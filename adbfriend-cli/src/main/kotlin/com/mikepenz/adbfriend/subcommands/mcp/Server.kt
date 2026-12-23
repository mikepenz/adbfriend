package com.mikepenz.adbfriend.subcommands.mcp

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.groups.OptionGroup
import com.github.ajalt.clikt.parameters.groups.cooccurring
import com.github.ajalt.clikt.parameters.options.*
import com.github.ajalt.clikt.parameters.types.boolean
import com.github.ajalt.clikt.parameters.types.int
import com.malinskiy.adam.request.device.Device
import com.mikepenz.adbfriend.subcommands.AdbCommand
import com.mikepenz.adbfriend.subcommands.mcp.tools.DEFAULT_ALLOWED_PATHS
import com.mikepenz.adbfriend.subcommands.mcp.tools.buildTools
import com.mikepenz.adbfriend.subcommands.mcp.tools.getDefaultHostAllowedPaths
import com.mikepenz.adbfriend.subcommands.mcp.utils.setupServer

private val PATH_LIST_OPTIONS = setOf("--allowed-paths", "--host-allowed-paths")

/**
 * Turns `--allowed-paths /a /b` into `--allowed-paths=/a --allowed-paths=/b`. clikt takes a value starting with `/`
 * for an option name, and the desktop extension can only pass a list as several values after one option.
 * An option without any value allows nothing, instead of taking the next option as its value.
 */
internal fun expandPathLists(args: List<String>): List<String> = buildList {
    var option: String? = null
    args.forEachIndexed { index, arg ->
        if (arg in PATH_LIST_OPTIONS) {
            option = arg
            if (args.getOrNull(index + 1)?.startsWith("-") != false) add("$arg=")
        } else if (option != null && !arg.startsWith("-")) {
            add("$option=$arg")
        } else {
            option = null
            add(arg)
        }
    }
}

class SseOptions : OptionGroup() {
    val sse by option().boolean().required()
    val port by option().int().default(3001)
}

class Server : AdbCommand() {
    val sseOptions by SseOptions().cooccurring()
    val tools by option().flag()
    val allowedPaths: List<String> by option(help = "List of allowed paths for file system operations on the Android device", envvar = "adbfriend-allowed-paths")
        .multiple(default = DEFAULT_ALLOWED_PATHS)
    val hostAllowedPaths: List<String> by option(
        help = "List of allowed paths for file system operations on the host system",
        envvar = "adbfriend-host-allowed-paths"
    ).multiple(default = getDefaultHostAllowedPaths())

    override val requireAdbServer = false
    override val failOnNoDevice = false
    override val enableLog = false

    override fun help(context: Context) = """
        Starts up a MCP server. The server provides tools for interacting with Android devices via ADB.
        File system operations on the Android device are restricted to the provided paths. (By default only `/sdcard/Download/`)
        File system operations on the host system are restricted to the provided host paths. (By default only `~/adbfriend/`)
        With `adbfriend --serials`, the tools only act on those devices.
    """.trimIndent()

    override suspend fun runWithAdb(devices: List<Device>) {
        // the desktop extension passes the `${HOME}` of its default host path on as is
        val hostPaths = hostAllowedPaths.map { it.replace("\${HOME}", System.getProperty("user.home")) }
        val builtTools = buildTools(adb, devices, allowedPaths, hostPaths, config.serials)

        if (tools) {
            echo()
            echo("Available MCP Tools:")
            echo()
            builtTools.forEach { echo("- ${it.tool.name} :: ${it.tool.description}") }
            return
        }

        setupServer(sseOptions, builtTools, ::echo)
    }
}
