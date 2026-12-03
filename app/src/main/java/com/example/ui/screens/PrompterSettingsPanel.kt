package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs

@Composable
fun PrompterSettingsPanel(
    speechSyncEnabled: Boolean,
    onToggleSpeechSync: () -> Unit,
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit,
    textAlignment: String,
    onTextAlignmentChange: (String) -> Unit,
    lineHeightMultiplier: Float,
    onLineHeightChange: (Float) -> Unit,
    speechEngine: String,
    onSpeechEngineChange: (String) -> Unit,
    scrollSpeed: Float,
    onScrollSpeedChange: (Float) -> Unit,
    defaultScrollSpeed: Float,
    onDefaultScrollSpeedChange: (Float) -> Unit,
    cameraOpacity: Float,
    onCameraOpacityChange: (Float) -> Unit,
    textOverlayOpacity: Float,
    onTextOverlayOpacityChange: (Float) -> Unit,
    prompterBackgroundOpacity: Float,
    onPrompterBackgroundOpacityChange: (Float) -> Unit,
    textColorHex: String,
    onTextColorChange: (String) -> Unit,
    isLowLightMode: Boolean,
    onLowLightModeChange: (Boolean) -> Unit,
    isMirrored: Boolean,
    onToggleMirroring: () -> Unit,
    isCameraMirrored: Boolean,
    onToggleCameraMirroring: () -> Unit,
    useOverlayRecording: Boolean,
    onToggleOverlayRecording: () -> Unit,
    showFocusGuide: Boolean,
    onShowFocusGuideChange: (Boolean) -> Unit,
    showContainerProgress: Boolean,
    onShowContainerProgressChange: (Boolean) -> Unit,
    showContainerReadingLine: Boolean,
    onShowContainerReadingLineChange: (Boolean) -> Unit,
    showEyeLineMarker: Boolean,
    onShowEyeLineMarkerChange: (Boolean) -> Unit,
    eyeLinePositionPercent: Float,
    onEyeLinePositionChange: (Float) -> Unit,
    eyeLineColorIndex: Int,
    onEyeLineColorIndexChange: (Int) -> Unit,
    eyeLineColors: List<Color>,
    isFrontCamera: Boolean,
    onToggleCameraFacing: () -> Unit,
    isDualCameraMode: Boolean,
    onToggleDualCameraMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 440.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Settings & Calibration",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Voice Speech-Sync Scroll",
                    fontSize = 11.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (speechSyncEnabled) "Synced to your voice speaking speed" else "Constant manual time-based speed",
                    fontSize = 9.sp,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
            Switch(
                checked = speechSyncEnabled,
                onCheckedChange = { onToggleSpeechSync() },
                modifier = Modifier.testTag("switch_speech_sync_scrolling")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Size ${fontSize.toInt()}sp", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
                Slider(
                    value = fontSize,
                    onValueChange = onFontSizeChange,
                    valueRange = 16f..48f,
                    modifier = Modifier.weight(1f).testTag("slider_font_size")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(18f, 24f, 32f, 40f).forEach { size ->
                    val isCurrent = fontSize.toInt() == size.toInt()
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onFontSizeChange(size) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("font_size_preset_${size.toInt()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (size) {
                                18f -> "S"
                                24f -> "M"
                                32f -> "L"
                                40f -> "XL"
                                else -> "${size.toInt()}"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Alignment", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Left", "Center", "Right").forEach { align ->
                    val isCurrent = textAlignment == align
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onTextAlignmentChange(align) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("text_align_${align.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = align,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = String.format(Locale.US, "Line Height %.1fx", lineHeightMultiplier),
                    fontSize = 11.sp,
                    color = Color.White,
                    modifier = Modifier.width(110.dp)
                )
                Slider(
                    value = lineHeightMultiplier,
                    onValueChange = onLineHeightChange,
                    valueRange = 1.0f..2.5f,
                    modifier = Modifier.weight(1f).testTag("slider_line_height")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("Tight", 1.2f, "tight"),
                    Triple("Normal", 1.5f, "normal"),
                    Triple("Loose", 1.8f, "loose"),
                    Triple("Double", 2.2f, "double")
                ).forEach { preset ->
                    val isCurrent = abs(lineHeightMultiplier - preset.second) < 0.05f
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onLineHeightChange(preset.second) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("line_height_preset_${preset.third}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.first,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Speech Engine", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Pair("Native Android", "Native"),
                    Pair("Web Speech API", "WebSpeech")
                ).forEach { engine ->
                    val isCurrent = speechEngine == engine.second
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSpeechEngineChange(engine.second) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("speech_engine_${engine.second.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = engine.first,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        if (!speechSyncEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speed ${scrollSpeed.toInt()}", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
                Slider(
                    value = scrollSpeed,
                    onValueChange = onScrollSpeedChange,
                    valueRange = 5f..100f,
                    modifier = Modifier.weight(1f).testTag("slider_scroll_speed")
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Default Speed ${defaultScrollSpeed.toInt()}", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
            Slider(
                value = defaultScrollSpeed,
                onValueChange = onDefaultScrollSpeedChange,
                valueRange = 5f..100f,
                modifier = Modifier.weight(1f).testTag("slider_default_scroll_speed")
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Behind Feed", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
            Slider(
                value = cameraOpacity,
                onValueChange = onCameraOpacityChange,
                valueRange = 0.05f..0.95f,
                modifier = Modifier.weight(1f).testTag("slider_camera_opacity")
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Overlay Opacity ${(textOverlayOpacity * 100).toInt()}%", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
            Slider(
                value = textOverlayOpacity,
                onValueChange = onTextOverlayOpacityChange,
                valueRange = 0.1f..1.0f,
                modifier = Modifier.weight(1f).testTag("slider_text_overlay_opacity")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bg Opacity ${(prompterBackgroundOpacity * 100).toInt()}%", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
                Slider(
                    value = prompterBackgroundOpacity,
                    onValueChange = onPrompterBackgroundOpacityChange,
                    valueRange = 0.0f..1.0f,
                    modifier = Modifier.weight(1f).testTag("slider_prompter_bg_opacity")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.0f, 0.3f, 0.6f, 0.9f).forEach { opacity ->
                    val isCurrent = abs(prompterBackgroundOpacity - opacity) < 0.05f
                    Box(
                        modifier = Modifier
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onPrompterBackgroundOpacityChange(opacity) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("bg_opacity_preset_${(opacity * 100).toInt()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (opacity) {
                                0.0f -> "Clear"
                                0.3f -> "30%"
                                0.6f -> "60%"
                                0.9f -> "Solid"
                                else -> "${(opacity * 100).toInt()}%"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Color Tint", fontSize = 11.sp, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorDot("#FFFFFF", activeColor = textColorHex, onClick = onTextColorChange)
                ColorDot("#00FF66", activeColor = textColorHex, onClick = onTextColorChange)
                ColorDot("#FFCC00", activeColor = textColorHex, onClick = onTextColorChange)
                ColorDot("#00FFFF", activeColor = textColorHex, onClick = onTextColorChange)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Low-Light Recording Theme", fontSize = 11.sp, color = Color.White)
                Text("Pitch-black OLED backdrop & bright neon contrast", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
            }
            Switch(
                checked = isLowLightMode,
                onCheckedChange = onLowLightModeChange,
                modifier = Modifier.testTag("switch_low_light_mode")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Horizontal Glass Mirroring", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = isMirrored,
                onCheckedChange = { onToggleMirroring() },
                modifier = Modifier.testTag("switch_mirror_text")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mirror Camera Feed", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = isCameraMirrored,
                onCheckedChange = { onToggleCameraMirroring() },
                modifier = Modifier.testTag("switch_mirror_camera")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Record Video with Text Overlay", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = useOverlayRecording,
                onCheckedChange = { onToggleOverlayRecording() },
                modifier = Modifier.testTag("switch_use_overlay_recording")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Focus Area Overlay", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = showFocusGuide,
                onCheckedChange = onShowFocusGuideChange,
                modifier = Modifier.testTag("switch_show_focus_guide")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Reading Progress Bar", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = showContainerProgress,
                onCheckedChange = onShowContainerProgressChange,
                modifier = Modifier.testTag("switch_show_container_progress")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Active Reading Line Tracker", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = showContainerReadingLine,
                onCheckedChange = onShowContainerReadingLineChange,
                modifier = Modifier.testTag("switch_show_container_reading_line")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Eye-Line Guide", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = showEyeLineMarker,
                    onCheckedChange = onShowEyeLineMarkerChange,
                    modifier = Modifier.testTag("switch_show_eyeline_marker")
                )
            }

            if (showEyeLineMarker) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "Guide Level %d%%", (eyeLinePositionPercent * 100).toInt()),
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.width(110.dp)
                    )
                    Slider(
                        value = eyeLinePositionPercent,
                        onValueChange = onEyeLinePositionChange,
                        valueRange = 0.1f..0.9f,
                        modifier = Modifier.weight(1f).testTag("slider_eyeline_position")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Guide Color", fontSize = 11.sp, color = Color.White, modifier = Modifier.width(110.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Coral", "Lime", "Blue", "Yellow").forEachIndexed { idx, label ->
                            val isCurrent = eyeLineColorIndex == idx
                            val dotColor = eyeLineColors.getOrElse(idx) { Color.White }
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onEyeLineColorIndexChange(idx) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("eyeline_color_select_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(dotColor, CircleShape)
                                    )
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) Color.Black else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Use Front-Facing Camera", fontSize = 11.sp, color = Color.White)
            Switch(
                checked = isFrontCamera,
                onCheckedChange = { onToggleCameraFacing() },
                modifier = Modifier.testTag("switch_camera_facing")
            )
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Dual-Camera (Front & Rear)", fontSize = 11.sp, color = Color.White)
                Text("Concurrently show both lens perspectives", fontSize = 9.sp, color = Color.White.copy(alpha = 0.6f))
            }
            Switch(
                checked = isDualCameraMode,
                onCheckedChange = { onToggleDualCameraMode() },
                modifier = Modifier.testTag("switch_dual_camera")
            )
        }
    }
}
