package app.readmilton.study

import java.io.*
import java.security.MessageDigest
import java.util.*
import java.util.zip.*

/** A backup is a zip: `books/<id>` for each imported book, then `milton.properties`.
 * The properties come last, so a file that was cut short has none and is refused. */
internal const val BackupFormat=1
private const val Notes="milton.properties"
private const val NotesLimit=64*1024*1024
internal class BadBackup(message:String):Exception(message)
/** What a restore will change. Nothing is visible until [changes] are saved. */
internal class Restored(val books:List<File>,val already:Int,val changes:Map<String,String>)

private val prefixes=listOf("title:","sha:","pos:","done:","seconds:","favorite","shelf:","bookmark","highlight","note",
    "anchors:","ranges:","quads:","pins:","speech:","rtl:")
private val whole=setOf("recent","history","shelves","size","spacing","margin","theme","auto","tint","sans","continuous","feedback","reduce","voice","speed")
private val oldPage=Regex("^p[0-9a-f].*")
/** Folder links are left out, because Android's permission for them cannot be copied. */
private fun travels(key:String)=key in whole||prefixes.any{key.startsWith(it)}||oldPage.matches(key)
private val bookId=Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.([a-z0-9]+)")

private fun InputStream.pour(out:OutputStream,limit:Long=Long.MAX_VALUE):String {
    val md=MessageDigest.getInstance("SHA-256")
    val block=ByteArray(65536)
    var total=0L
    while(true){
        val n=read(block)
        if(n<0)break
        total+=n
        if(total>limit)throw BadBackup("This backup holds a file Milton can’t read")
        md.update(block,0,n)
        out.write(block,0,n)
    }
    return Base64.getEncoder().encodeToString(md.digest())
}

internal fun writeBackup(output:OutputStream,books:List<File>,data:Map<String,String>,progress:(Int)->Unit={}){
    ZipOutputStream(BufferedOutputStream(output)).use{zip->
        // Most book files are compressed already.
        zip.setLevel(Deflater.BEST_SPEED)
        val all=Properties()
        all["format"]=BackupFormat.toString()
        books.forEachIndexed{i,f->
            progress(i)
            zip.putNextEntry(ZipEntry("books/"+f.name))
            all["sum."+f.name]=f.inputStream().use{it.pour(zip)}
            zip.closeEntry()
        }
        data.forEach{(k,v)->if(travels(k))all["data.$k"]=v}
        zip.putNextEntry(ZipEntry(Notes))
        all.store(zip,"Milton")
        zip.closeEntry()
    }
}

/** Unpacks into [stage], checks every book, then moves new ones into [shelf]. Books that are
 * already here keep their ID, and their notes from the backup are merged into it. */
internal fun readBackup(input:InputStream,stage:File,shelf:File,current:()->Map<String,String>,progress:(Int)->Unit={}):Restored {
    stage.deleteRecursively()
    stage.mkdirs()
    try{
        val sums=mutableMapOf<String,String>()
        var all:Properties?=null
        try{
            ZipInputStream(BufferedInputStream(input)).use{zip->
                while(true){
                    val entry=zip.nextEntry?:break
                    val name=entry.name
                    if(name==Notes){
                        val bytes=ByteArrayOutputStream()
                        zip.pour(bytes,NotesLimit.toLong())
                        all=Properties().apply{load(ByteArrayInputStream(bytes.toByteArray()))}
                    }else if(name.startsWith("books/")){
                        val id=name.removePrefix("books/")
                        val type=bookId.matchEntire(id)?.let{BookType.named(id)}?:continue
                        progress(sums.size)
                        sums[id]=File(stage,id).outputStream().use{zip.pour(it,type.megabytes*1024L*1024)}
                    }
                }
            }
        }catch(e:ZipException){throw BadBackup("This backup is damaged")}
        catch(e:EOFException){throw BadBackup("This backup is incomplete")}
        val found=all?:throw BadBackup(if(sums.isEmpty())"This isn’t a Milton backup" else "This backup is incomplete")
        val format=found.getProperty("format")?.toIntOrNull()?:throw BadBackup("This isn’t a Milton backup")
        if(format>BackupFormat)throw BadBackup("This backup needs a newer Milton")
        for(key in found.stringPropertyNames())if(key.startsWith("sum.")){
            val id=key.removePrefix("sum.")
            if(bookId.matches(id)&&BookType.named(id)!=null&&sums[id]!=found.getProperty(key))throw BadBackup("This backup is damaged")
        }
        val now=current()
        val here=shelf.listFiles().orEmpty().filter{"title:"+it.name in now}
        val known=here.associateBy{f->
            (now["sha:"+f.name]?:f.inputStream().use{it.pour(object:OutputStream(){override fun write(b:Int){};override fun write(b:ByteArray,o:Int,n:Int){}})})+f.extension
        }
        val moved=mutableMapOf<String,String>()
        val fresh=mutableListOf<Pair<File,File>>()
        for((id,sum) in sums){
            val same=known[sum+id.substringAfterLast('.')]
            when{
                same!=null->if(same.name!=id)moved[id]=same.name
                "title:$id" in now&&File(shelf,id).isFile->{
                    val other=UUID.randomUUID().toString()+"."+id.substringAfterLast('.')
                    moved[id]=other
                    fresh.add(File(stage,id) to File(shelf,other))
                }
                else->fresh.add(File(stage,id) to File(shelf,id))
            }
        }
        fun rename(s:String)=moved.entries.fold(s){a,(from,to)->a.replace(from,to)}
        val incoming=buildMap{
            for(key in found.stringPropertyNames())if(key.startsWith("data.")){
                val k=key.removePrefix("data.")
                val v=found.getProperty(key)
                if(travels(k))put(rename(k),if(k=="history"||k=="recent")rename(v) else v)
            }
        }
        val changes=merge(now,incoming)
        fresh.forEach{(from,to)->
            to.delete()
            if(!from.renameTo(to))throw IOException("Could not move a restored book")
        }
        return Restored(fresh.map{it.second},sums.size-fresh.size,changes)
    }finally{stage.deleteRecursively()}
}

/** Adds what is missing. What the reader already has on this phone always survives. */
internal fun merge(now:Map<String,String>,incoming:Map<String,String>):Map<String,String> {
    fun union(a:String,b:String,mark:String)=(a.split(mark)+b.split(mark)).filter{it.isNotBlank()}.distinct().joinToString(mark)
    fun placed(id:String)=!now["pos:$id"].isNullOrEmpty()||!now["p$id"].isNullOrEmpty()
    val result=mutableMapOf<String,String>()
    for((key,value) in incoming){
        val old=now[key].orEmpty()
        val next=when{
            key=="history"->union(old,value,",").split(',').take(500).joinToString(",")
            key=="shelves"||key.startsWith("quads:")||key.startsWith("pins:")->union(old,value,"\n")
            key.startsWith("ranges:")||key.startsWith("anchors:")->union(old,value,",")
            key.startsWith("seconds:")->maxOf(old.toLongOrNull()?:0,value.toLongOrNull()?:0).toString()
            // A place, its older form, and whether it was finished belong together.
            key.startsWith("pos:")||key.startsWith("done:")||key.startsWith("speech:")->if(placed(key.substringAfter(':')))old else value
            oldPage.matches(key)->if(placed(key.drop(1)))old else value
            key.startsWith("note")&&old.isNotBlank()&&value.isNotBlank()->if(value in old)old else if(old in value)value else old+"\n\n"+value
            old.isNotEmpty()->old
            else->value
        }
        if(next!=old)result[key]=next
    }
    return result
}
