package com.uhidroot.app.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CpuTopologyTest {

    /* 一加 13（8 Elite）实测拓扑 */
    private val elite = mapOf(0 to 3532800L, 1 to 3532800L, 2 to 3532800L, 3 to 3532800L,
        4 to 3532800L, 5 to 3532800L, 6 to 4320000L, 7 to 4320000L)

    /* 8 Gen 3 典型拓扑：cpu0-1 小核、cpu2-6 性能核、cpu7 超大核 */
    private val gen3 = mapOf(0 to 2278400L, 1 to 2278400L, 2 to 2956800L, 3 to 2956800L,
        4 to 3158400L, 5 to 3158400L, 6 to 3158400L, 7 to 3302400L)

    private fun online(raw: String) = CpuTopology.parseOnline(raw)

    @Test
    fun `parses online cpu list`() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7), online("0-7"))
        assertEquals(listOf(0, 1, 2, 3, 7), online("0-3,7"))
        assertEquals(listOf(2), online("2"))
        assertEquals(emptyList<Int>(), online(""))
    }

    @Test
    fun `clusters are sorted by max frequency descending`() {
        val c = CpuTopology.clusters(online("0-7")) { elite[it] ?: -1L }
        assertEquals(2, c.size)
        assertEquals(4320000L, c[0].maxKHz)
        assertEquals(listOf(6, 7), c[0].cpus)
        assertEquals(3532800L, c[1].maxKHz)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), c[1].cpus)
    }

    @Test
    fun `prime core is the big cluster core not cpu0`() {
        assertEquals(7, CpuTopology.primeCore(online("0-7")) { elite[it] ?: -1L })
        assertEquals(7, CpuTopology.primeCore(online("0-7")) { gen3[it] ?: -1L })
    }

    @Test
    fun `missing frequencies fall back to null and ignore cpu0 default`() {
        assertNull(CpuTopology.primeCore(online("0-7")) { -1L })
        assertEquals(listOf(3), CpuTopology.parseOnline("3").filter { it == 3 })
    }

    @Test
    fun `label shows frequency`() {
        assertEquals("cpu7 · 4320 MHz", CpuTopology.label(7, 4320000L))
        assertEquals("cpu3", CpuTopology.label(3, -1L))
    }
}
