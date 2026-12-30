package app.readmilton.study

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.github.junrar.Archive
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipFile
import milton.*

internal fun decodePicture(data:ByteArray,width:Int):ImageBitmap {
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
    BitmapFactory.decodeByteArray(data,0,data.size,opts)
    require(opts.outWidth in 1..16000 && opts.outHeight in 1..16000)
    opts.inJustDecodeBounds=false
    while(opts.outWidth/opts.inSampleSize>width*1.6 || opts.outHeight/opts.inSampleSize>minOf(3600,width*3))
        opts.inSampleSize*=2
    val bmp=requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts))
    bmp.prepareToDraw()
    return bmp.asImageBitmap()
}

internal class Comics(private val file:File,private val pool:PagePool):Pdf {
    private val rar=file.extension=="cbr"
    private val names=if(rar)Archive(file).use { archive->
        require(!archive.isEncrypted && archive.fileHeaders.none{it.isSolid||it.isEncrypted})
        imageOrder(archive.fileHeaders.map{it.fileName})
    }else ZipFile(file).use{zip->
        require(zip.size()<=10000)
        imageOrder(zip.entries().asSequence().map{it.name}.toList())
    }
    override val count=names.size.also{require(it in 1..5000)}
    override val printed get()=false
    @Volatile private var last=1.5f
    override fun ratio(index:Int)=last
    override suspend fun tile(index:Int,box:androidx.compose.ui.geometry.Rect,width:Int):ImageBitmap?=pool.direct{
        val data=bytes(index)
        val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(data,0,data.size,opts)
        // The shared rendering may already hold every pixel in the scan.
        if(opts.outWidth<=0||opts.outWidth<=baseWidth)return@direct null
        val region=android.graphics.Rect((box.left*opts.outWidth).toInt(),(box.top*opts.outHeight).toInt(),
            (box.right*opts.outWidth).toInt().coerceAtMost(opts.outWidth),(box.bottom*opts.outHeight).toInt().coerceAtMost(opts.outHeight))
        @Suppress("DEPRECATION") val decoder=android.graphics.BitmapRegionDecoder.newInstance(data,0,data.size,false)?:return@direct null
        try{
            var sample=1
            while(region.width()/(sample*2)>=box.width*width||region.width().toLong()*region.height()/(sample*sample)>12_000_000)sample*=2
            decoder.decodeRegion(region,BitmapFactory.Options().apply{inSampleSize=sample})?.asImageBitmap()
        }finally{decoder.recycle()}
    }
    override val baseWidth=if(pool.budget<20L*1024*1024)760 else 1080
    private fun bytes(n:Int)=if(!rar)ZipFile(file).use{it.readBounded(names[n])}else Archive(file).use{archive->
        val header=archive.fileHeaders.first{it.fileName==names[n]}
        require(header.fullUnpackSize in 1..12_000_000L)
        val data=ByteArray(header.fullUnpackSize.toInt())
        var offset=0
        archive.extractFile(header,object:OutputStream(){
            override fun write(b:Int){require(offset<data.size);data[offset++]=b.toByte()}
            override fun write(b:ByteArray,off:Int,len:Int){
                require(len in 0..data.size-offset)
                b.copyInto(data,offset,off,off+len)
                offset+=len
            }
        })
        require(offset==data.size)
        data
    }
    fun cover()=decodePicture(bytes(0),300)
    override fun cached(index:Int,width:Int)=pool.peek(PageKey(file.name,index,width))
    override suspend fun render(index:Int,width:Int)=pool.load(PageKey(file.name,index,width)){
        decodePicture(bytes(index),width).also{last=it.height.toFloat()/it.width}
    }
}
