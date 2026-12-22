package com.bh2xol.todo.feature.habit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import com.bh2xol.todo.core.model.DefaultParentPalette
import com.bh2xol.todo.core.model.HabitItem
import com.bh2xol.todo.core.model.HabitLog
import java.time.LocalDate
import java.util.UUID

@Composable
fun HabitScreen(
    habits: List<HabitItem>,
    logs: List<HabitLog>,
    onAddHabit: (HabitItem) -> Unit,
    onToggleDay: (habitId: String, epochDay: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAdd by remember { mutableStateOf(false) }
    var newHabitName by remember { mutableStateOf("") }
    val today = LocalDate.now()
    val recentDays = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("习惯打卡", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("新增习惯")
            }
        }

        if (habits.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("还没有习惯，点右上角「新增习惯」开始打卡", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(habits, key = { it.id }) { habit ->
                    val doneDays = logs.filter { it.habitId == habit.id }.map { it.dateEpochDay }.toSet()
                    val streak = computeStreak(today.toEpochDay(), doneDays)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(habit.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("连续 $streak 天 · 累计 ${doneDays.size} 次", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                recentDays.forEach { d ->
                                    val epochDay = d.toEpochDay()
                                    val checked = epochDay in doneDays
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${d.monthValue}/${d.dayOfMonth}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (checked) Color(habit.colorHex) else MaterialTheme.colorScheme.surfaceContainer)
                                                .clickable { onToggleDay(habit.id, epochDay) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (checked) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false; newHabitName = "" },
            title = { Text("新建习惯") },
            text = {
                OutlinedTextField(
                    value = newHabitName,
                    onValueChange = { newHabitName = it },
                    placeholder = { Text("例如：早睡 / 阅读 30 分钟") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newHabitName.isNotBlank()) {
                        onAddHabit(
                            HabitItem(
                                id = UUID.randomUUID().toString(),
                                name = newHabitName.trim(),
                                colorHex = DefaultParentPalette.nextForCount(habits.size),
                            )
                        )
                    }
                    showAdd = false
                    newHabitName = ""
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false; newHabitName = "" }) { Text("取消") }
            },
        )
    }
}

private fun computeStreak(todayEpochDay: Long, doneDays: Set<Long>): Int {
    var cursor = if (todayEpochDay in doneDays) todayEpochDay else todayEpochDay - 1
    var streak = 0
    while (cursor in doneDays) {
        streak++
        cursor--
    }
    return streak
}
