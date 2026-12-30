package com.kobrix.code.engine.core

import java.io.File

/**
 * Ported from AgentMT core (`EditHistory.kt`):
 * Turn-level file checkpoint stack supporting `/undo` and `/redo` across multiple files.
 */
class FileSnapshot(
    val absolutePath: String,
    val relativePath: String,
    val existed: Boolean,
    val bytes: ByteArray?
) {
    fun restore() {
        val f = File(absolutePath)
        if (existed && bytes != null) {
            f.parentFile?.mkdirs()
            f.writeBytes(bytes)
        } else if (f.exists()) {
            f.delete()
        }
    }

    companion object {
        fun captureCurrent(absolutePath: String, relativePath: String): FileSnapshot {
            val f = File(absolutePath)
            return FileSnapshot(
                absolutePath = absolutePath,
                relativePath = relativePath,
                existed = f.exists() && f.isFile,
                bytes = if (f.exists() && f.isFile) f.readBytes() else null
            )
        }
    }
}

data class TurnCheckpoint(
    val turnId: String,
    val label: String,
    val createdAtMs: Long,
    val files: List<FileSnapshot>
)

class EditHistoryManager {
    private val undoStack = ArrayDeque<TurnCheckpoint>()
    private val redoStack = ArrayDeque<TurnCheckpoint>()

    fun recordTurnCheckpoint(turnId: String, label: String, snapshots: List<FileSnapshot>) {
        if (snapshots.isEmpty()) return
        undoStack.addLast(
            TurnCheckpoint(
                turnId = turnId,
                label = label,
                createdAtMs = System.currentTimeMillis(),
                files = snapshots
            )
        )
        redoStack.clear()
        while (undoStack.size > 40) undoStack.removeFirst()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undoLastTurn(): TurnCheckpoint? {
        val cp = undoStack.removeLastOrNull() ?: return null
        val forwardSnapshots = cp.files.map { snap ->
            FileSnapshot.captureCurrent(snap.absolutePath, snap.relativePath)
        }
        cp.files.forEach { it.restore() }
        redoStack.addLast(cp.copy(files = forwardSnapshots))
        return cp
    }

    fun redoLastTurn(): TurnCheckpoint? {
        val cp = redoStack.removeLastOrNull() ?: return null
        val backwardSnapshots = cp.files.map { snap ->
            FileSnapshot.captureCurrent(snap.absolutePath, snap.relativePath)
        }
        cp.files.forEach { it.restore() }
        undoStack.addLast(cp.copy(files = backwardSnapshots))
        return cp
    }
}
