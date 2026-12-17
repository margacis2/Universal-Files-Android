package com.universalfiles.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `formatBytes formats common ranges accurately`() {
        assertEquals("Unknown", Formatters.formatBytes(null))
        assertEquals("Unknown", Formatters.formatBytes(-1L))
        assertEquals("0 B", Formatters.formatBytes(0L))
        assertEquals("512 B", Formatters.formatBytes(512L))
        assertEquals("1.0 KB", Formatters.formatBytes(1024L))
        assertEquals("1.0 MB", Formatters.formatBytes(1024L * 1024L))
        assertEquals("2.5 GB", Formatters.formatBytes((2.5 * 1024.0 * 1024.0 * 1024.0).toLong()))
    }

    @Test
    fun `formatTimestamp handles zero or negative gracefully`() {
        assertEquals("Unknown date", Formatters.formatTimestamp(0L))
        assertEquals("Unknown date", Formatters.formatTimestamp(-100L))
    }
}
