@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lexeler.zaryad.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexeler.zaryad.ui.ZaryadViewModel
import com.lexeler.zaryad.ui.components.DonutSlice
import com.lexeler.zaryad.ui.components.SectionTitle
import com.lexeler.zaryad.ui.components.StudyDonut
import com.lexeler.zaryad.ui.components.ZaryadCard
import com.lexeler.zaryad.ui.theme.Sad
import com.lexeler.zaryad.util.formatDuration
import com.lexeler.zaryad.util.formatStopwatch

@Composable
fun StudyScreen(vm: ZaryadViewModel, modifier: Modifier = Modifier) {
    val timer by vm.timer.collectAsStateWithLifecycle()
    val now by vm.nowMillis.collectAsStateWithLifecycle()
    val subjects by vm.subjects.collectAsStateWithLifecycle()
    val allSubjects by vm.allSubjects.collectAsStateWithLifecycle()
    val totals by vm.todaySubjectTotals.collectAsStateWithLifecycle()
    val totalSec by vm.todayStudySeconds.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            "Учёба",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (timer.running) {
                    val elapsed = ((now - timer.startMillis) / 1000).coerceAtLeast(0)
                    Text(
                        timer.subjectName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(timer.color),
                    )
                    Text(
                        formatStopwatch(elapsed),
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Button(
                        onClick = vm::stopTimer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Sad,
                            contentColor = MaterialTheme.colorScheme.background,
                        ),
                    ) {
                        Text("Стоп", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Text(
                        "Выбери предмет — пойдёт таймер",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        subjects.forEach { s ->
                            SubjectChip(s.name, Color(s.color)) { vm.startTimer(s) }
                        }
                        AddChip { showAdd = true }
                    }
                }
            }
        }

        SectionTitle("Сегодня по предметам")
        ZaryadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val slices = totals.mapNotNull { t ->
                    allSubjects.find { it.id == t.subjectId }?.let { s ->
                        DonutSlice(s.name, t.totalSec.toFloat(), Color(s.color))
                    }
                }
                StudyDonut(slices, Modifier.size(184.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatDuration(totalSec),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "сегодня",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (slices.isEmpty()) {
                    Text(
                        "Сегодня ещё не занимался",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slices.sortedByDescending { it.value }.forEach { sl ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(sl.color))
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    sl.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    formatDuration(sl.value.toLong()),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddSubjectDialog(
            onDismiss = { showAdd = false },
            onAdd = { name -> vm.addSubject(name); showAdd = false },
        )
    }
}

@Composable
private fun SubjectChip(name: String, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(color))
            Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            "+ предмет",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AddSubjectDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onAdd(text) }, enabled = text.isNotBlank()) { Text("Добавить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        title = { Text("Новый предмет") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Название") },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
    Spacer(Modifier.height(0.dp))
}
