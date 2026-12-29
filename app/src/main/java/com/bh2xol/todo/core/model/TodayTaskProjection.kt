package com.bh2xol.todo.core.model

/**
 * Pure projection for the "Today" (`TodoFolder.ID_TODAY`) view:
 * - If a task has subtasks and any descendant is scheduled (`startAtMillis != null`),
 *   Today delegates to the actionable descendant(s) due on or before [todayEndMillis]
 *   (e.g. "模拟电子" -> shows today's subtask "电子器件" with parent label "模拟电子").
 * - If a task has no subtasks (or none of its descendants have dates), Today shows the task itself
 *   when it lives in `ID_TODAY` or `startAtMillis <= todayEndMillis`.
 */
object TodayTaskProjection {

    fun collectTodayItems(
        allItems: List<TodoItem>,
        todayEndMillis: Long,
    ): List<TodoItem> {
        val byParent = allItems
            .filter { it.parentId != null }
            .groupBy { it.parentId!! }

        fun hasScheduledDescendant(itemId: String, visited: MutableSet<String> = HashSet()): Boolean {
            if (!visited.add(itemId)) return false
            val children = byParent[itemId].orEmpty()
            for (c in children) {
                if (c.startAtMillis != null) return true
                if (hasScheduledDescendant(c.id, visited)) return true
            }
            return false
        }

        val result = mutableListOf<TodoItem>()

        fun collectFrom(item: TodoItem, visited: MutableSet<String> = HashSet()) {
            if (!visited.add(item.id)) return
            val children = byParent[item.id].orEmpty()
            val delegateToChildren = children.isNotEmpty() && hasScheduledDescendant(item.id)
            if (delegateToChildren) {
                children.forEach { child -> collectFrom(child, visited) }
            } else {
                val isTodayOrOverdue = item.folderId == TodoFolder.ID_TODAY ||
                    (item.startAtMillis != null && item.startAtMillis <= todayEndMillis)
                if (isTodayOrOverdue) {
                    result.add(item)
                }
            }
        }

        allItems.filter { it.parentId == null }.forEach { root ->
            collectFrom(root)
        }

        return TimeConstraintValidator.sortByPriority(result)
    }

    fun resolveRoot(item: TodoItem, byId: Map<String, TodoItem>): TodoItem {
        var cur = item
        val visited = HashSet<String>()
        while (cur.parentId != null && visited.add(cur.id)) {
            cur = byId[cur.parentId] ?: break
        }
        return cur
    }

    /**
     * Returns full ancestor breadcrumb from root down to direct parent (e.g. "模拟电子 › 电子器件"
     * for a grandchild, "模拟电子" for a direct child, or null for a root task).
     */
    fun ancestorPath(item: TodoItem, byId: Map<String, TodoItem>): String? {
        if (item.parentId == null) return null
        val chain = mutableListOf<String>()
        var curId = item.parentId
        val visited = HashSet<String>().apply { add(item.id) }
        while (curId != null && visited.add(curId)) {
            val parent = byId[curId] ?: break
            chain.add(parent.title)
            curId = parent.parentId
        }
        if (chain.isEmpty()) return null
        return chain.asReversed().joinToString(" › ")
    }
}
