package dev.rik.island.notifications

/**
 * Verification codes and financial alerts aren't useful as a glanceable banner, and showing
 * them in an overlay widens who can see a one-time code or a balance. Skip them outright rather
 * than just redacting on the lock screen.
 */
private val SENSITIVE_KEYWORDS = listOf(
    "otp", "one-time password", "one time password", "verification code", "security code",
    "do not share", "don't share", "never share",
    "cvv", "card ending", "account ending", "account number",
    "debited", "credited", "balance is", "available balance", "transaction of",
)

private val STANDALONE_CODE_PATTERN = Regex("""\b\d{4,8}\b.{0,20}\b(code|otp|password)\b""", RegexOption.IGNORE_CASE)

fun isSensitiveContent(title: String, text: String): Boolean {
    val combined = "$title $text".lowercase()
    return SENSITIVE_KEYWORDS.any { combined.contains(it) } || STANDALONE_CODE_PATTERN.containsMatchIn(combined)
}
