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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.StudyPlan
import com.example.ui.DataState
import com.example.ui.components.FormattedMarkdownText

@Composable
fun StudyPlannerScreen(
    plannerOutput: String,
    isGenerating: Boolean,
    plannerError: String?,
    plansState: DataState<List<StudyPlan>>,
    onGeneratePlan: (examOrGoal: String, subjects: String, dailyHours: Int, daysCount: Int) -> Unit,
    onSavePlan: (title: String, examOrGoal: String, dailyHours: Int, daysCount: Int, scheduleText: String) -> Unit,
    onAdjustProgress: (StudyPlan, Int) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    var goal by remember { mutableStateOf("") }
    var subjects by remember { mutableStateOf("Mathematics, Science, English") }
    var dailyHours by remember { mutableIntStateOf(3) }
    var daysCount by remember { mutableIntStateOf(7) }

    val savedPlans = (plansState as? DataState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AI Study Planner",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Build realistic schedules with breaks, active recall, and progress milestones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    OutlinedTextField(
                        value = goal,
                        onValueChange = { goal = it },
                        label = { Text("Exam or Learning Goal") },
                        placeholder = { Text("e.g., Mid-Term Exams, Algebra Mastery, Python Basics") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("planner_goal_input")
                    )

                    OutlinedTextField(
                        value = subjects,
                        onValueChange = { subjects = it },
                        label = { Text("Subjects to Cover") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Daily Study Hours", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4, 6).forEach { hrs ->
                            FilterChip(
                                selected = dailyHours == hrs,
                                onClick = { dailyHours = hrs },
                                label = { Text("${hrs}h/day") }
                            )
                        }
                    }

                    Text("Plan Duration", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 7, 14, 30).forEach { days ->
                            FilterChip(
                                selected = daysCount == days,
                                onClick = { daysCount = days },
                                label = { Text("$days Days") }
                            )
                        }
                    }

                    if (plannerError != null) {
                        Text(
                            text = plannerError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = { onGeneratePlan(goal, subjects, dailyHours, daysCount) },
                        enabled = !isGenerating,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_plan_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isGenerating) "Building Schedule..." else "Create Study Schedule")
                    }
                }
            }
        }

        if (isGenerating || plannerOutput.isNotBlank()) {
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
                                    text = "Your Study Schedule",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!isGenerating && plannerOutput.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    onSavePlan(
                                        goal.ifBlank { "Study Schedule" },
                                        goal.ifBlank { subjects },
                                        dailyHours,
                                        daysCount,
                                        plannerOutput
                                    )
                                }) {
                                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save Plan")
                                }
                            }
                        }
                        if (plannerOutput.isNotBlank()) {
                            FormattedMarkdownText(text = plannerOutput)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Saved Study Plans (${savedPlans.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(savedPlans, key = { it.id }) { plan ->
            var expanded by remember { mutableStateOf(false) }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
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
                                text = plan.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${plan.dailyHours}h/day • ${plan.completedTasks}/${plan.totalTasks} days completed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeletePlan(plan.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Study Plan")
                        }
                    }

                    LinearProgressIndicator(
                        progress = {
                            if (plan.totalTasks <= 0) 0f
                            else (plan.completedTasks.toFloat() / plan.totalTasks.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { onAdjustProgress(plan, -1) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease completed days", modifier = Modifier.size(16.dp))
                        }
                        OutlinedButton(onClick = { onAdjustProgress(plan, 1) }) {
                            Icon(Icons.Default.Add, contentDescription = "Mark a day complete", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Complete Day")
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "Hide" else "View")
                        }
                    }

                    if (expanded) {
                        FormattedMarkdownText(text = plan.scheduleText)
                    }
                }
            }
        }
    }
}
