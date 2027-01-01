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
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import kotlinx.coroutines.*
import milton.*
import milton.State
import java.io.File
import java.util.UUID

class MainActivity:ComponentActivity(){
    private val engine=PdfEngine{name->assets.open(name).use{it.readBytes()}}
    private val voice by lazy { Voice(applicationContext){state?.playing=false} }
    private val cleanup=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val handler=Handler(Looper.getMainLooper())
    private val pending=mutableMapOf<String,String>()
    private var shelved=false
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
        // Listening carries on. Playback keeps the process alive and offers the controls.
        state?.active=false
        handler.removeCallbacks(flush)
        flush.run()
        updateWidget()
        super.onPause()
    }
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level:Int){
        super.onTrimMemory(level)
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)engine.pool.clear()
        if(level==android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL||level>=android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)slim()
    }
    /** Give back whatever can be loaded again. Speech that is playing keeps its voice and its place in the text. */
    private fun slim(){
        val playing=state?.playing==true
        if(!playing)voice.rest()
        cleanup.launch{engine.release(keepText=playing)}
    }
    private fun updateWidget(){
        val s=state?:return
        if(!shelved)return
        val b=s.books.find{it.id==s.recent}
        val percent=b?.let{s.progress(it)}?:0
        cleanup.launch{
            runCatching{
                val art=b?.artwork?.asAndroidBitmap()?:b?.takeIf{it.cover>0}?.let{
                    milton.assets.Res.readBytes("drawable/cover${it.cover}.webp").let{d->android.graphics.BitmapFactory.decodeByteArray(d,0,d.size)}
                }?:b?.takeIf{it.cover==0}?.let{cover(it.id)?.asAndroidBitmap()}
                if(b!=null)ShelfWidget.keep(applicationContext,b.title,percent,art)
            }.onFailure{android.util.Log.w("Milton","Widget",it)}
        }
    }
    /** The widget or the launcher shortcut asked for the current book. */
    private var continuing=false
    private fun carryOn(){
        val s=state?:return
        if(!continuing||!shelved)return
        continuing=false
        if(s.reader?.id==s.recent)return
        s.books.find{it.id==s.recent}?.let{s.open(it)}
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
        val playing=state?.playing==true
        cleanup.launch{engine.release(keepText=playing)}
    }
    override fun onDestroy(){
        if(live===this)Playback.idle={}
        Playback.show(applicationContext,null,null)
        if(live===this)live=null
        voice.dispose()
        handler.removeCallbacks(flush)
        flush.run()
        engine.pool.clear()
        cleanup.launch{engine.release();imports.withLock{catalog.close()};cleanup.cancel()}
        super.onDestroy()
    }
    private val prefs by lazy{getSharedPreferences("milton",MODE_PRIVATE)}
    private val shelf by lazy{File(filesDir,"books").apply{mkdirs()}}
    /** Copies still being made, and an empty `<id>.new` for each book that is only half added or half removed. */
    private val arriving by lazy{File(filesDir,"arriving").apply{mkdirs()}}
    // The same files can outlive this Activity during a configuration change.
    private companion object {
        val imports=Mutex()
        /** The Activity on screen, which can change during a long restore. */
        var live:MainActivity?=null
        /** Leftovers belong to an earlier process, so look for them once. */
        var swept=false
        var notice=""
    }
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
    private fun duplicate(f:File,hash:String):File? {
        catalog.matches(hash).map{File(shelf,it)}.firstOrNull{it.isFile&&it.extension==f.extension}?.let{return it}
        // Everything in the catalog has just been compared. Asking 5,000 files for their size takes far longer.
        val known=catalog.ids()
        for(name in shelf.list().orEmpty()){
            if(name in known||!prefs.contains("title:$name"))continue
            val other=File(shelf,name)
            if(other.extension!=f.extension||other.length()!=f.length())continue
            val key="sha:"+other.name
            val saved=prefs.getString(key,null)?:digest(other).also{prefs.edit().putString(key,it).apply()}
            if(saved==hash)return other
        }
        return null
    }
    /** The same bytes as a book whose private copy has gone. Give it back its old ID, and so its notes. */
    private fun returned(f:File,hash:String):Pair<File,String>? {
        val id=prefs.all.entries.firstOrNull{(k,v)->k.startsWith("sha:")&&v==hash&&!File(shelf,k.drop(4)).isFile&&
            k.endsWith("."+f.extension)&&prefs.contains("title:"+k.drop(4))}?.key?.drop(4)?:return null
        val home=File(shelf,id)
        return if(f.renameTo(home))home to prefs.getString("title:$id",null).orEmpty() else null
    }
    private fun lost():List<String> {
        val here=shelf.list().orEmpty().toHashSet()
        return prefs.all.entries.filter{(k,v)->k.startsWith("title:")&&v is String&&k.drop(6) !in here}.map{it.value.toString()}.sorted()
    }
    /** Finish what an earlier process left behind. Only files named by a mark are deleted, and never a book on the shelf. */
    private fun sweep(){
        if(swept)return
        swept=true
        val known=catalog.ids()
        for(f in arriving.listFiles().orEmpty()){
            val id=f.name.removeSuffix(".new")
            if(id!=f.name&&id !in known&&!prefs.contains("title:$id"))File(shelf,id).delete()
            f.delete()
        }
        // PDFBox and 0.5 delete these themselves, unless the process ends first.
        cacheDir.listFiles().orEmpty().filter{it.name.startsWith("PDFBox")&&it.extension=="tmp"||it.name.startsWith("read-")&&it.extension=="wav"}.forEach{it.delete()}
    }
    /** The phone was short of memory. The file itself may be fine. */
    private class Crowded(cause:Throwable):java.io.IOException("Not enough memory for this file",cause)
    /** A damaged or hostile file can exhaust the stack or the memory. That refuses the file. It must not end the app. */
    private suspend fun decode(f:File,title:String):Book=try{read(f,title)}
        catch(e:StackOverflowError){throw java.io.IOException("Nested too deeply",e)}
        catch(e:OutOfMemoryError){engine.pool.clear();throw Crowded(e)}
    private suspend fun read(f:File,title:String):Book {
        val pdf=when(f.extension){
            "pdf"->Pages(f,engine,File(cacheDir,"scan-"+f.name))
            "cbz","cbr"->Comics(f,engine.pool,File(cacheDir,"comic-"+f.name))
            else->null
        }
        val edition=when(f.extension){"epub"->edition(f);"fb2"->fiction(f);"md"->markdown(decodeText(f.readBytes()));"docx"->wordFile(f);"odt"->openText(f);"rtf"->richText(f.readBytes())
            "html"->webPage(f.readBytes());else->null}
        val words=if(f.extension in setOf("txt","md"))decoded(f.readBytes()) else null
        val beside=picturesOf(f.name)
        val source=(edition?.source ?: words?.let{plainText(it.text)})?.let{x->
            // Only pictures that were copied in take up room on a page.
            if(f.extension=="md"&&x.pictures.isNotEmpty())TextSource(x.text,x.marks,x.chapters,x.pictures.filter{File(beside,pictureName(it.path)).isFile},x.quiet,x.links) else x
        }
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
            if(source?.pictures.isNullOrEmpty())null else {path->withContext(Dispatchers.IO) {
                decodePicture(when(f.extension){
                    "fb2"->fictionPicture(f,path)
                    "rtf"->richPicture(f,path)
                    "md"->File(beside,pictureName(path)).readBytes()
                    else->ZipFile(f).use{it.readBounded(path)}
                },800)
            }}
        val b=Book(f.name,edition?.title.orEmpty().ifBlank{title},edition?.author.orEmpty().ifBlank{"On this device"},
            0,title,pages,pdf,source,cover,imageLoader,rtl=edition?.rtl==true||(pdf as? Comics)?.rtl==true,
            raw=if(f.extension=="md")words!!.text else "",guess=words?.guess.orEmpty())
        require(b.count in 1..5000)
        if(pdf==null)b.starts
        return b
    }
    private fun picturesOf(id:String)=File(filesDir,"pictures/$id")
    private fun pictureName(path:String)=path.hashCode().toUInt().toString(16)
    /** Copy the pictures a Markdown file names from the linked folder it lives in. Nothing else on the phone is read. */
    private suspend fun gather(id:String,from:Entry){
        val home=picturesOf(id)
        var room=60_000_000L
        for(pic in markdown(decodeText(File(shelf,id).readBytes())).source.pictures.distinctBy{it.path}){
            currentCoroutineContext().ensureActive()
            val to=File(home,pictureName(pic.path))
            if(to.isFile||room<=0)continue
            val part=File(home,to.name+".part")
            try{
                val uri=contentResolver.beside(from,pic.path)?:continue
                home.mkdirs()
                contentResolver.openInputStream(uri)!!.use{input->part.outputStream().use{out->
                    val bytes=ByteArray(65536)
                    var size=0L
                    while(true){val n=input.read(bytes);if(n<0)break;size+=n;if(size>12_000_000)throw java.io.IOException("Too large");out.write(bytes,0,n)}
                    room-=size
                }}
                part.renameTo(to)
            }catch(e:CancellationException){throw e}catch(_:Exception){}
            finally{part.delete()}
        }
    }
    private val catalog by lazy{Catalog(applicationContext)}
    private val incoming=kotlinx.coroutines.channels.Channel<List<android.net.Uri>>(kotlinx.coroutines.channels.Channel.UNLIMITED)
    private val refreshed=kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    @Suppress("DEPRECATION")
    private fun accept(intent:Intent){
        if(intent.action==Continue){continuing=true;carryOn();return}
        val files=runCatching{
            when(intent.action){
                Intent.ACTION_VIEW->listOfNotNull(intent.data)
                Intent.ACTION_SEND->listOfNotNull(intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM))
                Intent.ACTION_SEND_MULTIPLE->intent.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM).orEmpty()
                else->emptyList()
            }.filter{it.scheme=="content"}.distinct()
        }.getOrDefault(emptyList())
        if(files.isNotEmpty())ask(files)
        else if(intent.action in listOf(Intent.ACTION_SEND,Intent.ACTION_SEND_MULTIPLE))state?.message="Milton opens files, not links or text"
    }
    /** Requests that have not finished. They survive if Android ends the process meanwhile. */
    private val asked=mutableListOf<List<android.net.Uri>>()
    private fun ask(files:List<android.net.Uri>){asked.add(files);incoming.trySend(files)}
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        accept(intent)
    }
    private fun coverFile(f:File)=File(cacheDir,"cover-"+f.name+".webp")
    private suspend fun index(f:File,title:String,sum:String?=null):Book{
        val b=decode(f,title)
        val hash=sum?:prefs.getString("sha:"+f.name,null)?:digest(f)
        catalog.record(f,b,hash)
        prefs.edit().putString("title:"+f.name,b.title).putString("sha:"+f.name,hash).apply()
        b.artwork?.let{store(f,it)}
        return b
    }
    /** Decode a shelf cover on demand. Android may clear the cache at any time, so rebuild from the book. */
    private suspend fun cover(id:String):androidx.compose.ui.graphics.ImageBitmap?=withContext(Dispatchers.IO){
        val f=File(shelf,id)
        val saved=coverFile(f)
        if(saved.isFile){
            if(saved.length()==0L)return@withContext null
            runCatching{return@withContext decodePicture(saved.readBytes(),300)}
        }
        if(!f.isFile)return@withContext null
        // A whole book is read for this. A fast scroll must not start dozens at once.
        withContext(rebuilding){
            val picture=try{decode(f,"").artwork}catch(e:CancellationException){throw e}catch(_:Exception){null}
            if(picture!=null)store(f,picture)
            // Remember that a book has none, or it would be read again each time it scrolls into view.
            else if(f.extension !in setOf("pdf","cbz","cbr"))runCatching{coverFile(f).writeBytes(ByteArray(0))}
            picture
        }
    }
    @OptIn(ExperimentalCoroutinesApi::class) private val rebuilding=Dispatchers.IO.limitedParallelism(2)
    private fun store(f:File,picture:androidx.compose.ui.graphics.ImageBitmap)=runCatching{
        @Suppress("DEPRECATION")
        coverFile(f).outputStream().use{out->picture.asAndroidBitmap().compress(Bitmap.CompressFormat.WEBP,85,out)}
    }
    private fun compact(b:Book)=Book(b.id,b.title,b.author,0,b.title,emptyList(),
        indexedCount=b.count,indexedLength=b.length)
    /** [tries] counts earlier attempts at a folder's document that ended with the process. */
    private suspend fun importFile(uri:android.net.Uri,folder:Entry?=null,tries:Int=0):Book=withContext(Dispatchers.IO){
        val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
            if(it.moveToFirst())it.getString(0) else null
        }?:"Imported book"
        val type=BookType.of(name,contentResolver.getType(uri))?:throw Refused("Milton can’t open this kind of file")
        val ext=type.suffix
        val limit=type.megabytes*1024*1024
        val f=File(arriving,UUID.randomUUID().toString()+"."+ext)
        // Copy before taking the lock. A provider that stalls must not hold up the rest of the library.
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
                        if(total>limit)throw Refused("This file is too big. The limit for ${ext.uppercase()} is ${type.megabytes} MB.")
                        output.write(buf,0,n)
                    }
                }
            }
            imports.withLock{
                ensureActive()
                if(folder!=null)catalog.remember(folder,"?${tries+1}")
                val b=try{shelve(f,name)}catch(e:Exception){
                    // Blame the file only when the phone was not the cause. Running out of memory still counts as a try.
                    if(folder!=null)runCatching{catalog.remember(folder,when{
                        e is CancellationException||e is android.database.SQLException||StatFs(filesDir.path).availableBytes<20_000_000->"?$tries"
                        e is Crowded->"?${tries+1}"
                        else->unreadable
                    })}
                    throw e
                }
                if(folder!=null){
                    catalog.remember(folder,b.id)
                    if(b.stub)b else compact(b)
                }else b
            }
        }catch(e:Refused){
            // Too large. There is no reason to copy it again at the next check.
            if(folder!=null)catalog.remember(folder,unreadable)
            throw e
        }finally{f.delete()}
    }
    /** What a folder's document is worth until it changes or Milton does. */
    private val unreadable by lazy{"!"+packageManager.getPackageInfo(packageName,0).longVersionCode}
    /** Turn a finished copy into a book, or find the book it already is. */
    private suspend fun shelve(copy:File,name:String):Book {
        val hash=digest(copy)
        returned(copy,hash)?.let{(home,title)->
            val again=index(home,title,hash)
            handler.post{state?.message="Your notes and place are back"}
            return again
        }
        duplicate(copy,hash)?.let{return catalog.saved(it)?:index(it,prefs.getString("title:"+it.name,null)?:name,hash)}
        val f=File(shelf,copy.name)
        val mark=File(arriving,f.name+".new")
        mark.createNewFile()
        try{
            if(!copy.renameTo(f))throw java.io.IOException("Could not keep the copy")
            return index(f,name.substringBeforeLast('.'),hash)
        }catch(e:Exception){if(!prefs.contains("title:"+f.name)){f.delete();coverFile(f).delete()};throw e}
        finally{mark.delete()}
    }
    /** 0.7 and earlier linked one folder under "tree". */
    private fun trees()=(prefs.getString("trees",null)?:prefs.getString("tree",null)).orEmpty().lines().filter{it.isNotBlank()}.map{android.net.Uri.parse(it)}
    private fun link(all:List<android.net.Uri>){
        prefs.edit().putString("trees",all.distinct().joinToString("\n")).remove("tree").apply()
        state?.let(::showFolders)
    }
    private fun folderName(uri:android.net.Uri)=android.provider.DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifBlank{"Storage"}
    private fun showFolders(s:State){
        val all=trees().associate{it.toString() to folderName(it)}
        s.folders.keys.retainAll(all.keys)
        s.folders.putAll(all)
    }
    /** Runs outside the screen's lifetime, so turning the phone does not cut it short. */
    private fun library(s:State,label:String,work:suspend ()->String){
        if(s.busy.isNotEmpty())return
        s.busy=label
        handler.removeCallbacks(flush)
        flush.run()
        cleanup.launch{
            val said=try{imports.withLock{work()}}catch(e:CancellationException){throw e}
                catch(e:BadBackup){e.message.orEmpty()}
                catch(e:Exception){android.util.Log.w("Milton","Backup",e);"That didn’t work. Check free space and try again."}
            handler.post{s.busy="";(live?.state?:s).message=said}
        }
    }
    private fun texts()=prefs.all.mapNotNull{(k,v)->(v as? String)?.let{k to it}}.toMap()
    private fun backUp(s:State,uri:android.net.Uri)=library(s,"Backing up…"){
        val data=texts()
        val files=shelf.listFiles().orEmpty().filter{"title:"+it.name in data}
        try{
            contentResolver.openOutputStream(uri,"w")!!.use{out->
                writeBackup(out,files,data){n->handler.post{s.busy="Backing up ${n+1} of ${files.size}…"}}
            }
        }catch(e:Exception){
            runCatching{android.provider.DocumentsContract.deleteDocument(contentResolver,uri)}
            throw e
        }
        "Backed up ${files.size} ${if(files.size==1)"book" else "books"} and your notes"
    }
    private fun restore(s:State,uri:android.net.Uri)=library(s,"Restoring…"){
        val result=contentResolver.openInputStream(uri)!!.use{input->
            readBackup(input,File(filesDir,"restore"),shelf,::texts){n->handler.post{s.busy="Checking book ${n+1}…"}}
        }
        val edit=prefs.edit()
        result.changes.forEach{(k,v)->edit.putString(k,v)}
        check(edit.commit())
        var bad=0
        result.books.forEachIndexed{i,f->
            handler.post{s.busy="Adding ${i+1} of ${result.books.size}…"}
            try{index(f,prefs.getString("title:"+f.name,null)?:"Restored book")}
            catch(e:CancellationException){throw e}catch(_:Exception){bad++}
        }
        val said="${result.books.size-bad} restored · ${result.already} already here"+if(bad>0)" · $bad couldn’t be opened" else ""
        // Start again from what is saved, so nothing on screen is out of date.
        notice=said
        handler.post{live?.recreate()}
        said
    }
    /** Open one of Android's file choosers. A few phones have none, or it is switched off. */
    private fun ask(s:State,open:()->Unit){
        try{open()}catch(_:android.content.ActivityNotFoundException){s.message="Your phone’s Files app is off or missing"}
    }
    private suspend fun storage(s:State){
        s.bytes=withContext(Dispatchers.IO){shelf.listFiles().orEmpty().sumOf{it.length()}}
        s.audioBytes=withContext(Dispatchers.IO){File(cacheDir,"speech").listFiles().orEmpty().sumOf{it.length()}}
        s.lost=withContext(Dispatchers.IO){lost()}
    }
    private suspend fun scan(s:State){
        val linked=trees()
        if(linked.isEmpty()||s.scanning)return
        s.scanning=true
        s.scanInfo="Checking…"
        try{
            val lost=mutableListOf<String>()
            val files=withContext(Dispatchers.IO){linked.flatMap{uri->
                try{contentResolver.findBooks(uri)}
                catch(e:CancellationException){throw e}
                catch(_:Exception){lost.add(folderName(uri));emptyList()}
            }}
            var added=0
            var failed=0
            // Decide in one pass, off the main thread. Most checks find nothing new.
            val fresh=withContext(Dispatchers.IO){
                val known=catalog.sources()
                val here=shelf.list().orEmpty().toHashSet()
                files.mapNotNull{entry->
                    val outcome=known[entry.uri.toString()]?.takeIf{it.first==entry.stamp}?.second
                    val tries=outcome?.takeIf{it.startsWith("?")}?.drop(1)?.toIntOrNull()?:0
                    when{
                        outcome==null->entry to 0
                        outcome.isEmpty()||outcome in here->null
                        outcome==unreadable->{failed++;null}
                        // Twice this document was being read when the process ended. Do not let it end every start.
                        tries>=2->{catalog.remember(entry,unreadable);failed++;null}
                        else->entry to tries
                    }
                }
            }
            for((entry,tries) in fresh){
                currentCoroutineContext().ensureActive()
                try{
                    val b=importFile(entry.uri,entry,tries)
                    if(b.id.endsWith(".md"))withContext(Dispatchers.IO){runCatching{gather(b.id,entry)}}
                    if(s.books.none{it.id==b.id}){
                        s.books.add(0,b)
                        added++
                    }
                }catch(e:CancellationException){throw e}catch(_:Exception){failed++}
            }
            storage(s)
            s.scanInfo=listOfNotNull("$failed ${if(failed==1)"file" else "files"} couldn’t be opened".takeIf{failed>0},"Can’t open ${lost.joinToString()}. Link it again.".takeIf{lost.isNotEmpty()}).joinToString("\n")
            if(added>0)s.message="$added ${if(added==1)"book" else "books"} added"
        }catch(e:CancellationException){throw e}
        catch(_:Exception){s.scanInfo="Couldn’t check for new books"}
        finally{s.scanning=false}
    }
    private var openJob:Job?=null
    private suspend fun remove(s:State,b:Book){
        handler.removeCallbacks(flush)
        flush.run()
        val removed=withContext(Dispatchers.IO){imports.withLock{
            // Forget first and delete last. If this is cut short, the mark lets the next start finish it,
            // and the book neither returns from its folder nor shows up as missing.
            val f=File(shelf,b.id)
            val mark=File(arriving,f.name+".new")
            mark.createNewFile()
            catalog.forget(b.id)
            val edit=prefs.edit()
            prefs.all.keys.filter{it.contains(b.id)}.forEach{edit.remove(it)}
            if(!edit.commit())android.util.Log.w("Milton","A removal was not saved")
            coverFile(f).delete()
            File(cacheDir,"comic-"+f.name).deleteRecursively()
            File(cacheDir,"scan-"+f.name).deleteRecursively()
            picturesOf(f.name).deleteRecursively()
            (!f.exists()||f.delete()).also{if(it)mark.delete()}
        }}
        if(!removed)android.util.Log.w("Milton","A removed copy is deleted at the next start")
        s.covers.drop(b.id)
        s.books.removeAll{it.id==b.id}
        s.put("history",(s.history-b.id).joinToString(","))
        if(s.recent==b.id){s.recent=s.history.firstOrNull()?:"2701";save("recent",s.recent)}
        s.selected=null
        engine.pool.clear()
        storage(s)
        s.message="Book removed"
    }
    private var state:State?=null
    override fun onResume(){
        super.onResume()
        state?.active=true
        refreshed.trySend(Unit)
        state?.systemReduce=!android.animation.ValueAnimator.areAnimatorsEnabled()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        // Hold the M until the reader's own shelf is ready, so samples never flash by.
        val launched=SystemClock.uptimeMillis()
        val splash=installSplashScreen()
        splash.setKeepOnScreenCondition{!shelved&&SystemClock.uptimeMillis()-launched<1500}
        // The M lifts slightly while its page melts into the library.
        splash.setOnExitAnimationListener{shown->
            val ease=android.view.animation.PathInterpolator(.2f,0f,0f,1f)
            // Android gives no icon after some launches.
            runCatching{shown.iconView}.getOrNull()?.animate()?.alpha(0f)?.scaleX(1.12f)?.scaleY(1.12f)?.setDuration(260)?.setInterpolator(ease)?.start()
            shown.view.animate().alpha(0f).setStartDelay(90).setDuration(340).setInterpolator(ease).withEndAction{
                // Removing it resets the color of the status bar icons, so put the reader's back.
                val bars=WindowCompat.getInsetsController(window,window.decorView)
                val status=bars.isAppearanceLightStatusBars
                val navigation=bars.isAppearanceLightNavigationBars
                shown.remove()
                bars.isAppearanceLightStatusBars=status
                bars.isAppearanceLightNavigationBars=navigation
            }.start()
        }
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
                }catch(_:android.content.ActivityNotFoundException){s.message="No dictionary app found"}
            }
        }
        state=s
        live=this
        @Suppress("DEPRECATION")
        if(savedInstanceState==null)accept(intent)
        else savedInstanceState.getParcelableArrayList<android.net.Uri>("arriving")?.takeIf{it.isNotEmpty()}?.let(::ask)
        s.narrator=voice
        Playback.idle=::slim
        s.announce={now->Playback.show(applicationContext,now,s)}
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
                if(uri!=null)ask(listOf(uri))
            }
            val folder=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
                if(uri!=null)try{
                    contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    link(trees()+uri)
                    refreshed.trySend(Unit)
                }catch(_:Exception){s.message="Milton can’t open that folder"}
            }
            val saver=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null)backUp(s,uri)}
            val opener=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)restore(s,uri)}
            LaunchedEffect(Unit){
                s.backUp={ask(s){saver.launch("Milton backup ${java.time.LocalDate.now()}.zip")}}
                // Providers disagree about the type of a zip, and Android greys out what does not match.
                s.restore={ask(s){opener.launch(arrayOf("*/*"))}}
                s.browse={address->
                    try{startActivity(Intent(if(address.startsWith("mailto:",true))Intent.ACTION_SENDTO else Intent.ACTION_VIEW,android.net.Uri.parse(address)))}
                    catch(_:android.content.ActivityNotFoundException){s.message="No app can open this link"}
                }
                s.clearAudio={scope.launch{
                    withContext(Dispatchers.IO){File(cacheDir,"speech").listFiles().orEmpty().forEach{it.delete()}}
                    storage(s)
                    s.message="Saved audio cleared"
                }}
                s.share={title,text->
                    if(text.length>200_000)s.message="There are too many notes to share at once"
                    else startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT,title).putExtra(Intent.EXTRA_TEXT,text),null))
                }
                s.loadCover=::cover
                s.version=packageManager.getPackageInfo(packageName,0).versionName.orEmpty()
                s.addFolder={ask(s){folder.launch(null)}}
                s.scanFolder={refreshed.trySend(Unit)}
                s.unlink={address->
                    runCatching{contentResolver.releasePersistableUriPermission(android.net.Uri.parse(address),Intent.FLAG_GRANT_READ_URI_PERMISSION)}
                    link(trees().filter{it.toString()!=address})
                    s.scanInfo=""
                }
                showFolders(s)
                s.removeBook={b->scope.launch{remove(s,b)}}
                s.hydrate={b,notes->
                    openJob?.cancel()
                    val visit=s.visit
                    openJob=scope.launch{
                        s.message="Opening book…"
                        try{
                            val full=withContext(Dispatchers.IO){decode(File(shelf,b.id),b.title)}
                            val idx=s.books.indexOfFirst{it.id==b.id}
                            if(idx>=0){
                                s.books[idx]=full
                                if(s.message=="Opening book…")s.message=""
                                // A newer open or Back wins over a slow one.
                                if(s.visit==visit)s.open(full,notes)
                            }
                        }catch(e:CancellationException){throw e}
                        catch(_:Exception){
                            // Adding the file again restores a missing copy. It cannot repair a damaged one.
                            s.message=if(File(shelf,b.id).isFile)"Milton can’t open this book. It may be damaged."
                                else "This book’s file is missing. Add it again to get your notes and place back."
                        }
                    }
                }
                val restore=savedInstanceState?.getString("book")
                val unlisted=mutableListOf<Book>()
                val stored=withContext(Dispatchers.IO){imports.withLock{
                    sweep()
                    val known=catalog.all()
                    // Read each date once. Sorting by a live date is slow and can change midway.
                    shelf.listFiles().orEmpty().map{it to it.lastModified()}.sortedByDescending{it.second}.mapNotNull{(f,_)->
                        val row=known[f.name]?.takeIf{it.first==f.length()}?.second
                        // The title is saved a moment after the catalog. A process that ended in between lost only that.
                        val title=prefs.getString("title:"+f.name,null)
                            ?:row?.title?.also{prefs.edit().putString("title:"+f.name,it).apply()}?:return@mapNotNull null
                        // Show the book now and read it afterwards. One that cannot be read stays visible, with its notes.
                        row?:Book(f.name,title,"On this device",0,title,emptyList(),indexedCount=1,indexedLength=1_000_000).also(unlisted::add)
                    }
                }}
                s.books.addAll(0,stored.filter{book->s.books.none{it.id==book.id}})
                shelved=true
                if(notice.isNotEmpty()){s.message=notice;notice=""}
                if(restore!=null)s.books.find{it.id==restore}?.let{s.open(it)}
                carryOn()
                storage(s)
                launch{
                    for(b in unlisted){
                        val again=withContext(Dispatchers.IO){imports.withLock{
                            val f=File(shelf,b.id)
                            // It may have been opened or removed meanwhile.
                            // A file that ends the process twice is left for the reader to open by choice.
                            val key="tries:"+b.id
                            val tries=prefs.getInt(key,0)
                            if(!f.isFile||!prefs.contains("title:"+b.id)||tries>=2)null
                            else try{
                                check(prefs.edit().putInt(key,tries+1).commit())
                                compact(index(f,b.title))
                            }catch(e:CancellationException){throw e}catch(_:Exception){null}
                            finally{prefs.edit().remove(key).apply()}
                        }}?:continue
                        val at=s.books.indexOfFirst{it===b}
                        if(at>=0)s.books[at]=again
                    }
                    for(event in refreshed)scan(s)
                }
                var latest=0
                // Each request runs on its own, so a file that is slow to arrive does not hold up the next one.
                for(batch in incoming)launch{
                    val turn=++latest
                    val visit=s.visit
                    var added=0
                    var errors=0
                    for(uri in batch){
                        try{
                            s.message="Opening file…"
                            val b=importFile(uri)
                            val existing=s.books.find{it.id==b.id}
                            if(existing==null){
                                s.books.add(0,if(batch.size>1&&!b.stub)compact(b) else b)
                                added++
                            }
                            if(batch.size==1){
                                // A newer request, or a book opened meanwhile, wins over a slow one.
                                val open=turn==latest&&s.visit==visit
                                s.message=if(existing!=null)"Already in your library" else if(open&&b.guess.isNotEmpty())"Read as ${b.guess} text. If letters look wrong, save the file as UTF-8 and add it again." else if(open)"" else "Added to your library"
                                if(open)s.open(existing?:b)
                            }
                        }catch(e:CancellationException){throw e}
                        catch(e:Exception){errors++;s.message=(e as? Refused)?.message?:"Milton can’t open this file. It may be damaged, locked or empty."}
                    }
                    if(batch.size>1)s.message=listOf(added to "added",batch.size-errors-added to "already here",errors to "couldn’t be opened")
                        .filter{it.first>0}.joinToString(" · "){"${it.first} ${it.second}"}
                    asked.remove(batch)
                    storage(s)
                }
            }
            // Saved audio grows while listening.
            LaunchedEffect(s.settings){if(s.settings)storage(s)}
            // Bound retained full documents while keeping the most recent three warm.
            LaunchedEffect(s.reader){
                val keep=s.history.take(3)
                s.books.toList().forEachIndexed{i,b->
                    if(b.cover==0&&!b.stub&&b.id !in keep && s.reader!==b)s.books[i]=compact(b)
                }
            }
            LaunchedEffect(s.reader,s.position,s.listening,s.active){
                // Long pages outlast the screen timeout. Let go after ten idle minutes.
                val on=s.active&&s.reader!=null&&!s.listening
                if(on)window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if(on)delay(600_000)
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            PredictiveBackHandler(s.reader!=null||s.panel!=null||s.tab!=0||s.searching||s.settings){progress->
                val peek=s.reader!=null&&s.panel==null&&!s.listening
                try{
                    progress.collect{if(peek)s.leaving=it.progress}
                    s.back()
                }finally{s.leaving=0f}
            }
            Milton(s){ask(s){picker.launch(arrayOf("*/*"))}}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){
        outState.putString("book",state?.reader?.id)
        outState.putParcelableArrayList("arriving",ArrayList(asked.flatten().take(100)))
        super.onSaveInstanceState(outState)
    }
}
