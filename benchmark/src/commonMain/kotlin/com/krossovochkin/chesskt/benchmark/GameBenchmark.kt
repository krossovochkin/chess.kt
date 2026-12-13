package com.krossovochkin.chesskt.benchmark

import com.krossovochkin.chesskt.Game
import com.krossovochkin.chesskt.Move.Companion.asMove
import com.krossovochkin.chesskt.pgn.PgnParser
import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.BenchmarkTimeUnit
import kotlinx.benchmark.Measurement
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlinx.benchmark.Warmup

private const val KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"

private const val FISCHER_SPASSKY_1972_GAME_6 = """
    1. e4 e5 2. Nf3 Nc6 3. Bb5 a6
    4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Nb8 10. d4 Nbd7
    11. c4 c6 12. cxb5 axb5 13. Nc3 Bb7 14. Bg5 b4 15. Nb1 h6 16. Bh4 c5 17. dxe5
    Nxe4 18. Bxe7 Qxe7 19. exd6 Qf6 20. Nbd2 Nxd6 21. Nc4 Nxc4 22. Bxc4 Nb6
    23. Ne5 Rae8 24. Bxf7+ Rxf7 25. Nxf7 Rxe1+ 26. Qxe1 Kxf7 27. Qe3 Qg5 28. Qxg5
    hxg5 29. b3 Ke6 30. a3 Kd6 31. axb4 cxb4 32. Ra5 Nd5 33. f3 Bc8 34. Kf2 Bf5
    35. Ra7 g6 36. Ra6+ Kc5 37. Ke1 Nf4 38. g3 Nxh3 39. Kd2 Kb5 40. Rd6 Kc5 41. Ra6
    Nf2 42. g4 Bd3 43. Re6
"""

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = BenchmarkTimeUnit.SECONDS)
// open class and members are required by JMH (replaces the allopen plugin)
open class GameBenchmark {

    private lateinit var initialGame: Game
    private lateinit var kiwipeteGame: Game

    @Setup
    open fun setUp() {
        initialGame = Game.create()!!
        kiwipeteGame = Game.create(KIWIPETE)!!
    }

    @Benchmark
    open fun availableMovesInitialPosition(): Int {
        return initialGame.availableMoves().size
    }

    @Benchmark
    open fun availableMovesKiwipete(): Int {
        return kiwipeteGame.availableMoves().size
    }

    @Benchmark
    open fun createGameFromFen(): Game? {
        return Game.create(KIWIPETE)
    }

    @Benchmark
    open fun scholarsMate(): Boolean {
        val game = Game.create()!!
        listOf("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7").forEach { game.move(it.asMove()!!) }
        return game.isCheckmate
    }

    /**
     * Counts legal move sequences of length 2, expected result is 2039.
     */
    @Benchmark
    open fun perftDepth2Kiwipete(): Int {
        var count = 0
        Game.create(KIWIPETE)!!.availableMoves().forEach { move ->
            val game = Game.create(KIWIPETE)!!
            game.move(move)
            count += game.availableMoves().size
        }
        return count
    }

    @Benchmark
    open fun replayFullGame(): Boolean {
        val game = Game.create()!!
        PgnParser.parse(FISCHER_SPASSKY_1972_GAME_6).moves.forEach { game.move(it) }
        return game.isGameOver
    }
}
