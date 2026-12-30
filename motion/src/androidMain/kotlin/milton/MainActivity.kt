package app.readmilton.study

import android.content.*
import java.security.MessageDigest
import java.io.FileInputStream
import android.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.zip.ZipFile
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import kotlinx.coroutines.*
import milton.*
import milton.State
import java.io.File
import java.util.UUID

private class PdfEngine {
    val pool=PagePool((Runtime.getRuntime().maxMemory()/8).coerceAtMost(36L*1024*1024))
    private var active:File?=null
    private var renderer:PdfRenderer?=null

    fun open(file:File):PdfRenderer {
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        return try { PdfRenderer(fd) } catch(e:Exception){fd.close();throw e}
    }
    // Called only under the pool's renderer mutex, never on the UI thread.
    fun document(file:File):PdfRenderer {
        if(active!=file || renderer==null){
            close()
            renderer=open(file)
            active=file
        }
        return checkNotNull(renderer)
    }
    fun close(){
        renderer?.close()
        renderer=null
        active=null
    }
}

private class Pages(val file:File,val engine:PdfEngine):Pdf {
    override val count=engine.open(file).use{it.pageCount}
    // Leave room for the current page, its neighbors and small thumbnails.
    override val baseWidth=when {
        engine.pool.budget<14L*1024*1024->720
        engine.pool.budget<22L*1024*1024->900
        else->1080
    }
    override suspend fun extract(index:Int)=withContext(Dispatchers.IO){
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(file).use{doc->
            check(doc.currentAccessPermission.canExtractContent())
            com.tom_roush.pdfbox.text.PDFTextStripper().apply{
                startPage=index+1;endPage=index+1;sortByPosition=true
            }.getText(doc).replace(Regex("-\\r?\\n(?=[a-z])"),"")
        }
    }
    private fun key(index:Int,width:Int)=PageKey(file.name,index,width)
    override fun cached(index:Int,width:Int)=engine.pool.peek(key(index,width))
    override suspend fun render(index:Int,width:Int)=engine.pool.load(key(index,width)){
        engine.document(file).openPage(index).use{page->
            val h=(width.toLong()*page.height/page.width).coerceIn(1,4000).toInt()
            val bitmap=Bitmap.createBitmap(width,h,Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }
}
class MainActivity:ComponentActivity(){
    private val engine=PdfEngine()
    private val voice by lazy { Voice(applicationContext){state?.playing=false} }
    private val cleanup=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val handler=Handler(Looper.getMainLooper())
    private val pending=mutableMapOf<String,String>()
    private val flush=Runnable {
        if(pending.isNotEmpty()){
            val editor=prefs.edit()
            pending.forEach{(k,v)->editor.putString(k,v)}
            pending.clear()
            editor.apply()
        }
    }
    private fun save(key:String,value:String){
        pending[key]=value
        if(pending.size==1){
            handler.removeCallbacks(flush)
            handler.postDelayed(flush,180)
        }
    }
    override fun onPause(){
        state?.playing=false
        voice.transport(false,1f)
        state?.active=false
        handler.removeCallbacks(flush)
        flush.run()
        super.onPause()
    }
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level:Int){
        super.onTrimMemory(level)
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)engine.pool.clear()
    }
    private fun updatePower(){
        state?.batterySaver=getSystemService(PowerManager::class.java).isPowerSaveMode
    }
    private val powerChanges=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){updatePower()}
    }
    override fun onStart(){
        super.onStart()
        updatePower()
        registerReceiver(powerChanges,IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
    }
    override fun onStop(){
        unregisterReceiver(powerChanges)
        super.onStop()
        engine.pool.clear()
        cleanup.launch{engine.pool.releaseRenderer(engine::close)}
    }
    override fun onDestroy(){
        voice.dispose()
        handler.removeCallbacks(flush)
        flush.run()
        engine.pool.clear()
        cleanup.launch{engine.pool.releaseRenderer(engine::close);imports.withLock{catalog.close()};cleanup.cancel()}
        super.onDestroy()
    }
    private val prefs by lazy{getSharedPreferences("milton",MODE_PRIVATE)}
    private val shelf by lazy{File(filesDir,"books").apply{mkdirs()}}
    // The same files can outlive this Activity during a configuration change.
    private companion object { val imports=Mutex() }
    private fun digest(f:File):String{
        val md=MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use{input->
            val block=ByteArray(65536)
            while(true){
                val n=input.read(block)
                if(n<0)break
                md.update(block,0,n)
            }
        }
        return Base64.encodeToString(md.digest(),Base64.NO_WRAP)
    }
    private fun duplicate(f:File):File? {
        val hash=digest(f)
        catalog.match(hash)?.let{File(shelf,it)}?.takeIf{it.isFile}?.let{return it}
        for(other in shelf.listFiles().orEmpty()){
            if(other==f||other.length()!=f.length()||!prefs.contains("title:"+other.name))continue
            val key="sha:"+other.name
            val saved=prefs.getString(key,null)?:digest(other).also{prefs.edit().putString(key,it).apply()}
            if(saved==hash)return other
        }
        prefs.edit().putString("sha:"+f.name,hash).apply()
        return null
    }
    private suspend fun decode(f:File,title:String):Book {
        val pdf=when(f.extension){
            "pdf"->Pages(f,engine)
            "cbz","cbr"->Comics(f,engine.pool)
            else->null
        }
        val edition=when(f.extension){"epub"->edition(f);"fb2"->fiction(f);else->null}
        val source=edition?.source ?: if(pdf==null) TextSource(f.readText().replace("\r","").trim()) else null
        val pages=if(source==null)emptyList() else splitPages(source.text)
        val cover=try {
            when {
                pdf is Comics->pdf.cover()
                pdf!=null->pdf.render(0,260)
                edition?.cover==null->null
                f.extension=="fb2"->decodePicture(Base64.decode(edition.cover,Base64.DEFAULT),300)
                else->ZipFile(f).use{decodePicture(it.readBounded(edition.cover,5000000),300)}
            }
        }catch(e:CancellationException){throw e}catch(_:Exception){null}
        val imageLoader:(suspend (String)->androidx.compose.ui.graphics.ImageBitmap)?=
            if(f.extension!="epub")null else {path->withContext(Dispatchers.IO) {
                ZipFile(f).use{decodePicture(it.readBounded(path),800)}
            }}
        val b=Book(f.name,edition?.title.orEmpty().ifBlank{title},edition?.author.orEmpty().ifBlank{"On this device"},
            0,title,pages,pdf,source,cover,imageLoader)
        require(b.count in 1..5000)
        if(pdf==null){b.starts;b.wordCount}
        return b
    }
    private val catalog by lazy{Catalog(applicationContext)}
    private val incoming=kotlinx.coroutines.channels.Channel<List<android.net.Uri>>(16)
    private val refreshed=kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    @Suppress("DEPRECATION")
    private fun accept(intent:Intent){
        val files=runCatching{
            when(intent.action){
                Intent.ACTION_VIEW->listOfNotNull(intent.data)
                Intent.ACTION_SEND->listOfNotNull(intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM))
                Intent.ACTION_SEND_MULTIPLE->intent.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM).orEmpty()
                else->emptyList()
            }.filter{it.scheme=="content"}.distinct()
        }.getOrDefault(emptyList())
        if(files.isNotEmpty())incoming.trySend(files)
        else if(intent.action in listOf(Intent.ACTION_SEND,Intent.ACTION_SEND_MULTIPLE))state?.message="Share a book file as an attachment"
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        accept(intent)
    }
    private fun coverFile(f:File)=File(cacheDir,"cover-"+f.name+".webp")
    private suspend fun index(f:File,title:String):Book{
        val b=decode(f,title)
        val hash=prefs.getString("sha:"+f.name,null)?:digest(f)
        catalog.record(f,b,hash)
        prefs.edit().putString("title:"+f.name,b.title).putString("sha:"+f.name,hash).apply()
        runCatching{
            b.artwork?.let{picture->
                coverFile(f).outputStream().use{out->picture.asAndroidBitmap().compress(Bitmap.CompressFormat.WEBP,85,out)}
            }
        }
        return b
    }
    private fun compact(b:Book)=Book(b.id,b.title,b.author,0,b.title,emptyList(),artwork=b.artwork,
        indexedCount=b.count,indexedLength=b.length)
    private suspend fun importFile(uri:android.net.Uri,folder:Entry?=null):Book?=withContext(Dispatchers.IO){imports.withLock{
        if(folder!=null && catalog.seen(folder,shelf))return@withLock null
        val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
            if(it.moveToFirst())it.getString(0) else null
        }?:"Imported book"
        val ext=when(val suffix=name.substringAfterLast('.',"").lowercase()){
            "pdf","epub","fb2","cbz","cbr","txt"->suffix
            else->when(contentResolver.getType(uri)){
                "application/pdf"->"pdf"
                "application/epub+zip"->"epub"
                "text/plain"->"txt"
                "application/x-fictionbook+xml"->"fb2"
                "application/vnd.comicbook+zip","application/x-cbz"->"cbz"
                "application/vnd.comicbook-rar","application/x-cbr"->"cbr"
                else->error("Unknown file")
            }
        }
        val limit=when(ext){"txt"->1;"fb2"->11;"pdf","cbz","cbr"->128;else->32}*1024*1024
        val f=File(shelf,UUID.randomUUID().toString()+"."+ext)
        try{
            contentResolver.openInputStream(uri)!!.use{input->
                f.outputStream().use{output->
                    val buf=ByteArray(65536)
                    var total=0
                    while(true){
                        ensureActive()
                        val n=input.read(buf)
                        if(n<0)break
                        total+=n
                        require(total<=limit)
                        output.write(buf,0,n)
                    }
                }
            }
            val prior=duplicate(f)
            val b=if(prior!=null){
                f.delete()
                catalog.saved(prior)?:index(prior,prefs.getString("title:"+prior.name,null)?:name)
            }else index(f,name.substringBeforeLast('.'))
            if(folder!=null){
                catalog.remember(folder,b.id)
                if(b.stub)b else compact(b)
            }else b
        }catch(e:Exception){if(!prefs.contains("title:"+f.name))f.delete();throw e}
    }}
    private fun tree()=prefs.getString("tree",null)?.let{android.net.Uri.parse(it)}
    private suspend fun storage(s:State){
        s.bytes=withContext(Dispatchers.IO){shelf.listFiles().orEmpty().sumOf{it.length()}}
    }
    private suspend fun scan(s:State){
        val uri=tree()?:return
        if(s.scanning)return
        s.scanning=true
        s.scanInfo="Checking folder…"
        try{
            val files=withContext(Dispatchers.IO){contentResolver.findBooks(uri)}
            var added=0
            var failed=0
            for(entry in files){
                currentCoroutineContext().ensureActive()
                try{
                    val b=importFile(entry.uri,entry)?:continue
                    if(s.books.none{it.id==b.id}){
                        s.books.add(0,b)
                        added++
                    }
                }catch(e:CancellationException){throw e}catch(_:Exception){failed++}
            }
            storage(s)
            s.scanInfo="${files.size} checked · $added added"+if(failed>0)" · $failed skipped" else ""
            if(added>0)s.message="$added added to your library"
        }catch(e:CancellationException){throw e}
        catch(_:Exception){s.scanInfo="Can’t access the folder. Unlink and choose it again."}
        finally{s.scanning=false}
    }
    private var openJob:Job?=null
    private suspend fun remove(s:State,b:Book){
        val removed=withContext(Dispatchers.IO){imports.withLock{
            val f=File(shelf,b.id)
            if(f.exists()&&!f.delete())return@withLock false
            coverFile(f).delete()
            catalog.forget(b.id)
            true
        }}
        if(!removed){s.message="Couldn’t remove this copy";return}
        handler.removeCallbacks(flush)
        flush.run()
        val edit=prefs.edit()
        prefs.all.keys.filter{it.contains(b.id)}.forEach{edit.remove(it)}
        edit.apply()
        s.books.removeAll{it.id==b.id}
        s.put("history",(s.history-b.id).joinToString(","))
        if(s.recent==b.id){s.recent=s.history.firstOrNull()?:"2701";save("recent",s.recent)}
        s.selected=null
        engine.pool.clear()
        storage(s)
        s.message="Local copy removed"
    }
    private var state:State?=null
    override fun onResume(){
        super.onResume()
        state?.active=true
        refreshed.trySend(Unit)
        state?.systemReduce=!android.animation.ValueAnimator.areAnimatorsEnabled()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val s=State({pending[it]?:prefs.getString(it,null)},::save){
            window.decorView.performHapticFeedback(if(Build.VERSION.SDK_INT>=30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK)
        }
        s.define={word->
            try{
                startActivity(Intent(Intent.ACTION_DEFINE).putExtra(Intent.EXTRA_TEXT,word))
            }catch(_:android.content.ActivityNotFoundException){
                try{
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
                        .putExtra(Intent.EXTRA_PROCESS_TEXT,word).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true),"Look up"))
                }catch(_:android.content.ActivityNotFoundException){s.message="No dictionary available"}
            }
        }
        state=s
        if(savedInstanceState==null)accept(intent)
        s.narrator=voice
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)
        setContent {
            val scope=rememberCoroutineScope()
            LaunchedEffect(s.theme){
                WindowCompat.getInsetsController(window,window.decorView).apply{
                    isAppearanceLightStatusBars=s.theme<2
                    isAppearanceLightNavigationBars=s.theme<2
                }
            }
            val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
                if(uri!=null)incoming.trySend(listOf(uri))
            }
            val folder=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
                if(uri!=null)try{
                    contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    prefs.edit().putString("tree",uri.toString()).apply()
                    s.folderName=android.provider.DocumentsContract.getTreeDocumentId(uri)
                    refreshed.trySend(Unit)
                }catch(_:Exception){s.message="This provider didn’t grant folder access"}
            }
            LaunchedEffect(Unit){
                s.addFolder={folder.launch(null)}
                s.scanFolder={refreshed.trySend(Unit)}
                s.unlink={
                    tree()?.let{uri->runCatching{contentResolver.releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}}
                    prefs.edit().remove("tree").apply()
                    s.folderName=""
                    s.scanInfo=""
                }
                s.folderName=tree()?.let{android.provider.DocumentsContract.getTreeDocumentId(it)}.orEmpty()
                s.removeBook={b->scope.launch{remove(s,b)}}
                s.hydrate={b,notes->
                    openJob?.cancel()
                    openJob=scope.launch{
                        s.message="Opening book…"
                        try{
                            val full=withContext(Dispatchers.IO){imports.withLock{decode(File(shelf,b.id),b.title)}}
                            val idx=s.books.indexOfFirst{it.id==b.id}
                            if(idx>=0){
                                s.books[idx]=full
                                s.message=""
                                s.open(full,notes)
                            }
                        }catch(e:CancellationException){throw e}
                        catch(_:Exception){s.message="Can’t open this copy. Try importing the original."}
                    }
                }
                val restore=savedInstanceState?.getString("book")
                val stored=withContext(Dispatchers.IO){imports.withLock{
                    cacheDir.listFiles().orEmpty().filter{it.name.startsWith("read-") && it.extension=="wav" &&
                        it.lastModified()<System.currentTimeMillis()-86400000}.forEach{it.delete()}
                    shelf.listFiles().orEmpty().sortedByDescending{it.lastModified()}.mapNotNull{f->
                        val title=prefs.getString("title:"+f.name,null)?:return@mapNotNull null
                        runCatching{
                            val entry=catalog.saved(f)
                            if(entry==null)compact(index(f,title))
                            else entry.copy(artwork=runCatching{decodePicture(coverFile(f).readBytes(),300)}.getOrNull())
                        }.getOrNull()
                    }
                }}
                s.books.addAll(0,stored.filter{book->s.books.none{it.id==book.id}})
                if(restore!=null)s.books.find{it.id==restore}?.let{s.open(it)}
                storage(s)
                launch{for(event in refreshed)scan(s)}
                for(batch in incoming){
                    var added=0
                    var errors=0
                    for(uri in batch){
                        try{
                            s.message="Opening file…"
                            val b=importFile(uri)?:continue
                            val existing=s.books.find{it.id==b.id}
                            if(existing==null){
                                s.books.add(0,if(batch.size>1&&!b.stub)compact(b) else b)
                                added++
                            }
                            if(batch.size==1){
                                s.message=if(existing!=null)"Already in your library" else ""
                                s.open(existing?:b)
                            }
                        }catch(e:CancellationException){throw e}
                        catch(_:Exception){errors++;s.message="Couldn’t open this file. Check its format, size or encryption."}
                    }
                    if(batch.size>1)s.message="$added added · $errors skipped · ${batch.size-errors-added} already saved"
                    storage(s)
                }
            }
            // Bound retained full documents while keeping the most recent three warm.
            LaunchedEffect(s.reader){
                val keep=s.history.take(3)
                s.books.toList().forEachIndexed{i,b->
                    if(b.cover==0&&!b.stub&&b.id !in keep && s.reader!==b)s.books[i]=compact(b)
                }
            }
            BackHandler(s.reader!=null||s.panel!=null||s.tab!=0){s.back()}
            Milton(s){picker.launch(arrayOf("*/*"))}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){
        outState.putString("book",state?.reader?.id)
        super.onSaveInstanceState(outState)
    }
}
