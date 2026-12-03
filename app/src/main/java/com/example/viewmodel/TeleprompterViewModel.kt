package com.example.viewmodel

import android.app.Application
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraManager
import com.example.data.AppDatabase
import com.example.data.Script
import com.example.data.ScriptRepository
import com.example.speech.SpeechMatcher
import com.example.speech.SpeechSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TeleprompterViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = ScriptRepository(database.scriptDao())

    val cameraManager = CameraManager(application)
    val speechSessionManager = SpeechSessionManager(application)

    // Observable stream of scripts stored locally
    val scripts: StateFlow<List<Script>> = repository.allScripts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedScript = MutableStateFlow<Script?>(null)
    val selectedScript: StateFlow<Script?> = _selectedScript.asStateFlow()

    // Scroll settings adjusted on-the-fly
    private val _scrollSpeed = MutableStateFlow(25f)
    val scrollSpeed: StateFlow<Float> = _scrollSpeed.asStateFlow()

    private val _defaultScrollSpeed = MutableStateFlow(25f)
    val defaultScrollSpeed: StateFlow<Float> = _defaultScrollSpeed.asStateFlow()

    private val _textOverlayOpacity = MutableStateFlow(0.85f)
    val textOverlayOpacity: StateFlow<Float> = _textOverlayOpacity.asStateFlow()

    private val _fontSize = MutableStateFlow(24f)
    val fontSize: StateFlow<Float> = _fontSize.asStateFlow()

    private val _lineHeightMultiplier = MutableStateFlow(1.4f)
    val lineHeightMultiplier: StateFlow<Float> = _lineHeightMultiplier.asStateFlow()

    private val _prompterBackgroundOpacity = MutableStateFlow(0.3f)
    val prompterBackgroundOpacity: StateFlow<Float> = _prompterBackgroundOpacity.asStateFlow()

    private val _textAlignment = MutableStateFlow("Center")
    val textAlignment: StateFlow<String> = _textAlignment.asStateFlow()

    private val _isMirrored = MutableStateFlow(false)
    val isMirrored: StateFlow<Boolean> = _isMirrored.asStateFlow()

    private val _isCameraMirrored = MutableStateFlow(true)
    val isCameraMirrored: StateFlow<Boolean> = _isCameraMirrored.asStateFlow()

    private val _textColor = MutableStateFlow("#FFFFFF")
    val textColor: StateFlow<String> = _textColor.asStateFlow()

    // Prompter playing/scrolling configurations
    private val _isScrolling = MutableStateFlow(false)
    val isScrolling: StateFlow<Boolean> = _isScrolling.asStateFlow()

    private val _speechSyncEnabled = MutableStateFlow(false)
    val speechSyncEnabled: StateFlow<Boolean> = _speechSyncEnabled.asStateFlow()

    private val _speechEngine = MutableStateFlow("Native")
    val speechEngine: StateFlow<String> = _speechEngine.asStateFlow()

    // Keep track of the active auto-highlight index based on speech-recognition keywords
    private val _matchedWordIndex = MutableStateFlow(-1)
    val matchedWordIndex: StateFlow<Int> = _matchedWordIndex.asStateFlow()

    // Exported / last recorded video URI state
    val isRecordingVideo: StateFlow<Boolean> = cameraManager.isRecording
    val lastVideoUri: StateFlow<Uri?> = cameraManager.lastSavedVideoUri
    val useOverlayRecording: StateFlow<Boolean> = cameraManager.useOverlayRecording
    val isUserSpeaking: StateFlow<Boolean> = speechSessionManager.isUserSpeaking
    val speechConfidence: StateFlow<Float> = speechSessionManager.speechConfidence

    private val _isLowLightMode = MutableStateFlow(false)
    val isLowLightMode: StateFlow<Boolean> = _isLowLightMode.asStateFlow()

    fun setLowLightMode(enabled: Boolean) {
        _isLowLightMode.value = enabled
    }

    private val _recordingDurationSeconds = MutableStateFlow(0)
    val recordingDurationSeconds: StateFlow<Int> = _recordingDurationSeconds.asStateFlow()

    init {
        // Recording timer coroutine
        viewModelScope.launch {
            var timerJob: Job? = null
            isRecordingVideo.collect { isRecording ->
                timerJob?.cancel()
                if (isRecording) {
                    _recordingDurationSeconds.value = 0
                    timerJob = launch {
                        while (isActive) {
                            delay(1000L)
                            _recordingDurationSeconds.value += 1
                        }
                    }
                } else {
                    _recordingDurationSeconds.value = 0
                }
            }
        }

        // Feed partial speech recognition elements to find matches in our script
        viewModelScope.launch {
            speechSessionManager.partialResults.collect { speechText ->
                if (speechText.isNotEmpty() && _speechSyncEnabled.value) {
                    processSpeechMatching(speechText)
                }
            }
        }
    }

    fun selectScript(script: Script?) {
        _selectedScript.value = script
        if (script != null) {
            _scrollSpeed.value = script.speed
            _fontSize.value = script.fontSize
            _isMirrored.value = script.isMirrored
            _textColor.value = script.fontColor
        }
    }

    fun setScrollSpeed(speed: Float) {
        _scrollSpeed.value = speed
        cameraManager.overlayRecorder.scrollSpeed = speed
        saveSelectedScriptSettings()
    }

    fun setDefaultScrollSpeed(speed: Float) {
        _defaultScrollSpeed.value = speed
    }

    fun setTextOverlayOpacity(opacity: Float) {
        _textOverlayOpacity.value = opacity
    }

    fun setFontSize(size: Float) {
        _fontSize.value = size
        cameraManager.overlayRecorder.fontSize = size
        saveSelectedScriptSettings()
    }

    fun setLineHeightMultiplier(multiplier: Float) {
        _lineHeightMultiplier.value = multiplier
    }

    fun setSpeechEngine(engine: String) {
        _speechEngine.value = engine
        speechSessionManager.setSpeechEngine(engine)
    }

    fun setPrompterBackgroundOpacity(opacity: Float) {
        _prompterBackgroundOpacity.value = opacity
        cameraManager.overlayRecorder.backgroundOpacity = opacity
    }

    fun setTextAlignment(alignment: String) {
        _textAlignment.value = alignment
    }

    fun toggleMirroring() {
        _isMirrored.value = !_isMirrored.value
        cameraManager.overlayRecorder.isMirrored = _isMirrored.value
        saveSelectedScriptSettings()
    }

    fun toggleCameraMirroring() {
        _isCameraMirrored.value = !_isCameraMirrored.value
        cameraManager.overlayRecorder.isCameraMirrored = _isCameraMirrored.value
    }

    fun toggleOverlayRecording() {
        cameraManager.setUseOverlayRecording(!cameraManager.useOverlayRecording.value)
    }

    fun setTextColor(colorHex: String) {
        _textColor.value = colorHex
        cameraManager.overlayRecorder.textColor = try {
            android.graphics.Color.parseColor(colorHex)
        } catch (e: Exception) {
            android.graphics.Color.WHITE
        }
        saveSelectedScriptSettings()
    }

    fun toggleScrolling() {
        _isScrolling.value = !_isScrolling.value
        cameraManager.overlayRecorder.isScrolling = _isScrolling.value
        if (_isScrolling.value && _speechSyncEnabled.value) {
            speechSessionManager.startListening()
        } else {
            speechSessionManager.stopListening()
        }
    }

    fun stopAllPrompterActions() {
        _isScrolling.value = false
        cameraManager.overlayRecorder.isScrolling = false
        speechSessionManager.stopListening()
    }

    fun toggleSpeechSync() {
        _speechSyncEnabled.value = !_speechSyncEnabled.value
        if (_speechSyncEnabled.value && _isScrolling.value) {
            speechSessionManager.startListening()
        } else {
            speechSessionManager.stopListening()
            _matchedWordIndex.value = -1
        }
    }

    // --- CRUD Operations ---

    fun createScript(title: String, content: String) {
        viewModelScope.launch {
            val newScript = Script(
                title = title.ifBlank { "Untitled Script" },
                content = content,
                speed = _scrollSpeed.value,
                fontSize = _fontSize.value,
                isMirrored = _isMirrored.value,
                fontColor = _textColor.value,
                lastUpdated = System.currentTimeMillis()
            )
            val id = repository.insertScript(newScript)
            selectScript(newScript.copy(id = id.toInt()))
        }
    }

    fun updateScriptContent(title: String, content: String) {
        val current = _selectedScript.value ?: return
        viewModelScope.launch {
            val updated = current.copy(
                title = title,
                content = content,
                lastUpdated = System.currentTimeMillis()
            )
            repository.updateScript(updated)
            _selectedScript.value = updated
        }
    }

    fun deleteScript(script: Script) {
        viewModelScope.launch {
            repository.deleteScript(script)
            if (_selectedScript.value?.id == script.id) {
                _selectedScript.value = null
            }
        }
    }

    private fun saveSelectedScriptSettings() {
        val current = _selectedScript.value ?: return
        viewModelScope.launch {
            val updated = current.copy(
                speed = _scrollSpeed.value,
                fontSize = _fontSize.value,
                isMirrored = _isMirrored.value,
                fontColor = _textColor.value
            )
            repository.updateScript(updated)
            _selectedScript.value = updated
        }
    }

    fun importScriptsFromJson(jsonString: String, onSuccess: (Int) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val jsonArray = org.json.JSONArray(jsonString)
                var importedCount = 0
                for (i in 0 until jsonArray.length()) {
                    val jsonObj = jsonArray.getJSONObject(i)
                    val title = jsonObj.optString("title", "Imported Script")
                    val content = jsonObj.optString("content", "")
                    val speed = jsonObj.optDouble("speed", 25.0).toFloat()
                    val fontSize = jsonObj.optDouble("fontSize", 24.0).toFloat()
                    val isMirrored = jsonObj.optBoolean("isMirrored", false)
                    val fontColor = jsonObj.optString("fontColor", "#FFFFFF")
                    
                    val script = Script(
                        title = title,
                        content = content,
                        speed = speed,
                        fontSize = fontSize,
                        isMirrored = isMirrored,
                        fontColor = fontColor,
                        lastUpdated = System.currentTimeMillis()
                    )
                    repository.insertScript(script)
                    importedCount++
                }
                onSuccess(importedCount)
            } catch (e: Exception) {
                Log.e("TeleprompterViewModel", "Failed to import scripts", e)
                onError(e.message ?: "Unknown format error")
            }
        }
    }

    fun getExportJsonString(): String {
        val currentList = scripts.value
        val jsonArray = org.json.JSONArray()
        for (script in currentList) {
            val jsonObj = org.json.JSONObject()
            jsonObj.put("title", script.title)
            jsonObj.put("content", script.content)
            jsonObj.put("speed", script.speed.toDouble())
            jsonObj.put("fontSize", script.fontSize.toDouble())
            jsonObj.put("isMirrored", script.isMirrored)
            jsonObj.put("fontColor", script.fontColor)
            jsonArray.put(jsonObj)
        }
        return jsonArray.toString(2)
    }

    // --- Speech Scrolling Logic ---

    private fun processSpeechMatching(spokenText: String) {
        val script = _selectedScript.value ?: return
        val bestIndex = SpeechMatcher.findBestMatchIndex(
            scriptContent = script.content,
            spokenText = spokenText,
            currentIndex = _matchedWordIndex.value
        )
        if (bestIndex != -1) {
            _matchedWordIndex.value = bestIndex
            Log.d("TeleprompterViewModel", "Speech synced matched at index: $bestIndex")
        }
    }

    fun startCameraRecording(onVideoFileSaved: (Uri?) -> Unit) {
        val script = _selectedScript.value
        val title = script?.title ?: "Script"
        val content = script?.content ?: ""
        val speed = _scrollSpeed.value
        val size = _fontSize.value.toFloat()
        
        val parsedColor = try {
            android.graphics.Color.parseColor(_textColor.value)
        } catch (e: Exception) {
            android.graphics.Color.WHITE
        }
        
        cameraManager.startRecording(
            scriptTitle = title,
            scriptContent = content,
            scrollSpeed = speed,
            fontSize = size,
            textColor = parsedColor,
            isScrolling = _isScrolling.value,
            isMirrored = _isMirrored.value,
            backgroundOpacity = _prompterBackgroundOpacity.value,
            isCameraMirrored = _isCameraMirrored.value,
            onVideoFileSaved = onVideoFileSaved
        )
    }

    fun stopCameraRecording(onVideoFileSaved: (Uri?) -> Unit = {}) {
        cameraManager.stopRecording(onVideoFileSaved)
    }

    fun clearLastVideoUri() {
        cameraManager.clearLastSavedVideoUri()
    }

    fun downloadVideo(sourceUri: Uri, format: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val resolver = context.contentResolver
                
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val originalTitle = _selectedScript.value?.title?.replace(" ", "_") ?: "Teleprompter_Record"
                val fileName = "${originalTitle}_$timestamp.$format"
                val mimeType = if (format == "webm") "video/webm" else "video/mp4"

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                }

                val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }

                val targetUri = resolver.insert(collectionUri, contentValues)
                if (targetUri != null) {
                    resolver.openOutputStream(targetUri)?.use { outStream ->
                        resolver.openInputStream(sourceUri)?.use { inStream ->
                            inStream.copyTo(outStream)
                        }
                    }
                    withContext(Dispatchers.Main) {
                        onComplete(true, fileName)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onComplete(false, "Could not insert MediaStore entry")
                    }
                }
            } catch (e: Exception) {
                Log.e("TeleprompterViewModel", "Error downloading video in format $format: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onComplete(false, e.localizedMessage)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cameraManager.cleanup()
        speechSessionManager.cleanup()
    }
}
