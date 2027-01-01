package app.readmilton.study

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.widget.RemoteViews
import java.io.File

internal const val Continue="app.readmilton.study.CONTINUE"

/** The current book on the home screen. It draws only what [keep] saved, so it works while Milton is closed. */
class ShelfWidget:AppWidgetProvider(){
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray)=draw(context,manager,ids)
    internal companion object{
        private fun saved(c:Context)=c.getSharedPreferences("widget",Context.MODE_PRIVATE)
        private fun picture(c:Context)=File(c.filesDir,"widget.webp")
        fun keep(c:Context,title:String,percent:Int,cover:Bitmap?){
            if(cover==null)picture(c).delete()
            else{
                val small=Bitmap.createScaledBitmap(cover,176,(176f*cover.height/cover.width).toInt().coerceIn(1,400),true)
                @Suppress("DEPRECATION")
                picture(c).outputStream().use{small.compress(Bitmap.CompressFormat.WEBP,85,it)}
            }
            saved(c).edit().putString("title",title).putInt("percent",percent).apply()
            val manager=AppWidgetManager.getInstance(c)
            draw(c,manager,manager.getAppWidgetIds(ComponentName(c,ShelfWidget::class.java)))
        }
        private fun draw(c:Context,manager:AppWidgetManager,ids:IntArray){
            if(ids.isEmpty())return
            val title=saved(c).getString("title",null)
            val percent=saved(c).getInt("percent",0)
            val views=RemoteViews(c.packageName,R.layout.shelf_widget).apply{
                setTextViewText(R.id.widget_title,title?:"Milton")
                setTextViewText(R.id.widget_place,if(title==null)"Open a book to see it here" else c.getString(R.string.continue_reading)+"  ·  $percent%")
                setProgressBar(R.id.widget_progress,100,percent,false)
                val art=picture(c).takeIf{it.isFile}?.let{BitmapFactory.decodeFile(it.path)}
                if(art!=null)setImageViewBitmap(R.id.widget_cover,art) else setImageViewResource(R.id.widget_cover,R.mipmap.milton)
                setOnClickPendingIntent(R.id.widget,PendingIntent.getActivity(c,2,
                    Intent(c,MainActivity::class.java).setAction(Continue).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            manager.updateAppWidget(ids,views)
        }
    }
}
