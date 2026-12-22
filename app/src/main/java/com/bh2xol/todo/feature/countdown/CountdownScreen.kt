package com.bh2xol.todo.feature.countdown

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.DefaultParentPalette
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

@Composable
fun CountdownScreen(
    countdowns: List<CountdownItem>,
    onAddCountdown: (CountdownItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var dateInput by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var repeatYearly by remember { mutableStateOf(false) }
    val today = LocalDate.now()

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
            Text("倒数纪念日", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("新增纪念日")
            }
        }

        if (countdowns.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("暂无纪念日，点击右上角添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 240.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(countdowns, key = { it.id }) { cd ->
                    val rawTarget = LocalDate.ofEpochDay(cd.targetDateEpochDay)
                    val effectiveTarget = if (cd.repeatYearly) {
                        var next = rawTarget.withYear(today.year)
                        if (next.isBefore(today)) next = next.plusYears(1)
                        next
                    } else {
                        rawTarget
                    }
                    val diff = ChronoUnit.DAYS.between(today, effectiveTarget)
                    val statusText = when {
                        diff > 0 -> "还有 $diff 天"
                        diff < 0 -> "已过去 ${-diff} 天"
                        else -> "就是今天"
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(cd.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "目标日：$effectiveTarget" + if (cd.repeatYearly) "（每年循环）" else "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = statusText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(cd.colorHex),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("新建倒数纪念日") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("名称") },
                        placeholder = { Text("例如：发版日 / 生日") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it },
                        label = { Text("目标日期 (YYYY-MM-DD)") },
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("每年重复", fontSize = 13.sp)
                        Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedDate = runCatching { LocalDate.parse(dateInput.trim()) }.getOrNull()
                    if (title.isNotBlank() && parsedDate != null) {
                        onAddCountdown(
                            CountdownItem(
                                id = UUID.randomUUID().toString(),
                                title = title.trim(),
                                targetDateEpochDay = parsedDate.toEpochDay(),
                                repeatYearly = repeatYearly,
                                colorHex = DefaultParentPalette.nextForCount(countdowns.size),
                            )
                        )
                    }
                    showAdd = false
                    title = ""
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("取消") }
            },
        )
    }
}
