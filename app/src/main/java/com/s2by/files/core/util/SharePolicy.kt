package com.s2by.files.core.util

import com.s2by.files.core.fs.FsUtil
import java.io.File

object SharePolicy {
    fun mayShare(file: File, privateDirs: List<File>, cacheDirs: List<File>): Boolean =
        privateDirs.none { FsUtil.isSameOrDescendant(it, file) } || cacheDirs.any { FsUtil.isSameOrDescendant(it, file) }
}
