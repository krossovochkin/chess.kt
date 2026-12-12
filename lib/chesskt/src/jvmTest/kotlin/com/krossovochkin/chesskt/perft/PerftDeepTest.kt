package com.krossovochkin.chesskt.perft

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Slow, so runs on JVM only.
 */
class PerftDeepTest {

    @Test
    fun depth3() {
        assertEquals(emptyList(), perftMismatches(depth = 3))
    }
}
