package com.krossovochkin.chesskt.delegate

import com.krossovochkin.chesskt.*
import com.krossovochkin.chesskt.Board

internal class AttackStateDelegate(
    private val moveDelegateProvider: () -> MoveDelegate
) {
    private val moveDelegate by lazy { moveDelegateProvider() }
    private val tempBoard = Board()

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
        val kingSquares = board.findSquares(Piece(Piece.Type.King, color))
        check(kingSquares.size == 1)

        return isSquareUnderAttack(
            board = board,
            square = kingSquares.first(),
            color = color.invert(),
        )
    }

    /**
     * Same as [getSquareAttackState] but stops on the first attacker and does not build the reason.
     */
    private fun isSquareUnderAttack(
        board: Board,
        square: Square,
        color: Piece.Color,
    ): Boolean {
        board.forEachPiece(color) { fromSquare, piece ->
            val isMoveAvailable = moveDelegate.checkMove(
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
            ) is MoveResult.Success
            // promotion is possible only for pawns
            if (isMoveAvailable || piece.type == Piece.Type.Pawn && moveDelegate.checkMove(
                    board = board,
                    tempBoard = tempBoard,
                    move = Move.PromotionMove(
                        fromFile = fromSquare.file,
                        toFile = square.file,
                        toRank = square.rank,
                        promotionPiece = Piece.Type.Queen,
                        isCapture = null
                    ),
                    color = color,
                ) is MoveResult.Success
            ) {
                return true
            }
        }
        return false
    }

    sealed class SquareAttackState {
        object NotAttacked : SquareAttackState()

        data class UnderAttack(
            val reason: String,
        ) : SquareAttackState()
    }
}
