package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.Surface
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class OverlayMediaRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var recordingSurface: Surface? = null
    private var _isRecording = false
    val isRecording: Boolean get() = _isRecording

    // Elapsed time for scrolling
    private var lastTimeMs = 0L
    private var activeScrollY = 0f

    // Dynamic session configuration to overlay onto the video stream
    @Volatile var scriptTitle = "Script"
    @Volatile var scriptContent = ""
    @Volatile var scrollSpeed = 25f
    @Volatile var fontSize = 24f
    @Volatile var textColor = android.graphics.Color.WHITE
    @Volatile var isScrolling = false
    @Volatile var isMirrored = false
    @Volatile var backgroundOpacity = 0.4f
    @Volatile var isCameraMirrored = true

    private val videoWidth = 720
    private val videoHeight = 1280

    private var outputFile: File? = null

    // Reusable drawing objects to avoid per-frame allocations at 30fps
    private val frameMatrix = Matrix()
    private val scrimPaint = Paint().apply {
        color = android.graphics.Color.BLACK
    }
    private val textPaint = TextPaint().apply {
        isAntiAlias = true
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private var cachedLayout: StaticLayout? = null
    private var cachedLayoutText: String? = null
    private var cachedLayoutFontSize: Float = -1f
    private var cachedLayoutColor: Int = 0

    fun start(onStarted: () -> Unit, onError: (String) -> Unit): Pair<Surface, File>? {
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val tempDir = context.cacheDir
            val file = File(tempDir, "Teleprompter_Overlay_$timestamp.mp4")
            outputFile = file

            var surface: Surface? = null
            var success = false

            // Attempt 1: Start with Microphone audio included
            try {
                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    MediaRecorder()
                }

                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setOutputFile(file.absolutePath)
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setVideoSize(videoWidth, videoHeight)
                recorder.setVideoFrameRate(30)
                recorder.setVideoEncodingBitRate(4000000)

                recorder.prepare()
                recorder.start()

                mediaRecorder = recorder
                surface = recorder.surface
                success = true
                Log.d("OverlayMediaRecorder", "Successfully started overlay session WITH audio.")
            } catch (authException: Exception) {
                Log.w("OverlayMediaRecorder", "Audio record init failed (mic in use or lacks grant). Rolling back to SILENT camera capture.", authException)
            }

            // Attempt 2: Silent video fallback
            if (!success) {
                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    MediaRecorder()
                }

                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setOutputFile(file.absolutePath)
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                recorder.setVideoSize(videoWidth, videoHeight)
                recorder.setVideoFrameRate(30)
                recorder.setVideoEncodingBitRate(4000000)

                recorder.prepare()
                recorder.start()

                mediaRecorder = recorder
                surface = recorder.surface
                Log.d("OverlayMediaRecorder", "Successfully started overlay session (SILENT backup).")
            }

            if (surface != null) {
                recordingSurface = surface
                _isRecording = true
                lastTimeMs = System.currentTimeMillis()
                activeScrollY = 0f
                onStarted()
                return Pair(surface, file)
            } else {
                onError("Failed to secure active video encoder Surface.")
                return null
            }
        } catch (e: Exception) {
            Log.e("OverlayMediaRecorder", "Preparation crashed", e)
            onError(e.message ?: "Encoder config fault")
            return null
        }
    }

    fun drawFrame(frameBitmap: Bitmap, rotationDegrees: Int) {
        if (!_isRecording) return
        val surface = recordingSurface ?: return

        try {
            val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                surface.lockHardwareCanvas()
            } else {
                surface.lockCanvas(null)
            }

            if (canvas != null) {
                // Tracking delta time for script autoscrolling alignment
                val now = System.currentTimeMillis()
                val deltaSeconds = (now - lastTimeMs) / 1000f
                lastTimeMs = now

                if (isScrolling) {
                    val pixelsPerSecond = scrollSpeed * 10f
                    activeScrollY += pixelsPerSecond * deltaSeconds
                }

                // Fill with black base canvas
                canvas.drawColor(android.graphics.Color.BLACK)

                // 1. Render camera background
                frameMatrix.reset()
                frameMatrix.postTranslate(-frameBitmap.width / 2f, -frameBitmap.height / 2f)
                frameMatrix.postRotate(rotationDegrees.toFloat())

                val rotatedWidth = if (rotationDegrees % 180 == 0) frameBitmap.width else frameBitmap.height
                val rotatedHeight = if (rotationDegrees % 180 == 0) frameBitmap.height else frameBitmap.width

                val scale = maxOf(videoWidth.toFloat() / rotatedWidth, videoHeight.toFloat() / rotatedHeight)
                val scaleX = if (isCameraMirrored) -scale else scale
                frameMatrix.postScale(scaleX, scale)
                frameMatrix.postTranslate(videoWidth / 2f, videoHeight / 2f)

                canvas.drawBitmap(frameBitmap, frameMatrix, null)

                // 2. Draw black contrast scrim (matching opacity slider setup)
                scrimPaint.alpha = (backgroundOpacity * 255).toInt().coerceIn(0, 255)
                canvas.drawRect(0f, 0f, videoWidth.toFloat(), videoHeight.toFloat(), scrimPaint)

                // 3. Render Teleprompter overlays
                canvas.save()
                if (isMirrored) {
                    canvas.scale(-1f, 1f, videoWidth / 2f, videoHeight / 2f)
                }

                val marginX = videoWidth * 0.08f
                val textWidth = (videoWidth - (2 * marginX)).toInt()

                val cleanText = scriptContent.ifEmpty { "Empty Script" }
                val currentFontSize = fontSize
                val currentColor = textColor
                val textLayout = if (
                    cachedLayout != null &&
                    cachedLayoutText == cleanText &&
                    cachedLayoutFontSize == currentFontSize &&
                    cachedLayoutColor == currentColor
                ) {
                    cachedLayout!!
                } else {
                    textPaint.color = currentColor
                    textPaint.textSize = currentFontSize * (videoWidth / 360f)
                    StaticLayout.Builder.obtain(
                        cleanText,
                        0,
                        cleanText.length,
                        textPaint,
                        textWidth
                    ).setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setLineSpacing(0f, 1.2f)
                        .build().also {
                            cachedLayout = it
                            cachedLayoutText = cleanText
                            cachedLayoutFontSize = currentFontSize
                            cachedLayoutColor = currentColor
                        }
                }

                val startY = videoHeight * 0.6f
                val yPos = startY - activeScrollY

                canvas.translate(marginX, yPos)
                textLayout.draw(canvas)
                canvas.restore()

                surface.unlockCanvasAndPost(canvas)
            }
        } catch (e: Exception) {
            Log.e("OverlayMediaRecorder", "Failed drawing overlay frame, skipping frame", e)
        }
    }

    fun stop(): File? {
        _isRecording = false
        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.w("OverlayMediaRecorder", "MediaRecorder stop failed, stream too short, deleting", e)
        }
        mediaRecorder?.release()
        mediaRecorder = null
        recordingSurface = null

        val currentFile = outputFile
        outputFile = null
        return currentFile
    }

    fun saveVideoToMediaStore(context: Context, file: File, title: String): Uri? {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${title.replace(" ", "_")}_Overlay_$timestamp"

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TeleprompterOverlay")
            }
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        try {
            val uri = resolver.insert(collection, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { outStream ->
                    file.inputStream().use { inStream ->
                        inStream.copyTo(outStream)
                    }
                }
                return uri
            }
        } catch (e: Exception) {
            Log.e("OverlayMediaRecorder", "Failed to save file to MediaStore gallery", e)
        } finally {
            if (file.exists()) {
                file.delete()
            }
        }
        return null
    }
}
