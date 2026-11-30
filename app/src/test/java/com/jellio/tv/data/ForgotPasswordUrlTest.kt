package com.jellio.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForgotPasswordUrlTest {
    @Test fun acceptsHttpAndHttpsAndTrims() {
        assertEquals("https://auth.example.com/recover", sanitizeForgotPasswordUrl("  https://auth.example.com/recover \n"))
        assertEquals("http://10.0.0.5:9000/r?x=1", sanitizeForgotPasswordUrl("http://10.0.0.5:9000/r?x=1"))
        assertEquals("HTTPS://Example.com", sanitizeForgotPasswordUrl("HTTPS://Example.com"))
    }

    @Test fun rejectsOthers() {
        assertNull(sanitizeForgotPasswordUrl(null))
        assertNull(sanitizeForgotPasswordUrl(""))
        assertNull(sanitizeForgotPasswordUrl("   "))
        assertNull(sanitizeForgotPasswordUrl("javascript:alert(1)"))
        assertNull(sanitizeForgotPasswordUrl("ftp://example.com"))
        assertNull(sanitizeForgotPasswordUrl("example.com/reset"))
        assertNull(sanitizeForgotPasswordUrl("/relative/path"))
        assertNull(sanitizeForgotPasswordUrl("https://"))
        assertNull(sanitizeForgotPasswordUrl("https:///path"))
        assertNull(sanitizeForgotPasswordUrl("https://a.com/ b"))
    }

    @Test fun parsesBothCasings() {
        assertEquals("https://a.com/x", forgotPasswordUrlFrom(mapOf("forgotPasswordUrl" to "https://a.com/x")))
        assertEquals("https://a.com/x", forgotPasswordUrlFrom(mapOf("ForgotPasswordUrl" to "https://a.com/x")))
        assertEquals("https://a.com/x", forgotPasswordUrlFrom(mapOf("FORGOTPASSWORDURL" to " https://a.com/x ")))
    }

    @Test fun missingNullOrWrongTypeIsNotSet() {
        assertNull(forgotPasswordUrlFrom(null))
        assertNull(forgotPasswordUrlFrom(emptyMap<String, Any?>()))
        assertNull(forgotPasswordUrlFrom(mapOf("forgotPasswordUrl" to null)))
        assertNull(forgotPasswordUrlFrom(mapOf("forgotPasswordUrl" to 5)))
        assertNull(forgotPasswordUrlFrom(mapOf("forgotPasswordUrl" to "mailto:a@b.c")))
    }

    @Test fun modeParsesBothCasingsAndDefaultsToCode() {
        assertEquals(ForgotPasswordMode.EMAIL, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to "email")))
        assertEquals(ForgotPasswordMode.EMAIL, forgotPasswordModeFrom(mapOf("ForgotPasswordMode" to "EMAIL")))
        assertEquals(ForgotPasswordMode.EMAIL, forgotPasswordModeFrom(mapOf("forgotpasswordmode" to " Email ")))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to "code")))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to "sms")))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to "")))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to 5)))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(mapOf("forgotPasswordMode" to null)))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(emptyMap<String, Any?>()))
        assertEquals(ForgotPasswordMode.CODE, forgotPasswordModeFrom(null))
    }

    @Test fun configCarriesUrlAndMode() {
        val c = forgotPasswordConfigFrom(mapOf("ForgotPasswordUrl" to "https://a.com/x", "ForgotPasswordMode" to "email"))
        assertEquals("https://a.com/x", c.url)
        assertEquals(ForgotPasswordMode.EMAIL, c.mode)
        assertEquals(ForgotPasswordConfig(), forgotPasswordConfigFrom(null))
    }

    @Test fun flowPrecedence() {
        val url = "https://a.com/x"
        assertEquals(ForgotPasswordFlow.QR_URL, forgotPasswordFlowFor(ForgotPasswordConfig(url, ForgotPasswordMode.EMAIL)))
        assertEquals(ForgotPasswordFlow.QR_URL, forgotPasswordFlowFor(ForgotPasswordConfig(url, ForgotPasswordMode.CODE)))
        assertEquals(ForgotPasswordFlow.EMAIL, forgotPasswordFlowFor(ForgotPasswordConfig(null, ForgotPasswordMode.EMAIL)))
        assertEquals(ForgotPasswordFlow.CODE, forgotPasswordFlowFor(ForgotPasswordConfig(null, ForgotPasswordMode.CODE)))
        assertEquals(ForgotPasswordFlow.CODE, forgotPasswordFlowFor(null))
    }

    @Test fun neutralStatusIsClientErrorsOnly() {
        assertEquals(true, isNeutralResetStatus(400))
        assertEquals(true, isNeutralResetStatus(404))
        assertEquals(false, isNeutralResetStatus(500))
        assertEquals(false, isNeutralResetStatus(200))
    }
}
