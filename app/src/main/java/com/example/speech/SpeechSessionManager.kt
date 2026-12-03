package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SpeechSessionManager(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private val _partialResults = MutableStateFlow("")
    val partialResults: StateFlow<String> = _partialResults

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening

    private val _isUserSpeaking = MutableStateFlow(false)
    val isUserSpeaking: StateFlow<Boolean> = _isUserSpeaking

    private val _speechConfidence = MutableStateFlow(0f)
    val speechConfidence: StateFlow<Float> = _speechConfidence

    private val handler = Handler(Looper.getMainLooper())
    private var shouldBeListening = false
    
    private var speechEngine = "Native" // "Native" or "WebSpeech"
    private var webView: WebView? = null
    private var isWebSpeechSupported = false

    fun setSpeechEngine(engine: String) {
        if (speechEngine != engine) {
            val wasListening = shouldBeListening
            if (wasListening) {
                stopListening()
            }
            speechEngine = engine
            if (wasListening) {
                startListening()
            }
        }
    }

    fun getSpeechEngine(): String = speechEngine

    private fun initWebView() {
        handler.post {
            try {
                if (webView == null) {
                    webView = WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        
                        webChromeClient = object : WebChromeClient() {
                            override fun onPermissionRequest(request: PermissionRequest) {
                                val isLocalOrigin = request.origin?.toString()?.startsWith("https://localhost") == true
                                if (isLocalOrigin) {
                                    val audioResources = request.resources
                                        .filter { it == PermissionRequest.RESOURCE_AUDIO_CAPTURE }
                                        .toTypedArray()
                                    if (audioResources.isNotEmpty()) {
                                        request.grant(audioResources)
                                    } else {
                                        request.deny()
                                    }
                                } else {
                                    request.deny()
                                }
                            }
                        }
                        
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onListeningStarted() {
                                _isListening.value = true
                                _isUserSpeaking.value = false
                                _speechConfidence.value = 0f
                                Log.d("SpeechSessionManager", "WebSpeech: Listening started")
                            }

                            @JavascriptInterface
                            fun onSpeechResult(result: String, confidence: Float) {
                                _partialResults.value = result
                                _speechConfidence.value = confidence
                                _isUserSpeaking.value = true
                                Log.d("SpeechSessionManager", "WebSpeech Result: $result (Confidence: $confidence)")
                            }

                            @JavascriptInterface
                            fun onSpeechError(error: String) {
                                Log.e("SpeechSessionManager", "WebSpeech Error: $error")
                                if (error == "not_supported") {
                                    isWebSpeechSupported = false
                                }
                                _isUserSpeaking.value = false
                                _isListening.value = false
                                _speechConfidence.value = 0f
                            }

                            @JavascriptInterface
                            fun onListeningStopped() {
                                _isListening.value = false
                                _isUserSpeaking.value = false
                                _speechConfidence.value = 0f
                                Log.d("SpeechSessionManager", "WebSpeech: Listening stopped")
                                if (shouldBeListening && speechEngine == "WebSpeech") {
                                    handler.postDelayed({
                                        if (shouldBeListening && speechEngine == "WebSpeech") {
                                            startListeningWebSpeech()
                                        }
                                    }, 300)
                                }
                            }
                        }, "AndroidBridge")
                        
                        loadDataWithBaseURL("https://localhost", htmlContent, "text/html", "UTF-8", null)
                    }
                    isWebSpeechSupported = true
                }
            } catch (e: Exception) {
                Log.e("SpeechSessionManager", "Error initializing WebView for WebSpeech: ${e.message}")
                isWebSpeechSupported = false
            }
        }
    }

    fun startListening() {
        shouldBeListening = true
        if (speechEngine == "WebSpeech") {
            if (webView == null) {
                initWebView()
            }
            startListeningWebSpeech()
        } else {
            startListeningNative()
        }
    }

    private fun startListeningWebSpeech() {
        handler.post {
            try {
                webView?.evaluateJavascript("start();", null)
            } catch (e: Exception) {
                Log.e("SpeechSessionManager", "Error calling start() in WebView: ${e.message}")
            }
        }
    }

    private fun stopListeningWebSpeech() {
        handler.post {
            try {
                webView?.evaluateJavascript("stop();", null)
            } catch (e: Exception) {
                Log.e("SpeechSessionManager", "Error calling stop() in WebView: ${e.message}")
            }
        }
    }

    private fun startListeningNative() {
        if (!shouldBeListening) return

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e("SpeechSessionManager", "Speech recognition not available on this device")
            return
        }
        
        try {
            // Clean any previous active speech sessions safely
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
            
            _isListening.value = true
            _partialResults.value = ""
            _speechConfidence.value = 0f
            
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d("SpeechSessionManager", "Ready for speech")
                        _speechConfidence.value = 0f
                    }

                    override fun onBeginningOfSpeech() {
                        _isUserSpeaking.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        // If RMS dB is positive, we are detecting voice input activity
                        if (rmsdB > 2f) {
                            _isUserSpeaking.value = true
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isUserSpeaking.value = false
                    }

                    override fun onError(error: Int) {
                        Log.e("SpeechSessionManager", "Speech error code: $error")
                        _isUserSpeaking.value = false
                        _isListening.value = false
                        _speechConfidence.value = 0f

                        // If still enabled, schedule a clean restart after a tiny buffer
                        if (shouldBeListening && speechEngine == "Native") {
                            handler.removeCallbacksAndMessages(null)
                            handler.postDelayed({
                                if (shouldBeListening && speechEngine == "Native") {
                                    startListeningNative()
                                }
                            }, 400)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val confidence = scores?.firstOrNull() ?: 0.85f
                        _speechConfidence.value = confidence.coerceIn(0f, 1f)
                        if (!matches.isNullOrEmpty()) {
                            _partialResults.value = matches[0]
                            Log.d("SpeechSessionManager", "Results: ${matches[0]} (Confidence: $confidence)")
                        }
                        _isUserSpeaking.value = false
                        _isListening.value = false

                        // Schedule immediate restart to support seamless continuous dictation
                        if (shouldBeListening && speechEngine == "Native") {
                            handler.removeCallbacksAndMessages(null)
                            handler.postDelayed({
                                if (shouldBeListening && speechEngine == "Native") {
                                    startListeningNative()
                                }
                            }, 150)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val scores = partialResults?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val confidence = scores?.firstOrNull() ?: 0.80f
                        _speechConfidence.value = confidence.coerceIn(0f, 1f)
                        if (!matches.isNullOrEmpty()) {
                            _partialResults.value = matches[0]
                            _isUserSpeaking.value = true
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e("SpeechSessionManager", "Speech start error: ${e.message}")
            _isListening.value = false
            
            if (shouldBeListening && speechEngine == "Native") {
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({
                    if (shouldBeListening && speechEngine == "Native") {
                        startListeningNative()
                    }
                }, 1000)
            }
        }
    }

    fun stopListening() {
        shouldBeListening = false
        handler.removeCallbacksAndMessages(null)
        _isListening.value = false
        _isUserSpeaking.value = false
        
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (e: Exception) {
            Log.e("SpeechSessionManager", "Error destroying speech recognizer: ${e.message}")
        }
        
        stopListeningWebSpeech()
    }

    fun cleanup() {
        stopListening()
        handler.post {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    companion object {
        private val htmlContent = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="utf-8">
                <script>
                    var recognition;
                    try {
                        var SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
                        if (SpeechRecognition) {
                            recognition = new SpeechRecognition();
                            recognition.continuous = true;
                            recognition.interimResults = true;
                            recognition.lang = 'en-US';
                            
                            recognition.onstart = function() {
                                AndroidBridge.onListeningStarted();
                            };
                            
                            recognition.onresult = function(event) {
                                var interim_transcript = '';
                                var final_transcript = '';
                                var confidence = 0.0;
                                for (var i = event.resultIndex; i < event.results.length; ++i) {
                                    if (event.results[i].isFinal) {
                                        final_transcript += event.results[i][0].transcript;
                                    } else {
                                        interim_transcript += event.results[i][0].transcript;
                                    }
                                    if (event.results[i][0] && typeof event.results[i][0].confidence === 'number') {
                                        confidence = event.results[i][0].confidence;
                                    }
                                }
                                var result = final_transcript || interim_transcript;
                                AndroidBridge.onSpeechResult(result, confidence);
                            };
                            
                            recognition.onerror = function(event) {
                                AndroidBridge.onSpeechError(event.error);
                            };
                            
                            recognition.onend = function() {
                                AndroidBridge.onListeningStopped();
                            };
                        } else {
                            AndroidBridge.onSpeechError("not_supported");
                        }
                    } catch(e) {
                        AndroidBridge.onSpeechError(e.message);
                    }
                    
                    function start() {
                        if (recognition) {
                            try {
                                recognition.start();
                            } catch(e) {
                                AndroidBridge.onSpeechError("start_error: " + e.message);
                            }
                        } else {
                            AndroidBridge.onSpeechError("not_initialized");
                        }
                    }
                    
                    function stop() {
                        if (recognition) {
                            try {
                                recognition.stop();
                            } catch(e) {}
                        }
                    }
                </script>
            </head>
            <body>
                <h1>Web Speech API Bridge</h1>
            </body>
            </html>
        """.trimIndent()
    }
}
