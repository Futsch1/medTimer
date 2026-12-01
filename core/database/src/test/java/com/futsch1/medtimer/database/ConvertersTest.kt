package com.futsch1.medtimer.database

import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `should preserve boolean list JSON`() {
        val json = "[true,false,true]"

        assertEquals(listOf(true, false, true), converters.fromString(json))
        assertEquals(json, converters.fromList(mutableListOf(true, false, true)))
    }

    @Test
    fun `should preserve double list JSON`() {
        val json = "[1.5,0.25,-3.0]"

        assertEquals(listOf(1.5, 0.25, -3.0), converters.doubleListFromString(json))
        assertEquals(json, converters.fromDoubleList(mutableListOf(1.5, 0.25, -3.0)))
    }

    @Test
    fun `should preserve string list JSON`() {
        val json = "[\"tag\",\"with \\\"quotes\\\"\",\"\"]"

        assertEquals(listOf("tag", "with \"quotes\"", ""), converters.fromStringString(json))
        assertEquals(json, converters.fromStringList(listOf("tag", "with \"quotes\"", "")))
    }
}
