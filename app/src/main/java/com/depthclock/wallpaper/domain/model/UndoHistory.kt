package com.depthclock.wallpaper.domain.model

/**
 * Immutable bounded undo/redo stack for live editor state changes.
 */
data class UndoHistory<T>(
    val past: List<T> = emptyList(),
    val current: T,
    val future: List<T> = emptyList(),
    val maxDepth: Int = 40
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun push(next: T): UndoHistory<T> {
        if (next == current) return this
        val updatedPast = (past + current).takeLast(maxDepth)
        return copy(past = updatedPast, current = next, future = emptyList())
    }

    /** Replaces current state without adding an undo frame (e.g. continuous slider drag). */
    fun replaceCurrent(next: T): UndoHistory<T> = copy(current = next)

    fun undo(): UndoHistory<T> {
        if (past.isEmpty()) return this
        val previous = past.last()
        return copy(
            past = past.dropLast(1),
            current = previous,
            future = listOf(current) + future
        )
    }

    fun redo(): UndoHistory<T> {
        if (future.isEmpty()) return this
        val next = future.first()
        return copy(
            past = (past + current).takeLast(maxDepth),
            current = next,
            future = future.drop(1)
        )
    }
}
