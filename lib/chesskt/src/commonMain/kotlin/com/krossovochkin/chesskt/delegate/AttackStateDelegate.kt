package com.krossovochkin.chesskt.delegate

import com.krossovochkin.chesskt.*
import com.krossovochkin.chesskt.Board

internal class AttackStateDelegate(
    private val moveDelegateProvider: () -> MoveDelegate
) {
    private val moveDelegate by lazy { moveDelegateProvider() }
    private val tempBoard = Board()

    private companion object {
        val KNIGHT_FILE_STEPS = intArrayOf(1, 2, 2, 1, -1, -2, -2, -1)
        val KNIGHT_RANK_STEPS = intArrayOf(2, 1, -1, -2, -2, -1, 1, 2)

        // first four are straight, last four are diagonal
        val DIRECTION_FILE_STEPS = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1)
        val DIRECTION_RANK_STEPS = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
    }

    fun getKingAttackState(
        board: Board,
        color: Piece.Color,
    ): SquareAttackState {
        val kingSquares =
            board.findPiecesSquares { it.type == Piece.Type.King && it.color == color }
        check(kingSquares.size == 1)
        val kingSquare = kingSquares.keys.first()

        return getSquareAttackState(
            board = board,
            square = kingSquare,
            color = color.invert(),
        )
    }

    fun getSquareAttackState(
        board: Board,
        square: Square,
        color: Piece.Color,
    ): SquareAttackState {
        val attackSquares = board
            .findPiecesSquares { it.color == color }
            .filter { (fromSquare, piece) ->
                moveDelegate.checkMove(
                    board = board,
                    tempBoard = tempBoard,
                    move = Move.GeneralMove(
                        piece = piece.type,
                        fromFile = fromSquare.file,
                        fromRank = fromSquare.rank,
                        toFile = square.file,
                        toRank = square.rank,
                        isCapture = null
                    ),
                    color = color,
                ) is MoveResult.Success || moveDelegate.checkMove(
                    board = board,
                    tempBoard = tempBoard,
                    move = Move.PromotionMove(
                        fromFile = fromSquare.file,
                        toFile = square.file,
                        toRank = square.rank,
                        // no need to check all promotion pieces
                        // if possible to promote, then doesn't matter to what piece
                        promotionPiece = Piece.Type.Queen,
                        isCapture = null
                    ),
                    color = color,
                ) is MoveResult.Success
            }

        return if (attackSquares.isEmpty()) {
            SquareAttackState.NotAttacked
        } else {
            SquareAttackState.UnderAttack("square $square under attack by ${attackSquares.keys.joinToString()}")
        }
    }

    fun isKingUnderAttack(
        board: Board,
        color: Piece.Color,
    ): Boolean {
        return isSquareAttacked(
            board = board,
            square = board.findKing(color),
            by = color.invert(),
        )
    }

    /**
     * Looks at the squares from which the given square can be attacked,
     * without simulating moves or copying the board.
     * Pinned pieces still attack, as for check detection only the attack matters.
     */
    private fun isSquareAttacked(
        board: Board,
        square: Square,
        by: Piece.Color,
    ): Boolean {
        val file = square.file
        val rank = square.rank

        // pawns attack forward diagonally, so attacker stands one rank behind the target
        val pawnRank = if (by == Piece.Color.White) rank - 1 else rank + 1
        if (pawnRank in 0..7) {
            if (file > 0 && board.isPawn(file - 1, pawnRank, by)) return true
            if (file < 7 && board.isPawn(file + 1, pawnRank, by)) return true
        }

        for (i in KNIGHT_FILE_STEPS.indices) {
            val f = file + KNIGHT_FILE_STEPS[i]
            val r = rank + KNIGHT_RANK_STEPS[i]
            if (f in 0..7 && r in 0..7) {
                val piece = board.get(f, r)
                if (piece != null && piece.color == by && piece.type == Piece.Type.Knight) {
                    return true
                }
            }
        }

        for (i in DIRECTION_FILE_STEPS.indices) {
            val isDiagonal = i >= 4
            var f = file + DIRECTION_FILE_STEPS[i]
            var r = rank + DIRECTION_RANK_STEPS[i]
            var distance = 1
            while (f in 0..7 && r in 0..7) {
                val piece = board.get(f, r)
                if (piece != null) {
                    if (piece.color == by) {
                        when (piece.type) {
                            Piece.Type.Queen -> return true
                            Piece.Type.Rook -> if (!isDiagonal) return true
                            Piece.Type.Bishop -> if (isDiagonal) return true
                            Piece.Type.King -> if (distance == 1) return true
                            else -> Unit
                        }
                    }
                    break
                }
                f += DIRECTION_FILE_STEPS[i]
                r += DIRECTION_RANK_STEPS[i]
                distance++
            }
        }
        return false
    }

    private fun Board.isPawn(file: Int, rank: Int, color: Piece.Color): Boolean {
        val piece = get(file, rank)
        return piece != null && piece.type == Piece.Type.Pawn && piece.color == color
    }

    sealed class SquareAttackState {
        object NotAttacked : SquareAttackState()

        data class UnderAttack(
            val reason: String,
        ) : SquareAttackState()
    }
}
