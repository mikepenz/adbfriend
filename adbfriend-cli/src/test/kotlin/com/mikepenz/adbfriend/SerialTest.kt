package com.mikepenz.adbfriend

import com.mikepenz.adbfriend.subcommands.mcp.utils.isSerialAllowed
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SerialTest {
    private val serials = listOf("emulator-5554")

    private fun arguments(serial: String) = buildJsonObject { put("serial", JsonPrimitive(serial)) }

    @Test
    fun allowsTheListedDevicesAndCallsWithoutADevice() {
        assertTrue(isSerialAllowed(arguments("emulator-5554"), serials))
        assertTrue(isSerialAllowed(buildJsonObject { }, serials))
        assertTrue(isSerialAllowed(null, serials))
    }

    @Test
    fun rejectsOtherDevices() {
        listOf("R58M123", "", " emulator-5554", "EMULATOR-5554").forEach {
            assertFalse(isSerialAllowed(arguments(it), serials), it)
        }
    }
}
