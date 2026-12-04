package com.gymdays.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowClassTest {
    @Test fun phoneWidthsAreCompact() {
        assertEquals(WindowClass.Compact, WindowClass.of(0))
        assertEquals(WindowClass.Compact, WindowClass.of(599))
    }

    @Test fun tabletPortraitIsMedium() {
        assertEquals(WindowClass.Medium, WindowClass.of(600))
        assertEquals(WindowClass.Medium, WindowClass.of(839))
    }

    @Test fun wideWindowsAreExpanded() {
        assertEquals(WindowClass.Expanded, WindowClass.of(840))
        assertEquals(WindowClass.Expanded, WindowClass.of(1280))
    }
}
