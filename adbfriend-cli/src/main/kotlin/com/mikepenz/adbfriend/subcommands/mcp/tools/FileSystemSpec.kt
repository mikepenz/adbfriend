package com.mikepenz.adbfriend.subcommands.mcp.tools

import com.mikepenz.adbfriend.subcommands.mcp.exception.ToolException
import java.io.File
import java.nio.file.Files


// Define allowed paths for security
internal val DEFAULT_ALLOWED_PATHS = listOf(
    "/sdcard/Download/"
)

/**
 * Whether the device path is one of the allowed directories or lies inside one.
 * `..` is rejected rather than resolved: only the device knows where it leads once links are followed.
 */
internal fun isPathAllowed(path: String, allowedPaths: List<String>): Boolean {
    if ('\u0000' in path || path.split('/').any { it == ".." }) return false
    return allowedPaths.any { allowedPath ->
        allowedPath.startsWith("/") && "$path/".startsWith(allowedPath.trimEnd('/') + "/")
    }
}

internal fun verifyPathAllowed(path: String, allowedPaths: List<String>) {
    if (!isPathAllowed(path, allowedPaths)) {
        throw ToolException("Access to path '$path' is not allowed for security reasons. Allowed paths: ${allowedPaths.joinToString()}")
    }
}

// Define default allowed paths for the host system
internal fun getDefaultHostAllowedPaths(): List<String> {
    val userHome = System.getProperty("user.home")
    return listOf("$userHome/adbfriend")
}


/**
 * Resolves `..` and symlinks in [path], and checks that the result is one of the allowed directories or lies inside one.
 *
 * @return the resolved file. Use it for the file access, so that what was checked is what gets opened.
 */
internal fun verifyHostPathAllowed(path: String, allowedHostPaths: List<String>): File {
    val resolved = File(path).canonicalFile
    val allowed = allowedHostPaths.any { allowedPath ->
        allowedPath.isNotBlank() && resolved.toPath().startsWith(File(allowedPath).canonicalFile.toPath())
    }
    // Canonicalisation can leave a link unresolved (missing target, or `..` after a missing folder), and file access
    // would still follow it. A fully resolved path has no link in it, so reject any that does.
    val hasLink = generateSequence(resolved) { it.parentFile }.any { Files.isSymbolicLink(it.toPath()) }
    if (!allowed || hasLink) {
        throw ToolException("Access to path '$path' on host system is not allowed for security reasons. Allowed paths: ${allowedHostPaths.joinToString()}")
    }
    return resolved
}
