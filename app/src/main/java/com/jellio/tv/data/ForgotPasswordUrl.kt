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
