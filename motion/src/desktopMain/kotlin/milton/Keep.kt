package app.readmilton.study

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/** Small texts under names, the same ones Android keeps, in one file. Each save writes a new file and then swaps it in,
 * so a computer that stops halfway leaves the old one. The one before is kept as well. */
internal class Keep(private val file:File){
    private val all=ConcurrentHashMap<String,String>()
    private val before=File(file.path+".old")
    private val writer=Executors.newSingleThreadScheduledExecutor{job->Thread(job,"Milton settings").apply{isDaemon=true}}
    private var due:ScheduledFuture<*>?=null
    init{
        for(f in listOf(file,before)){
            val found=runCatching{f.inputStream().use{Properties().apply{load(it)}}}.getOrNull()?:continue
            // Written last. A file without it was cut short.
            if(found.remove(End)==null)continue
            found.forEach{(k,v)->all[k.toString()]=v.toString()}
            break
        }
    }
    operator fun get(key:String)=all[key]
    operator fun set(key:String,value:String){if(all.put(key,value)!=value)later()}
    fun remove(key:String){if(all.remove(key)!=null)later()}
    operator fun contains(key:String)=all.containsKey(key)
    fun map():Map<String,String> =HashMap(all)
    @Synchronized private fun later(){if(due?.isDone!=false)due=writer.schedule({runCatching{write()}.onFailure{System.err.println("Not saved: $it")}},400,TimeUnit.MILLISECONDS)}
    @Synchronized private fun write(){
        val out=java.io.ByteArrayOutputStream()
        Properties().apply{putAll(all)}.store(out,null)
        val fresh=File(file.path+".new")
        java.io.FileOutputStream(fresh).use{f->out.writeTo(f);f.write("$End=1\n".toByteArray());f.fd.sync()}
        if(file.isFile)Files.copy(file.toPath(),before.toPath(),StandardCopyOption.REPLACE_EXISTING)
        try{Files.move(fresh.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)}
        catch(_:java.nio.file.AtomicMoveNotSupportedException){Files.move(fresh.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING)}
    }
    /** Save now. Called before the app ends, and before anything that must not be half done. */
    fun flush(){synchronized(this){due?.cancel(false);due=null};write()}
    private companion object{const val End="milton.end"}
}
