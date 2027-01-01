package app.readmilton.study

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import java.util.zip.ZipFile
import milton.*

internal class Comics(private val file:File,private val pool:PagePool,spare:File):Pdf {
    private val rar=file.extension=="cbr"
    /** ComicInfo.xml marks manga that reads from right to left. */
    val rtl=!rar&&runCatching{ZipFile(file).use{zip->
        zip.entries().asSequence().firstOrNull{it.name.substringAfterLast('/').equals("ComicInfo.xml",true)}?.let{zip.readBounded(it.name,500_000).decodeToString()}
    }?.contains(Regex("<Manga>\\s*YesAndRightToLeft"))==true}.getOrDefault(false)
    private val archive=if(rar)RarPages(file,spare) else null
    private val names=archive?.names?:ZipFile(file).use{zip->
        require(zip.size()<=10000)
        imageOrder(zip.entries().asSequence().map{it.name}.toList())
    }
    override val count=names.size.also{require(it in 1..5000)}
    override val printed get()=false
    @Volatile private var last=1.5f
    override fun ratio(index:Int)=last
    override suspend fun tile(index:Int,box:Rect,width:Int):ImageBitmap?=pool.direct{cutPicture(bytes(index),box,width,baseWidth)}
    override val baseWidth=if(pool.budget<20L*1024*1024)760 else if(pool.budget<100L*1024*1024)1080 else 1600
    private fun bytes(n:Int)=archive?.bytes(n)?:ZipFile(file).use{it.readBounded(names[n])}
    fun cover()=decodePicture(bytes(0),300)
    override fun cached(index:Int,width:Int)=pool.peek(PageKey(file.name,index,width))
    override suspend fun render(index:Int,width:Int)=pool.load(PageKey(file.name,index,width)){
        decodePicture(bytes(index),width).also{last=it.height.toFloat()/it.width}
    }
}
