package com.mikepenz.adbfriend.extensions

import com.malinskiy.adam.AndroidDebugBridgeClient
import com.malinskiy.adam.request.device.Device
import com.malinskiy.adam.request.shell.v2.ShellCommandRequest

/**
 * Quotes a value so the device shell reads it as one literal word. Use it for every value placed into a shell command.
 * Sync requests (push, pull, list) don't go through a shell, so their paths must not be quoted.
 */
fun String.shellQuote() = "'" + replace("'", "'\\''") + "'"

/**
 * Fetches the model from the device
 */
suspend inline fun AndroidDebugBridgeClient.fetchModel(device: Device, crossinline echo: (String) -> Unit): String? {
    val result = execute(
        request = ShellCommandRequest("getprop ro.product.model"), serial = device.serial
    )
    result.errorOutput.trim().takeIf { it.isNotBlank() }?.let {
        echo("  ⚠\uFE0F Failed to fetch `ro.product.model` ($it)")
    }
    return result.output.trim()
}
