package dev.magicbuckets.karoo.xert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XertParsingTest {
    @Test fun remainingTargets() {
        val body = """{"targets":{"daily":{"total":60,"low":45,"high":12,"peak":3},
            "remaining":{"total":52.9,"low":40.0,"high":10.4,"peak":2.5}},"workout_of_the_day":null}"""
        val t = XertParsing.remainingTargets(body)!!
        assertEquals(40.0, t.low, 0.0); assertEquals(10.4, t.high, 0.0); assertEquals(2.5, t.peak, 0.0)
    }

    @Test fun signatureNestedAnywhere() {
        val body = """{"success":true,"status":"Productive","signature":{"ltp":210,"ftp":265.4,"hie":18.2,"pp":1020}}"""
        val s = XertParsing.signature(body)!!
        assertEquals(265.4, s.ftp, 0.0); assertEquals(18.2, s.hie, 0.0); assertEquals(1020.0, s.pp, 0.0)
    }

    @Test fun missingSignature() = assertNull(XertParsing.signature("""{"x":1}"""))

    @Test fun tokens() {
        val t = XertParsing.tokens("""{"access_token":"a","refresh_token":"r","expires_in":3600,"token_type":"Bearer"}""")
        assertEquals("a", t.access); assertEquals("r", t.refresh); assertEquals(3600L, t.expiresInSec)
    }

    @Test fun licence() {
        val body = """{"licence":"xl1:your_app:1798384705:9c1f","client_id":"your_app","expires_at":"2026-12-27T15:18:25Z"}"""
        assertEquals("xl1:your_app:1798384705:9c1f", XertParsing.licence(body))
    }
}
