package dev.magicbuckets.karoo.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandInEngineTest {
    private val sig = Signature(ftp = 250.0, ltp = 190.0, hie = 20.0, pp = 900.0)

    @Test fun oneHourAtFtpIsAbout100Xss() {
        val e = StandInEngine(sig)
        e.setDay(Xss(40.0, 10.0, 2.5))
        // just below FTP stays in Low
        for (t in 1..3600L) e.push(t, 249.99)
        assertEquals(100.0, e.state().done.low, 0.2)
        assertEquals(0.0, e.state().done.high, 0.0)
    }

    @Test fun powerBandsPickBuckets() {
        val e = StandInEngine(sig)
        e.push(1, 300.0) // FTP..FTP+25% of (PP-FTP)=412.5 -> High
        e.push(2, 600.0) // -> Peak
        e.push(3, 100.0) // -> Low
        val d = e.state().done
        assertTrue(d.low > 0 && d.high > 0 && d.peak > 0)
    }

    @Test fun repeatedOrOldSamplesIgnored() {
        val e = StandInEngine(sig)
        e.push(5, 250.0)
        e.push(5, 250.0)
        e.push(4, 250.0)
        assertEquals(100.0 / 3600.0, e.state().done.high, 1e-9)
    }
}
