package com.krossovochkin.chesskt.delegate

import com.krossovochkin.chesskt.Move
import com.krossovochkin.chesskt.Piece

class HalfMoveCountDelegate(
    currentMove: Int,
) {

    var currentMove: Int = currentMove
        private set

    fun update(move: Move) {
        when {
            move.isCapture == true -> {
                currentMove = 0
            }
            move is Move.GeneralMove && move.piece == Piece.Type.Pawn -> {
                currentMove = 0
            }
            move is Move.PromotionMove -> {
                currentMove = 0
            }
            else -> {
                currentMove++
            }
        }
    }

    fun check(): Boolean {
        return currentMove >= FIFTY_MOVES_HALF_MOVE_COUNT
    }

    private companion object {
        // fifty moves rule: fifty moves by each side, which is one hundred half-moves
        const val FIFTY_MOVES_HALF_MOVE_COUNT = 100
    }
}
