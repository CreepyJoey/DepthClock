package com.depthclock.wallpaper

import com.depthclock.wallpaper.domain.model.UndoHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoHistoryTest {

    @Test
    fun pushUndoRedoAndBranchClearWorkCorrectly() {
        var h = UndoHistory(current = "v0")
        assertFalse(h.canUndo)
        assertFalse(h.canRedo)

        h = h.push("v1").push("v2")
        assertEquals("v2", h.current)
        assertTrue(h.canUndo)
        assertFalse(h.canRedo)

        h = h.undo()
        assertEquals("v1", h.current)
        assertTrue(h.canRedo)

        h = h.redo()
        assertEquals("v2", h.current)
        assertFalse(h.canRedo)

        // Pushing after undo discards redo branch
        h = h.undo().push("v1_alt")
        assertEquals("v1_alt", h.current)
        assertFalse(h.canRedo)
    }

    @Test
    fun historyRespectsMaxDepth() {
        var h = UndoHistory(current = 0, maxDepth = 3)
        for (i in 1..10) {
            h = h.push(i)
        }
        assertEquals(3, h.past.size)
        assertEquals(listOf(7, 8, 9), h.past)
        assertEquals(10, h.current)
    }
}
