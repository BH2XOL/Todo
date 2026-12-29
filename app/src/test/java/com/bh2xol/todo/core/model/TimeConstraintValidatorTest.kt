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

    @Test
    fun `swapping subtask sortOrder reorders outline numbers within same priority bucket`() {
        val root = item(id = "root")
        val s1 = item(id = "s1", parentId = "root", sortOrder = 0)
        val s2 = item(id = "s2", parentId = "root", sortOrder = 1)
        val s3 = item(id = "s3", parentId = "root", sortOrder = 2)

        val initialOutline = TimeConstraintValidator.buildOutline("root", listOf(root, s1, s2, s3))
        assertEquals(
            listOf("s1" to "1", "s2" to "2", "s3" to "3"),
            initialOutline.map { it.item.id to it.numberLabel },
        )

        val swappedS1 = s1.copy(sortOrder = 1)
        val swappedS2 = s2.copy(sortOrder = 0)
        val reorderedOutline = TimeConstraintValidator.buildOutline("root", listOf(root, swappedS1, swappedS2, s3))
        assertEquals(
            listOf("s2" to "1", "s1" to "2", "s3" to "3"),
            reorderedOutline.map { it.item.id to it.numberLabel },
        )
    }

    @Test
    fun `sortByPriority preserves active-pinned-priority precedence over sortOrder`() {
        val activeLowLate = item(id = "low", sortOrder = 0, priority = Priority.LOW)
        val activeHighEarly = item(id = "high", sortOrder = 5, priority = Priority.HIGH)
        val pinnedNone = item(id = "pinned", sortOrder = 10, priority = Priority.NONE).copy(isPinned = true)
        val completedHigh = item(id = "done", sortOrder = 0, priority = Priority.HIGH).toggleComplete(nowMillis = 500L)

        val sorted = TimeConstraintValidator.sortByPriority(
            listOf(activeLowLate, completedHigh, activeHighEarly, pinnedNone),
        )
        assertEquals(listOf("pinned", "high", "low", "done"), sorted.map { it.id })
    }

    @Test
    fun `sortSubtasks allows cross-priority custom order once manually reordered`() {
        val root = item(id = "root")
        // Initial all-zero sortOrder falls back to priority desc
        val pLow0 = item(id = "low", parentId = "root", sortOrder = 0, priority = Priority.LOW)
        val pHigh0 = item(id = "high", parentId = "root", sortOrder = 0, priority = Priority.HIGH)
        val initial = TimeConstraintValidator.buildOutline("root", listOf(root, pLow0, pHigh0))
        assertEquals(listOf("high", "low"), initial.map { it.item.id })

        // After user drags low above high (MANUAL_ORDER_BASE + index), custom order wins across priorities
        val base = TimeConstraintValidator.MANUAL_ORDER_BASE
        val newlyAdded = item(id = "new_high", parentId = "root", sortOrder = 0, priority = Priority.HIGH)
        val reordered = TimeConstraintValidator.buildOutline(
            "root",
            listOf(root, pLow0.copy(sortOrder = base), pHigh0.copy(sortOrder = base + 1), newlyAdded),
        )
        assertEquals(listOf("low", "high", "new_high"), reordered.map { it.item.id })
    }

    @Test
    fun `swapping grandchild sortOrder updates nested outline numbering cleanly`() {
        val root = item(id = "root")
        val child = item(id = "c1", parentId = "root", sortOrder = 0)
        val grandA = item(id = "g1", parentId = "c1", sortOrder = 0)
        val grandB = item(id = "g2", parentId = "c1", sortOrder = 1)

        val before = TimeConstraintValidator.buildOutline("root", listOf(root, child, grandA, grandB))
        assertEquals(
            listOf("c1" to "1", "g1" to "1.1", "g2" to "1.2"),
            before.map { it.item.id to it.numberLabel },
        )

        val after = TimeConstraintValidator.buildOutline(
            "root",
            listOf(root, child, grandA.copy(sortOrder = 1), grandB.copy(sortOrder = 0)),
        )
        assertEquals(
            listOf("c1" to "1", "g2" to "1.1", "g1" to "1.2"),
            after.map { it.item.id to it.numberLabel },
        )
    }

    @Test
    fun `collectDescendants gathers full subtree for cascade delete snapshot restore`() {
        val root = item(id = "root")
        val c1 = item(id = "c1", parentId = "root")
        val c2 = item(id = "c2", parentId = "root")
        val g1 = item(id = "g1", parentId = "c1")
        val other = item(id = "other")

        val descendants = TimeConstraintValidator.collectDescendants("root", listOf(root, c1, c2, g1, other))
        assertEquals(setOf("c1", "c2", "g1"), descendants.map { it.id }.toSet())
    }

    @Test
    fun `TimeCascadePlanner expands child and root ancestors upward when grandchild exceeds range`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val child = item(id = "c1", parentId = "root", start = 2000L, end = 4000L)
        val grand = item(id = "g1", parentId = "c1", start = 2500L, end = 3000L)

        // Move grandchild past both child and root end (to 6000..7000)
        val plan = TimeCascadePlanner.planSave(
            candidate = grand.copy(startAtMillis = 6000L, endAtMillis = 7000L),
            allItems = listOf(root, child, grand),
            nowMillis = 999L,
        )
        val byId = plan.updatedItems.associateBy { it.id }

        assertEquals(2000L, byId.getValue("c1").startAtMillis)
        assertEquals(7000L, byId.getValue("c1").endAtMillis)
        assertEquals(1000L, byId.getValue("root").startAtMillis)
        assertEquals(7000L, byId.getValue("root").endAtMillis)
        assertEquals(listOf("c1", "root"), plan.expandedAncestorTitles)
    }

    @Test
    fun `TimeCascadePlanner shifts all scheduled descendants on pure parent move and clamps on shrink`() {
        val root = item(id = "root", start = 1000L, end = 5000L)
        val child = item(id = "c1", parentId = "root", start = 2000L, end = 4000L)
        val grand = item(id = "g1", parentId = "c1", start = 2500L, end = 3500L)

        // Pure move: shift root by +1000
        val movePlan = TimeCascadePlanner.planSave(
            candidate = root.copy(startAtMillis = 2000L, endAtMillis = 6000L),
            allItems = listOf(root, child, grand),
            nowMillis = 999L,
        )
        val moved = movePlan.updatedItems.associateBy { it.id }
        assertEquals(2, movePlan.shiftedDescendantCount)
        assertEquals(3000L, moved.getValue("c1").startAtMillis)
        assertEquals(5000L, moved.getValue("c1").endAtMillis)
        assertEquals(3500L, moved.getValue("g1").startAtMillis)
        assertEquals(4500L, moved.getValue("g1").endAtMillis)

        // Shrink: shorten root end from 5000 -> 3000 clamps child & grandchild cleanly
        val shrinkPlan = TimeCascadePlanner.planSave(
            candidate = root.copy(startAtMillis = 1000L, endAtMillis = 3000L),
            allItems = listOf(root, child, grand),
            nowMillis = 999L,
        )
        val shrunk = shrinkPlan.updatedItems.associateBy { it.id }
        assertEquals(0, shrinkPlan.shiftedDescendantCount)
        assertEquals(3000L, shrunk.getValue("c1").endAtMillis)
        assertEquals(3000L, shrunk.getValue("g1").endAtMillis)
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
