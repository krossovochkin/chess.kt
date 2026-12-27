package com.krossovochkin.chesskt.mcp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ChessTest {

    @Test
    fun `detects checkmate`() {
        val position = replay(null, listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#"))

        assertTrue(position.isCheckmate)
        assertTrue(position.legalMoves.isEmpty())
    }

    @Test
    fun `detects checkmate and stalemate in starting position`() {
        assertTrue(replay("R5k1/5ppp/8/8/8/8/8/4K3 b - - 0 1", emptyList()).isCheckmate)
        assertTrue(replay("k7/2Q5/8/8/8/8/8/4K3 b - - 0 1", emptyList()).isDraw)
    }

    @Test
    fun `accepts move with check mark`() {
        assertEquals("black", replay(null, listOf("Nf3+")).turn)
    }

    @Test
    fun `rejects illegal move`() {
        assertFailsWith<IllegalArgumentException> { replay(null, listOf("e5")) }
    }
}
