package com.mikepenz.adbfriend.subcommands.mcp.utils

import com.malinskiy.adam.AndroidDebugBridgeClient
import com.malinskiy.adam.request.Feature
import com.malinskiy.adam.request.shell.v2.ShellCommandRequest
import com.malinskiy.adam.request.sync.v2.ListFileRequest
import com.malinskiy.adam.request.sync.v2.PushFileRequest
import com.mikepenz.adbfriend.extensions.shellQuote
import com.mikepenz.adbfriend.subcommands.mcp.exception.ToolException
import com.mikepenz.adbfriend.utils.withResettableTimeoutOrNull
import java.io.File

private const val PUSH_IDLE_TIMEOUT_MS = 10_000L

/**
 * Pushes [local] to the device, and returns once the device has confirmed the file.
 *
 * The transfer only advances while its progress is read. adam doesn't understand the reply to a failed push
 * and never finishes it, so give up once there is no more progress.
 */
internal suspend fun AndroidDebugBridgeClient.pushFile(serial: String, local: File, remotePath: String) {
    withResettableTimeoutOrNull(PUSH_IDLE_TIMEOUT_MS) {
        val progress = execute(
            PushFileRequest(local, remotePath, listOf(Feature.LS_V2, Feature.STAT_V2, Feature.SENDRECV_V2), mode = "0644"),
            scope = this,
            serial = serial
        )
        @Suppress("unused")
        for (percentage in progress) reset()
    } ?: throw ToolException("The device did not confirm the file transfer to '$remotePath'.")
}


/**
 * Searches for files and directories on an Android device using the `find` command.
 *
 * @param serial The serial number of the Android device to search on
 * @param path The path on the device to start searching from
 * @param recursive Whether to search recursively through subdirectories (default: false)
 * @param pattern Optional glob pattern to filter files by name (default: null)
 * @return List of found files and directories
 * @throws ToolException If the search operation fails
 */
suspend fun AndroidDebugBridgeClient.findFilesOnDevice(
    serial: String,
    path: String,
    pattern: String,
    recursive: Boolean = false,
): List<String> {
    val adb = this
    // Build the find command
    val findCommand = StringBuilder("find ${path.shellQuote()}")
    if (!recursive) {
        findCommand.append(" -maxdepth 1")
    }

    // Add name pattern to the find command if provided
    // For the find command, we need to use -name with the pattern
    // We'll use -iname for case-insensitive matching
    findCommand.append(" \\( -iname ${pattern.shellQuote()} \\)")
    // Still include both files and directories that match the pattern
    findCommand.append(" -a \\( -type f -o -type d \\)")

    // Execute the find command
    val response = adb.execute(
        request = ShellCommandRequest(findCommand.toString()),
        serial = serial
    )

    if (response.errorOutput.isNotBlank()) {
        throw ToolException("Failed to search files: ${response.errorOutput}")
    }

    return response.output.lines()
}


/**
 * Lists files and directories at the specified path on an Android device.
 * Can optionally list files recursively in subdirectories.
 */
internal suspend fun AndroidDebugBridgeClient.listFiles(
    serial: String,
    path: String,
    allowedPaths: List<String>,
    recursive: Boolean = false,
): List<Pair<String, com.malinskiy.adam.request.sync.model.FileEntry>> {
    val allFiles = mutableListOf<Pair<String, com.malinskiy.adam.request.sync.model.FileEntry>>()

    try {
        // Get the list of files at the current path
        val files = execute(
            ListFileRequest(path, listOf(Feature.LS_V2, Feature.STAT_V2)),
            serial = serial
        )

        // Process each file
        files.forEach { file ->
            if (file.name != null) {
                // Add the file to the result list
                allFiles.add(path to file)

                // If recursive and this is a directory, process its contents
                if (recursive && file.isDirectory() && file.name != "." && file.name != "..") {
                    val subPath = if (path.endsWith("/")) "$path${file.name}" else "$path/${file.name}"

                    try {
                        // Recursively list files in the subdirectory
                        allFiles.addAll(listFiles(serial, subPath, allowedPaths, true))
                    } catch (e: Exception) {
                        // Skip this directory if not allowed or if there's an error
                    }
                }
            }
        }
    } catch (e: Exception) {
        // Skip this directory if there's an error
    }

    return allFiles
}