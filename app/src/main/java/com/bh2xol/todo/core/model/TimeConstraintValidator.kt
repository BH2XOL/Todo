package com.bh2xol.todo.core.model

sealed interface TimeValidationResult {
    data object Valid : TimeValidationResult
    data class InvalidOrder(val startAtMillis: Long, val endAtMillis: Long) : TimeValidationResult
    data class StartsBeforeParent(
        val parentId: String,
        val parentStartAtMillis: Long,
        val childStartAtMillis: Long,
    ) : TimeValidationResult

    data class EndsAfterParent(
        val parentId: String,
        val parentEndAtMillis: Long,
        val childEndAtMillis: Long,
    ) : TimeValidationResult

    data class ParentShrinkConflict(val conflictingChildIds: List<String>) : TimeValidationResult
}

data class OutlineNode(
    val item: TodoItem,
    val numberLabel: String,
    val depth: Int,
)

/**
 * Enforces hierarchical time containment (child time must stay within parent & root time bounds)
 * and computes deterministic outline numbering & priority ordering.
 */
object TimeConstraintValidator {

    /** Validate a child item's [startAtMillis, endAtMillis] against all ancestors up to the root idea. */
    fun validateAgainstAncestors(
        parentId: String?,
        startAtMillis: Long?,
        endAtMillis: Long?,
        itemsById: Map<String, TodoItem>,
    ): TimeValidationResult {
        if (startAtMillis != null && endAtMillis != null && startAtMillis > endAtMillis) {
            return TimeValidationResult.InvalidOrder(startAtMillis, endAtMillis)
        }

        var cursorId = parentId
        val visited = HashSet<String>()
        while (cursorId != null && visited.add(cursorId)) {
            val ancestor = itemsById[cursorId] ?: break
            val effectiveStart = startAtMillis ?: endAtMillis
            if (ancestor.startAtMillis != null && effectiveStart != null && effectiveStart < ancestor.startAtMillis) {
                return TimeValidationResult.StartsBeforeParent(
                    parentId = ancestor.id,
                    parentStartAtMillis = ancestor.startAtMillis,
                    childStartAtMillis = effectiveStart,
                )
            }
            val effectiveEnd = endAtMillis ?: startAtMillis
            if (ancestor.endAtMillis != null && effectiveEnd != null && effectiveEnd > ancestor.endAtMillis) {
                return TimeValidationResult.EndsAfterParent(
                    parentId = ancestor.id,
                    parentEndAtMillis = ancestor.endAtMillis,
                    childEndAtMillis = effectiveEnd,
                )
            }
            cursorId = ancestor.parentId
        }
        return TimeValidationResult.Valid
    }

    /** Check whether shrinking a parent's time bounds would violate any existing descendant's times. */
    fun validateParentTimeChange(
        parentId: String,
        newStartAtMillis: Long?,
        newEndAtMillis: Long?,
        allItems: List<TodoItem>,
    ): TimeValidationResult {
        if (newStartAtMillis != null && newEndAtMillis != null && newStartAtMillis > newEndAtMillis) {
            return TimeValidationResult.InvalidOrder(newStartAtMillis, newEndAtMillis)
        }
        val descendants = collectDescendants(parentId, allItems)
        val conflicts = descendants.filter { child ->
            val childStart = child.startAtMillis ?: child.endAtMillis
            val childEnd = child.endAtMillis ?: child.startAtMillis
            val beforeStart = newStartAtMillis != null && childStart != null && childStart < newStartAtMillis
            val afterEnd = newEndAtMillis != null && childEnd != null && childEnd > newEndAtMillis
            beforeStart || afterEnd
        }.map { it.id }

        return if (conflicts.isEmpty()) {
            TimeValidationResult.Valid
        } else {
            TimeValidationResult.ParentShrinkConflict(conflicts)
        }
    }

    /** Walk up [TodoItem.parentId] safely (with cycle guard) to return the top-level root task ID. */
    fun findRootId(itemId: String, itemsById: Map<String, TodoItem>): String {
        var currentId = itemId
        val visited = HashSet<String>()
        while (visited.add(currentId)) {
            val parentId = itemsById[currentId]?.parentId ?: break
            if (parentId !in itemsById) break
            currentId = parentId
        }
        return currentId
    }

