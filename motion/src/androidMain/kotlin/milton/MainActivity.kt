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
        handler.removeCallbacks(flush)
        flush.run()
        engine.pool.clear()
        cleanup.launch{engine.pool.releaseRenderer(engine::close);cleanup.cancel()}
        super.onDestroy()
    }
    private val prefs by lazy{getSharedPreferences("milton",MODE_PRIVATE)}
    private val shelf by lazy{File(filesDir,"books").apply{mkdirs()}}
    private val imports=Mutex()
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
    private var state:State?=null
    override fun onResume(){
        super.onResume()
        state?.active=true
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
        setContent {
            val scope=rememberCoroutineScope()
            LaunchedEffect(s.theme){
                WindowCompat.getInsetsController(window,window.decorView).apply{
                    isAppearanceLightStatusBars=s.theme<2
                    isAppearanceLightNavigationBars=s.theme<2
                }
            }
            LaunchedEffect(Unit){
                val stored=withContext(Dispatchers.IO){imports.withLock{
                    shelf.listFiles().orEmpty().sortedByDescending{it.lastModified()}.mapNotNull{f->
                        val title=prefs.getString("title:"+f.name,null)?:return@mapNotNull null
                        runCatching{decode(f,title)}.getOrNull()
                    }
                }}
                s.books.addAll(0,stored.filter{book->s.books.none{it.id==book.id}})
                savedInstanceState?.getString("book")?.let{id->s.books.find{it.id==id}?.let{s.open(it)}}
            }
            val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
                if(uri!=null)scope.launch {
                    s.message="Opening file…"
                    try {
                        var existing=false
                        val b=withContext(Dispatchers.IO){imports.withLock{
                            val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                                if(it.moveToFirst())it.getString(0) else null
                            }?:"Imported book"
                            val ext=when(val suffix=name.substringAfterLast('.',"").lowercase()){
                                "pdf","epub","fb2","cbz","cbr","txt"->suffix
                                else->when(contentResolver.getType(uri)){
                                    "application/pdf"->"pdf"
                                    "application/epub+zip"->"epub"
                                    "text/plain"->"txt"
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
                                            val n=input.read(buf)
                                            if(n<0)break
                                            total+=n
                                            require(total<=limit)
                                            output.write(buf,0,n)
                                        }
                                    }
                                }
                                val prior=duplicate(f)
                                if(prior!=null){
                                    existing=true
                                    f.delete()
                                    return@withLock decode(prior,prefs.getString("title:"+prior.name,null)?:name)
                                }
                                decode(f,name.substringBeforeLast('.')).also{prefs.edit().putString("title:"+f.name,it.title).apply()}
                            }catch(e:Exception){f.delete();throw e}
                        }}
                        val chosen=s.books.firstOrNull{it.id==b.id}?:b.also{s.books.add(0,it)}
                        s.message=if(existing)"Already in your library" else ""
                        s.open(chosen)
                    }catch(e:CancellationException){throw e}
                    catch(e:Exception){s.message="Couldn’t open this file. Check its format, size or encryption."}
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
