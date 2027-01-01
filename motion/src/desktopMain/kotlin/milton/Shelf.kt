package app.readmilton.study

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import milton.*
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Where this computer keeps Milton's own things, and what can be made again. */
internal class Homes(val data:File,val cache:File){
    companion object{
        fun here():Homes {
            System.getenv("MILTON_HOME")?.let{return Homes(File(it),File(it,"cache"))}
            val user=File(System.getProperty("user.home"))
            val system=System.getProperty("os.name")
            fun named(name:String)=System.getenv(name)?.takeIf{it.isNotBlank()}?.let(::File)
            return when{
                system.startsWith("Mac")->Homes(File(user,"Library/Application Support/Milton"),File(user,"Library/Caches/Milton"))
                // Not "Milton", which is where Windows installs the app, and what it deletes with it.
                system.startsWith("Windows")->File(named("LOCALAPPDATA")?:File(user,"AppData/Local"),"Milton Library").let{Homes(it,File(it,"Cache"))}
                else->Homes(File(named("XDG_DATA_HOME")?:File(user,".local/share"),"milton"),File(named("XDG_CACHE_HOME")?:File(user,".cache"),"milton"))
            }
        }
    }
}

/** The library on a computer. Books are copied in, as on Android, under the same IDs and names, so a backup from one
 * opens on the other. Knows nothing about the screen. */
internal class Shelf(private val homes:Homes,val engine:PdfEngine){
    val keep=Keep(File(homes.data.apply{mkdirs()},"milton.properties"))
    /** What each file holds, so a start does not have to open them all. It can be made again. */
    private val catalog=Keep(File(homes.data,"catalog.properties"))
    private val books=File(homes.data,"books").apply{mkdirs()}
    private val arriving=File(homes.data,"arriving").apply{mkdirs()}
    private val covers=File(homes.cache,"covers").apply{mkdirs()}
    val speech=File(homes.cache,"speech")
    private val lock=Mutex()

    private fun digest(f:File):String {
        val md=MessageDigest.getInstance("SHA-256")
        f.inputStream().use{input->val block=ByteArray(65536);while(true){val n=input.read(block);if(n<0)break;md.update(block,0,n)}}
        return Base64.getEncoder().encodeToString(md.digest())
    }
    private fun pictures(id:String)=File(homes.data,"pictures/$id")
    /** A damaged or hostile file can exhaust the stack or the memory. That refuses the file. It must not end the app. */
    private suspend fun decode(f:File,title:String,drawn:Boolean=false):Book=try{
        readBook(f,title,engine.pool,homes.cache,pictures(f.name),drawn){Pages(it,engine,File(homes.cache,"scan-"+it.name))}
    }catch(e:StackOverflowError){throw IOException("Nested too deeply",e)}
    catch(e:OutOfMemoryError){engine.pool.clear();throw IOException("Not enough memory for this file",e)}

