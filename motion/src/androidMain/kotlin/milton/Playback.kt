package app.readmilton.study

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.*
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.*
import milton.Now
import milton.State
import milton.assets.Res

/** Keeps narration alive with the screen off and puts its controls on the lock screen,
 * in the notification shade and on headsets. The reader itself stays in [milton.Talk]. */
internal class Playback:Service(){
    private lateinit var session:MediaSession
    private val ui=Handler(Looper.getMainLooper())
    private val scope=MainScope()
    private var picture:Pair<String,Bitmap?>?=null
    private var front=false
    private val rest=Runnable{leave();idle()}
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onCreate(){
        super.onCreate()
        live=this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Channel,"Listening",NotificationManager.IMPORTANCE_LOW).apply{setShowBadge(false)})
        session=MediaSession(this,"Milton").apply{
            setCallback(object:MediaSession.Callback(){
                override fun onPlay(){state?.talk?.play(true)}
                override fun onPause(){state?.talk?.play(false)}
                override fun onSkipToNext(){state?.talk?.next()}
                override fun onSkipToPrevious(){state?.talk?.previous()}
                override fun onStop(){state?.endListening()}
            },ui)
            isActive=true
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        // Android requires a notification for every foreground start, even one that is already over.
        update(true)
        when(intent?.action){
            "toggle"->state?.let{it.talk?.play(!it.playing)}
            "next"->state?.talk?.next()
            "previous"->state?.talk?.previous()
            "stop"->state?.endListening()
        }
        if(now==null)leave()
        return START_NOT_STICKY
    }
    // Android shows media session notices without the notification permission, so Milton never asks for it.
    @android.annotation.SuppressLint("NotificationPermission")
    private fun update(start:Boolean=false){
        val n=now
        val playing=n?.playing==true
        val book=n?.book
        if(book!=null&&picture?.first!=book.id){
            picture=book.id to book.artwork?.asAndroidBitmap()
            if(book.artwork==null)scope.launch{
                val found=withContext(Dispatchers.IO){runCatching{
                    if(book.cover>0)Res.readBytes("drawable/cover${book.cover}.webp").let{BitmapFactory.decodeByteArray(it,0,it.size,BitmapFactory.Options().apply{inSampleSize=2})}
                    else state?.loadCover?.invoke(book.id)?.asAndroidBitmap()
                }.getOrNull()}
                if(found!=null&&now?.book?.id==book.id){picture=book.id to found;update()}
            }
        }
        val art=picture?.second
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,book?.title?:"Milton")
            .putString(MediaMetadata.METADATA_KEY_ARTIST,listOfNotNull(book?.writer?.takeIf{it.isNotBlank()},n?.place).joinToString("  ·  "))
            .apply{if(art!=null)putBitmap(MediaMetadata.METADATA_KEY_ART,art)}.build())
        session.setPlaybackState(PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
            .setState(if(playing)PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,n?.speed?:1f).build())
        fun act(icon:Int,label:String,name:String)=Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,icon),label,
            PendingIntent.getService(this,name.hashCode(),Intent(this,Playback::class.java).setAction(name),PendingIntent.FLAG_IMMUTABLE)).build()
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        val notice=Notification.Builder(this,Channel).setSmallIcon(R.drawable.playback_book)
            .setContentTitle(book?.title?:"Milton").setContentText(n?.place).setLargeIcon(art)
            .setContentIntent(open).setDeleteIntent(PendingIntent.getService(this,1,Intent(this,Playback::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE))
            .setVisibility(Notification.VISIBILITY_PUBLIC).setShowWhen(false).setOngoing(playing)
            .addAction(act(R.drawable.playback_previous,"Previous sentence","previous"))
            .addAction(act(if(playing)R.drawable.playback_pause else R.drawable.playback_play,if(playing)"Pause" else "Play","toggle"))
            .addAction(act(R.drawable.playback_next,"Next sentence","next"))
            .addAction(act(R.drawable.playback_stop,"Stop listening","stop"))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0,1,2)).build()
        if(start||!front){
            if(Build.VERSION.SDK_INT>=29)startForeground(Id,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(Id,notice)
            front=true
        }else getSystemService(NotificationManager::class.java).notify(Id,notice)
        ui.removeCallbacks(rest)
        // A long pause gives the notification and the memory back.
        if(!playing)ui.postDelayed(rest,15*60_000L)
    }
    private fun leave(){
        ui.removeCallbacks(rest)
        if(front)stopForeground(STOP_FOREGROUND_REMOVE)
        front=false
        stopSelf()
        live=null
    }
    override fun onTaskRemoved(rootIntent:Intent?){state?.endListening();leave()}
    override fun onDestroy(){
        ui.removeCallbacks(rest)
        scope.cancel()
        session.release()
        if(live===this)live=null
        super.onDestroy()
    }
    companion object{
        private const val Channel="listening"
        private const val Id=7
        private var live:Playback?=null
        private var now:Now?=null
        private var state:State?=null
        /** After a long pause, gives back memory that can be loaded again. */
        var idle:()->Unit={}
        /** Main thread only. Null ends the session. */
        fun show(app:Context,what:Now?,from:State?){
            now=what
            state=from
            val service=live
            when{
                what==null->service?.leave()
                service!=null->service.update()
                what.playing->try{
                    app.startForegroundService(Intent(app,Playback::class.java))
                }catch(e:IllegalStateException){
                    // Android refuses a start from the background. Speech goes on while it allows.
                    android.util.Log.w("Milton","No playback service",e)
                }
            }
        }
    }
}
