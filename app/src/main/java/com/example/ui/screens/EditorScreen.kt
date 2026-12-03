package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.TeleprompterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: TeleprompterViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeScript by viewModel.selectedScript.collectAsState()

    var title by remember(activeScript?.id) { mutableStateOf(activeScript?.title ?: "") }
    var content by remember(activeScript?.id) { mutableStateOf(activeScript?.content ?: "") }
    var showUnsavedChangesDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = remember(title, content, activeScript) {
        title != (activeScript?.title ?: "") || content != (activeScript?.content ?: "")
    }

    val handleBackNavigation = {
        if (hasUnsavedChanges) {
            showUnsavedChangesDialog = true
        } else {
            focusManager.clearFocus()
            onNavigateBack()
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showUnsavedChangesDialog = true
    }

    val focusManager = LocalFocusManager.current

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val (fileName, fileContent) = withContext(Dispatchers.IO) {
                        val name = getFileName(context, uri)
                        val text = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()?.use { it.readText() } ?: ""
                        name to text
                    }

                    content = fileContent
                    if (title.isBlank()) {
                        title = fileName.substringBeforeLast(".")
                    }
                    Toast.makeText(context, "Successfully loaded text file into script body!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Failed to import file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (activeScript == null) "Create tele-script" else "Edit script") },
                navigationIcon = {
                    IconButton(onClick = handleBackNavigation) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        modifier = Modifier.testTag("import_file_into_editor")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Import text file",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            if (content.isNotBlank()) {
                                coroutineScope.launch {
                                    try {
                                        val fileUri = withContext(Dispatchers.IO) {
                                            val tempDir = context.cacheDir
                                            val safeTitle = title.ifBlank { "Untitled" }.replace(Regex("[^a-zA-Z0-9-_]"), "_").take(30)
                                            val fileName = "${safeTitle}_script.txt"
                                            val scriptFile = java.io.File(tempDir, fileName)
                                            scriptFile.writeText(content)
                                            val authority = "${context.packageName}.fileprovider"
                                            androidx.core.content.FileProvider.getUriForFile(context, authority, scriptFile)
                                        }

                                        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_STREAM, fileUri)
                                            putExtra(android.content.Intent.EXTRA_SUBJECT, title)
                                            putExtra(android.content.Intent.EXTRA_TEXT, content)
                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(shareIntent, "Save or Share Script File"))
                                    } catch (e: Exception) {
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        val clip = android.content.ClipData.newPlainText(title, content)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                Toast.makeText(context, "Script content is empty!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("export_file_from_editor")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Export script as file",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            if (content.isBlank()) {
                                Toast.makeText(context, "Please enter script content before saving.", Toast.LENGTH_SHORT).show()
                                return@IconButton
                            }
                            if (activeScript == null) {
                                viewModel.createScript(title, content)
                            } else {
                                viewModel.updateScriptContent(title, content)
                            }
                            focusManager.clearFocus()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("save_script_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save script",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Script Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Script Title", color = MaterialTheme.colorScheme.primary) },
                    placeholder = { Text("Enter a catchy video / script title...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("script_title_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Script lines content entry area
                Text(
                    text = "Script Body",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("Type, paste, or import your lines here... Write [PAUSE] where you'd like to catch your breath!", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp)
                        .testTag("script_content_input"),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                
                Spacer(modifier = Modifier.height(120.dp))
            }
        }
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("You have unsaved edits to this script. Do you want to save before leaving?") },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedChangesDialog = false
                        if (content.isBlank()) {
                            Toast.makeText(context, "Please enter script content before saving.", Toast.LENGTH_SHORT).show()
                        } else {
                            if (activeScript == null) {
                                viewModel.createScript(title, content)
                            } else {
                                viewModel.updateScriptContent(title, content)
                            }
                            focusManager.clearFocus()
                            onNavigateBack()
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showUnsavedChangesDialog = false }) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            showUnsavedChangesDialog = false
                            focusManager.clearFocus()
                            onNavigateBack()
                        }
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }
}
