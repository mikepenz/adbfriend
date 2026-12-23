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
    fun leavesAnOptionWithoutValueAndOtherArgumentsAlone() {
        val args = listOf("sync", "--local-path", "/a", "mcp", "server", "--allowed-paths", "--tools")
        assertEquals(args, expandPathLists(args))
    }
}
