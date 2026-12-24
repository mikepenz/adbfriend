package com.mikepenz.adbfriend

import com.mikepenz.adbfriend.subcommands.mcp.expandPathLists
import kotlin.test.Test
import kotlin.test.assertEquals

class ArgumentsTest {
    @Test
    fun repeatsThePathOptionForEveryValue() {
        assertEquals(
            listOf("mcp", "server", "--allowed-paths=/a b/", "--allowed-paths=/c/", "--host-allowed-paths=/d", "--tools"),
            expandPathLists(listOf("mcp", "server", "--allowed-paths", "/a b/", "/c/", "--host-allowed-paths", "/d", "--tools")),
        )
    }

    @Test
    fun anOptionWithoutValueAllowsNothing() {
        assertEquals(
            listOf("--allowed-paths=", "--host-allowed-paths=/h", "--tools"),
            expandPathLists(listOf("--allowed-paths", "--host-allowed-paths", "/h", "--tools")),
        )
        assertEquals(listOf("--host-allowed-paths="), expandPathLists(listOf("--host-allowed-paths")))
    }

    @Test
    fun leavesOtherArgumentsAlone() {
        val args = listOf("sync", "--local-path", "/a", "--remote-path", "/b")
        assertEquals(args, expandPathLists(args))
    }
}
