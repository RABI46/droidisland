package com.droidisland.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.droidisland.app.MainActivity
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.island.RecordingActionCallbacks
import com.droidisland.app.model.ScreenRecordingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScreenRecordingService : Service() {
    companion object {
        const val ACTION_START = "com.droidisland.app.action.START_RECORDING"
        const val ACTION_STOP = "com.droidisland.app.action.STOP_RECORDING"
        const val ACTION_PAUSE_RESUME = "com.droidisland.app.action.PAUSE_RESUME_RECORDING"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val NOTIFICATION_ID = 2002
        const val CHANNEL_ID = "droidbubble_recording_channel"
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var timerJob: Job? = null
    private var durationSeconds: Long = 0L
    private var isPaused: Boolean = false
    private var recordingStarted = false
    private var islandRecordingOwner: Any? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var videoFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val resultData =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(EXTRA_RESULT_DATA)
                    }

                if (resultCode != 0 && resultData != null) {
                    promoteToForegroundWithNotification()
                    startRecording(resultCode, resultData)
                } else {
                    stopSelf()
                }
            }

            ACTION_STOP -> {
                stopRecording()
            }

            ACTION_PAUSE_RESUME -> {
                togglePauseRecording()
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForegroundWithNotification() {
        val stopIntent =
            Intent(this, ScreenRecordingService::class.java).apply {
                action = ACTION_STOP
            }
        val stopPendingIntent =
            PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("Recording Screen")
                .setContentText("Tap Stop to finish screen capture")
                .setContentIntent(openPendingIntent)
                .addAction(android.R.drawable.ic_media_pause, "Stop", stopPendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
        )
    }

    private fun startRecording(
        resultCode: Int,
        resultData: Intent,
    ) {
        try {
            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            if (recordingStarted) return
            val projection = checkNotNull(projectionManager.getMediaProjection(resultCode, resultData))
            mediaProjection = projection

            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val dimensions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = windowManager.maximumWindowMetrics.bounds
                recordingDimensions(bounds.width(), bounds.height(), resources.displayMetrics.densityDpi)
            } else {
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.getRealMetrics(metrics)
                recordingDimensions(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
            }
            val width = dimensions.width
            val height = dimensions.height
            val density = dimensions.densityDpi

            val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val appRecordingsDir = File(moviesDir, "Droidisland")
            if (!appRecordingsDir.exists()) appRecordingsDir.mkdirs()

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            videoFile = File(appRecordingsDir, "REC_$timestamp.mp4")

            val recorder =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(this)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }.also { mediaRecorder = it }
            recorder.apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(width, height)
                setVideoFrameRate(30)
                setVideoEncodingBitRate(8 * 1000 * 1000)
                setOutputFile(videoFile!!.absolutePath)
                prepare()
            }

            virtualDisplay =
                checkNotNull(
                    projection.createVirtualDisplay(
                        "DroidislandScreenCapture",
                        width,
                        height,
                        density,
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        recorder.surface,
                        null,
                        null,
                    ),
                )

            recorder.start()
            recordingStarted = true
            val owner = Any()
            islandRecordingOwner = owner
            durationSeconds = 0L
            isPaused = false
            IslandStateManager.publishRecording(
                owner,
                ScreenRecordingState(isRecording = true, durationSeconds = 0L, isPaused = false),
                RecordingActionCallbacks(
                    stop = { IslandStateManager.ownsRecordingActions(owner) && stopRecording() },
                    togglePause = { IslandStateManager.ownsRecordingActions(owner) && togglePauseRecording() },
                ),
            )

            startTimer(owner)
        } catch (e: Exception) {
            Log.e("ScreenRecordingService", "Failed to start screen recording", e)
            cleanupRecording(publishFile = false, finishService = true)
        }
    }

    private fun startTimer(owner: Any) {
        timerJob?.cancel()
        timerJob =
            serviceScope.launch {
                while (isActive) {
                    delay(1000)
                    if (!IslandStateManager.ownsRecordingActions(owner)) break
                    if (!isPaused) {
                        durationSeconds++
                        IslandStateManager.updateRecordingState(
                            owner, ScreenRecordingState(isRecording = true, durationSeconds = durationSeconds, isPaused = false),
                        )
                    }
                }
            }
    }

    private fun togglePauseRecording(): Boolean {
        val recorder = mediaRecorder ?: return false
        if (!recordingStarted) return false
        val targetPaused = !isPaused
        return applyConfirmedRecorderOperation(
            operation = { if (targetPaused) recorder.pause() else recorder.resume() },
            publish = {
                isPaused = targetPaused
                islandRecordingOwner?.let { owner ->
                    IslandStateManager.updateRecordingState(
                        owner, ScreenRecordingState(isRecording = true, durationSeconds = durationSeconds, isPaused = isPaused),
                    )
                }
            },
            onFailure = { Log.w("ScreenRecordingService", "Recorder did not accept pause or resume", it) },
        )
    }

    private fun stopRecording(): Boolean {
        val recorder = mediaRecorder ?: return false
        if (!recordingStarted) return false
        return applyConfirmedRecorderOperation(
            operation = { recorder.stop() },
            publish = {
                recordingStarted = false
                cleanupRecording(publishFile = true, finishService = true)
            },
            onFailure = { Log.w("ScreenRecordingService", "Recorder did not accept stop", it) },
        )
    }

    /** Lifecycle destruction always releases resources, but only a successful stop exposes a saved video. */
    private fun cleanupRecording(publishFile: Boolean, finishService: Boolean) {
        timerJob?.cancel()
        timerJob = null
        val recorder = mediaRecorder
        mediaRecorder = null
        recordingStarted = false
        try {
            recorder?.reset()
        } catch (e: Exception) {
            Log.w("ScreenRecordingService", "Error resetting recorder", e)
        }
        try {
            recorder?.release()
        } catch (e: Exception) {
            Log.w("ScreenRecordingService", "Error releasing recorder", e)
        }
        try {
            virtualDisplay?.release()
        } catch (e: Exception) {
            Log.w("ScreenRecordingService", "Error releasing virtualDisplay", e)
        }
        virtualDisplay = null
        try {
            mediaProjection?.stop()
        } catch (e: Exception) {
            Log.w("ScreenRecordingService", "Error stopping mediaProjection", e)
        }
        mediaProjection = null
        islandRecordingOwner?.let(IslandStateManager::releaseRecordingActions)
        islandRecordingOwner = null
        val output = videoFile
        videoFile = null
        if (publishFile && output?.isFile == true && output.length() > 0L) {
            runCatching {
                android.media.MediaScannerConnection.scanFile(this, arrayOf(output.absolutePath), arrayOf("video/mp4"), null)
            }.onFailure { Log.w("ScreenRecordingService", "Could not index saved recording", it) }
        }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            .onFailure { Log.w("ScreenRecordingService", "Could not remove foreground recording notification", it) }
        if (finishService) stopSelf()
    }

    override fun onDestroy() {
        // If Android destroys the service independently of the UI, release every resource regardless of stop outcome.
        val recorder = mediaRecorder
        val stopped = recordingStarted && recorder != null && dispatchExternalAction(true, { recorder.stop() }) {
            Log.w("ScreenRecordingService", "Recorder stop failed during destruction", it)
        }
        cleanupRecording(publishFile = stopped, finishService = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                "Droidisland Screen Recording",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows notifications when screen recording is active"
            }
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }
}