    fun collectDescendants(rootId: String, allItems: List<TodoItem>): List<TodoItem> {
        val byParent = allItems.groupBy { it.parentId }
        val result = mutableListOf<TodoItem>()
        val queue = ArrayDeque<String>()
        queue.add(rootId)
        val visited = HashSet<String>()
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            val children = byParent[current].orEmpty()
            result.addAll(children)
            children.forEach { queue.add(it.id) }
        }
        return result
    }

    /** Sort items with active before done/abandoned, pinned first, then higher priority first. */
    fun sortByPriority(items: List<TodoItem>): List<TodoItem> =
        items.sortedWith(
            compareBy<TodoItem> { it.status.isDoneOrAbandoned }
                .thenByDescending { it.isPinned }
                .thenByDescending { it.priority.rank }
                .thenBy { it.sortOrder }
                .thenBy { it.createdAtMillis }
        )

    /**
     * Sentinel base for explicit manual subtask ordering across priority levels.
     * Legacy/default items use small `sortOrder` values (0, 1, 2, ...) and remain sorted by priority first.
     */
    const val MANUAL_ORDER_BASE = 1_000_000

    /**
     * Sort sibling subtasks. Keeps active before done/abandoned and pinned first.
     * Within each group, if the user has explicitly reordered items (`sortOrder >= MANUAL_ORDER_BASE`),
     * preserve that exact custom order across priorities (with newly added items appended below by priority).
     */
    fun sortSubtasks(items: List<TodoItem>): List<TodoItem> {
        if (items.size <= 1) return items
        return items
            .groupBy { it.status.isDoneOrAbandoned to it.isPinned }
            .entries
            .sortedWith(compareBy<Map.Entry<Pair<Boolean, Boolean>, List<TodoItem>>> { it.key.first }.thenByDescending { it.key.second })
            .flatMap { (_, group) ->
                val hasManualOrder = group.any { it.sortOrder >= MANUAL_ORDER_BASE }
                if (hasManualOrder) {
                    group.sortedWith(
                        compareBy<TodoItem> { it.sortOrder < MANUAL_ORDER_BASE }
                            .thenBy { if (it.sortOrder >= MANUAL_ORDER_BASE) it.sortOrder else 0 }
                            .thenByDescending { it.priority.rank }
                            .thenBy { it.sortOrder }
                            .thenBy { it.createdAtMillis }
                    )
                } else {
                    group.sortedWith(
                        compareByDescending<TodoItem> { it.priority.rank }
                            .thenBy { it.sortOrder }
                            .thenBy { it.createdAtMillis }
                    )
                }
            }
    }

    /** Build flattened hierarchical outline nodes ("1", "1.1", "1.2", "2") under [rootId]. */
    fun buildOutline(rootId: String, allItems: List<TodoItem>): List<OutlineNode> {
        val byParent = allItems.groupBy { it.parentId }
        val out = mutableListOf<OutlineNode>()
        val visited = HashSet<String>()

        fun walk(parentId: String, prefix: String, depth: Int) {
            val children = sortSubtasks(byParent[parentId].orEmpty())
            children.forEachIndexed { idx, child ->
                if (!visited.add(child.id)) return@forEachIndexed
                val label = if (prefix.isEmpty()) "${idx + 1}" else "$prefix.${idx + 1}"
                out.add(OutlineNode(item = child, numberLabel = label, depth = depth))
                walk(child.id, label, depth + 1)
            }
        }

        walk(rootId, prefix = "", depth = 0)
        return out
    }
}

data class TimeCascadePlan(
    val updatedItems: List<TodoItem>,
    val expandedAncestorTitles: List<String>,
    val shiftedDescendantCount: Int,
)

/**
 * Flexible cascade planner for Plan 1 (auto-expand ancestors upward + shift/clamp descendants):
 * - Moving a parent (pure translation: deltaStart == deltaEnd != 0) shifts all scheduled descendants by the same delta.
 * - Shrinking a parent smoothly clamps protruding descendants inside the new [start, end] range.
 * - Moving/extending a child or grandchild beyond its parent/ancestors automatically expands the ancestor chain upward.
 */
