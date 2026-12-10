package com.ripple.filemanager.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import com.ripple.filemanager.R
import com.ripple.filemanager.video.engine.LibVlcPlayerEngine
import com.ripple.filemanager.video.engine.PlaybackState
import com.ripple.filemanager.video.engine.VideoAspectRatio
import com.ripple.filemanager.video.engine.VideoPlayerOptions
import com.ripple.filemanager.video.engine.VideoSource
import com.ripple.filemanager.video.subtitles.SubtitleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import kotlin.math.roundToInt

/**
 * Resizable floating video overlay window managed in a foreground playback service.
 * Supports:
 * - Dragging the window anywhere on screen
 * - Bottom-right corner drag handle & two-finger pinch to resize smoothly
 * - Play/Pause, -10s / +10s seek, Expand back to fullscreen VideoPlayerActivity, and Close
 */
class FloatingVideoService : Service() {

    companion object {
        private const val TAG = "FloatingVideoService"
        private const val CHANNEL_ID = "ripple_floating_video_channel"
        private const val NOTIFICATION_ID = 4402

        const val EXTRA_PLAYLIST_PATHS = "extra_playlist_paths"
        const val EXTRA_PLAYLIST_INDEX = "extra_playlist_index"
        const val EXTRA_START_POSITION_MS = "extra_start_position_ms"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_ASPECT_RATIO = "extra_aspect_ratio"
        const val ACTION_STOP_FLOATING = "com.ripple.filemanager.ACTION_STOP_FLOATING_VIDEO"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: VideoPlayerPrefs
    private lateinit var subtitleManager: SubtitleManager
    private var engine: LibVlcPlayerEngine? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false

    private var rootContainer: FrameLayout? = null
    private var videoLayout: VLCVideoLayout? = null
    private var controlsOverlay: FrameLayout? = null
    private var playPauseBtn: ImageButton? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var playlist: ArrayList<String> = arrayListOf()
    private var playlistIndex = 0
    private var currentFileKey = ""
    private var currentAspect = VideoAspectRatio.FIT
    private var videoRatio = 16f / 9f

    private val handler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val hideControlsRunnable = Runnable {
        controlsOverlay?.animate()?.alpha(0f)?.setDuration(180)?.withEndAction {
            controlsOverlay?.visibility = View.GONE
        }?.start()
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                engine?.pause()
                updatePlayPauseIcon(false)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = VideoPlayerPrefs(this)
        subtitleManager = SubtitleManager(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_FLOATING) {
            closeAndStop()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()

        val incomingPlaylist = intent?.getStringArrayListExtra(EXTRA_PLAYLIST_PATHS)
        if (!incomingPlaylist.isNullOrEmpty()) {
            playlist = incomingPlaylist
            playlistIndex = intent.getIntExtra(EXTRA_PLAYLIST_INDEX, 0).coerceIn(0, playlist.lastIndex)
            currentFileKey = playlist[playlistIndex]
        } else {
            closeAndStop()
            return START_NOT_STICKY
        }

        val startPos = intent.getLongExtra(EXTRA_START_POSITION_MS, prefs.getSavedPosition(currentFileKey))
        val speed = intent.getFloatExtra(EXTRA_SPEED, prefs.defaultSpeed)
        val aspectName = intent.getStringExtra(EXTRA_ASPECT_RATIO)
        currentAspect = aspectName?.let {
            try { VideoAspectRatio.valueOf(it) } catch (_: Exception) { VideoAspectRatio.FIT }
        } ?: VideoAspectRatio.FIT

        ensureOverlayCreated()
        openVideo(startPos, speed)
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Floating Video Player",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controls for resizable floating video window"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun startForegroundCompat() {
        val stopIntent = Intent(this, FloatingVideoService::class.java).apply {
            action = ACTION_STOP_FLOATING
        }
        val stopPending = PendingIntent.getService(
            this,
            401,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Floating video player active")
            .setContentText("Drag to move or pull corner handle to resize")
            .setOngoing(true)
            .setSilent(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close", stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun ensureOverlayCreated() {
        if (rootContainer != null) return

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val minW = dp(180f)
        val maxW = (screenWidth * 0.94f).roundToInt().coerceAtLeast(minW)
        val savedW = prefs.floatingWindowWidthPx.takeIf { it in minW..maxW }
        val initialW = savedW ?: (screenWidth * 0.62f).roundToInt().coerceIn(minW, maxW)
        val initialH = (initialW / videoRatio).roundToInt().coerceIn(dp(110f), (screenHeight * 0.6f).roundToInt())

        val lp = WindowManager.LayoutParams(
            initialW,
            initialH,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth - initialW) / 2
            y = dp(72f)
        }
        layoutParams = lp

        val cornerPx = dp(16f).toFloat()
        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerPx)
                }
            }
            elevation = dp(10f).toFloat()
        }

        val vlcLayout = VLCVideoLayout(this)
        container.addView(
            vlcLayout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        videoLayout = vlcLayout

        // Subtle crisp outline overlay for visibility in pure dark modes
        val borderView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = cornerPx
                setStroke(dp(1f), Color.argb(72, 255, 255, 255))
            }
        }
        container.addView(
            borderView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Controls overlay (Expand, Close, -10s, Play/Pause, +10s)
        val controls = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(115, 0, 0, 0))
            visibility = View.GONE
            alpha = 0f
        }

        fun makeCircleBtn(iconRes: Int, contentDesc: String, onClick: () -> Unit): ImageButton {
            return ImageButton(this).apply {
                setImageResource(iconRes)
                setColorFilter(Color.WHITE)
                contentDescription = contentDesc
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(145, 0, 0, 0))
                }
                setPadding(dp(7f), dp(7f), dp(7f), dp(7f))
                setOnClickListener {
                    scheduleHideControls()
                    onClick()
                }
            }
        }

        val expandBtn = makeCircleBtn(android.R.drawable.ic_menu_crop, "Expand to fullscreen") {
            expandToFullPlayer()
        }
        controls.addView(
            expandBtn,
            FrameLayout.LayoutParams(dp(34f), dp(34f), Gravity.TOP or Gravity.START).apply {
                setMargins(dp(8f), dp(8f), 0, 0)
            }
        )

        val closeBtn = makeCircleBtn(android.R.drawable.ic_menu_close_clear_cancel, "Close") {
            closeAndStop()
        }
        controls.addView(
            closeBtn,
            FrameLayout.LayoutParams(dp(34f), dp(34f), Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(8f), dp(8f), 0)
            }
        )

        val transportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val rwBtn = makeCircleBtn(android.R.drawable.ic_media_rew, "Rewind 10s") {
            val cur = engine?.currentPosition?.value ?: 0L
            engine?.seekTo((cur - 10_000L).coerceAtLeast(0L))
        }
        val ppBtn = makeCircleBtn(android.R.drawable.ic_media_pause, "Play or Pause") {
            val eng = engine ?: return@makeCircleBtn
            if (eng.isPlaying || eng.playbackState.value is PlaybackState.Playing) {
                eng.pause()
                updatePlayPauseIcon(false)
            } else {
                requestAudioFocus()
                eng.play()
                updatePlayPauseIcon(true)
            }
        }
        playPauseBtn = ppBtn
        val ffBtn = makeCircleBtn(android.R.drawable.ic_media_ff, "Forward 10s") {
            val cur = engine?.currentPosition?.value ?: 0L
            val dur = engine?.duration?.value ?: Long.MAX_VALUE
            engine?.seekTo((cur + 10_000L).coerceAtMost(dur))
        }
        transportRow.addView(rwBtn, LinearLayout.LayoutParams(dp(34f), dp(34f)).apply { marginEnd = dp(8f) })
        transportRow.addView(ppBtn, LinearLayout.LayoutParams(dp(40f), dp(40f)))
        transportRow.addView(ffBtn, LinearLayout.LayoutParams(dp(34f), dp(34f)).apply { marginStart = dp(8f) })

        controls.addView(
            transportRow,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        container.addView(
            controls,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        controlsOverlay = controls

        // Visible bottom-right corner drag-to-resize grip
        val resizeGrip = FrameLayout(this).apply {
            contentDescription = "Drag to resize floating video"
            val dot = View(this@FloatingVideoService).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(185, 255, 255, 255))
                }
            }
            addView(dot, FrameLayout.LayoutParams(dp(7f), dp(7f), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, dp(6f), dp(6f))
            })
        }
        var resizeStartX = 0f
        var resizeStartW = 0
        resizeGrip.setOnTouchListener { _, event ->
            val p = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resizeStartX = event.rawX
                    resizeStartW = p.width
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = (event.rawX - resizeStartX).roundToInt()
                    applyWindowWidth((resizeStartW + delta), persist = false)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    layoutParams?.let { prefs.floatingWindowWidthPx = it.width }
                    true
                }
                else -> false
            }
        }
        container.addView(
            resizeGrip,
            FrameLayout.LayoutParams(dp(30f), dp(30f), Gravity.BOTTOM or Gravity.END)
        )

        // Two-finger pinch-to-resize + single-finger drag-to-move + tap-for-controls
        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val curW = layoutParams?.width ?: return false
                    applyWindowWidth((curW * detector.scaleFactor).roundToInt(), persist = false)
                    return true
                }

                override fun onScaleEnd(detector: ScaleGestureDetector) {
                    layoutParams?.let { prefs.floatingWindowWidthPx = it.width }
                }
            }
        )

        var dragInitialX = 0
        var dragInitialY = 0
        var touchInitialX = 0f
        var touchInitialY = 0f
        var hasMoved = false

        container.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            if (scaleDetector.isInProgress) {
                hasMoved = true
                return@setOnTouchListener true
            }
            val p = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragInitialX = p.x
                    dragInitialY = p.y
                    touchInitialX = event.rawX
                    touchInitialY = event.rawY
                    hasMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchInitialX).roundToInt()
                    val dy = (event.rawY - touchInitialY).roundToInt()
                    if (kotlin.math.abs(dx) > dp(4f) || kotlin.math.abs(dy) > dp(4f)) {
                        hasMoved = true
                        val maxX = (resources.displayMetrics.widthPixels - p.width).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - p.height).coerceAtLeast(0)
                        p.x = (dragInitialX + dx).coerceIn(0, maxX)
                        p.y = (dragInitialY + dy).coerceIn(0, maxY)
                        try {
                            windowManager.updateViewLayout(container, p)
                        } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!hasMoved) {
                        toggleControls()
                    }
                    true
                }
                else -> false
            }
        }

        rootContainer = container
        try {
            windowManager.addView(container, lp)
        } catch (e: Exception) {
            Log.e(TAG, "Failed adding floating window overlay", e)
            stopSelf()
        }
    }

    private fun applyWindowWidth(targetW: Int, persist: Boolean) {
        val p = layoutParams ?: return
        val container = rootContainer ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val minW = dp(180f)
        val maxW = (screenW * 0.94f).roundToInt().coerceAtLeast(minW)
        val clampedW = targetW.coerceIn(minW, maxW)
        val clampedH = (clampedW / videoRatio).roundToInt().coerceIn(dp(105f), (screenH * 0.72f).roundToInt())

        if (p.width != clampedW || p.height != clampedH) {
            p.width = clampedW
            p.height = clampedH
            p.x = p.x.coerceIn(0, (screenW - clampedW).coerceAtLeast(0))
            p.y = p.y.coerceIn(0, (screenH - clampedH).coerceAtLeast(0))
            try {
                windowManager.updateViewLayout(container, p)
                engine?.refreshVideoSurface()
            } catch (_: Exception) {}
        }
        if (persist) {
            prefs.floatingWindowWidthPx = clampedW
        }
    }

    private fun toggleControls() {
        val overlay = controlsOverlay ?: return
        handler.removeCallbacks(hideControlsRunnable)
        if (overlay.visibility == View.VISIBLE) {
            overlay.animate().alpha(0f).setDuration(150).withEndAction {
                overlay.visibility = View.GONE
            }.start()
        } else {
            overlay.visibility = View.VISIBLE
            overlay.animate().alpha(1f).setDuration(150).start()
            scheduleHideControls()
        }
    }

    private fun scheduleHideControls() {
        handler.removeCallbacks(hideControlsRunnable)
        handler.postDelayed(hideControlsRunnable, 3500L)
    }

    private fun updatePlayPauseIcon(playing: Boolean) {
        playPauseBtn?.setImageResource(
            if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
    }

    private fun openVideo(startPositionMs: Long, speed: Float) {
        val raw = playlist[playlistIndex]
        val (uri, title, path) = if (raw.startsWith("content://")) {
            val u = android.net.Uri.parse(raw)
            Triple(u, u.lastPathSegment ?: "Video", null)
        } else if (raw.startsWith("file://")) {
            val u = android.net.Uri.parse(raw)
            val p = u.path
            Triple(u, p?.let { File(it).name } ?: "Video", p)
        } else {
            val f = File(raw)
            Triple(android.net.Uri.fromFile(f), f.name, f.absolutePath)
        }

        val eng = engine ?: LibVlcPlayerEngine(this, subtitleManager.getSubtitleStyle()).also { e ->
            engine = e
            videoLayout?.let { e.attachVideoLayout(it, useTextureView = true) }
            serviceScope.launch {
                e.videoWidth.collect { w ->
                    val h = e.videoHeight.value
                    if (w > 0 && h > 0) {
                        videoRatio = (w.toFloat() / h.toFloat()).coerceIn(0.55f, 2.2f)
                        layoutParams?.let { applyWindowWidth(it.width, persist = false) }
                    }
                }
            }
            serviceScope.launch {
                e.videoHeight.collect { h ->
                    val w = e.videoWidth.value
                    if (w > 0 && h > 0) {
                        videoRatio = (w.toFloat() / h.toFloat()).coerceIn(0.55f, 2.2f)
                        layoutParams?.let { applyWindowWidth(it.width, persist = false) }
                    }
                }
            }
            serviceScope.launch {
                e.playbackState.collect { st ->
                    updatePlayPauseIcon(st is PlaybackState.Playing)
                }
            }
        }

        requestAudioFocus()
        eng.open(
            VideoSource(uri = uri, title = title, path = path),
            VideoPlayerOptions(
                hwAcceleration = prefs.hwAcceleration,
                startPositionMs = startPositionMs,
                speed = speed,
                subtitleEncoding = subtitleManager.getDefaultEncoding()
            )
        )
        eng.setAspectRatio(currentAspect)
    }

    private fun expandToFullPlayer() {
        val eng = engine
        if (eng != null && currentFileKey.isNotBlank()) {
            prefs.savePosition(currentFileKey, eng.currentPosition.value, eng.duration.value)
        }
        val intent = Intent(this, VideoPlayerActivity::class.java).apply {
            putStringArrayListExtra(VideoPlayerActivity.EXTRA_PLAYLIST_PATHS, playlist)
            putExtra(VideoPlayerActivity.EXTRA_PLAYLIST_INDEX, playlistIndex)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        closeAndStop()
        startActivity(intent)
    }

    private fun closeAndStop() {
        handler.removeCallbacks(hideControlsRunnable)
        val eng = engine
        if (eng != null && currentFileKey.isNotBlank()) {
            prefs.savePosition(currentFileKey, eng.currentPosition.value, eng.duration.value)
        }
        eng?.pause()
        eng?.detachVideoLayout()
        abandonAudioFocus()

        rootContainer?.let { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            } catch (_: Exception) {}
        }
        rootContainer = null
        videoLayout = null
        controlsOverlay = null
        playPauseBtn = null

        eng?.release()
        engine = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun requestAudioFocus() {
        if (hasAudioFocus) return
        val am = audioManager ?: return
        hasAudioFocus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setOnAudioFocusChangeListener { change ->
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            engine?.pause()
                            updatePlayPauseIcon(false)
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> {
                            engine?.play()
                            updatePlayPauseIcon(true)
                        }
                    }
                }
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
        hasAudioFocus = false
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        try {
            unregisterReceiver(noisyReceiver)
        } catch (_: Exception) {}
        engine?.pause()
        engine?.detachVideoLayout()
        engine?.release()
        engine = null
        rootContainer?.let { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            } catch (_: Exception) {}
        }
        rootContainer = null
        abandonAudioFocus()
    }
}
