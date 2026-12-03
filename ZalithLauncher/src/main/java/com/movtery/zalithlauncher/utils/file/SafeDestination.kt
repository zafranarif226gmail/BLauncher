package com.movtery.zalithlauncher.utils.file

import java.io.File

/** Resolve untrusted manifest/archive names; include existing symlinks in the containment check. */
fun safeDestination(root: File, relative: String): File {
    val normalized = relative.replace('\\', '/')
    require(normalized.isNotBlank() && !normalized.startsWith('/') && !Regex("^[A-Za-z]:").containsMatchIn(normalized)) {
        "Expected a relative file path: $relative"
    }
    require(normalized.split('/').none { it == ".." }) { "Path traversal rejected: $relative" }
    val canonicalRoot = root.canonicalFile.toPath()
    val target = File(root, normalized).canonicalFile
    require(target.toPath() != canonicalRoot && target.toPath().startsWith(canonicalRoot)) {
        "Path escapes installation directory: $relative"
    }
    return target
}