object TimeCascadePlanner {

    fun planSave(
        candidate: TodoItem,
        allItems: List<TodoItem>,
        nowMillis: Long = System.currentTimeMillis(),
    ): TimeCascadePlan {
        val byId = allItems.associateBy { it.id }
        val existing = byId[candidate.id]
        val updates = LinkedHashMap<String, TodoItem>()
        updates[candidate.id] = candidate

        var shiftedDescendantCount = 0

        // 1. Downward cascade when editing an existing item that has descendants
        if (existing != null) {
            val descendants = TimeConstraintValidator.collectDescendants(candidate.id, allItems)
            if (descendants.isNotEmpty() && candidate.startAtMillis != null) {
                val candStart = candidate.startAtMillis
                val candEnd = candidate.endAtMillis ?: candidate.startAtMillis
                val oldStart = existing.startAtMillis
                val oldEnd = existing.endAtMillis ?: existing.startAtMillis

                val deltaStart = if (oldStart != null) candStart - oldStart else 0L
                val deltaEnd = if (oldEnd != null) candEnd - oldEnd else 0L
                val isPureMove = oldStart != null && deltaStart != 0L && deltaStart == deltaEnd

                if (isPureMove) {
                    descendants.forEach { desc ->
                        if (desc.startAtMillis != null) {
                            val newDescStart = desc.startAtMillis + deltaStart
                            val newDescEnd = desc.endAtMillis?.let { it + deltaStart }
                            val newReminder = desc.reminderAtMillis?.let { it + deltaStart }
                            updates[desc.id] = desc.copy(
                                startAtMillis = newDescStart,
                                endAtMillis = newDescEnd,
                                reminderAtMillis = newReminder,
                                updatedAtMillis = nowMillis,
                            )
                            shiftedDescendantCount++
                        }
                    }
                } else {
                    descendants.forEach { desc ->
                        if (desc.startAtMillis != null) {
                            val dStart = desc.startAtMillis
                            val dEnd = desc.endAtMillis ?: dStart
                            val clampedStart = dStart.coerceIn(candStart, candEnd)
                            val clampedEnd = dEnd.coerceIn(clampedStart, candEnd)
                            if (clampedStart != dStart || clampedEnd != dEnd) {
                                updates[desc.id] = desc.copy(
                                    startAtMillis = clampedStart,
                                    endAtMillis = if (desc.endAtMillis != null || clampedEnd > clampedStart) clampedEnd else null,
                                    updatedAtMillis = nowMillis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Upward cascade: expand ancestors (child -> parent -> root) to encompass [candidate]
        val expandedAncestorTitles = mutableListOf<String>()
        if (candidate.parentId != null && candidate.startAtMillis != null) {
            val childStart = candidate.startAtMillis
            val childEnd = candidate.endAtMillis ?: candidate.startAtMillis
            var curParentId: String? = candidate.parentId
            val visited = HashSet<String>().apply { add(candidate.id) }
            while (curParentId != null && visited.add(curParentId)) {
                val ancestor = updates[curParentId] ?: byId[curParentId] ?: break
                val ancStart = ancestor.startAtMillis
                val ancEnd = ancestor.endAtMillis ?: ancestor.startAtMillis
                val newAncStart = if (ancStart == null) childStart else minOf(ancStart, childStart)
                val newAncEnd = if (ancEnd == null) childEnd else maxOf(ancEnd, childEnd)
                if (ancStart == null || newAncStart != ancStart || newAncEnd != ancEnd) {
                    updates[ancestor.id] = ancestor.copy(
                        startAtMillis = newAncStart,
                        endAtMillis = newAncEnd,
                        isRangeMode = ancestor.isRangeMode || newAncEnd > newAncStart,
                        updatedAtMillis = nowMillis,
                    )
                    expandedAncestorTitles.add(ancestor.title)
                }
                curParentId = ancestor.parentId
            }
        }

        return TimeCascadePlan(
            updatedItems = updates.values.toList(),
            expandedAncestorTitles = expandedAncestorTitles,
            shiftedDescendantCount = shiftedDescendantCount,
        )
    }
}
