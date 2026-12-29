package com.app.spacesaver.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

/** How many items an operation finished and how many it could not. */
data class OpSummary(val done: Int, val failed: Int) {
    operator fun plus(other: OpSummary) = OpSummary(done + other.done, failed + other.failed)
}

enum class NameResult { Ok, Invalid, Exists, Failed }

/**
 * The file manager's changes to files: copy, move, delete, rename and new folder. Needs no Android services, so it
 * is unit tested with temp folders. The rules that keep it safe:
 * - nothing is ever overwritten: a copy or move into a folder that has the same name becomes "name (1)";
 * - a folder is never copied or moved into itself or one of its own subfolders;
 * - symbolic links are never followed (a link is skipped when copying, and only the link is removed when deleting);
 * - delete never touches anything outside the storage root it is given, nor the root itself.
 */
class BrowserOps(private val io: CoroutineDispatcher = Dispatchers.IO) {

    suspend fun copy(sources: List<File>, destDir: File): OpSummary = withContext(io) {
        sources.fold(OpSummary(0, 0)) { total, source -> total + copyOne(source, destDir) }
    }

    suspend fun move(sources: List<File>, destDir: File): OpSummary = withContext(io) {
        sources.fold(OpSummary(0, 0)) { total, source -> total + moveOne(source, destDir) }
    }

    /** Permanent. [storageRoot] is the storage the browser is on; items outside it, and the root itself, are refused. */
    suspend fun delete(targets: List<File>, storageRoot: File): OpSummary = withContext(io) {
        val base = canonical(storageRoot)
        targets.fold(OpSummary(0, 0)) { total, target ->
            val inside = base != null && isStrictlyInside(target, base)
            total + if (inside && deleteTree(target)) OpSummary(1, 0) else OpSummary(0, 1)
        }
    }

    suspend fun rename(file: File, newName: String): NameResult = withContext(io) {
        val name = newName.trim()
        val parent = file.parentFile
        when {
            !isValidName(name) || parent == null -> NameResult.Invalid
            name == file.name -> NameResult.Ok
            File(parent, name).exists() -> NameResult.Exists
            file.renameTo(File(parent, name)) -> NameResult.Ok
            else -> NameResult.Failed
        }
    }

    suspend fun createFolder(parent: File, name: String): NameResult = withContext(io) {
        val clean = name.trim()
        when {
            !isValidName(clean) -> NameResult.Invalid
            File(parent, clean).exists() -> NameResult.Exists
            File(parent, clean).mkdir() -> NameResult.Ok
            else -> NameResult.Failed
        }
    }

    private suspend fun copyOne(source: File, destDir: File): OpSummary {
        if (!source.exists() || isSymlink(source) || isInsideOrSame(destDir, source)) return OpSummary(0, 1)
        val target = uniqueTarget(destDir, source.name)
        return if (copyTree(source, target)) OpSummary(1, 0) else {
            deleteTree(target) // remove the half-made copy; the target did not exist before
            OpSummary(0, 1)
        }
    }

    private suspend fun moveOne(source: File, destDir: File): OpSummary {
        if (!source.exists() || isSymlink(source) || isInsideOrSame(destDir, source)) return OpSummary(0, 1)
        // Already in that folder: nothing to do.
        if (canonical(source.parentFile) == canonical(destDir)) return OpSummary(1, 0)
        val target = uniqueTarget(destDir, source.name)
        if (source.renameTo(target)) return OpSummary(1, 0)
        // A different storage (SD card): copy, and only remove the original once the copy is complete.
        return if (copyTree(source, target) && deleteTree(source)) OpSummary(1, 0) else {
            if (source.exists()) deleteTree(target)
            OpSummary(0, 1)
        }
    }

    private suspend fun copyTree(source: File, target: File): Boolean {
        currentCoroutineContext().ensureActive()
        if (isSymlink(source)) return true // links are skipped, not followed
        return if (source.isDirectory) {
            if (!target.mkdir()) return false
            val children = source.listFiles() ?: return false
            children.all { copyTree(it, File(target, it.name)) }
        } else {
            runCatching { source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } } }.isSuccess
        }
    }

    private suspend fun deleteTree(file: File): Boolean {
        currentCoroutineContext().ensureActive()
        if (isSymlink(file)) return file.delete() // only the link, never what it points to
        if (file.isDirectory) {
            val children = file.listFiles()
            var ok = true
            children?.forEach { if (!deleteTree(it)) ok = false }
            if (!ok) return false
        }
        return file.delete()
    }

    companion object {
        /** A usable file name: not empty, not "." or "..", no "/" and no NUL, at most 255 bytes. */
        fun isValidName(name: String): Boolean =
            name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\u0000' !in name &&
                name.toByteArray().size <= 255

        /** [name] inside [dir], or "name (1)", "name (2)"... (before the extension for files) when it is taken. */
        fun uniqueTarget(dir: File, name: String): File {
            val first = File(dir, name)
            if (!first.exists()) return first
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0) name.substring(0, dot) else name
            val ext = if (dot > 0) name.substring(dot) else ""
            var n = 1
            while (true) {
                val candidate = File(dir, "$base ($n)$ext")
                if (!candidate.exists()) return candidate
                n++
            }
        }

        private fun canonical(file: File?): String? = file?.let { runCatching { it.canonicalPath }.getOrNull() }

        /** True when [dest] is [folder] itself or lies inside it. */
        private fun isInsideOrSame(dest: File, folder: File): Boolean {
            val d = canonical(dest) ?: return true
            val f = canonical(folder) ?: return true
            return d == f || d.startsWith(f + File.separator)
        }

        private fun isStrictlyInside(file: File, rootCanonical: String): Boolean {
            // A link is judged by where the link itself is, not where it points.
            val path = (if (isSymlink(file)) canonical(file.parentFile)?.let { "$it${File.separator}${file.name}" } else canonical(file))
                ?: return false
            return path.startsWith(rootCanonical + File.separator)
        }

        private fun isSymlink(file: File): Boolean =
            runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)
    }
}
