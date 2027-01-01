package com.deeper.hirz.service

import org.junit.Assert.assertEquals
import org.junit.Test

class UnnamedLooksTest {

    @Test
    fun whatIsRememberedAboutUnnamedWindowsStaysBoundedAndPerApp() {
        val looks = UnnamedLooks(3)
        repeat(2) { assertEquals(false, looks.look("a", setOf(1))) }
        assertEquals(false, looks.look("b", setOf(1)))
        assertEquals(true, looks.look("a", setOf(1)))
        repeat(300) { window -> repeat(3) { looks.look("a", setOf(100 + window)) } }
        assertEquals(UnnamedLooks.MAX_WINDOWS, looks.windowCount("a"))
        repeat(100) { looks.look("app$it", setOf(1)) }
        assertEquals(UnnamedLooks.MAX_APPS, looks.appCount)
    }
}
