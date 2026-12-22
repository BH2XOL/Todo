package com.bh2xol.todo.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeConstraintValidatorTest {

    @Test
    fun `child and grandchild times within parent bounds are valid`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val child = item(id = "c1", parentId = "root", start = 1500L, end = 4000L)
        val map = listOf(root, child).associateBy { it.id }

        val res = TimeConstraintValidator.validateAgainstAncestors(
            parentId = "c1",
            startAtMillis = 2000L,
            endAtMillis = 3500L,
            itemsById = map,
        )
        assertEquals(TimeValidationResult.Valid, res)
    }

    @Test
    fun `grandchild cannot exceed root bounds even when direct parent is unbounded`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val child = item(id = "c1", parentId = "root", start = null, end = null)
        val map = listOf(root, child).associateBy { it.id }

        val tooEarly = TimeConstraintValidator.validateAgainstAncestors(
            parentId = "c1",
            startAtMillis = 900L,
            endAtMillis = 3000L,
            itemsById = map,
        )
        assertTrue(tooEarly is TimeValidationResult.StartsBeforeParent)

        val tooLate = TimeConstraintValidator.validateAgainstAncestors(
            parentId = "c1",
            startAtMillis = 2000L,
            endAtMillis = 5500L,
            itemsById = map,
        )
        assertTrue(tooLate is TimeValidationResult.EndsAfterParent)
    }

    @Test
    fun `shrinking parent detects conflicting descendants`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val c1 = item(id = "c1", parentId = "root", start = 1200L, end = 4500L)
        val res = TimeConstraintValidator.validateParentTimeChange(
            parentId = "root",
            newStartAtMillis = 1500L,
            newEndAtMillis = 4000L,
            allItems = listOf(root, c1),
        )
        assertTrue(res is TimeValidationResult.ParentShrinkConflict)
        assertEquals(listOf("c1"), (res as TimeValidationResult.ParentShrinkConflict).conflictingChildIds)
    }

    @Test
    fun `outline numbering and priority sorting follow high to none and pinned first`() {
        val root = item(id = "root")
        val low = item(id = "low", parentId = "root", priority = Priority.LOW, sortOrder = 0)
        val high = item(id = "high", parentId = "root", priority = Priority.HIGH, sortOrder = 1)
        val med = item(id = "med", parentId = "root", priority = Priority.MEDIUM, sortOrder = 2)
        val sub1 = item(id = "sub1", parentId = "high", priority = Priority.NONE, sortOrder = 0)
        val sub2 = item(id = "sub2", parentId = "high", priority = Priority.HIGH, sortOrder = 1)

        val outline = TimeConstraintValidator.buildOutline(
            rootId = "root",
            allItems = listOf(root, low, high, med, sub1, sub2),
        )
        assertEquals(
            listOf(
                "high" to "1",
                "sub2" to "1.1",
                "sub1" to "1.2",
                "med" to "2",
                "low" to "3",
            ),
            outline.map { it.item.id to it.numberLabel },
        )
    }

    @Test
    fun `single-point subtask cannot exceed parent end time`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val map = listOf(root).associateBy { it.id }

        val res = TimeConstraintValidator.validateAgainstAncestors(
            parentId = "root",
            startAtMillis = 6000L,
            endAtMillis = null,
            itemsById = map,
        )
        assertTrue(res is TimeValidationResult.EndsAfterParent)
        assertEquals(6000L, (res as TimeValidationResult.EndsAfterParent).childEndAtMillis)
    }

    @Test
    fun `shrinking parent detects single-point child exceeding new end time`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val pointChild = item(id = "p1", parentId = "root", start = 4500L, end = null)

        val res = TimeConstraintValidator.validateParentTimeChange(
            parentId = "root",
            newStartAtMillis = 1000L,
            newEndAtMillis = 4000L,
            allItems = listOf(root, pointChild),
        )
        assertTrue(res is TimeValidationResult.ParentShrinkConflict)
        assertEquals(listOf("p1"), (res as TimeValidationResult.ParentShrinkConflict).conflictingChildIds)
    }

    @Test
    fun `findRootId walks up ancestors and guards against cycles`() {
        val root = item(id = "root")
        val child = item(id = "c1", parentId = "root")
        val grandchild = item(id = "g1", parentId = "c1")
        val map = listOf(root, child, grandchild).associateBy { it.id }

        assertEquals("root", TimeConstraintValidator.findRootId("root", map))
        assertEquals("root", TimeConstraintValidator.findRootId("c1", map))
        assertEquals("root", TimeConstraintValidator.findRootId("g1", map))
        assertEquals("missing", TimeConstraintValidator.findRootId("missing", map))

        val cycleA = item(id = "a", parentId = "b")
        val cycleB = item(id = "b", parentId = "a")
        val cycleMap = listOf(cycleA, cycleB).associateBy { it.id }
        val resolved = TimeConstraintValidator.findRootId("a", cycleMap)
        assertTrue(resolved == "a" || resolved == "b")
    }

    @Test
    fun `abandon marks abandoned and clicking again restarts active`() {
        val active = item(id = "t1")
        val abandoned = active.toggleAbandon(nowMillis = 2000L)
        assertEquals(TaskStatus.ABANDONED, abandoned.status)
        assertTrue(abandoned.status.isDoneOrAbandoned)

        val restarted = abandoned.toggleAbandon(nowMillis = 3000L)
        assertEquals(TaskStatus.ACTIVE, restarted.status)
        assertNull(restarted.completedAtMillis)
    }

    private fun item(
        id: String,
        parentId: String? = null,
        priority: Priority = Priority.NONE,
        start: Long? = null,
        end: Long? = null,
        sortOrder: Int = 0,
    ) = TodoItem(
        id = id,
        folderId = TodoFolder.ID_INBOX,
        parentId = parentId,
        title = id,
        priority = priority,
        startAtMillis = start,
        endAtMillis = end,
        sortOrder = sortOrder,
        createdAtMillis = 100L,
    )
}
