package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SmartToolType
import com.example.model.StudyNote
import com.example.ui.DataState
import com.example.ui.components.FormattedMarkdownText

@Composable
fun SmartStudioScreen(
    selectedTool: SmartToolType,
    onSelectTool: (SmartToolType) -> Unit,
    toolOutput: String,
    isGenerating: Boolean,
    toolError: String?,
    notesState: DataState<List<StudyNote>>,
    onRunTool: (tool: SmartToolType, input: String, subject: String, targetLang: String) -> Unit,
    onStopTool: () -> Unit,
    onSaveAsNote: (title: String, subject: String, tool: SmartToolType, content: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var inputText by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("General") }
    var targetLanguage by remember { mutableStateOf("Hindi") }
    val savedNotes = (notesState as? DataState.Success)?.data.orEmpty()

    val subjects = listOf("General", "Mathematics", "Science", "Social Science", "English", "Coding")
    val languages = listOf("Hindi", "English", "Hinglish", "Sanskrit", "French", "Spanish")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Smart Studio & Notes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Generate structured revision notes, summaries, translations, essays, and coding guides.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SmartToolType.entries) { tool ->
                    FilterChip(
                        selected = selectedTool == tool,
                        onClick = { onSelectTool(tool) },
                        label = { Text(tool.label) }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val hint = when (selectedTool) {
                        SmartToolType.NOTES -> "Enter topic (e.g., Cell Division, Trigonometry Identities)"
                        SmartToolType.SUMMARY -> "Paste paragraph, chapter text, or article to summarize"
                        SmartToolType.TRANSLATION -> "Enter sentence or paragraph to translate & explain"
                        SmartToolType.WRITING -> "Describe essay, formal letter, application, or report topic"
                        SmartToolType.CODE -> "Ask a programming concept or paste code to debug/explain"
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text(selectedTool.label) },
                        placeholder = { Text(hint) },
                        minLines = 3,
                        maxLines = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_tool_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { subj ->
                            FilterChip(
                                selected = subject == subj,
                                onClick = { subject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }

                    if (selectedTool == SmartToolType.TRANSLATION) {
                        Text("Target Language", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(languages) { lang ->
                                FilterChip(
                                    selected = targetLanguage == lang,
                                    onClick = { targetLanguage = lang },
                                    label = { Text(lang) }
                                )
                            }
                        }
                    }

                    if (toolError != null) {
                        Text(
                            text = toolError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isGenerating) {
                            OutlinedButton(
                                onClick = onStopTool,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onRunTool(selectedTool, inputText, subject, targetLanguage)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("run_smart_tool_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate ${selectedTool.firestoreValue}")
                            }
                        }
                    }
                }
            }
        }

        if (isGenerating || toolOutput.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isGenerating) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                }
                                Text(
                                    text = "Generated Output",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!isGenerating && toolOutput.isNotBlank()) {
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(toolOutput))
                                        onShowMessage("Copied to clipboard")
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy output")
                                    }
                                    IconButton(onClick = {
                                        val noteTitle = inputText.trim().take(60).ifBlank { selectedTool.label }
                                        onSaveAsNote(noteTitle, subject, selectedTool, toolOutput)
                                    }) {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to Notes")
                                    }
                                }
                            }
                        }
                        if (toolOutput.isNotBlank()) {
                            FormattedMarkdownText(text = toolOutput)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Saved Study Notes (${savedNotes.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (savedNotes.isEmpty()) {
            item {
                Text(
                    text = "Saved notes, summaries, translations, essays, and code guides appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(savedNotes, key = { it.id }) { note ->
                var expanded by remember { mutableStateOf(false) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${note.toolType} • ${note.subject}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(note.content))
                                    onShowMessage("Note copied")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Note")
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Note")
                                }
                            }
                        }
                        if (expanded) {
                            FormattedMarkdownText(text = note.content)
                        } else {
                            Text(
                                text = note.content.take(180) + if (note.content.length > 180) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "Collapse" else "Read Full Note")
                        }
                    }
                }
            }
        }
    }
}
