package com.mikepenz.adbfriend.subcommands.mcp.tools

import com.malinskiy.adam.AndroidDebugBridgeClient
import com.malinskiy.adam.request.device.Device
import com.mikepenz.adbfriend.subcommands.mcp.utils.restrictedTo

fun buildTools(
    adb: AndroidDebugBridgeClient,
    devices: List<Device>,
    allowedPaths: List<String> = DEFAULT_ALLOWED_PATHS,
    hostAllowedPaths: List<String> = getDefaultHostAllowedPaths(),
    allowedSerials: List<String>? = null,
) = buildList {
    add(createCheckAdbSpeedTool())
    addAll(createInstalledPackageTools(adb))
    add(createConnectedDevicesTool(adb, devices))
    add(createGetInstalledPackagesTool(adb))
    add(createTestConfigurationTool(adb))
    add(createProxyTool(adb))
    addAll(createFileSystemTools(adb, allowedPaths, hostAllowedPaths))
    add(createCaptureScreenshotTool(adb, hostAllowedPaths))
    add(createInstallApkTool(adb, hostAllowedPaths))
}.let { tools ->
    if (allowedSerials.isNullOrEmpty()) tools else tools.map { it.restrictedTo(allowedSerials) }
}
