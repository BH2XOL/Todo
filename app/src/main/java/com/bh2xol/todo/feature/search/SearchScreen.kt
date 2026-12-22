package com.bh2xol.todo.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.feature.rail.PriorityFlagIcon

/**
 * Global search supporting tag filtering (#tag + chip tap), full-content matching,
 * priority filters, and recent search history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    countdowns: List<CountdownItem>,
    onOpenItem: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    val history = remember { mutableStateListOf<String>() }

    val allTags = remember(allItems) {
        allItems.flatMap { it.tags }.distinct().sorted()
    }
    val folderNames = remember(folders) { folders.associate { it.id to it.name } }

    val matchedItems = remember(query, selectedTag, selectedPriority, allItems) {
        val raw = query.trim()
        val inlineTags = Regex("#([^\\s#]+)").findAll(raw).map { it.groupValues[1] }.toList()
        val textQuery = raw.replace(Regex("#[^\\s#]+"), "").trim().lowercase()

        TimeConstraintValidator.sortByPriority(
            allItems.filter { item ->
                val matchesTagChip = selectedTag == null || item.tags.any { it.equals(selectedTag, ignoreCase = true) }
                val matchesInlineTags = inlineTags.all { t -> item.tags.any { it.contains(t, ignoreCase = true) } }
                val matchesPriority = selectedPriority == null || item.priority == selectedPriority
                val matchesContent = textQuery.isBlank() ||
                    item.title.lowercase().contains(textQuery) ||
                    item.note.lowercase().contains(textQuery) ||
                    item.tags.any { it.lowercase().contains(textQuery) }
                matchesTagChip && matchesInlineTags && matchesPriority && matchesContent
            }
        )
    }

    val matchedCountdowns = remember(query, countdowns) {
        val q = query.trim().lowercase()
        if (q.isBlank()) emptyList() else countdowns.filter { it.title.lowercase().contains(q) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("搜索", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "清空")
                    }
                }
            },
            placeholder = { Text("搜标题、大纲内容、笔记，或输入 #标签...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (allTags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = if (selectedTag == tag) null else tag },
                        label = { Text("#$tag", fontSize = 12.sp) },
                    )
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Priority.entries.forEach { p ->
                FilterChip(
                    selected = selectedPriority == p,
                    onClick = { selectedPriority = if (selectedPriority == p) null else p },
                    leadingIcon = { PriorityFlagIcon(priority = p, size = 14.dp) },
                    label = {
                        Text(
                            when (p) {
                                Priority.HIGH -> "高"
                                Priority.MEDIUM -> "中"
                                Priority.LOW -> "低"
                                Priority.NONE -> "无"
                            },
                            fontSize = 12.sp,
                        )
                    },
                )
            }
        }

        if (query.isBlank() && history.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                history.take(6).forEach { h ->
                    FilterChip(selected = false, onClick = { query = h }, label = { Text(h, fontSize = 11.sp) })
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(matchedItems, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val trimmed = query.trim()
                            if (trimmed.isNotBlank() && trimmed !in history) {
                                history.add(0, trimmed)
                            }
                            onOpenItem(item)
                        },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            val folderLabel = folderNames[item.folderId] ?: "清单"
                            val tagStr = item.tags.joinToString(" ") { "#$it" }
                            Text(
                                text = listOfNotNull(folderLabel, tagStr.ifBlank { null }, item.note.take(40).ifBlank { null }).joinToString(" · "),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        PriorityFlagIcon(priority = item.priority, size = 18.dp)
                    }
                }
            }

            if (matchedCountdowns.isNotEmpty()) {
                item {
                    Text("匹配纪念日", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(matchedCountdowns, key = { it.id }) { cd ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(10.dp),
                    ) {
                        Text(cd.title, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
