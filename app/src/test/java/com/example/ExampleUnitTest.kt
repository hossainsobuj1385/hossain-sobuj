package com.example

import com.example.core.LinkHelpers
import com.example.ui.components.computeJobDeadlineBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ExampleUnitTest {
    @Test
    fun linkHelpers_validatesHttpsAndDrivePreview() {
        assertTrue(LinkHelpers.isSafeHttpsUrl("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUv/view"))
        assertTrue(LinkHelpers.isSafeHttpsUrl(""))
        assertFalse(LinkHelpers.isSafeHttpsUrl("http://insecure.example.com"))
        assertFalse(LinkHelpers.isSafeHttpsUrl("javascript:alert(1)"))

        assertEquals(
            "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUv/preview",
            LinkHelpers.toDrivePreviewUrl("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUv/view")
        )
        assertTrue(LinkHelpers.isR2DevWarning("https://pub-123.r2.dev/video.mp4"))
        assertFalse(LinkHelpers.isR2DevWarning("https://media.example.com/video.mp4"))
    }

    @Test
    fun jobDeadlineBadge_classifiesExpiredTodayAndUpcoming() {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val today = Calendar.getInstance()
        assertEquals("আজ শেষ দিন", computeJobDeadlineBadge(fmt.format(today.time)).label)

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        assertEquals("মেয়াদ শেষ", computeJobDeadlineBadge(fmt.format(yesterday.time)).label)

        val inThreeDays = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 3) }
        val soonLabel = computeJobDeadlineBadge(fmt.format(inThreeDays.time)).label
        assertTrue("Expected soon label, got $soonLabel", soonLabel.startsWith("শীঘ্রই শেষ"))

        val inThirtyDays = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 30) }
        val activeLabel = computeJobDeadlineBadge(fmt.format(inThirtyDays.time)).label
        assertTrue("Expected active label, got $activeLabel", activeLabel.startsWith("চলমান"))
    }
}
