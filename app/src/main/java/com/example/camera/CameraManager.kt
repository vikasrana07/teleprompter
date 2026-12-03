package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ConcurrentCamera
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraManager(private val context: Context) {
    
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    val overlayRecorder = OverlayMediaRecorder(context)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera

    private val _isDualCameraMode = MutableStateFlow(false)
    val isDualCameraMode: StateFlow<Boolean> = _isDualCameraMode

    private val _useOverlayRecording = MutableStateFlow(false)
    val useOverlayRecording: StateFlow<Boolean> = _useOverlayRecording

    private val _lastSavedVideoUri = MutableStateFlow<Uri?>(null)
    val lastSavedVideoUri: StateFlow<Uri?> = _lastSavedVideoUri

    fun toggleCameraFacing(
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView,
        secondaryPreviewView: androidx.camera.view.PreviewView? = null
    ) {
        _isFrontCamera.value = !_isFrontCamera.value
        // Rebind the camera to draw the correct preview
        bindCameraUseCases(lifecycleOwner, previewView, secondaryPreviewView)
    }

    fun setDualCameraMode(enabled: Boolean, lifecycleOwner: LifecycleOwner, previewView: androidx.camera.view.PreviewView, secondaryPreviewView: androidx.camera.view.PreviewView? = null) {
        _isDualCameraMode.value = enabled
        bindCameraUseCases(lifecycleOwner, previewView, secondaryPreviewView)
    }

    fun toggleDualCameraMode(lifecycleOwner: LifecycleOwner, previewView: androidx.camera.view.PreviewView, secondaryPreviewView: androidx.camera.view.PreviewView? = null) {
        _isDualCameraMode.value = !_isDualCameraMode.value
        bindCameraUseCases(lifecycleOwner, previewView, secondaryPreviewView)
    }

    fun setUseOverlayRecording(enabled: Boolean) {
        _useOverlayRecording.value = enabled
    }

    fun bindCameraUseCases(
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView,
        secondaryPreviewView: androidx.camera.view.PreviewView? = null
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()

                // Create a basic Compose-friendly layout preview
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                // Recorder is configured for top audio-visual rendering standard
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.SD)) // SD for fast, bulletproof rendering on virtualized system Emulators
                    .build()
                
                videoCapture = VideoCapture.withOutput(recorder)

                // ImageAnalysis Use Case for Overlay Recording frame rendering
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build().also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            try {
                                if (overlayRecorder.isRecording) {
                                    val bitmap = imageProxy.toBitmap()
                                    try {
                                        overlayRecorder.drawFrame(bitmap, imageProxy.imageInfo.rotationDegrees)
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("CameraManager", "Overlay analysis engine frame drop", e)
                            } finally {
                                imageProxy.close()
                            }
                        }
                    }

                // Try dual camera concurrent binding if enabled and supported by the device
                val hasConcurrentSupport = _isDualCameraMode.value && 
                        secondaryPreviewView != null && 
                        cameraProvider.availableConcurrentCameraInfos.isNotEmpty()

                if (hasConcurrentSupport && secondaryPreviewView != null) {
                    try {
                        val frontSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                        val backSelector = CameraSelector.DEFAULT_BACK_CAMERA

                        val frontPreview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val backPreview = Preview.Builder().build().also {
                            it.surfaceProvider = secondaryPreviewView.surfaceProvider
                        }

                        val frontUseCaseGroup = UseCaseGroup.Builder()
                            .addUseCase(frontPreview)
                            .apply {
                                videoCapture?.let { addUseCase(it) }
                                imageAnalysis?.let { addUseCase(it) }
                            }
                            .build()

                        val backUseCaseGroup = UseCaseGroup.Builder()
                            .addUseCase(backPreview)
                            .build()

                        val frontConfig = ConcurrentCamera.SingleCameraConfig(
                            frontSelector,
                            frontUseCaseGroup,
                            lifecycleOwner
                        )

                        val backConfig = ConcurrentCamera.SingleCameraConfig(
                            backSelector,
                            backUseCaseGroup,
                            lifecycleOwner
                        )

                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(listOf(frontConfig, backConfig))
                        Log.d("CameraManager", "Concurrent camera successfully bound to lifecycle")
                        return@addListener
                    } catch (ex: Exception) {
                        Log.e("CameraManager", "Concurrent binding failed, falling back to standard: ${ex.message}", ex)
                    }
                }

                // Fallback / Standard single-camera binding
                // Select lens
                val cameraSelector = if (_isFrontCamera.value) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // Unbind current bindings and bind new
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    videoCapture,
                    imageAnalysis
                )
                
                Log.d("CameraManager", "Camera successfully bound to lifecycle owner")
            } catch (e: Exception) {
                Log.e("CameraManager", "Use case binding failed: ${e.message}", e)
            }
        }, mainExecutor)
    }

    fun startRecording(
        scriptTitle: String,
        scriptContent: String,
        scrollSpeed: Float,
        fontSize: Float,
        textColor: Int,
        isScrolling: Boolean,
        isMirrored: Boolean,
        backgroundOpacity: Float,
        isCameraMirrored: Boolean,
        onVideoFileSaved: (Uri?) -> Unit
    ) {
        if (_useOverlayRecording.value) {
            overlayRecorder.scriptTitle = scriptTitle
            overlayRecorder.scriptContent = scriptContent
            overlayRecorder.scrollSpeed = scrollSpeed
            overlayRecorder.fontSize = fontSize
            overlayRecorder.textColor = textColor
            overlayRecorder.isScrolling = isScrolling
            overlayRecorder.isMirrored = isMirrored
            overlayRecorder.backgroundOpacity = backgroundOpacity
            overlayRecorder.isCameraMirrored = isCameraMirrored

            overlayRecorder.start(
                onStarted = {
                    _isRecording.value = true
                    Log.d("CameraManager", "Overlay video recording started successfully.")
                },
                onError = { err ->
                    _isRecording.value = false
                    onVideoFileSaved(null)
                    Log.e("CameraManager", "Failed starting overlay recorder: $err")
                }
            )
        } else {
            startStandardRecording(onVideoFileSaved)
        }
    }

    // Default startRecording signature for backward compatibility or simple triggers
    fun startRecording(onVideoFileSaved: (Uri?) -> Unit) {
        startRecording(
            scriptTitle = "Script",
            scriptContent = "",
            scrollSpeed = 25f,
            fontSize = 24f,
            textColor = android.graphics.Color.WHITE,
            isScrolling = false,
            isMirrored = false,
            backgroundOpacity = 0.4f,
            isCameraMirrored = true,
            onVideoFileSaved = onVideoFileSaved
        )
    }

    private fun startStandardRecording(onVideoFileSaved: (Uri?) -> Unit) {
        val videoCapture = this.videoCapture
        if (videoCapture == null) {
            Log.e("CameraManager", "Failed: VideoCapture represents null")
            onVideoFileSaved(null)
            return
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Teleprompter_Record_$timestamp"
        
        // Setup MediaStore content values
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TeleprompterCam")
            }
        }

        val mediaStoreOutputOptions = MediaStoreOutputOptions
            .Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(contentValues)
            .build()

        try {
            // Start video recorder capturing mic audio alongside lens video
            activeRecording = videoCapture.output
                .prepareRecording(context, mediaStoreOutputOptions)
                .withAudioEnabled()
                .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                    when (recordEvent) {
                        is VideoRecordEvent.Start -> {
                            _isRecording.value = true
                            Log.d("CameraManager", "Video recording started.")
                        }
                        is VideoRecordEvent.Finalize -> {
                            _isRecording.value = false
                            if (!recordEvent.hasError()) {
                                val savedUri = recordEvent.outputResults.outputUri
                                _lastSavedVideoUri.value = savedUri
                                onVideoFileSaved(savedUri)
                                Log.d("CameraManager", "Video recorded successfully. Saved: $savedUri")
                            } else {
                                Log.e("CameraManager", "Video recording error: ${recordEvent.error}")
                                activeRecording?.close()
                                activeRecording = null
                                // Try fallback capture (some devices require fallback when no mic permission/channels configured)
                                onVideoFileSaved(null)
                            }
                        }
                    }
                }
        } catch (e: SecurityException) {
            Log.e("CameraManager", "Permission denied: Audio raw record exception ${e.message}")
            // Attempt to record without audio if audio permissions are missing or failed
            startRecordingWithoutAudio(onVideoFileSaved)
        } catch (e: Exception) {
            Log.e("CameraManager", "Recorder prepare execution exception ${e.message}")
            onVideoFileSaved(null)
        }
    }

    private fun startRecordingWithoutAudio(onVideoFileSaved: (Uri?) -> Unit) {
        val videoCapture = this.videoCapture ?: return
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Teleprompter_Silent_$timestamp"
        
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TeleprompterCam")
            }
        }

        val mediaStoreOutputOptions = MediaStoreOutputOptions
            .Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(contentValues)
            .build()

        try {
            activeRecording = videoCapture.output
                .prepareRecording(context, mediaStoreOutputOptions)
                .start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                    when (recordEvent) {
                        is VideoRecordEvent.Start -> {
                            _isRecording.value = true
                        }
                        is VideoRecordEvent.Finalize -> {
                            _isRecording.value = false
                            if (!recordEvent.hasError()) {
                                val savedUri = recordEvent.outputResults.outputUri
                                _lastSavedVideoUri.value = savedUri
                                onVideoFileSaved(savedUri)
                            } else {
                                activeRecording?.close()
                                activeRecording = null
                                onVideoFileSaved(null)
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e("CameraManager", "Failed back-up silent recording layout: ${e.message}")
            onVideoFileSaved(null)
        }
    }

    fun stopRecording(onVideoFileSaved: (Uri?) -> Unit = {}) {
        if (_useOverlayRecording.value) {
            val file = overlayRecorder.stop()
            _isRecording.value = false
            if (file != null && file.exists()) {
                val title = overlayRecorder.scriptTitle
                cameraExecutor.execute {
                    val uri = overlayRecorder.saveVideoToMediaStore(context, file, title)
                    _lastSavedVideoUri.value = uri
                    mainExecutor.execute {
                        onVideoFileSaved(uri)
                    }
                    Log.d("CameraManager", "Saved overlay video to local MediaStore gallery: $uri")
                }
            } else {
                onVideoFileSaved(null)
            }
        } else {
            activeRecording?.stop()
            activeRecording = null
            _isRecording.value = false
            Log.d("CameraManager", "Video recording command requested stop.")
        }
    }

    fun clearLastSavedVideoUri() {
        _lastSavedVideoUri.value = null
    }

    fun cleanup() {
        cameraExecutor.shutdown()
    }
}
