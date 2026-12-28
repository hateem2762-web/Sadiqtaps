package io.github.himanshujain112.skytaps.control

internal val pointKinds = setOf(Kind.TAP_POINT, Kind.TYPE_FOCUSED, Kind.ENTER)

/** The smallest tappable control containing the point, if the app exposes one. */
internal fun Screen.clickableAt(x: Int, y: Int): Int? = items.indices
    .filter { items[it].clickable }
    .mapNotNull { i -> items[i].box()?.takeIf { it.contains(x, y) }?.let { i to it } }
    .minByOrNull { (_, box) -> box.area }?.first