    fun compact(b:Book)=Book(b.id,b.title,b.author,0,b.title,emptyList(),indexedCount=b.count,indexedLength=b.length)
    private fun row(f:File):Book? {
        val p=catalog["book:"+f.name]?.split('\t')?:return null
        if(p.size!=5||p[4]!=f.length().toString())return null
        return Book(f.name,p[0],p[1],0,p[0],emptyList(),indexedCount=p[2].toIntOrNull()?:return null,indexedLength=p[3].toIntOrNull()?:return null)
    }
    /** The cover of a PDF is drawn later, when the library shows it, so that the first page comes first. */
    private fun cover(id:String)=File(covers,"$id.webp")
    private fun store(id:String,picture:ImageBitmap)=runCatching{
        Image.makeFromBitmap(picture.asSkiaBitmap()).use{it.encodeToData(EncodedImageFormat.WEBP,88)!!.use{d->cover(id).writeBytes(d.bytes)}}
    }
    private suspend fun index(f:File,title:String,sum:String?=null):Book {
        val b=decode(f,title)
        fun flat(s:String)=s.replace('\t',' ').replace('\n',' ')
        catalog["book:"+f.name]=listOf(flat(b.title),flat(b.author),b.count,b.length,f.length()).joinToString("\t")
        keep["title:"+f.name]=b.title
        keep["sha:"+f.name]=sum?:keep["sha:"+f.name]?:digest(f)
        b.artwork?.let{store(f.name,it)}
        return b
    }
    /** Every book, newest first. Finishes or undoes what an earlier run left halfway. */
    suspend fun list():List<Book> =withContext(Dispatchers.IO){lock.withLock{
        for(f in arriving.listFiles().orEmpty()){
            val id=f.name.removeSuffix(".new")
            if(id!=f.name&&"title:$id" !in keep)File(books,id).delete()
            f.delete()
        }
        books.listFiles().orEmpty().filter{BookType.named(it.name)!=null}.map{it to it.lastModified()}.sortedByDescending{it.second}.mapNotNull{(f,_)->
            val title=keep["title:"+f.name]?:return@mapNotNull null
            row(f)?:try{compact(index(f,title))}catch(e:CancellationException){throw e}
                // It stays visible with its notes. Opening it says what is wrong.
                catch(_:Exception){Book(f.name,title,"On this device",0,title,emptyList(),indexedCount=1,indexedLength=1_000_000)}
        }
    }}
    suspend fun open(b:Book)=withContext(Dispatchers.IO){decode(File(books,b.id),b.title)}
    suspend fun cover(id:String,make:Boolean=true):ImageBitmap?=withContext(Dispatchers.IO){
        val saved=cover(id)
        if(saved.isFile)return@withContext if(saved.length()==0L)null else runCatching{decodePicture(saved.readBytes(),300)}.getOrNull()
        val f=File(books,id)
        if(!make||!f.isFile)return@withContext null
        val picture=try{decode(f,"",true).artwork}catch(e:CancellationException){throw e}catch(_:Exception){null}
        if(picture!=null)store(id,picture) else runCatching{saved.writeBytes(ByteArray(0))}
        picture
    }
    /** Copy a file in, or find the book it already is. The original is never touched. */
    suspend fun import(from:File,within:File=from.absoluteFile.parentFile):Book=withContext(Dispatchers.IO){
        val type=BookType.named(from.name)?:throw Refused("Milton can’t read this type of file yet")
        if(from.length()>type.megabytes*1024L*1024)throw Refused("This file is larger than the ${type.megabytes} MB limit for ${type.suffix.uppercase()}")
        val copy=File(arriving,UUID.randomUUID().toString()+"."+type.suffix)
        try{
            Files.copy(from.toPath(),copy.toPath())
            lock.withLock{
                val name=from.name.substringBeforeLast('.')
                val hash=digest(copy)
                val twins=keep.map().filter{(k,v)->k.startsWith("sha:")&&v==hash&&k.endsWith("."+type.suffix)}.keys.map{it.drop(4)}.filter{"title:$it" in keep}
                twins.firstOrNull{File(books,it).isFile}?.let{id->return@withLock row(File(books,id))?:index(File(books,id),keep["title:$id"]?:name,hash)}
                // A book whose file went missing gets its old ID back, and with it its notes.
                val home=File(books,twins.firstOrNull()?:copy.name)
                val mark=File(arriving,home.name+".new").apply{createNewFile()}
                try{
                    if(type==BookType.Markdown)gather(from,copy,home.name,within)
                    Files.move(copy.toPath(),home.toPath())
                    index(home,keep["title:"+home.name]?:name,hash)
                }catch(e:Exception){
                    if("title:"+home.name !in keep){home.delete();cover(home.name).delete();pictures(home.name).deleteRecursively()}
                    throw e
                }finally{mark.delete()}
            }
        }finally{copy.delete()}
    }
    /** Copy the pictures a Markdown file names, from its own folder or the linked one around it. Nothing else is read. */
    private fun gather(from:File,copy:File,id:String,within:File){
        var room=60_000_000L
        val limit=within.canonicalFile.toPath()
        for(pic in markdown(decodeText(copy.readBytes())).source.pictures.distinctBy{it.path})runCatching{
            val path=java.net.URLDecoder.decode(pic.path.substringBefore('?').substringBefore('#').replace("+","%2B"),"UTF-8")
            val f=File(from.absoluteFile.parentFile,path).canonicalFile
            if(!f.toPath().startsWith(limit)||!f.isFile||f.length()>12_000_000||f.length()>room)return@runCatching
            room-=f.length()
            f.copyTo(File(pictures(id).apply{mkdirs()},pictureName(pic.path)),true)
        }
    }
    suspend fun remove(id:String)=withContext(Dispatchers.IO){lock.withLock{
        // Forget first and delete last. If this is cut short, the mark lets the next start finish it.
        val mark=File(arriving,"$id.new").apply{createNewFile()}
        catalog.remove("book:$id")
        keep.map().keys.filter{id in it}.forEach(keep::remove)
        // A linked folder must not bring it back.
        catalog.map().filter{(k,v)->k.startsWith("from:")&&v.endsWith("\t$id")}.forEach{(k,v)->catalog[k]=v.substringBefore('\t')+"\t"}
        keep.flush();catalog.flush()
        cover(id).delete()
        for(f in listOf(File(homes.cache,"comic-$id"),File(homes.cache,"scan-$id"),pictures(id)))f.deleteRecursively()
        val f=File(books,id)
        // Windows does not delete a file that is open, and a page may just have been drawn from it.
        for(attempt in 1..5){
            engine.release()
            if(!f.exists()||f.delete()){mark.delete();break}
            delay(150)
        }
    }}
    fun folders()=keep["trees"].orEmpty().lines().filter{it.isNotBlank()}
    fun link(all:List<String>){keep["trees"]=all.distinct().joinToString("\n")}
    class Found(val added:List<Book>,val failed:Int,val lost:List<String>)
    suspend fun scan(each:(Book)->Unit):Found=withContext(Dispatchers.IO){
        val added=mutableListOf<Book>()
        var failed=0
        val lost=mutableListOf<String>()
        for(path in folders()){
            val root=File(path)
            if(!root.isDirectory||root.list()==null){lost.add(root.name);continue}
            for(f in root.walkTopDown().onEnter{!it.name.startsWith(".")&&!Files.isSymbolicLink(it.toPath())}.maxDepth(12).filter{it.isFile&&!it.name.startsWith(".")&&BookType.named(it.name)!=null}){
                ensureActive()
                val key="from:"+f.path
                val stamp="${f.length()}|${f.lastModified()}"
                val known=catalog[key]?.split('\t')?.takeIf{it[0]==stamp}?.getOrNull(1)
                // Already here, removed by the reader, or unreadable until it or Milton changes.
                if(known!=null&&(known.isEmpty()||known=="!${Parts.version}"||File(books,known).isFile)){if(known.startsWith("!"))failed++;continue}
                try{
                    val b=import(f,root)
                    catalog[key]="$stamp\t${b.id}"
                    compact(b).let{added.add(it);withContext(Dispatchers.Default){each(it)}}
                }catch(e:CancellationException){throw e}
                catch(_:Exception){catalog[key]="$stamp\t!${Parts.version}";failed++}
            }
        }
        Found(added,failed,lost)
    }
    fun size()=books.listFiles().orEmpty().sumOf{it.length()}
    fun speechSize()=speech.listFiles().orEmpty().sumOf{it.length()}
    fun lost():List<String> {
        val here=books.list().orEmpty().toHashSet()
        return keep.map().filterKeys{it.startsWith("title:")&&it.drop(6) !in here}.values.sorted()
    }
    suspend fun backUp(to:File,say:(String)->Unit):Int=withContext(Dispatchers.IO){lock.withLock{
        val data=keep.map()
        val files=books.listFiles().orEmpty().filter{"title:"+it.name in data}
        val part=File(to.path+".part")
        try{
            part.outputStream().use{writeBackup(it,files,data){n->say("Backing up ${n+1} of ${files.size}…")}}
            Files.move(part.toPath(),to.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }finally{part.delete()}
        files.size
    }}
    suspend fun restore(from:File,say:(String)->Unit):String=withContext(Dispatchers.IO){lock.withLock{
        val result=from.inputStream().use{readBackup(it,File(homes.data,"restore"),books,keep::map){n->say("Checking book ${n+1}…")}}
        result.changes.forEach{(k,v)->keep[k]=v}
        keep.flush()
        var bad=0
        result.books.forEachIndexed{i,f->
            say("Adding ${i+1} of ${result.books.size}…")
            try{index(f,keep["title:"+f.name]?:"Restored book")}catch(e:CancellationException){throw e}catch(_:Exception){bad++}
        }
        "${result.books.size-bad} restored · ${result.already} already here"+if(bad>0)" · $bad unreadable" else ""
    }}
    fun flush(){keep.flush();catalog.flush()}
}
