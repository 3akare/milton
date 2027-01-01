package app.readmilton.study

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlin.math.roundToInt
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Rect as Area

private fun open(data:ByteArray)=Image.makeFromEncoded(data).also{require(it.width in 1..16000&&it.height in 1..16000)}
private fun Image.drawn(from:Area,w:Int,h:Int):ImageBitmap=Surface.makeRasterN32Premul(w,h).use{to->
    to.canvas.drawImageRect(this,from,Area.makeWH(w.toFloat(),h.toFloat()),FilterMipmap(FilterMode.LINEAR,MipmapMode.LINEAR),null,true)
    to.makeImageSnapshot().use{it.toComposeImageBitmap()}
}
/** About [width] pixels wide. A computer's screen shows more of them than a phone's. */
internal fun decodePicture(data:ByteArray,width:Int):ImageBitmap=open(data).use{image->
    val scale=minOf(1f,width*1.6f/image.width,maxOf(3600f,width*3f)/image.height)
    if(scale==1f)image.toComposeImageBitmap()
    else image.drawn(Area.makeWH(image.width.toFloat(),image.height.toFloat()),(image.width*scale).roundToInt().coerceAtLeast(1),(image.height*scale).roundToInt().coerceAtLeast(1))
}
/** Part of a picture, as if all of it were [width] pixels wide. Null when it has no more than [enough] to show. */
internal fun cutPicture(data:ByteArray,box:Rect,width:Int,enough:Int):ImageBitmap?=open(data).use{image->
    // The shared rendering may already hold every pixel in the scan.
    if(image.width<=enough*1.6f)return null
    val from=Area.makeLTRB(box.left*image.width,box.top*image.height,box.right*image.width,box.bottom*image.height)
    val scale=minOf(1f,width.toFloat()/image.width,kotlin.math.sqrt(12_000_000f/(from.width*from.height)))
    image.drawn(from,(from.width*scale).roundToInt().coerceAtLeast(1),(from.height*scale).roundToInt().coerceAtLeast(1))
}
