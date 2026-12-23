package com.bh2xol.todo.feature.search

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bh2xol.todo.core.i18n.tr
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import com.bh2xol.todo.core.theme.accessibleAccentColor
import com.bh2xol.todo.core.ui.AppEmptyState
import com.bh2xol.todo.core.ui.AppPageHeader
import com.bh2xol.todo.core.ui.AppSoftBadge
import com.bh2xol.todo.core.ui.AppSpacing
import com.bh2xol.todo.core.ui.LocalIsCompactPhone
import com.bh2xol.todo.core.ui.cardSurfaceColor
import com.bh2xol.todo.feature.rail.PriorityFlagIcon
import org.json.JSONArray
import java.time.LocalDate

private const val SEARCH_PREFS_NAME = "todo_search_prefs"
private const val KEY_RECENT_HISTORY = "recent_search_history"
private const val MAX_HISTORY_SIZE = 8

/**
 * Global search supporting tag filtering (#tag + chip tap), full-content matching,
 * priority filters, and persisted recent search history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    allItems: List<TodoItem>,
    folders: List<TodoFolder>,
    countdowns: List<CountdownItem>,
    onOpenItem: (TodoItem) -> Unit,
    onOpenCountdown: (CountdownItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(SEARCH_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    val history = remember(prefs) {
        mutableStateListOf<String>().apply {
            addAll(loadSearchHistory(prefs))
        }
    }

    fun recordQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return
        history.removeAll { it.equals(trimmed, ignoreCase = true) }
        history.add(0, trimmed)
        while (history.size > MAX_HISTORY_SIZE) {
            history.removeAt(history.lastIndex)
        }
        saveSearchHistory(prefs, history)
    }

    fun clearHistory() {
        history.clear()
        saveSearchHistory(prefs, emptyList())
    }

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
            },
        )
    }

    val matchedCountdowns = remember(query, countdowns) {
        val q = query.trim().lowercase()
        if (q.isBlank()) emptyList() else countdowns.filter { it.title.lowercase().contains(q) }
    }

    val hasActiveFilter = query.isNotBlank() || selectedTag != null || selectedPriority != null
    val isCompactPhone = LocalIsCompactPhone.current
    val pagePad = if (isCompactPhone) AppSpacing.pagePadPhone else AppSpacing.lg
    val cardColor = cardSurfaceColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pagePad),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        if (!isCompactPhone) {
            AppPageHeader(
                title = tr("search.title", "搜索"),
                hideTitleOnCompactPhone = true,
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = tr("action.clear", "清除"))
                    }
                }
            },
            placeholder = { Text(tr("search.placeholder", "搜索标题、笔记，或输入 #标签...")) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cardColor,
                unfocusedContainerColor = cardColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { recordQuery(query) }),
            modifier = Modifier.fillMaxWidth(),
        )

        if (allTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = if (selectedTag == tag) null else tag },
                        label = { Text("#$tag", style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Priority.entries.forEach { p ->
                FilterChip(
                    selected = selectedPriority == p,
                    onClick = { selectedPriority = if (selectedPriority == p) null else p },
                    leadingIcon = { PriorityFlagIcon(priority = p, size = 14.dp) },
                    label = {
                        Text(
                            text = when (p) {
                                Priority.HIGH -> tr("quadrant.q1", "重要且紧急")
                                Priority.MEDIUM -> tr("quadrant.q2", "重要不紧急")
                                Priority.LOW -> tr("quadrant.q3", "紧急不重要")
                                Priority.NONE -> tr("quadrant.q4", "不紧急不重要")
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
        }

        if (query.isBlank() && history.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "最近搜索",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = ::clearHistory,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "清空",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    history.take(MAX_HISTORY_SIZE).forEach { h ->
                        FilterChip(
                            selected = false,
                            onClick = { query = h },
                            label = { Text(h, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        if (matchedItems.isEmpty() && matchedCountdowns.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AppEmptyState(
                    icon = Icons.Default.Search,
                    title = "没有匹配的结果",
                    subtitle = if (hasActiveFilter) "尝试换个关键词或调整标签与优先级筛选" else "输入关键词开始搜索任务与纪念日",
                    action = if (hasActiveFilter) {
                        {
                            TextButton(
                                onClick = {
                                    query = ""
                                    selectedTag = null
                                    selectedPriority = null
                                },
                            ) {
                                Text("重置筛选")
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                contentPadding = PaddingValues(bottom = AppSpacing.lg),
            ) {
                items(matchedItems, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                recordQuery(query)
                                onOpenItem(item)
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = cardSurfaceColor(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val folderLabel = folderNames[item.folderId] ?: "清单"
                                val tagStr = item.tags.joinToString(" ") { "#$it" }
                                Text(
                                    text = listOfNotNull(
                                        folderLabel,
                                        tagStr.ifBlank { null },
                                        item.note.take(40).ifBlank { null },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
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
                    item(key = "section_countdowns") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AppSpacing.sm, bottom = AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Text(
                                text = "匹配纪念日",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AppSoftBadge(text = matchedCountdowns.size.toString())
                        }
                    }
                    items(matchedCountdowns, key = { "cd_${it.id}" }) { cd ->
                        val targetDate = LocalDate.ofEpochDay(cd.targetDateEpochDay)
                        val accent = accessibleAccentColor(cd.colorHex)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    recordQuery(query)
                                    onOpenCountdown(cd)
                                },
                            shape = MaterialTheme.shapes.medium,
                            color = cardSurfaceColor(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Event,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = cd.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = targetDate.toString() + if (cd.repeatYearly) " · 每年循环" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (cd.isPinned) {
                                    AppSoftBadge(
                                        text = "置顶",
                                        containerColor = accent.copy(alpha = 0.12f),
                                        contentColor = accent,
                                    )
                                    Spacer(Modifier.width(AppSpacing.xs))
                                }
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadSearchHistory(prefs: SharedPreferences): List<String> {
    val raw = prefs.getString(KEY_RECENT_HISTORY, null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val entry = arr.optString(i).trim()
                if (entry.isNotBlank()) add(entry)
            }
        }.take(MAX_HISTORY_SIZE)
    }.getOrDefault(emptyList())
}

private fun saveSearchHistory(prefs: SharedPreferences, items: List<String>) {
    val arr = JSONArray()
    items.take(MAX_HISTORY_SIZE).forEach { arr.put(it) }
    prefs.edit().putString(KEY_RECENT_HISTORY, arr.toString()).apply()
}
