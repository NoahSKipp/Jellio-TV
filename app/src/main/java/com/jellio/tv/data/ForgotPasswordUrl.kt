package com.jellio.tv.data

// Plugin /Jellio/auth/config: an admin-set recovery address. Accepts only an
// absolute http(s) URL; anything else counts as not set.
fun sanitizeForgotPasswordUrl(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty() || value.any { it.isWhitespace() }) return null
    val lower = value.lowercase()
    val rest = when {
        lower.startsWith("https://") -> value.substring(8)
        lower.startsWith("http://") -> value.substring(7)
        else -> return null
    }
    val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
    return if (host.isEmpty()) null else value
}

// Reads the config object as parsed JSON; the key may be camelCase or PascalCase.
fun forgotPasswordUrlFrom(config: Map<*, *>?): String? {
    if (config == null) return null
    val entry = config.entries.firstOrNull { (it.key as? String).equals("forgotPasswordUrl", ignoreCase = true) }
    return sanitizeForgotPasswordUrl(entry?.value as? String)
}

enum class ForgotPasswordMode { CODE, EMAIL }

// Unknown, blank or missing values mean the reset-code flow.
fun parseForgotPasswordMode(raw: String?): ForgotPasswordMode =
    if (raw?.trim().equals("email", ignoreCase = true)) ForgotPasswordMode.EMAIL else ForgotPasswordMode.CODE

fun forgotPasswordModeFrom(config: Map<*, *>?): ForgotPasswordMode {
    if (config == null) return ForgotPasswordMode.CODE
    val entry = config.entries.firstOrNull { (it.key as? String).equals("forgotPasswordMode", ignoreCase = true) }
    return parseForgotPasswordMode(entry?.value as? String)
}

data class ForgotPasswordConfig(
    val url: String? = null,
    val mode: ForgotPasswordMode = ForgotPasswordMode.CODE,
)

fun forgotPasswordConfigFrom(config: Map<*, *>?): ForgotPasswordConfig =
    ForgotPasswordConfig(forgotPasswordUrlFrom(config), forgotPasswordModeFrom(config))

enum class ForgotPasswordFlow { QR_URL, EMAIL, CODE }

// A configured URL always wins over the mode.
fun forgotPasswordFlowFor(config: ForgotPasswordConfig?): ForgotPasswordFlow = when {
    config == null -> ForgotPasswordFlow.CODE
    config.url != null -> ForgotPasswordFlow.QR_URL
    config.mode == ForgotPasswordMode.EMAIL -> ForgotPasswordFlow.EMAIL
    else -> ForgotPasswordFlow.CODE
}

// In email mode a 4xx must look the same as success so account existence is not revealed.
fun isNeutralResetStatus(httpCode: Int): Boolean = httpCode in 400..499
