// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.himanshujain112.skytaps.skydive

import java.util.Locale

/** Which controls get a short, cancellable pause before Skydive presses them: sending, paying, deleting. */
internal object ReviewPause {
    const val MS = 4_000L
    private const val MAX_LABEL = 40

    private val risky = Regex(
        "(?<![\\p{L}\\p{N}])(?:send|resend|post|publish|pay|buy|purchase|place order|order now|transfer|donate|" +
            "subscribe|delete|remove|erase|discard|trash|uninstall|" +
            "gönder|paylaş|sil|kaldır|öde|satın al)(?![\\p{L}\\p{N}])"
    )

    /** The first label that names a risky action, or null. Long texts are content, not buttons. */
    fun match(labels: List<CharSequence?>): String? = labels.asSequence()
        .mapNotNull { it?.toString()?.trim() }
        .filter { it.length in 1..MAX_LABEL }
        .firstOrNull {
            // A dotted capital I lowercases to "i" plus a combining dot.
            risky.containsMatchIn(it.replace('_', ' ').lowercase(Locale.ROOT).replace("\u0307", ""))
        }
}
