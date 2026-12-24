package com.mikepenz.adbfriend

import com.mikepenz.adbfriend.extensions.shellQuote
import com.mikepenz.adbfriend.subcommands.mcp.exception.ToolException
import com.mikepenz.adbfriend.subcommands.mcp.tools.isPathAllowed
import com.mikepenz.adbfriend.subcommands.mcp.tools.verifyHostPathAllowed
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevicePathTest {
    private val allowed = listOf("/sdcard/Download/")

    @Test
    fun acceptsTheAllowedDirectoryAndItsContent() {
        listOf("/sdcard/Download", "/sdcard/Download/", "/sdcard/Download/a b/c.txt", "/sdcard/Download/..hidden").forEach {
            assertTrue(isPathAllowed(it, allowed), it)
        }
    }

    @Test
    fun rejectsEverythingElse() {
        listOf(
            "/sdcard/Download/../../data/outside.txt",
            "/sdcard/Download/..",
            "/sdcard/Download-other/x",
            "/data/outside.txt",
            "sdcard/Download/x",
            "/sdcard/Download/x\u0000",
        ).forEach { assertFalse(isPathAllowed(it, allowed), it) }
    }

    @Test
    fun matchesWholeSegmentsWithoutTrailingSlash() {
        assertTrue(isPathAllowed("/sdcard/Download/x", listOf("/sdcard/Download")))
        assertFalse(isPathAllowed("/sdcard/DownloadX", listOf("/sdcard/Download")))
    }

    @Test
    fun blankEntriesAllowNothing() {
        assertFalse(isPathAllowed("/data/x", listOf("", " ")))
    }
}

class HostPathTest {
    private val home: File = Files.createTempDirectory("adbfriend-test").toFile().canonicalFile
    private val root = File(home, "adbfriend").apply { mkdirs() }
    private val outside = File(home, "outside").apply { mkdirs() }
    private val allowed = listOf(root.path)

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun assertRejected(path: String) {
        assertFailsWith<ToolException>(path) { verifyHostPathAllowed(path, allowed) }
    }

    private fun link(name: String, target: File) {
        Files.createSymbolicLink(File(root, name).toPath(), target.toPath())
    }

    @Test
    fun acceptsFilesInsideAndReturnsTheResolvedPath() {
        assertEquals(File(root, "new/file"), verifyHostPathAllowed("$root/new/file", allowed))
        assertEquals(File(root, "file"), verifyHostPathAllowed("$root/sub/../file", allowed))
    }

    @Test
    fun rejectsTraversalAndSiblings() {
        assertRejected("$root/../.bashrc")
        assertRejected("$root/missing/../../.bashrc")
        assertRejected("$home/adbfriend-other/x")
        assertRejected("$home/.bashrc")
    }

    @Test
    fun rejectsLinksLeavingTheDirectory() {
        link("dir", outside)
        link("file", File(outside, "existing").apply { writeText("x") })
        link("dangling", File(outside, "missing"))
        assertRejected("$root/dir/x")
        assertRejected("$root/file")
        assertRejected("$root/dangling")
        // canonicalisation collapses `..` after a missing folder and leaves the link behind it unresolved
        assertRejected("$root/missing/../dir/x")
        assertRejected("$root/missing/../dir/existing")
        assertRejected("$root/missing/../file")
    }

    @Test
    fun acceptsAnAllowedDirectoryThatIsItselfALink() {
        val alias = File(home, "alias").toPath()
        Files.createSymbolicLink(alias, root.toPath())
        assertEquals(File(root, "x"), verifyHostPathAllowed("$alias/x", listOf(alias.toString())))
    }

    @Test
    fun blankEntriesAllowNothing() {
        assertFailsWith<ToolException> { verifyHostPathAllowed("x", listOf("")) }
    }
}

class ShellQuoteTest {
    @Test
    fun shellReadsTheValueBackUnchanged() {
        listOf(
            "plain",
            "with space",
            "it's",
            "'; echo injected; '",
            "x\" \\); echo injected; echo \"",
            "\$(echo injected)",
            "`echo injected`",
            "a\\b",
            "line\nbreak",
            "*",
            "",
        ).forEach { value ->
            val process = ProcessBuilder("/bin/sh", "-c", "printf %s ${value.shellQuote()}").start()
            assertEquals(value, process.inputStream.bufferedReader().readText())
        }
    }
}
