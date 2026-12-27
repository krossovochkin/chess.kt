package com.krossovochkin.chesskt.mcp

import com.krossovochkin.chesskt.Game
import com.krossovochkin.chesskt.toSan

internal data class Position(
    val fen: String,
    val turn: String,
    val legalMoves: List<String>,
    val isCheck: Boolean,
    val isCheckmate: Boolean,
    val isDraw: Boolean,
)

/**
 * Replays [moves] from the starting [fen]. Stateless, so that threefold repetition is still detected.
 *
 * @throws IllegalArgumentException with a message meant for the client
 */
internal fun replay(fen: String?, moves: List<String>): Position {
    val game = requireNotNull(if (fen == null) Game.create() else Game.create(fen)) { "Invalid FEN: $fen" }
    moves.forEachIndexed { index, input ->
        require(!game.isGameOver) { "Game is over, cannot play move ${index + 1} '$input'" }
        val legal = game.availableMoves()
        // check and mate marks are not a part of notation used here
        val san = input.trim().trimEnd('+', '#', '!', '?').replace('0', 'O')
        val move = requireNotNull(legal.find { it.toSan(legal) == san }) {
            "Illegal move ${index + 1} '$input' in ${game.fen}. Legal moves: ${legal.joinToString { it.toSan(legal) }}"
        }
        check(game.move(move))
    }
    val legal = if (game.isGameOver) emptyList() else game.availableMoves()
    val isStalemate = !game.isGameOver && legal.isEmpty() && !game.isCheck
    return Position(
        fen = game.fen,
        turn = if (game.isWhiteTurn) "white" else "black",
        legalMoves = legal.map { it.toSan(legal) },
        isCheck = game.isCheck,
        isCheckmate = game.isCheck && (game.isCheckmate || !game.isGameOver && legal.isEmpty()),
        isDraw = game.isDraw || isStalemate,
    )
}
