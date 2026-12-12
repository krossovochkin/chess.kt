package com.krossovochkin.chesskt

import com.krossovochkin.chesskt.Move.Companion.asMove
import com.krossovochkin.chesskt.Square.Companion.asSquare
import com.krossovochkin.chesskt.fen.FenParser
import com.krossovochkin.chesskt.fen.FenSerializer
import com.krossovochkin.chesskt.pgn.PgnParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameTest {

    @Test
    fun `create game with default position successfully created`() {
        val game = Game.create()

        requireNotNull(game)
        check(!game.isGameOver)
        check(game.isWhiteTurn)

        assertEquals(
            expectedFen = FenParser.DEFAULT_POSITION,
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    @Test
    fun `white pawn initial position move two squares successfully moves`() {
        val game = Game.create()
        requireNotNull(game)

        assertTrue(game.move("e4".asMove()!!))

        assertEquals(
            expectedFen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1",
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    @Test
    fun `black pawn initial position move two squares successfully moves`() {
        val game = Game.create("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1")
        requireNotNull(game)

        assertTrue(game.move("c5".asMove()!!))

        assertEquals(
            expectedFen = "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2",
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    @Test
    fun `white knight initial position move successfully moves`() {
        val game = Game.create("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        requireNotNull(game)

        assertTrue(game.move("e4".asMove()!!))
        assertTrue(game.move("c5".asMove()!!))
        assertTrue(game.move("Nf3".asMove()!!))

        assertEquals(
            expectedFen = "rnbqkbnr/pp1ppppp/8/2p5/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    @Test
    fun `when three same positions arise then game ends with threefold repetition`() {
        val game = Game.create("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        requireNotNull(game)

        listOf(
            "d4", "d5",
            "Qd3", "Qd6",
            "Qd1", "Nf6",
            "Qd3", "Ng8",
            "Qd1", "Nf6",
            "Qd3", "Ng8",
        ).forEach {
            assertTrue(game.move(it.asMove()!!))
        }

        assertTrue(game.isThreefoldRepetition)
        assertEquals(
            expectedFen = "rnb1kbnr/ppp1pppp/3q4/3p4/3P4/3Q4/PPP1PPPP/RNB1KBNR w KQkq - 10 7",
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    @Test
    fun `if only two kings left then game ends with insufficient material draw`() {
        val game = Game.create("8/8/3k4/8/2Kr4/8/8/8 w - - 0 1")
        requireNotNull(game)

        assertTrue(game.move("Kxd4".asMove()!!))

        assertTrue(game.isInsufficientMaterial)
        assertEquals(
            expectedFen = "8/8/3k4/8/3K4/8/8/8 b - - 0 1",
            actualFen = FenSerializer.serialize(game.state)
        )
    }

    private fun newGame(fen: String? = null): Game {
        val game = if (fen == null) Game.create() else Game.create(fen)
        return requireNotNull(game)
    }

    private fun Game.play(vararg moves: String) {
        moves.forEach { assertTrue(move(it.asMove()!!), "move $it should be legal") }
    }

    private fun Game.piece(square: String): Piece? = getPiece(square.asSquare()!!)

    @Test
    fun `scholars mate ends game with white win`() {
        val game = newGame()
        var result: GameResult? = null
        game.setGameResultCallback { result = it }

        game.play("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7")

        assertTrue(game.isGameOver)
        assertTrue(game.isCheckmate)
        assertTrue(game.isCheck)
        assertFalse(game.isDraw)
        assertEquals(Piece.Color.White, game.winner)
        assertEquals(GameResult.Checkmate(Piece.Color.White), result)
        assertFalse(game.move("a6".asMove()!!))
    }

    @Test
    fun `fools mate ends game with black win`() {
        val game = newGame()

        game.play("f3", "e5", "g4", "Qh4")

        assertTrue(game.isCheckmate)
        assertEquals(Piece.Color.Black, game.winner)
    }

    @Test
    fun `stalemate ends game with draw`() {
        val game = newGame("7k/8/5QK1/8/8/8/8/8 w - - 0 1")

        game.play("Qf7")

        assertTrue(game.isGameOver)
        assertTrue(game.isStalemate)
        assertTrue(game.isDraw)
        assertFalse(game.isCheckmate)
        assertNull(game.winner)
    }

    @Test
    fun `threefold repetition ends game with draw`() {
        val game = newGame()

        game.play("Nf3", "Nf6", "Ng1", "Ng8", "Nf3", "Nf6", "Ng1")
        assertFalse(game.isGameOver)

        // initial position occurs for the third time
        game.play("Ng8")

        assertTrue(game.isThreefoldRepetition)
        assertTrue(game.isDraw)
    }

    @Test
    fun `fifty moves without capture or pawn move ends game with draw`() {
        val game = newGame("r3k3/8/8/8/8/8/8/R3K3 w - - 98 60")
        var result: GameResult? = null
        game.setGameResultCallback { result = it }

        game.play("Ra2")
        assertFalse(game.isGameOver)

        game.play("Ra7")

        assertTrue(game.isDraw)
        assertEquals(GameResult.Draw.FiftyMoves, result)
    }

    @Test
    fun `checkmate on the fiftieth move wins instead of draw`() {
        val game = newGame("6k1/5ppp/8/8/8/8/8/R5K1 w - - 99 60")

        game.play("Ra8")

        assertTrue(game.isCheckmate)
        assertFalse(game.isDraw)
        assertEquals(Piece.Color.White, game.winner)
    }

    @Test
    fun `fen without clocks is rejected`() {
        assertNull(Game.create("4k3/8/8/8/8/8/8/4K3 w - -"))
        assertNotNull(Game.create("4k3/8/8/8/8/8/8/4K3 w - - 0 1"))
    }

    @Test
    fun `fen with wrong board size is rejected`() {
        assertNull(Game.create("4k3/8/8/8/8/8/8/4K3p w - - 0 1"))
        assertNull(Game.create("4k3/8/8/8/8/8/8/8/4K3 w - - 0 1"))
    }

    @Test
    fun `fen without exactly one king per side is rejected`() {
        assertNull(Game.create("4k3/8/8/8/8/8/8/8 w - - 0 1"))
        assertNull(Game.create("4k3/8/8/8/8/8/8/3KK3 w - - 0 1"))
    }

    @Test
    fun `king captures last piece and game is draw by insufficient material`() {
        val game = newGame("4k3/8/8/8/8/8/4q3/4K3 w - - 0 1")

        game.play("Kxe2")

        assertTrue(game.isInsufficientMaterial)
        assertTrue(game.isDraw)
    }

    @Test
    fun `king and knight against king is insufficient material`() {
        val game = newGame("4k3/8/8/8/8/8/3qn3/4K3 w - - 0 1")

        game.play("Kxd2")

        assertTrue(game.isInsufficientMaterial)
    }

    @Test
    fun `king and bishop against king is insufficient material`() {
        val game = newGame("4k3/8/8/8/8/8/3qb3/4K3 w - - 0 1")

        game.play("Kxd2")

        assertTrue(game.isInsufficientMaterial)
    }

    @Test
    fun `king and bishop against king and bishop on same color is insufficient material`() {
        val game = newGame("4k3/8/8/8/8/8/3qb3/4KB2 w - - 0 1")

        game.play("Kxd2")

        assertTrue(game.isInsufficientMaterial)
    }

    @Test
    fun `king and bishop against king and bishop on different colors is not insufficient material`() {
        val game = newGame("4k3/6b1/8/8/8/8/3q4/4KB2 w - - 0 1")

        game.play("Kxd2")

        assertFalse(game.isGameOver)
    }

    @Test
    fun `king and knight against king and knight is not insufficient material`() {
        val game = newGame("4k3/8/8/8/8/8/3qn3/4KN2 w - - 0 1")

        game.play("Kxd2")

        assertFalse(game.isGameOver)
    }

    @Test
    fun `king and rook against king is not insufficient material`() {
        val game = newGame("4k3/8/8/8/8/r7/3q4/4K3 w - - 0 1")

        game.play("Kxd2")

        assertFalse(game.isGameOver)
    }

    @Test
    fun `check is reported and cleared by blocking`() {
        val game = newGame()

        game.play("e4", "f5", "Qh5")
        assertTrue(game.isCheck)
        assertFalse(game.isGameOver)

        game.play("g6")
        assertFalse(game.isCheck)
    }

    @Test
    fun `pinned piece cannot move`() {
        val game = newGame("4k3/4r3/8/8/8/8/4B3/4K3 w - - 0 1")

        assertFalse(game.move("Bd3".asMove()!!))
        assertTrue(game.isWhiteTurn)
    }

    @Test
    fun `illegal move is rejected and turn does not change`() {
        val game = newGame()

        assertFalse(game.move("e5".asMove()!!))
        assertTrue(game.isWhiteTurn)
        assertNull(game.piece("e5"))
    }

    @Test
    fun `available moves in initial position`() {
        val game = newGame()

        assertEquals(20, game.availableMoves().size)
        assertEquals(2, game.availableMoves("e2".asSquare()).size)
        assertEquals(2, game.availableMoves("g1".asSquare()).size)
        assertTrue(game.availableMoves("e1".asSquare()).isEmpty())
        assertTrue(game.availableMoves("e7".asSquare()).isEmpty())
    }

    @Test
    fun `both sides castle`() {
        val game = newGame("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")

        game.play("O-O", "O-O-O")

        assertEquals(Piece(Piece.Type.King, Piece.Color.White), game.piece("g1"))
        assertEquals(Piece(Piece.Type.Rook, Piece.Color.White), game.piece("f1"))
        assertEquals(Piece(Piece.Type.King, Piece.Color.Black), game.piece("c8"))
        assertEquals(Piece(Piece.Type.Rook, Piece.Color.Black), game.piece("d8"))
    }

    @Test
    fun `castling is not allowed after king moved`() {
        val game = newGame("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")

        game.play("Ke2", "Ke7", "Ke1", "Ke8")

        assertFalse(game.move("O-O".asMove()!!))
        assertFalse(game.move("O-O-O".asMove()!!))
    }

    @Test
    fun `castling is not allowed after rook moved`() {
        val game = newGame("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")

        game.play("Rh2", "Rh7", "Rh1", "Rh8")

        assertFalse(game.move("O-O".asMove()!!))
        assertTrue(game.move("O-O-O".asMove()!!))
    }

    @Test
    fun `castling is not allowed through attacked square`() {
        val game = newGame("5r1k/8/8/8/8/8/8/4K2R w K - 0 1")

        assertFalse(game.move("O-O".asMove()!!))
    }

    @Test
    fun `castling is not allowed while in check`() {
        val game = newGame("4r2k/8/8/8/8/8/8/R3K2R w KQ - 0 1")

        assertFalse(game.move("O-O".asMove()!!))
        assertFalse(game.move("O-O-O".asMove()!!))
    }

    @Test
    fun `castling is not allowed with piece in between`() {
        val game = newGame("4k3/8/8/8/8/8/8/RN2K2R w KQ - 0 1")

        assertFalse(game.move("O-O-O".asMove()!!))
        assertTrue(game.move("O-O".asMove()!!))
    }

    @Test
    fun `en passant capture removes the pawn`() {
        val game = newGame()

        game.play("e4", "a6", "e5", "d5", "exd6")

        assertNull(game.piece("d5"))
        assertEquals(Piece(Piece.Type.Pawn, Piece.Color.White), game.piece("d6"))
    }

    @Test
    fun `en passant capture is among available moves`() {
        val game = newGame("4k3/8/8/8/1p6/8/P7/4K3 w - - 0 1")

        game.play("a4")

        val moves = game.availableMoves("b4".asSquare())
        assertEquals(2, moves.size)
        assertEquals(1, moves.count { it.isCapture == true })
        game.play("bxa3")
        assertNull(game.piece("a4"))
        assertEquals(Piece(Piece.Type.Pawn, Piece.Color.Black), game.piece("a3"))
    }

    @Test
    fun `piece moving to en passant square does not remove pawn`() {
        val game = newGame("4k3/8/8/8/3p2n1/8/4P3/4K3 w - - 0 1")

        game.play("e4", "Ne3")

        assertEquals(Piece(Piece.Type.Pawn, Piece.Color.White), game.piece("e4"))
        assertEquals(Piece(Piece.Type.Knight, Piece.Color.Black), game.piece("e3"))
    }

    @Test
    fun `en passant is only available immediately`() {
        val game = newGame()

        game.play("e4", "a6", "e5", "d5", "h3", "h6")

        assertFalse(game.move("exd6".asMove()!!))
    }

    @Test
    fun `pawn promotes to queen`() {
        val game = newGame("8/P6k/8/8/8/8/8/K7 w - - 0 1")

        game.play("a8=Q")

        assertEquals(Piece(Piece.Type.Queen, Piece.Color.White), game.piece("a8"))
        assertNull(game.piece("a7"))
    }

    @Test
    fun `pawn promotes with capture to knight`() {
        val game = newGame("1r5k/P7/8/8/8/8/8/K7 w - - 0 1")

        game.play("axb8=N")

        assertEquals(Piece(Piece.Type.Knight, Piece.Color.White), game.piece("b8"))
    }

    @Test
    fun `black pawn promotes`() {
        val game = newGame("7k/8/8/8/8/8/p7/6K1 b - - 0 1")

        game.play("a1=R")

        assertEquals(Piece(Piece.Type.Rook, Piece.Color.Black), game.piece("a1"))
    }

    @Test
    fun `full pgn game is replayed without illegal moves`() {
        val pgn = """
            1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 {This opening is called the Ruy Lopez.}
            4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Nb8 10. d4 Nbd7
            11. c4 c6 12. cxb5 axb5 13. Nc3 Bb7 14. Bg5 b4 15. Nb1 h6 16. Bh4 c5 17. dxe5
            Nxe4 18. Bxe7 Qxe7 19. exd6 Qf6 20. Nbd2 Nxd6 21. Nc4 Nxc4 22. Bxc4 Nb6
            23. Ne5 Rae8 24. Bxf7+ Rxf7 25. Nxf7 Rxe1+ 26. Qxe1 Kxf7 27. Qe3 Qg5 28. Qxg5
            hxg5 29. b3 Ke6 30. a3 Kd6 31. axb4 cxb4 32. Ra5 Nd5 33. f3 Bc8 34. Kf2 Bf5
            35. Ra7 g6 36. Ra6+ Kc5 37. Ke1 Nf4 38. g3 Nxh3 39. Kd2 Kb5 40. Rd6 Kc5 41. Ra6
            Nf2 42. g4 Bd3 43. Re6
        """.trimIndent()

        val moves = PgnParser.parse(pgn).moves
        val game = newGame()
        moves.forEachIndexed { index, move ->
            assertTrue(game.move(move), "ply ${index + 1}: $move")
        }

        assertEquals(85, moves.size)
        assertFalse(game.isGameOver)
    }

    @Test
    fun `invalid fen is rejected`() {
        assertNull(Game.create("not a fen"))
    }

    @Test
    fun `moves and squares have notation`() {
        assertEquals("O-O", "0-0".asMove().toString())
        assertEquals("O-O-O", "O-O-O".asMove().toString())
        assertEquals("e4", "e4".asSquare().toString())
        assertNull("i9".asSquare())
        assertNull("e".asSquare())
        assertNull("".asMove())
        assertNull("exd".asMove())
        assertNull("e8=K".asMove())
        assertNull("Ne8=Q".asMove())
        assertNull("e4=Q".asMove())
    }

    @Test
    fun `move created from squares is castle when king moves two squares`() {
        val king = Piece(Piece.Type.King, Piece.Color.White)

        assertEquals(
            Move.CastleMove(Move.CastleMove.CastleType.Short),
            Move.create(king, "e1".asSquare()!!, "g1".asSquare()!!)
        )
        assertEquals(
            Move.CastleMove(Move.CastleMove.CastleType.Long),
            Move.create(king, "e1".asSquare()!!, "c1".asSquare()!!)
        )
    }

    @Test
    fun `move created from squares can be played`() {
        val game = newGame()
        val pawn = assertNotNull(game.piece("e2"))

        assertTrue(game.move(Move.create(pawn, "e2".asSquare()!!, "e4".asSquare()!!)))
        assertEquals(pawn, game.piece("e4"))
        assertFalse(game.isWhiteTurn)
    }

    @Test
    fun `square colors follow the board`() {
        assertFalse("a1".asSquare()!!.isLight)
        assertTrue("h1".asSquare()!!.isLight)
    }

    private fun assertEquals(expectedFen: String, actualFen: String) {
        kotlin.test.assertEquals(expectedFen, actualFen)
    }
}
