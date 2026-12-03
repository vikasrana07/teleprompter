package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.example.viewmodel.TeleprompterViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrompterScreen(
    viewModel: TeleprompterViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val activeScript by viewModel.selectedScript.collectAsState()
    val scrollSpeed by viewModel.scrollSpeed.collectAsState()
    val fontSize by viewModel.fontSize.collectAsState()
    val isMirrored by viewModel.isMirrored.collectAsState()
    val textColorHex by viewModel.textColor.collectAsState()

    val isScrolling by viewModel.isScrolling.collectAsState()
    val isRecordingVideo by viewModel.isRecordingVideo.collectAsState()
    val speechSyncEnabled by viewModel.speechSyncEnabled.collectAsState()
    val speechEngine by viewModel.speechEngine.collectAsState()
    val matchedWordIndex by viewModel.matchedWordIndex.collectAsState()
    val lastVideoUri by viewModel.lastVideoUri.collectAsState()

    // Configurable Camera configuration
    val isFrontCamera by viewModel.cameraManager.isFrontCamera.collectAsState()
    val defaultScrollSpeed by viewModel.defaultScrollSpeed.collectAsState()
    val textOverlayOpacity by viewModel.textOverlayOpacity.collectAsState()
    val prompterBackgroundOpacity by viewModel.prompterBackgroundOpacity.collectAsState()
    val textAlignment by viewModel.textAlignment.collectAsState()
    val lineHeightMultiplier by viewModel.lineHeightMultiplier.collectAsState()
    val isCameraMirrored by viewModel.isCameraMirrored.collectAsState()
    val useOverlayRecording by viewModel.useOverlayRecording.collectAsState()
    val isUserSpeaking by viewModel.isUserSpeaking.collectAsState()
    val speechConfidence by viewModel.speechConfidence.collectAsState()
    val isLowLightMode by viewModel.isLowLightMode.collectAsState()
    val recordingDurationSeconds by viewModel.recordingDurationSeconds.collectAsState()
    var cameraOpacity by remember { mutableStateOf(0.4f) }
    var showAdjustSliders by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var lastDownloadedUri by remember { mutableStateOf<Uri?>(null) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showFocusGuide by remember { mutableStateOf(true) }
    var showEyeLineMarker by remember { mutableStateOf(true) }
    var showContainerProgress by remember { mutableStateOf(true) }
    var showContainerReadingLine by remember { mutableStateOf(true) }
    var eyeLinePositionPercent by remember { mutableStateOf(0.35f) }
    var eyeLineColorIndex by remember { mutableStateOf(0) }
    val eyeLineColors = remember {
        listOf(
            Color(0xFFFF5252), // Coral/Red
            Color(0xFF00E676), // Lime Green
            Color(0xFF29B6F6), // Cyber Blue
            Color(0xFFFFEE58)  // Vivid Yellow
        )
    }
    var isSpeedPanelExpanded by remember { mutableStateOf(false) }
    
    // Post-recording statistics tracking
    var recordingStartTime by remember { mutableStateOf(0L) }
    var recordingStartWordIndex by remember { mutableStateOf(0) }
    var recordingStartMatchedWordIndex by remember { mutableStateOf(-1) }
    var finalSessionTimeSeconds by remember { mutableStateOf(0) }
    var finalWordsRead by remember { mutableStateOf(0) }
    var finalWpm by remember { mutableStateOf(0) }

    val coroutineScope = rememberCoroutineScope()

    val infiniteTransition = rememberInfiniteTransition(label = "speech_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    // Check required camera & record audio permissions
    val permissionState = rememberMultiplePermissionsState(
        permissions = listOf(
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.RECORD_AUDIO
        )
    )

    // Script parsing for timed scroll, flowing paragraph layout, and speech highlighting
    val scriptWords = remember(activeScript) {
        activeScript?.content?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()
    }
    val scriptParagraphs = remember(activeScript) {
        val content = activeScript?.content.orEmpty()
        if (content.isBlank()) {
            emptyList()
        } else {
            val result = mutableListOf<List<Pair<Int, String>>>()
            var globalIdx = 0
            content.split("\n").forEach { line ->
                val lineWords = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (lineWords.isNotEmpty()) {
                    // Chunk very long paragraphs (e.g. > 35 words) so LazyColumn scrolling stays smooth
                    lineWords.chunked(35).forEach { chunk ->
                        val indexedChunk = chunk.map { word ->
                            val pair = globalIdx to word
                            globalIdx++
                            pair
                        }
                        result.add(indexedChunk)
                    }
                }
            }
            result
        }
    }
    val wordToParagraphIndex = remember(scriptParagraphs) {
        buildMap {
            scriptParagraphs.forEachIndexed { pIndex, words ->
                words.forEach { (wordIdx, _) -> put(wordIdx, pIndex) }
            }
        }
    }

    // LazyColumn setup to anchor scrolling
    val listState = rememberLazyListState()

    // Convert HEX color string safely
    val parsedTextColor = remember(textColorHex) {
        try {
            Color(android.graphics.Color.parseColor(textColorHex))
        } catch (e: Exception) {
            Color.White
        }
    }

    // Camera PreviewView initialization
    val previewView = remember { PreviewView(context) }
    val secondaryPreviewView = remember { PreviewView(context) }
    val isDualCameraMode by viewModel.cameraManager.isDualCameraMode.collectAsState()

    // Bind preview when permissions are yielded and lifecycle activates
    LaunchedEffect(permissionState.allPermissionsGranted, isFrontCamera, isDualCameraMode) {
        if (permissionState.allPermissionsGranted) {
            viewModel.cameraManager.bindCameraUseCases(lifecycleOwner, previewView, secondaryPreviewView)
        }
    }

    // Engine A: Normal Time-based scrolling loop (disabled when speech sync is running instead)
    LaunchedEffect(isScrolling, scrollSpeed, speechSyncEnabled) {
        if (isScrolling && !speechSyncEnabled) {
            val stepSize = (scrollSpeed * 0.8f).coerceIn(1f, 150f)
            while (isActive) {
                listState.animateScrollBy(
                    value = stepSize,
                    animationSpec = tween(durationMillis = 80, easing = LinearEasing)
                )
                delay(80)
            }
        }
    }

    // Engine B: Speech alignment auto-scrolling
    LaunchedEffect(matchedWordIndex, speechSyncEnabled) {
        if (speechSyncEnabled && matchedWordIndex != -1) {
            val targetParagraph = wordToParagraphIndex[matchedWordIndex] ?: 0
            listState.animateScrollToItem(index = targetParagraph)
        }
    }

    // Track recording session statistics and show export dialog when recording completes and we have a valid video uri saving event
    LaunchedEffect(isRecordingVideo) {
        if (isRecordingVideo) {
            recordingStartTime = System.currentTimeMillis()
            recordingStartWordIndex = scriptParagraphs.getOrNull(listState.firstVisibleItemIndex)?.firstOrNull()?.first ?: 0
            recordingStartMatchedWordIndex = matchedWordIndex
        } else {
            if (recordingStartTime > 0L) {
                val endTime = System.currentTimeMillis()
                val totalMillis = endTime - recordingStartTime
                val totalSecs = (totalMillis / 1000).toInt().coerceAtLeast(1)
                finalSessionTimeSeconds = totalSecs

                val endWordIndex = scriptParagraphs.getOrNull(listState.firstVisibleItemIndex)?.firstOrNull()?.first ?: 0
                val endMatchedWordIndex = matchedWordIndex

                val wordsScrolled = (endWordIndex - recordingStartWordIndex).coerceAtLeast(0)
                val wordsSpoken = if (speechSyncEnabled && endMatchedWordIndex != -1 && recordingStartMatchedWordIndex != -1) {
                    (endMatchedWordIndex - recordingStartMatchedWordIndex).coerceAtLeast(0)
                } else if (speechSyncEnabled && endMatchedWordIndex != -1) {
                    endMatchedWordIndex.coerceAtLeast(0)
                } else {
                    0
                }

                val calculatedWordsRead = if (speechSyncEnabled) {
                    if (wordsSpoken > 0) wordsSpoken else wordsScrolled
                } else {
                    wordsScrolled
                }
                finalWordsRead = calculatedWordsRead

                val totalMins = totalSecs / 60.0
                finalWpm = if (totalMins > 0.0) {
                    (calculatedWordsRead / totalMins).toInt()
                } else {
                    0
                }

                recordingStartTime = 0L
            }
        }
    }

    LaunchedEffect(isRecordingVideo, lastVideoUri) {
        if (!isRecordingVideo && lastVideoUri != null && lastVideoUri != lastDownloadedUri) {
            lastDownloadedUri = lastVideoUri
            showExportDialog = true
        }
    }

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            viewModel.stopAllPrompterActions()
        }
    }

    DisposableEffect(isRecordingVideo, context) {
        val activity = context as? Activity
        if (isRecordingVideo) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        }
        onDispose {
            if (isRecordingVideo) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    Scaffold(
        topBar = {
            if (!isFullScreen) {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RecordingLedIndicator(isRecording = isRecordingVideo)
                            Text(
                                text = activeScript?.title ?: "Prompter Studio",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            viewModel.stopAllPrompterActions()
                            onNavigateBack()
                        }) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { isFullScreen = true },
                            modifier = Modifier.testTag("fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Enter Full Screen Mode",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { showAdjustSliders = !showAdjustSliders }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Quick Adjust Parameters",
                                tint = if (showAdjustSliders) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = Color.Black
        ) {
            if (!permissionState.allPermissionsGranted) {
                PermissionRequestLayout(permissionState = permissionState)
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    
                    // Layer 1 - Real Camera Feed (Supports Dual-Camera with inset view)
                    if (isDualCameraMode) {
                        // Main/Primary Camera Stream
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = if (isCameraMirrored) -1f else 1f
                                }
                                .alpha(cameraOpacity)
                                .testTag("camera_preview_view")
                        )

                        // Secondary Camera Inset/PIP View (Front & Back)
                        Box(
                            modifier = Modifier
                                .padding(16.dp)
                                .size(width = 120.dp, height = 170.dp)
                                .align(Alignment.TopEnd)
                                .background(Color(0xFF1E1E1E), shape = RoundedCornerShape(12.dp))
                                .border(2.dp, MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("secondary_camera_preview_container")
                        ) {
                            AndroidView(
                                factory = { secondaryPreviewView },
                                modifier = Modifier.fillMaxSize()
                            )
                            
                            // PIP HUD overlay with REC and zoom metrics
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.TopStart),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(Color.Red, CircleShape)
                                    )
                                    Text(
                                        text = "REAR",
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                
                                Text(
                                    text = "1.0x",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    } else {
                        // Standard Single Camera Feed
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = if (isCameraMirrored) -1f else 1f
                                }
                                .alpha(cameraOpacity)
                                .testTag("camera_preview_view")
                        )
                    }

                    // Eye-Contact Centralizing Guide Overlay (Focus Box in upper-middle of screen)
                    if (!isFullScreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 8.dp, end = 8.dp)
                                .border(
                                    width = 2.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(Color.Black.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Helpful minimal dynamic guidance
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "👀 LOOK DIRECTLY HERE FOR HIGH EYE-CONTACT",
                                    fontSize = 10.sp,
                                    letterSpacing = 1.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                )
                                
                                // Visual horizontal pointer line
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.95f)
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (speechSyncEnabled) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .graphicsLayer {
                                                        if (isUserSpeaking) {
                                                            scaleX = pulseScale
                                                            scaleY = pulseScale
                                                        }
                                                    }
                                                    .background(
                                                        color = if (isUserSpeaking) Color.Green else Color.Cyan,
                                                        shape = CircleShape
                                                    )
                                            )
                                            Text(
                                                text = if (isUserSpeaking) "🎙️ Speaking... (Synced)" else "🎙️ Listening... (Speak to Scroll)",
                                                fontSize = 9.sp,
                                                color = if (isUserSpeaking) Color.Green.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.7f),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            
                                            Spacer(modifier = Modifier.width(4.dp))
                                            
                                            val confidencePercent = (speechConfidence * 100).toInt()
                                            val (confColor, confLabel) = when {
                                                speechConfidence >= 0.85f -> Color(0xFF00E676) to "High ($confidencePercent%)"
                                                speechConfidence >= 0.60f -> Color(0xFFFFD600) to "Good ($confidencePercent%)"
                                                speechConfidence > 0.0f -> Color(0xFFFF5252) to "Low ($confidencePercent%)"
                                                else -> Color.Gray.copy(alpha = 0.8f) to "Awaiting"
                                            }
                                            
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .background(confColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    .testTag("speech_confidence_indicator")
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .background(confColor, CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = confLabel,
                                                    fontSize = 8.sp,
                                                    color = confColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "⏳ Speed ${scrollSpeed.toInt()}",
                                                fontSize = 9.sp,
                                                color = Color.White.copy(alpha = 0.6f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Focal Reader Target Zone",
                                        fontSize = 9.sp,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic read progress indicator bar
                    if (scriptWords.isNotEmpty()) {
                        val visibleWordIndex by remember(scriptParagraphs) {
                            derivedStateOf {
                                scriptParagraphs.getOrNull(listState.firstVisibleItemIndex)
                                    ?.firstOrNull()?.first ?: 0
                            }
                        }
                        val currentWordIndex = if (speechSyncEnabled && matchedWordIndex >= 0) {
                            matchedWordIndex
                        } else {
                            visibleWordIndex
                        }
                        
                        val totalWords = scriptWords.size
                        val progressFraction = if (totalWords > 0) {
                            (currentWordIndex.toFloat() / totalWords.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        
                        val remainingWords = (totalWords - currentWordIndex).coerceAtLeast(0)
                        
                        val estimatedWpm = if (speechSyncEnabled) {
                            140f
                        } else {
                            (scrollSpeed * 5.6f).coerceIn(40f, 350f)
                        }
                        
                        val remainingSeconds = if (estimatedWpm > 0 && remainingWords > 0) {
                            (remainingWords.toFloat() / estimatedWpm * 60f).toInt()
                        } else {
                            0
                        }
                        
                        val remainingHoursString = if (remainingSeconds >= 3600) "${remainingSeconds / 3600}h " else ""
                        val remainingMinutes = (remainingSeconds % 3600) / 60
                        val remainingSecs = remainingSeconds % 60
                        val timeString = if (remainingSeconds > 0) {
                            "Est. remaining: $remainingHoursString${remainingMinutes}m ${remainingSecs}s"
                        } else {
                            "Completed"
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(
                                    top = if (isFullScreen) 12.dp else 200.dp,
                                    start = 16.dp,
                                    end = 16.dp
                                )
                                .testTag("reading_progress_bar"),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.Black.copy(alpha = 0.75f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.15f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.HourglassTop,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Position: $currentWordIndex / $totalWords words (${(progressFraction * 100).toInt()}%)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    
                                    Text(
                                        text = timeString,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(6.dp))
                                
                                LinearProgressIndicator(
                                    progress = progressFraction,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color.White.copy(alpha = 0.15f),
                                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Layer 2 - Real Scrolling Teleprompter Component
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = if (isFullScreen) 32.dp else 10.dp,
                                bottom = if (isFullScreen) 32.dp else 120.dp
                            ) // Leave spacing for triggers below
                            .then(
                                if (isFullScreen) {
                                    Modifier.clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        viewModel.toggleScrolling()
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        if (scriptWords.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "This script contains no words to display.",
                                    color = Color.White,
                                    fontSize = 16.sp
                                )
                            }
                        } else {
                            // Render scrollable text
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(if (isLowLightMode) Color.Black else Color.Black.copy(alpha = prompterBackgroundOpacity))
                                    .graphicsLayer {
                                        alpha = if (isRecordingVideo) textOverlayOpacity else 1.0f; if (isMirrored) {
                                            scaleX = -1f // Horizontally reverse for mirroring physical glass
                                        }
                                    }
                                    .padding(horizontal = 24.dp),
                                contentPadding = PaddingValues(top = 40.dp, bottom = 400.dp) // Double bottom spacer to scroll off completely
                            ) {
                                // Render flowing paragraphs with inline word highlighting
                                itemsIndexed(scriptParagraphs) { _, paragraphWords ->
                                    val flowArrangement = when (textAlignment) {
                                        "Left" -> if (isMirrored) Arrangement.End else Arrangement.Start
                                        "Right" -> if (isMirrored) Arrangement.Start else Arrangement.End
                                        else -> Arrangement.Center
                                    }

                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            space = (fontSize * 0.28f).dp,
                                            alignment = when (flowArrangement) {
                                                Arrangement.Start -> Alignment.Start
                                                Arrangement.End -> Alignment.End
                                                else -> Alignment.CenterHorizontally
                                            }
                                        ),
                                        verticalArrangement = Arrangement.spacedBy((fontSize * 0.2f).dp)
                                    ) {
                                        paragraphWords.forEach { (index, word) ->
                                            val isHighlighted = index == matchedWordIndex

                                            val wordColor by animateColorAsState(
                                                targetValue = if (speechSyncEnabled) {
                                                    if (isHighlighted) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        val baseColor = if (isLowLightMode) Color.White else parsedTextColor
                                                        baseColor.copy(alpha = 0.45f)
                                                    }
                                                } else {
                                                    if (isLowLightMode) Color.White else parsedTextColor
                                                },
                                                animationSpec = tween(durationMillis = 150)
                                            )

                                            val wordWeight = if (isHighlighted && speechSyncEnabled) FontWeight.ExtraBold else FontWeight.SemiBold
                                            val wordScale = if (isHighlighted && speechSyncEnabled) 1.15f else 1.0f

                                            Text(
                                                text = word,
                                                color = wordColor,
                                                fontSize = fontSize.sp,
                                                fontFamily = FontFamily.SansSerif,
                                                fontWeight = wordWeight,
                                                lineHeight = (fontSize * lineHeightMultiplier).sp,
                                                modifier = Modifier
                                                    .scaleSelf(wordScale)
                                                    .testTag("prompter_word_$index")
                                            )
                                        }
                                    }
                                }
                            }

                            // Elegant horizontal progress bar overlay right at the top edge of the text container
                            if (showContainerProgress && scriptWords.isNotEmpty()) {
                                val visibleContainerWordIndex by remember(scriptParagraphs) {
                                    derivedStateOf {
                                        scriptParagraphs.getOrNull(listState.firstVisibleItemIndex)
                                            ?.firstOrNull()?.first ?: 0
                                    }
                                }
                                val containerWordIndex = if (speechSyncEnabled && matchedWordIndex >= 0) {
                                    matchedWordIndex
                                } else {
                                    visibleContainerWordIndex
                                }
                                val containerTotalWords = scriptWords.size
                                val containerProgressFraction = if (containerTotalWords > 0) {
                                    (containerWordIndex.toFloat() / containerTotalWords.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val animatedContainerProgress by animateFloatAsState(
                                    targetValue = containerProgressFraction,
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                    label = "ContainerProgress"
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .zIndex(10f)
                                ) {
                                    LinearProgressIndicator(
                                        progress = animatedContainerProgress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .shadow(4.dp, RoundedCornerShape(2.dp))
                                            .testTag("container_progress_bar"),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = Color.White.copy(alpha = 0.15f),
                                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                    )
                                    
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                                    shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "PROGRESS: ${(containerProgressFraction * 100).toInt()}%",
                                                color = Color.Black,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Active Reading Position Tracker Line Overlay
                            if (showContainerReadingLine && scriptWords.isNotEmpty()) {
                                val visibleLineWordIndex by remember(scriptParagraphs) {
                                    derivedStateOf {
                                        scriptParagraphs.getOrNull(listState.firstVisibleItemIndex)
                                            ?.firstOrNull()?.first ?: 0
                                    }
                                }
                                val containerWordIndex = if (speechSyncEnabled && matchedWordIndex >= 0) {
                                    matchedWordIndex
                                } else {
                                    visibleLineWordIndex
                                }
                                val containerTotalWords = scriptWords.size
                                val containerProgressFraction = if (containerTotalWords > 0) {
                                    (containerWordIndex.toFloat() / containerTotalWords.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val animatedLineProgress by animateFloatAsState(
                                    targetValue = containerProgressFraction,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                                    label = "LineProgress"
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                        .align(Alignment.BottomCenter)
                                        .offset(y = if (isFullScreen) (-8).dp else (-10).dp)
                                        .zIndex(8f)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.5f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                        .testTag("reading_position_line_overlay"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Background guide line
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.White.copy(alpha = 0.05f),
                                                        Color.White.copy(alpha = 0.25f),
                                                        Color.White.copy(alpha = 0.05f)
                                                    )
                                                )
                                            )
                                    )

                                    // Active glowing progress line segment
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.5.dp)
                                            .align(Alignment.Center)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animatedLineProgress)
                                                .height(1.5.dp)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        colors = listOf(
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                                            MaterialTheme.colorScheme.primary
                                                        )
                                                    )
                                                )
                                        )
                                    }

                                    // Interactive/responsive sliding bead with glow
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .align(Alignment.Center),
                                        contentAlignment = androidx.compose.ui.BiasAlignment(
                                            horizontalBias = (animatedLineProgress * 2f) - 1f,
                                            verticalBias = 0f
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f * pulseScale),
                                                    shape = CircleShape
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape
                                                )
                                                .shadow(elevation = 4.dp, shape = CircleShape)
                                        )
                                    }

                                    // Left/Right side margins to clear text overlaps slightly
                                    Text(
                                        text = "0%",
                                        color = Color.White.copy(alpha = 0.4f),
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(start = 12.dp)
                                    )

                                    Text(
                                        text = "100%",
                                        color = Color.White.copy(alpha = 0.4f),
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .padding(end = 12.dp)
                                    )
                                }
                            }

                            // Floating HUD for Auto-Scroll Speed, Font Size, & Play/Pause controls (hidden if speech sync is enabled)
                            if (!speechSyncEnabled) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = if (isFullScreen) 40.dp else 16.dp)
                                        .fillMaxWidth(0.92f)
                                        .background(Color.Black.copy(alpha = 0.92f), shape = RoundedCornerShape(24.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(24.dp))
                                        .padding(14.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        // Row 1: On-the-fly tuning controls
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Font Size Control Group
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FormatSize,
                                                    contentDescription = "Font size icon",
                                                    tint = Color.White.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val newSize = (fontSize - 2f).coerceAtLeast(16f)
                                                        viewModel.setFontSize(newSize)
                                                    },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                        .testTag("hud_font_down")
                                                ) {
                                                    Icon(Icons.Default.Remove, "Smaller text", tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                                Text(
                                                    text = "${fontSize.toInt()}sp",
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(36.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val newSize = (fontSize + 2f).coerceAtMost(48f)
                                                        viewModel.setFontSize(newSize)
                                                    },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                        .testTag("hud_font_up")
                                                ) {
                                                    Icon(Icons.Default.Add, "Larger text", tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }

                                            // Speed Control Group
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Speed,
                                                    contentDescription = "Speed icon",
                                                    tint = Color.White.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val newSpeed = (scrollSpeed - 5f).coerceAtLeast(5f)
                                                        viewModel.setScrollSpeed(newSpeed)
                                                    },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                        .testTag("hud_speed_down_button")
                                                ) {
                                                    Icon(Icons.Default.Remove, "Slower scroll", tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                                Text(
                                                    text = "${scrollSpeed.toInt()}",
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(28.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val newSpeed = (scrollSpeed + 5f).coerceAtMost(100f)
                                                        viewModel.setScrollSpeed(newSpeed)
                                                    },
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                        .testTag("hud_speed_up_button")
                                                ) {
                                                    Icon(Icons.Default.Add, "Faster scroll", tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }

                                        Divider(color = Color.White.copy(alpha = 0.1f))

                                        // Row 2: Central Actions & Play/Pause State Title
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Rewind / Reset Button
                                            IconButton(
                                                onClick = {
                                                    viewModel.stopAllPrompterActions()
                                                    coroutineScope.launch {
                                                        listState.animateScrollToItem(0)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                    .testTag("hud_reset_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Replay,
                                                    contentDescription = "Restart scroller",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            // Central Play / Pause Toggle
                                            FilledIconButton(
                                                onClick = { viewModel.toggleScrolling() },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("hud_play_pause_button"),
                                                colors = IconButtonDefaults.filledIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = Color.Black
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = if (isScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isScrolling) "Pause scrolling" else "Play / Resume scrolling",
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }

                                            // Text Status indicator
                                            Text(
                                                text = if (isScrolling) "SCROLLING" else "PAUSED",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isScrolling) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f),
                                                modifier = Modifier.width(64.dp),
                                                textAlign = TextAlign.End
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Subtle focus area overlay to highlight the line currently being read
                        if (showFocusGuide && scriptWords.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .align(Alignment.Center)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                                            )
                                        )
                                    )
                                    .testTag("focus_area_overlay"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Border accent lines (top and bottom)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                        .align(Alignment.TopCenter)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                        .align(Alignment.BottomCenter)
                                )

                                // Subtle "FOCUS AREA" label badge
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(topStart = 0.dp, topEnd = 4.dp, bottomStart = 0.dp, bottomEnd = 4.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset(y = (-6).dp)
                                ) {
                                    Text(
                                        text = "FOCUS AREA",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                // Reading margin indicators on the sides to visually guide the speaker's eyes
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left Chevron bracket guide
                                    Text(
                                        text = "▶  ",
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )

                                    // Right Chevron bracket guide
                                    Text(
                                        text = "  ◀",
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        // Visual horizontal guide line ('eye-line' marker) across the screen
                        if (showEyeLineMarker && scriptWords.isNotEmpty()) {
                            val activeColor = eyeLineColors.getOrElse(eyeLineColorIndex) { Color(0xFFFF5252) }
                            val verticalBias = (eyeLinePositionPercent * 2f) - 1f
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(androidx.compose.ui.BiasAlignment(0f, verticalBias))
                                    .height(24.dp)
                                    .testTag("eye_line_marker_container"),
                                contentAlignment = Alignment.Center
                            ) {
                                // The central eye-line
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.5.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    activeColor.copy(alpha = 0.05f),
                                                    activeColor.copy(alpha = 0.8f),
                                                    activeColor.copy(alpha = 0.05f)
                                                )
                                            )
                                        )
                                        .testTag("eye_line_marker_line")
                                )
                                
                                // Left indicator (small inward-pointing triangle / arrowhead)
                                Icon(
                                    imageVector = Icons.Default.ArrowRight,
                                    contentDescription = "Eye-line guide indicator left",
                                    tint = activeColor,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 2.dp)
                                        .size(16.dp)
                                )

                                // Right indicator (small inward-pointing triangle / arrowhead)
                                Icon(
                                    imageVector = Icons.Default.ArrowLeft,
                                    contentDescription = "Eye-line guide indicator right",
                                    tint = activeColor,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 2.dp)
                                        .size(16.dp)
                                )
                                
                                // Center badge "EYE-LINE GUIDE"
                                Surface(
                                    color = activeColor.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, activeColor.copy(alpha = 0.3f)),
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Text(
                                        text = "EYE-LINE GUIDE",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = activeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Interactive Auto-Scroll Speed control panel (sidebar)
                        if (!speechSyncEnabled) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 16.dp)
                                    .zIndex(10f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Expandable Handle / Mini-Status button
                                    Surface(
                                        color = if (isSpeedPanelExpanded) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .clickable { isSpeedPanelExpanded = !isSpeedPanelExpanded }
                                            .testTag("speed_panel_toggle_button")
                                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(18.dp)),
                                        tonalElevation = 4.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Speed,
                                                contentDescription = "Speed control",
                                                tint = if (isSpeedPanelExpanded) Color.Black else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Speed ${scrollSpeed.toInt()}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSpeedPanelExpanded) Color.Black else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    // Detailed expanded speed panel
                                    AnimatedVisibility(
                                        visible = isSpeedPanelExpanded,
                                        enter = androidx.compose.animation.expandVertically() + fadeIn(),
                                        exit = androidx.compose.animation.shrinkVertically() + fadeOut()
                                    ) {
                                        Card(
                                            modifier = Modifier
                                                .width(135.dp)
                                                .testTag("speed_detailed_panel"),
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color.Black.copy(alpha = 0.92f)
                                            ),
                                            shape = RoundedCornerShape(20.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = "SPEED SCALING",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.8.sp,
                                                    color = Color.White.copy(alpha = 0.5f)
                                                )

                                                // Increment and Decrement combined with direct drag-slider
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    // Slow down button
                                                    IconButton(
                                                        onClick = {
                                                            val newSpeed = (scrollSpeed - 5f).coerceAtLeast(5f)
                                                            viewModel.setScrollSpeed(newSpeed)
                                                        },
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                            .testTag("slider_speed_dec")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Remove,
                                                            contentDescription = "Decrease scroll speed",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }

                                                    Text(
                                                        text = "${scrollSpeed.toInt()}",
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.weight(1f),
                                                        textAlign = TextAlign.Center
                                                    )

                                                    // Speed up button
                                                    IconButton(
                                                        onClick = {
                                                            val newSpeed = (scrollSpeed + 5f).coerceAtMost(100f)
                                                            viewModel.setScrollSpeed(newSpeed)
                                                        },
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                                            .testTag("slider_speed_inc")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = "Increase scroll speed",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }

                                                // Custom Slider Track using simple Touch-and-Drag UI for fine grain speed
                                                BoxWithConstraints(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(110.dp)
                                                        .padding(horizontal = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val maxHeightPx = constraints.maxHeight.toFloat()
                                                    val minVal = 5f
                                                    val maxVal = 100f

                                                    // Vertical track
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .width(14.dp)
                                                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
                                                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(7.dp))
                                                            .pointerInput(Unit) {
                                                                detectTapGestures { offset ->
                                                                    val fraction = (maxHeightPx - offset.y) / maxHeightPx
                                                                    val newSpeed = (minVal + fraction * (maxVal - minVal)).coerceIn(minVal, maxVal)
                                                                    viewModel.setScrollSpeed(newSpeed)
                                                                }
                                                            }
                                                            .pointerInput(Unit) {
                                                                detectDragGestures { change, _ ->
                                                                    val fraction = (maxHeightPx - change.position.y) / maxHeightPx
                                                                    val newSpeed = (minVal + fraction * (maxVal - minVal)).coerceIn(minVal, maxVal)
                                                                    viewModel.setScrollSpeed(newSpeed)
                                                                }
                                                            }
                                                    ) {
                                                        // Speed ratio filling
                                                        val fillFraction = (scrollSpeed - minVal) / (maxVal - minVal)
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .fillMaxHeight(fillFraction.coerceIn(0f, 1f))
                                                                .align(Alignment.BottomCenter)
                                                                .background(
                                                                    Brush.verticalGradient(
                                                                        colors = listOf(
                                                                            MaterialTheme.colorScheme.primary,
                                                                            MaterialTheme.colorScheme.secondary
                                                                        )
                                                                    ),
                                                                    shape = RoundedCornerShape(7.dp)
                                                                )
                                                        )

                                                        // Indicator thumb/dot
                                                        Box(
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .align(Alignment.BottomCenter)
                                                                .offset(y = (-((fillFraction.coerceIn(0f, 1f) * (110 - 16)).dp)))
                                                                .background(Color.White, CircleShape)
                                                                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = "PRESET PACES",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.5.sp,
                                                    color = Color.White.copy(alpha = 0.4f),
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )

                                                // Presets: Slow (15), Normal (30), Fast (55), Extreme (85)
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    val presets = listOf(
                                                        Triple("Slow (15)", 15f, "S"),
                                                        Triple("Steady (30)", 30f, "M"),
                                                        Triple("Fast (55)", 55f, "F"),
                                                        Triple("Spurt (85)", 85f, "X")
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        presets.forEach { preset ->
                                                            val isCurrent = scrollSpeed.toInt() == preset.second.toInt()
                                                            Box(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .background(
                                                                        if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                                                        shape = RoundedCornerShape(6.dp)
                                                                    )
                                                                    .clickable {
                                                                        viewModel.setScrollSpeed(preset.second)
                                                                    }
                                                                    .padding(vertical = 6.dp)
                                                                    .testTag("preset_speed_${preset.third}"),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(
                                                                    text = preset.third,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (isCurrent) Color.Black else Color.White
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live active indicators overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 210.dp, end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        AnimatedVisibility(
                            visible = isRecordingVideo,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = Color.Red,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RecordingLedIndicator(
                                            isRecording = true,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "RECORDING",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                val minutes = recordingDurationSeconds / 60
                                val seconds = recordingDurationSeconds % 60
                                val formattedTime = String.format("%02d:%02d", minutes, seconds)

                                Surface(
                                    color = if (isLowLightMode) Color.Black else Color.Black.copy(alpha = 0.8f),
                                    contentColor = Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .background(Color.Black, shape = RoundedCornerShape(12.dp))
                                        .border(1.dp, Color.Red.copy(alpha = 0.8f), shape = RoundedCornerShape(12.dp))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("recording_duration_timer"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = "Session duration timer",
                                            tint = Color.Red,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = formattedTime,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Adjustable floating customization settings sliders drawer
                    AnimatedVisibility(
                        visible = showAdjustSliders && !isFullScreen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 120.dp, start = 16.dp, end = 16.dp)
                            .background(Color.Black.copy(alpha = 0.9f), shape = RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        PrompterSettingsPanel(
                            speechSyncEnabled = speechSyncEnabled,
                            onToggleSpeechSync = { viewModel.toggleSpeechSync() },
                            fontSize = fontSize,
                            onFontSizeChange = { viewModel.setFontSize(it) },
                            textAlignment = textAlignment,
                            onTextAlignmentChange = { viewModel.setTextAlignment(it) },
                            lineHeightMultiplier = lineHeightMultiplier,
                            onLineHeightChange = { viewModel.setLineHeightMultiplier(it) },
                            speechEngine = speechEngine,
                            onSpeechEngineChange = { viewModel.setSpeechEngine(it) },
                            scrollSpeed = scrollSpeed,
                            onScrollSpeedChange = { viewModel.setScrollSpeed(it) },
                            defaultScrollSpeed = defaultScrollSpeed,
                            onDefaultScrollSpeedChange = { viewModel.setDefaultScrollSpeed(it) },
                            cameraOpacity = cameraOpacity,
                            onCameraOpacityChange = { cameraOpacity = it },
                            textOverlayOpacity = textOverlayOpacity,
                            onTextOverlayOpacityChange = { viewModel.setTextOverlayOpacity(it) },
                            prompterBackgroundOpacity = prompterBackgroundOpacity,
                            onPrompterBackgroundOpacityChange = { viewModel.setPrompterBackgroundOpacity(it) },
                            textColorHex = textColorHex,
                            onTextColorChange = { viewModel.setTextColor(it) },
                            isLowLightMode = isLowLightMode,
                            onLowLightModeChange = { viewModel.setLowLightMode(it) },
                            isMirrored = isMirrored,
                            onToggleMirroring = { viewModel.toggleMirroring() },
                            isCameraMirrored = isCameraMirrored,
                            onToggleCameraMirroring = { viewModel.toggleCameraMirroring() },
                            useOverlayRecording = useOverlayRecording,
                            onToggleOverlayRecording = { viewModel.toggleOverlayRecording() },
                            showFocusGuide = showFocusGuide,
                            onShowFocusGuideChange = { showFocusGuide = it },
                            showContainerProgress = showContainerProgress,
                            onShowContainerProgressChange = { showContainerProgress = it },
                            showContainerReadingLine = showContainerReadingLine,
                            onShowContainerReadingLineChange = { showContainerReadingLine = it },
                            showEyeLineMarker = showEyeLineMarker,
                            onShowEyeLineMarkerChange = { showEyeLineMarker = it },
                            eyeLinePositionPercent = eyeLinePositionPercent,
                            onEyeLinePositionChange = { eyeLinePositionPercent = it },
                            eyeLineColorIndex = eyeLineColorIndex,
                            onEyeLineColorIndexChange = { eyeLineColorIndex = it },
                            eyeLineColors = eyeLineColors,
                            isFrontCamera = isFrontCamera,
                            onToggleCameraFacing = { viewModel.cameraManager.toggleCameraFacing(lifecycleOwner, previewView, secondaryPreviewView) },
                            isDualCameraMode = isDualCameraMode,
                            onToggleDualCameraMode = { viewModel.cameraManager.toggleDualCameraMode(lifecycleOwner, previewView, secondaryPreviewView) }
                        )
                    }

                    // Bottom main studio workflow desk (Play/Pause, Record, Mic, Lens Switcher)
                    if (!isFullScreen) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                            color = Color(0xFF111111)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Camera Facing Lens Swap
                                    IconButton(
                                        onClick = { viewModel.cameraManager.toggleCameraFacing(lifecycleOwner, previewView, secondaryPreviewView) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(Color.White.copy(alpha = 0.1f), shape = CircleShape)
                                            .testTag("swap_lens_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FlipCameraAndroid,
                                            contentDescription = "Switch camera lens direction",
                                            tint = Color.White
                                        )
                                    }

                                    // Speech-Sync Toggle
                                    IconButton(
                                        onClick = { viewModel.toggleSpeechSync() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(
                                                if (speechSyncEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f),
                                                shape = CircleShape
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (speechSyncEnabled) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .testTag("toggle_speech_sync_button")
                                    ) {
                                        Icon(
                                            imageVector = if (speechSyncEnabled) Icons.Default.Hearing else Icons.Default.HearingDisabled,
                                            contentDescription = "Toggle voice scrolling alignment",
                                            tint = if (speechSyncEnabled) MaterialTheme.colorScheme.primary else Color.White
                                        )
                                    }

                                    // Smooth color animations for the button state changes
                                    val buttonContainerColor by animateColorAsState(
                                        targetValue = if (isRecordingVideo) Color.White else Color.Red,
                                        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                                        label = "RecordingButtonContainer"
                                    )
                                    val buttonContentColor by animateColorAsState(
                                        targetValue = if (isRecordingVideo) Color.Red else Color.White,
                                        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                                        label = "RecordingButtonContent"
                                    )
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (isRecordingVideo) 1.25f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        ),
                                        label = "RecordingIconScale"
                                    )
                                    val iconRotation by animateFloatAsState(
                                        targetValue = if (isRecordingVideo) 180f else 0f,
                                        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                                        label = "RecordingIconRotation"
                                    )

                                    // Main Recording Trigger
                                    FloatingActionButton(
                                        onClick = {
                                            if (isRecordingVideo) {
                                                viewModel.stopCameraRecording()
                                            } else {
                                                viewModel.startCameraRecording { savedUri ->
                                                    if (savedUri == null) {
                                                        Toast.makeText(context, "Recording completed. Check local files.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .size(64.dp)
                                            .testTag("record_video_button"),
                                        containerColor = buttonContainerColor,
                                        contentColor = buttonContentColor,
                                        shape = CircleShape
                                    ) {
                                        Crossfade(
                                            targetState = isRecordingVideo,
                                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                                            label = "RecordingIconTransition"
                                        ) { recordingActive ->
                                            Icon(
                                                imageVector = if (recordingActive) Icons.Default.StopCircle else Icons.Default.Videocam,
                                                contentDescription = "Trigger video recording",
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                        rotationZ = iconRotation
                                                    }
                                            )
                                        }
                                    }

                                    // Play / Scroll controller
                                    IconButton(
                                        onClick = { viewModel.toggleScrolling() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(
                                                if (isScrolling) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.1f),
                                                shape = CircleShape
                                            )
                                            .testTag("play_prompter_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Trigger automatic scroll",
                                            tint = if (isScrolling) MaterialTheme.colorScheme.primary else Color.White
                                        )
                                    }

                                    // Back/Reset button
                                    IconButton(
                                        onClick = {
                                            viewModel.stopAllPrompterActions()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(Color.White.copy(alpha = 0.1f), shape = CircleShape)
                                            .testTag("reset_prompter_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Reset scroll positions",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isFullScreen) {
                        IconButton(
                            onClick = { isFullScreen = false },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(24.dp)
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.5f), shape = CircleShape)
                                .testTag("exit_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FullscreenExit,
                                contentDescription = "Exit Full Screen Mode",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    // Export successful dialog
    val exportedUri = lastVideoUri
    if (showExportDialog && exportedUri != null) {
        ExportSessionDialog(
            videoUri = exportedUri,
            sessionTimeSeconds = finalSessionTimeSeconds,
            wordsRead = finalWordsRead,
            wpm = finalWpm,
            onDownloadMp4 = { uri, callback ->
                viewModel.downloadVideo(uri, "mp4", callback)
            },
            onDismiss = {
                showExportDialog = false
                viewModel.clearLastVideoUri()
            }
        )
    }
}
