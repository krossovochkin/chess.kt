package com.krossovochkin.chesskt.perft

import kotlin.test.Test
import kotlin.test.assertEquals

class PerftDepthTest {

    @Test
    fun depth1() {
        assertEquals(emptyList(), perftMismatches(depth = 1))
    }

    @Test
    fun depth2() {
        assertEquals(emptyList(), perftMismatches(depth = 2))
    }
}
