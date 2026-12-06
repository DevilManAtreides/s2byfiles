package com.s2by.files.core.model

import android.annotation.SuppressLint
import android.os.Build
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val isHidden: Boolean,
    val canRead: Boolean,
    val canWrite: Boolean,
    val isSymlink: Boolean = false,
    val childCount: Int = -1,
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    val parentPath: String?
        get() = File(path).parent

    companion object {
        fun of(file: File): FileItem {
            fast(file)?.let { return it }
            return FileItem(
                name = file.name,
                path = file.absolutePath,
                isDirectory = file.isDirectory,
                size = if (file.isDirectory) 0L else file.length(),
                lastModified = file.lastModified(),
                isHidden = file.isHidden || file.name.startsWith('.'),
                canRead = file.canRead(),
                canWrite = file.canWrite(),
                isSymlink = com.s2by.files.core.fs.FsUtil.isSymlink(file),
            )
        }

        /**
         * Reads type, size, modified time and the symlink flag with a single filesystem call instead of four.
         * Shared storage is slow per call, so this matters in big folders. Returns null if unavailable.
         */
        @SuppressLint("NewApi")
        private fun fast(file: File): FileItem? {
            if (Build.VERSION.SDK_INT < 26) return null
            return try {
                val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                val link = attrs.isSymbolicLink
                val dir = if (link) file.isDirectory else attrs.isDirectory
                FileItem(
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = dir,
                    size = if (dir) 0L else if (link) file.length() else attrs.size(),
                    lastModified = if (link) file.lastModified() else attrs.lastModifiedTime().toMillis(),
                    isHidden = file.isHidden || file.name.startsWith('.'),
                    canRead = file.canRead(),
                    canWrite = file.canWrite(),
                    isSymlink = link,
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
