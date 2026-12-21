package io.github.daivietpda.cube3store

import io.github.daivietpda.cube3store.data.MagiskVersion
import io.github.daivietpda.cube3store.data.MagiskVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagiskVersionsTest {
    private val app311 = MagiskVersion("31.1", 31100)
    private val core307 = MagiskVersion("30.7", 30700)

    @Test
    fun mismatchWhenAppAndCoreDiffer() {
        assertTrue(MagiskVersions.mismatch(app311, core307))
        assertTrue(MagiskVersions.mismatch(core307, app311))
    }

    @Test
    fun noMismatchWhenEqualOrUnknown() {
        assertFalse(MagiskVersions.mismatch(app311, MagiskVersion("31.1", 31100)))
        assertFalse(MagiskVersions.mismatch(null, core307))
        assertFalse(MagiskVersions.mismatch(app311, null))
        assertFalse(MagiskVersions.mismatch(app311, MagiskVersion("?", 0)))
    }

    @Test
    fun parsesMagiskOutput() {
        assertEquals(30700L, MagiskVersions.parseCode("30700\n"))
        assertNull(MagiskVersions.parseCode("Permission denied"))
        assertNull(MagiskVersions.parseCode(""))
        assertEquals("30.7", MagiskVersions.parseName("30.7:MAGISK:R\n"))
        assertNull(MagiskVersions.parseName(""))
        assertEquals(MagiskVersion("31.1", 31100), MagiskVersions.fromOutput("31.1:MAGISK:R", "31100"))
        assertEquals(MagiskVersion("30.7", 30700), MagiskVersions.fromOutput("", "30700"))
        assertNull(MagiskVersions.fromOutput("31.1:MAGISK:R", ""))
    }

    @Test
    fun namesFromCode() {
        assertEquals("30.7", MagiskVersions.nameFromCode(30700))
        assertEquals("27.0", MagiskVersions.nameFromCode(27000))
        assertEquals("30.7-1", MagiskVersions.nameFromCode(30701))
    }
}
