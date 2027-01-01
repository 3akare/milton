package app.readmilton.study

import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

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

/** Part of a picture, as if all of it were [width] pixels wide. Null when it has no more than [enough] to show. */
internal fun cutPicture(data:ByteArray,box:Rect,width:Int,enough:Int):ImageBitmap? {
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(data,0,data.size,opts)
    // The shared rendering may already hold every pixel in the scan.
    if(opts.outWidth<=0||opts.outWidth<=enough)return null
    val region=android.graphics.Rect((box.left*opts.outWidth).toInt(),(box.top*opts.outHeight).toInt(),
        (box.right*opts.outWidth).toInt().coerceAtMost(opts.outWidth),(box.bottom*opts.outHeight).toInt().coerceAtMost(opts.outHeight))
    @Suppress("DEPRECATION") val decoder=android.graphics.BitmapRegionDecoder.newInstance(data,0,data.size,false)?:return null
    try{
        var sample=1
        while(region.width()/(sample*2)>=box.width*width||region.width().toLong()*region.height()/(sample*sample)>12_000_000)sample*=2
        return decoder.decodeRegion(region,BitmapFactory.Options().apply{inSampleSize=sample})?.asImageBitmap()
    }finally{decoder.recycle()}
}
