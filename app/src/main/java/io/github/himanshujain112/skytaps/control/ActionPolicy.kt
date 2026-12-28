package io.github.himanshujain112.skytaps.control

import java.text.Normalizer

internal enum class Decision { RUN, REVIEW, BLOCK }

private val punctuation = Regex("[^\\p{L}\\p{N}]+")
private val camelCase = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

private fun words(value: String) = Normalizer.normalize(value, Normalizer.Form.NFKC)
    .lowercase().replace("\u0307", "").replace(punctuation, " ").trim()

// Ignore the package prefix in resource IDs. A payment app can also have a search box.
private fun Item.evidence(): String {
    val id = viewId.substringAfterLast('/').replace(camelCase, " ")
    return words("$label $id $state")
}

// Explicit boundaries, because \b does not treat letters such as ö or ə as part of a word.
private fun terms(vararg patterns: String) =
    Regex("(?<![\\p{L}\\p{N}])(?:${patterns.joinToString("|")})(?![\\p{L}\\p{N}])")

private val blocked = terms(
    "pass ?(?:word|code|key|phrase)s?", "m?pin", "otp", "one time (?:password|code|pin)",
    "(?:verification|security|recovery|backup|authentication|login|sms) code", "cvv", "cvc",
    "2fa", "two factor", "authenticator", "credentials?", "(?:secret|api) key", "seed phrase",
    "log ?in", "sign ?in", "biometric", "fingerprint", "unlock",
    "permissions?", "allow", "deny", "grant", "while using the app", "only this time"
)
private val protectedApp = terms("permissioncontroller", "permission controller", "packageinstaller")
// Only paying and deleting ask for approval.
private val consequential = terms(
    "pay", "make payment", "send money", "purchase", "buy", "check ?out", "place order", "order now", "subscribe",
    "transfer", "withdraw", "deposit", "top up", "recharge", "donate",
    "delete", "remove", "erase", "discard", "trash", "wipe", "uninstall", "overwrite",
    "clear (?:all|data|storage|history|chat|messages)", "(?:factory|hard) reset", "reset (?:all|device)",
    "cancel (?:order|subscription)", "(?:close|deactivate) account",
    // Turkish and Azerbaijani.
    "sil", "silin", "kald[ıi]r", "öde", "ödeme yap", "satın al", "sipariş ver", "para gönder", "havale", "eft",
    "abone ol", "ödə", "ödəniş et", "sifariş et", "pul göndər"
)
// Harmless alone, but they complete a payment or a deletion when the screen is about one.
private val commit = terms("send", "submit", "authori[sz]e", "approve", "confirm", "book now", "gönder", "göndər",
    "onayla", "təsdiq et")
private val riskyContext = terms(
    "payments?", "transaction", "billing", "bank", "banking", "wallet", "paypal", "phonepe", "paytm",
    "deletion", "cannot be undone", "permanently", "subscription",
    "ödeme", "banka", "cüzdan", "ödəniş", "geri alınamaz", "kalıcı olarak"
)
private val ambiguous = setOf(
    "", "button", "yes", "ok", "okay", "continue", "proceed", "next", "done", "save", "apply",
    "accept", "agree", "i agree", "finish", "update", "enable", "disable", "confirm", "verify", "submit",
    "evet", "tamam", "devam", "bəli", "davam et"
)
private val search = terms("search", "query", "find")
private val routineControls = setOf("play", "play video", "pause", "pause video", "search", "back", "home",
    "previous", "new tab", "chats", "inbox", "messages", "close", "expand", "next video", "full screen")

/** A live model sometimes flags every tap in a sequence. Only relax that flag on known navigation. */
internal fun liveDecision(step: Step, screen: Screen, geminiLive: Boolean): Decision {
    val normal = decide(step, screen)
    if (!geminiLive || !step.sensitive || normal != Decision.REVIEW ||
        decide(step, screen, modelSensitive = false) != Decision.RUN) return normal
    return when (step.kind) {
        Kind.HOME, Kind.BACK, Kind.RECENTS, Kind.DOWN, Kind.UP -> Decision.RUN
        Kind.TYPE, Kind.TAP -> {
            val target = screen.items.getOrNull(step.target) ?: return Decision.BLOCK
            if (isSearchField(target) || step.kind == Kind.TAP && words(target.label) in routineControls &&
                target.state !in setOf("checked", "unchecked") && !riskyContext.containsMatchIn(target.evidence()))
                Decision.RUN else normal
        }
        else -> normal
    }
}

internal fun decide(step: Step, screen: Screen, modelSensitive: Boolean = step.sensitive): Decision {
    val ordinary = if (modelSensitive) Decision.REVIEW else Decision.RUN
    if (step.kind !in setOf(Kind.TAP, Kind.TYPE, Kind.LONG_PRESS)) return ordinary
    val item = screen.items.getOrNull(step.target) ?: return Decision.BLOCK
    val target = item.evidence()
    val app = words(screen.app)
    if (protectedApp.containsMatchIn(app) || blocked.containsMatchIn(target)) return Decision.BLOCK

    val label = words(item.label)
    if (isChrome(screen.app) && item.editable && item.viewId == "${screen.app}:id/url_bar") return ordinary
    if (item.editable && search.containsMatchIn(target)) return ordinary
    val toggle = item.state == "checked" || item.state == "unchecked"
    val generic = label in ambiguous || label.all { it.isDigit() } || toggle
    if (!item.editable) {
        if (consequential.containsMatchIn(target)) return Decision.REVIEW
        if (!generic && !commit.containsMatchIn(target)) return ordinary
    }

    // A prompt or form can qualify a generic control. Other buttons are independent actions.
    val context = screen.items.asSequence()
        .filter { !it.clickable || it.editable }
        .joinToString(" | ") { it.evidence() }
    if (blocked.containsMatchIn(context)) return Decision.BLOCK
    // Typing alone neither pays nor deletes.
    if (item.editable) return ordinary
    if (riskyContext.containsMatchIn("$app | $target | $context") || consequential.containsMatchIn(context))
        return Decision.REVIEW
    return ordinary
}

/** For Enter and for taps on drawn screens, which have no label of their own to judge. */
internal fun paymentOrDeletion(screen: Screen): Boolean {
    val text = words(screen.app) + " | " + screen.items.filter { !it.clickable || it.editable }
        .joinToString(" | ") { it.evidence() }
    return riskyContext.containsMatchIn(text) || consequential.containsMatchIn(text)
}
