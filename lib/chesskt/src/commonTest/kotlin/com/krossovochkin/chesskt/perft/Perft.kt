package com.krossovochkin.chesskt.perft

import com.krossovochkin.chesskt.Game
import com.krossovochkin.chesskt.fen.FenSerializer

/**
 * Reference positions with known number of legal move sequences (perft).
 * See https://www.chessprogramming.org/Perft_Results
 *
 * [nodes] contains counts for depth 1, 2, 3 in this order.
 */
internal class PerftPosition(
    val name: String,
    val fen: String,
    val nodes: List<Long>,
)

internal val perftPositions = listOf(
    PerftPosition(
        name = "initial",
        fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        nodes = listOf(20, 400, 8902),
    ),
    PerftPosition(
        name = "kiwipete",
        fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
        nodes = listOf(48, 2039, 97862),
    ),
    PerftPosition(
        name = "position3",
        fen = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
        nodes = listOf(14, 191, 2812),
    ),
    PerftPosition(
        name = "position4",
        fen = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",
        nodes = listOf(6, 264, 9467),
    ),
    PerftPosition(
        name = "position5",
        fen = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8",
        nodes = listOf(44, 1486, 62379),
    ),
    PerftPosition(
        name = "position6",
        fen = "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10",
        nodes = listOf(46, 2079, 89890),
    ),
)

internal fun perft(fen: String, depth: Int): Long {
    val game = requireNotNull(Game.create(fen)) { "invalid fen: $fen" }
    val moves = game.availableMoves()
    if (depth == 1) {
        return moves.size.toLong()
    }

    var count = 0L
    moves.forEach { move ->
        val child = requireNotNull(Game.create(fen))
        check(child.move(move)) { "move $move rejected in $fen" }
        count += perft(FenSerializer.serialize(child.state), depth - 1)
    }
    return count
}

/**
 * @return description of all positions for which perft result is different from the expected one
 */
internal fun perftMismatches(depth: Int): List<String> {
    return perftPositions.mapNotNull { position ->
        val expected = position.nodes[depth - 1]
        val actual = perft(position.fen, depth)
        if (expected != actual) {
            "${position.name}: depth $depth expected $expected but was $actual"
        } else {
            null
        }
    }
}
