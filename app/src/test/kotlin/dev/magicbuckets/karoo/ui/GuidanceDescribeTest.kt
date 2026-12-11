package dev.magicbuckets.karoo.ui

import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.Guidance
import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.ui.GuidanceRenderer.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuidanceDescribeTest {
    private val nan = Double.NaN
    private fun g(state: String, target: Double = 385.0, label: String = "INT TIME", timer: Double = 102.0) = Guidance(
        state, target, 380.0, 145.0, 175.0, 6.2, 7.0, 5.0, 2.0, 6.0, 180.0, 60.0, 2490.0, 102.0, 4.0, timer, label,
    )
    private fun s(g: Guidance?, now: Double? = 352.0) =
        BucketState(Xss(40.0, 10.0, 2.5), Xss(17.4, 5.0, 1.0), guidance = g, currentPower = now)

    @Test fun interval() {
        val v = GuidanceRenderer.describe(s(g("INTERVAL")))
        assertEquals(Kind.WORK, v.stateColour)
        assertEquals("INTERVAL PWR", v.targetLabel)
        assertEquals("385", v.target)
        assertEquals("now 352 ▲", v.now) // more than 5% under
        assertEquals("1:42", v.timer)
        assertEquals("Int 3 / 6", v.foot)
        assertEquals(5.0, v.recoverTo!!, 0.0)
        assertEquals("Time left 41:30", v.right)
    }

    @Test fun enduranceDay() {
        val v = GuidanceRenderer.describe(s(g("ENDURANCE", target = 175.0, label = "TIME LEFT").copy(timeLeft = 760.0), now = 178.0))
        assertEquals(true, v.endurance)
        assertEquals("XMB ENDURANCE", v.title)
        assertEquals("Low XSS left 22.6", v.right)
        assertEquals("TIME LEFT", v.timerLabel)
        assertEquals("12:40", v.timer) // no hours under 60 min
        assertEquals(17.4f / 40f, v.timerFill, 1e-4f)
        assertEquals("175", v.target)
        assertEquals("now 178", v.now)
        assertNull(v.challenge)
    }

    @Test fun readyShowsNextIntervalAndDoesNotJudgePower() {
        val v = GuidanceRenderer.describe(s(g("READY", target = 150.0, label = "XSS LEFT", timer = 18.44), now = 168.0))
        assertEquals("NEXT INTERVAL", v.targetLabel)
        assertEquals("380", v.target)
        assertEquals("now 168", v.now)
        assertEquals("18.4", v.timer)
    }

    @Test fun powerOff() = assertNull(GuidanceRenderer.describe(s(g("RECOVERY"), now = null)).now)

    @Test fun noEngineYet() {
        val v = GuidanceRenderer.describe(BucketState(Xss(), Xss(), note = null))
        assertEquals("XMB", v.state)
        assertEquals("—", v.target)
    }

    @Test fun clock() {
        assertEquals("1:05:00", GuidanceRenderer.clock(3900.0))
        assertEquals("—", GuidanceRenderer.clock(nan))
    }
}
