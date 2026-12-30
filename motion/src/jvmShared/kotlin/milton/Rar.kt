package app.readmilton.study

import com.github.junrar.Archive
import com.github.junrar.exception.*
import com.github.junrar.rarfile.FileHeader
import java.io.*

/** A refusal with a reason worth showing. */
internal class Refused(message:String):Exception(message)

/** Pictures inside a RAR comic. Files in a solid archive can only be read in order, so those are
 * unpacked once into [spare], which Android may clear at any time. */
internal class RarPages(private val file:File,private val spare:File){
    private val solid:Boolean
    val names:List<String>
    init{
        try{
            Archive(file).use{a->
                if(a.isEncrypted||a.fileHeaders.any{it.isEncrypted})throw Refused("This comic is locked with a password")
                solid=a.mainHeader?.isSolid==true||a.fileHeaders.any{it.isSolid}
                names=imageOrder(a.fileHeaders.filterNot{it.isDirectory}.map{it.fileName})
            }
        }catch(e:RarException){throw Refused(if(e is UnsupportedRarVersionException||e is UnsupportedRarMethodException||e is UnsupportedDictionarySizeException)
            "This kind of RAR isn’t supported. Save the comic as CBZ and try again." else "This comic is damaged or incomplete")}
    }
    private fun page(n:Int)=File(spare,n.toString())
    private fun Archive.read(h:FileHeader):ByteArray {
        val limit=12_000_000
        val out=ByteArrayOutputStream(h.fullUnpackSize.coerceIn(0,limit.toLong()).toInt())
        extractFile(h,object:OutputStream(){
            override fun write(b:Int)=write(byteArrayOf(b.toByte()),0,1)
            override fun write(b:ByteArray,off:Int,len:Int){
                if(out.size()+len>limit)throw IOException("Page too large")
                out.write(b,off,len)
            }
        })
        require(out.size()>0)
        return out.toByteArray()
    }
    @Synchronized private fun unpack(){
        val done=File(spare,"done")
        if(done.isFile&&names.indices.all{page(it).isFile})return
        spare.deleteRecursively()
        spare.mkdirs()
        val order=names.withIndex().associate{(i,n)->n to i}
        var total=0L
        Archive(file).use{a->for(h in a.fileHeaders){
            val n=order[h.fileName]?:continue
            val data=a.read(h)
            total+=data.size
            require(total<600_000_000L)
            page(n).writeBytes(data)
        }}
        done.createNewFile()
    }
    fun bytes(n:Int):ByteArray {
        if(!solid)return Archive(file).use{a->a.read(a.fileHeaders.first{it.fileName==names[n]})}
        unpack()
        return page(n).readBytes()
    }
}
