package com.krossovochkin.chesskt.delegate

internal class ThreefoldRepetitionDelegate {

    private val map = mutableMapOf<String, Int>()

    fun check(fen: String): Boolean {
        // position is: pieces placement, side to move, castling rights and en passant square
        val position = fen.split(' ').take(POSITION_FIELDS_COUNT).joinToString(" ")
        map[position] = (map[position] ?: 0) + 1

        return map[position] == 3
    }

    private companion object {
        const val POSITION_FIELDS_COUNT = 4
    }
}
