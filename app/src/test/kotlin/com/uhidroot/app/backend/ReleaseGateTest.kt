package com.uhidroot.app.backend

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseGateTest {

    @Test
    fun `identical releases pass`() {
        assertEquals(
            ReleaseGate.Verdict.OK,
            ReleaseGate.evaluate("6.6.118-android15-8-g9bc34d5b0c79-4k", "6.6.118-android15-8-g9bc34d5b0c79-4k"),
        )
    }

    @Test
    fun `different releases are rejected`() {
        assertEquals(
            ReleaseGate.Verdict.MISMATCH,
            ReleaseGate.evaluate("6.6.118-android15-8-g9bc34d5b0c79-4k", "6.6.89-android15-8-g7e1f3c083cc6-4k"),
        )
    }

    @Test
    fun `empty side never blocks (unknown beats wrong)`() {
        assertEquals(ReleaseGate.Verdict.OK, ReleaseGate.evaluate("", "6.6.118-x"))
        assertEquals(ReleaseGate.Verdict.OK, ReleaseGate.evaluate("6.6.118-x", ""))
        assertEquals(ReleaseGate.Verdict.OK, ReleaseGate.evaluate("", ""))
    }
}
