package io.github.himanshujain112.skytaps.control

import io.github.himanshujain112.skytaps.chat.UserNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PointTargetsTest {
    private val game = Screen("com.example.game", 1, emptyList())
    private fun button(bounds: String) = Item("Buy", true, false, false, bounds, "")

    @Test fun `a game with no controls accepts a point tap`() {
        val step = decodeStep("""{"action":"tap_point","x":500,"y":820}""", game)
        assertEquals(Kind.TAP_POINT, step.kind)
        assertEquals(500 to 820, step.x to step.y)
    }

    @Test fun `points outside the image are refused`() {
        for (json in listOf("""{"action":"tap_point","x":1001,"y":5}""", """{"action":"tap_point","x":5}"""))
            assertThrows(UserNotice::class.java) { decodeStep(json, game) }
    }

    @Test fun `the smallest control under the point is found`() {
        val screen = game.copy(items = listOf(button("0 0 1000 1000"), button("100 100 200 200")))
        assertEquals(1, screen.clickableAt(150, 150))
        assertEquals(0, screen.clickableAt(500, 500))
        assertNull(screen.clickableAt(1500, 5))
    }
}
