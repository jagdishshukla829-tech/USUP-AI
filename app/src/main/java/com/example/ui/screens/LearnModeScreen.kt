package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AppDestination

private data class LearningModule(
    val subject: String,
    val mode: String,
    val description: String,
    val icon: ImageVector,
    val prompts: List<String>,
    val isQuizAction: Boolean = false
)

@Composable
fun LearnModeScreen(
    onStartChatWithPreset: (subject: String, mode: String, starterPrompt: String?) -> Unit,
    onNavigateToQuiz: () -> Unit
) {
    val modules = listOf(
        LearningModule(
            subject = "Mathematics",
            mode = "Mathematics Assistant",
            description = "Step-by-step arithmetic, algebra, geometry, mensuration, and statistics with formula explanations.",
            icon = Icons.Default.Calculate,
            prompts = listOf(
                "Explain quadratic formula and solve 2x² + 5x - 3 = 0",
                "Explain Pythagoras Theorem with a real-life example",
                "Find mean, median, mode of: 12, 15, 18, 15, 20"
            )
        ),
        LearningModule(
            subject = "Science",
            mode = "Science Assistant",
            description = "Physics, Chemistry, and Biology concepts, laws, experiments, and clear conceptual diagrams.",
            icon = Icons.Default.Biotech,
            prompts = listOf(
                "Explain Ohm's Law and draw a simple circuit ASCII diagram",
                "How do chemical equations balance? Show 2 examples",
                "Explain human respiration and cellular ATP simply"
            )
        ),
        LearningModule(
            subject = "Social Science",
            mode = "Social Science Assistant",
            description = "History timelines, Geography systems, Civics & governance, and Economics made easy.",
            icon = Icons.Default.HistoryEdu,
            prompts = listOf(
                "Explain the causes of the Industrial Revolution chronologically",
                "How do monsoon winds work in South Asia?",
                "Explain Supply and Demand with an everyday student example"
            )
        ),
        LearningModule(
            subject = "English",
            mode = "English Learning",
            description = "Grammar coaching, vocabulary builder, reading comprehension, essay writing, and English-to-Hindi help.",
            icon = Icons.Default.Abc,
            prompts = listOf(
                "Explain Active vs Passive Voice with 5 practice examples",
                "Teach me 5 strong academic vocabulary words with Hindi meanings",
                "Help me write a formal application to my school principal"
            )
        ),
        LearningModule(
            subject = "Exam Prep",
            mode = "Examination Preparation",
            description = "Chapter-wise MCQs, practice tests, AI answer evaluation, and targeted topic feedback.",
            icon = Icons.Default.Quiz,
            prompts = listOf(
                "Give me 5 rapid-fire exam revision questions on Motion",
                "How do I avoid silly mistakes in math board exams?"
            ),
            isQuizAction = true
        ),
        LearningModule(
            subject = "Coding",
            mode = "AI Coding Assistant",
            description = "Learn Python, Kotlin, Java, HTML/CSS, loops, recursion, and debugging step by step.",
            icon = Icons.Default.Code,
            prompts = listOf(
                "Explain recursion in Python using factorial step by step",
                "Difference between Array and Linked List simply"
            )
        ),
        LearningModule(
            subject = "General Knowledge",
            mode = "General Knowledge",
            description = "World geography, science breakthroughs, logical reasoning, and everyday curiosity.",
            icon = Icons.Default.Public,
            prompts = listOf(
                "How does GPS calculate our exact location on Earth?",
                "Give me 3 logical reasoning puzzles to sharpen my mind"
            )
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Student Learning Mode",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pick a dedicated subject tutor or tap any starter topic to begin an interactive lesson.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(modules) { module ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (module.isQuizAction) onNavigateToQuiz()
                                else onStartChatWithPreset(module.subject, module.mode, null)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = module.icon,
                                contentDescription = module.mode,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = module.mode,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = module.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open ${module.mode}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    module.prompts.forEach { prompt ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onStartChatWithPreset(module.subject, module.mode, prompt)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
