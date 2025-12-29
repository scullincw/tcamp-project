package com.scullincw.tcalendar.ics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class IcsParserTest {

    @Test
    fun parse_basic_ics() {
        val text = requireNotNull(javaClass.classLoader?.getResource("ics/basic.ics"))
            .readText()
        val cal = IcsParser().parse(text)
        assertEquals(1, cal.events.size)
        val e = cal.events.first()
        assertEquals("basic-1@tcalendar", e.uid)
        assertEquals("测试会议", e.summary)
        assertEquals("1号会议室", e.location)
        assertNotNull(e.dtStampMillis)
        assertEquals("第一行\n第二行;含分号,含逗号\\含反斜杠", e.description)
    }
}


