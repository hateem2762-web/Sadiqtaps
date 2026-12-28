package io.github.himanshujain112.skytaps.skydive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewPauseTest {
    @Test fun `pay and delete buttons pause`() {
        for (label in listOf("Send money", "Delete chat", "Pay now", "btn_pay", "Para gönder", "SİL", "Satın al"))
            assertEquals(label, ReviewPause.match(listOf(label)))
    }

    @Test fun `ordinary controls and message text do not`() {
        for (label in listOf("Open", "Send", "Gönder", "Post", "Sender", "Silent mode", "Payments history", null, "",
            "Can you send me the photos from yesterday when you get home?"))
            assertNull(label, ReviewPause.match(listOf(label)))
    }
}
