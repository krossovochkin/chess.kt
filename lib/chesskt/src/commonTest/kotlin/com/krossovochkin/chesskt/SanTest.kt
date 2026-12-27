package com.krossovochkin.chesskt

import kotlin.test.Test
import kotlin.test.assertTrue

class SanTest {

    private fun assertSan(fen: String, expected: String) {
        val moves = Game.create(fen)!!.availableMoves()
        val san = moves.map { it.toSan(moves) }
        assertTrue(expected in san, "$expected not in $san")
    }

    @Test
    fun `disambiguates by file`() = assertSan("4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1", "Nbd2")

    @Test
    fun `disambiguates by rank`() = assertSan("4k3/8/8/R7/8/8/8/R3K3 w - - 0 1", "R1a3")

    @Test
    fun `disambiguates by square`() = assertSan("1k6/8/8/8/4Q2Q/8/8/K6Q w - - 0 1", "Qh4e1")

    @Test
    fun `marks capture`() = assertSan("4k3/8/8/3p4/8/2N5/8/4K3 w - - 0 1", "Nxd5")

    @Test
    fun `marks en passant capture`() = assertSan("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2", "exd6")

    @Test
    fun `marks promotion with capture`() = assertSan("3nk3/4P3/8/8/8/8/8/4K3 w - - 0 1", "exd8=Q")

    @Test
    fun `marks castling`() = assertSan("4k3/8/8/8/8/8/8/4K2R w K - 0 1", "O-O")
}
