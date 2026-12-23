package com.mikepenz.adbfriend.subcommands.mcp.tools

import com.malinskiy.adam.AndroidDebugBridgeClient
import com.malinskiy.adam.request.Feature
import com.malinskiy.adam.request.pkg.InstallRemotePackageRequest
import com.malinskiy.adam.request.shell.v2.ShellCommandRequest
import com.malinskiy.adam.request.sync.v2.PushFileRequest
import com.mikepenz.adbfriend.extensions.shellQuote
import com.mikepenz.adbfriend.subcommands.mcp.exception.ToolException
import com.mikepenz.adbfriend.subcommands.mcp.utils.*
import io.modelcontextprotocol.kotlin.sdk.server.RegisteredTool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.util.UUID

/**
 * Creates a tool for installing an APK on an Android device.
 * The APK file must be located on the host system within the allowed paths.
 */
fun createInstallApkTool(
    adb: AndroidDebugBridgeClient,
    hostAllowedPaths: List<String>? = null,
): RegisteredTool = createTool(
    name = "install-apk",
    description = """
        Installs an APK on the Android device from a file on the host system.
        The APK file must be located within the allowed host paths.
        Use with caution as this can install potentially harmful applications.
    """.trimIndent(),
    inputSchema = INSTALL_APK_TOOL_INPUT,
    outputSchema = ToolSchema(
        properties = buildJsonObject {
            applyDefaultOutputSchema(
                successDescription = "Whether the APK was installed successfully",
                messageDescription = "An optional status message informing about errors during execution"
            )
            put("apk_path", buildJsonObject {
                put("type", JsonPrimitive("string"))
                put("description", JsonPrimitive("The path to the APK file on the host system"))
            })
        },
        required = listOf("success")
    ),
    annotations = {
        copy(
            readOnlyHint = false,
            openWorldHint = false,
            destructiveHint = true,
        )
    }
) {
    val serial = inputSerial
    val apkPath = inputApkPath

    // Use provided host allowed paths or default if not provided
    val apkFile = verifyHostPathAllowed(apkPath, hostAllowedPaths ?: getDefaultHostAllowedPaths())

    // Check if the APK file exists
    if (!apkFile.exists() || !apkFile.isFile) {
        throw ToolException("APK file not found: $apkPath")
    }
    if (!apkFile.extension.equals("apk", ignoreCase = true)) {
        throw ToolException("Not an APK file: $apkPath")
    }

    // adam puts this path into `pm install` unquoted, so the host file name must not be part of it
    val remotePath = "/data/local/tmp/adbfriend-${UUID.randomUUID()}.apk"

    try {
        // Push the APK file to the device
        val channel = adb.execute(
            request = PushFileRequest(
                local = apkFile,
                remotePath = remotePath,
                supportedFeatures = listOf(Feature.LS_V2, Feature.STAT_V2, Feature.SENDRECV_V2)
            ),
            scope = CoroutineScope(Dispatchers.IO),
            serial = serial
        )

        for (installProgress in channel) {
            // wait until the file is fully pulled
        }

        val installResponse = adb.execute(
            request = InstallRemotePackageRequest(
                remotePath,
                true,
            ),
            serial = serial
        )

        // Check if installation was successful
        val success = installResponse.output.trim().contains("Success")

        buildJsonObject {
            put("success", JsonPrimitive(success))
            put("apk_path", JsonPrimitive(apkPath))
            val message = if (success) "APK installed successfully" else "Failed to install APK: ${installResponse.output.trim()}"
            put("message", JsonPrimitive(message))
        }.asStructuredResponse()
    } catch (e: Exception) {
        "Failed to install APK: ${e.message}".asStructuredResponse()
    } finally {
        val _ = runCatching { adb.execute(request = ShellCommandRequest("rm -f ${remotePath.shellQuote()}"), serial = serial) }
    }
}
