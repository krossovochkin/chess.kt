package com.krossovochkin.chesskt.delegate

import com.krossovochkin.chesskt.*
import com.krossovochkin.chesskt.Board
import kotlin.math.abs

internal class MoveAvailabilityDelegate(
    private val moveDelegate: MoveDelegate,
) {

    private val tempBoard = Board()

    fun getAvailableMoves(
        board: Board,
        color: Piece.Color,
        square: Square? = null,
    ): List<Move> {
        if (square != null) {
            return board.getAvailableMovesInternal(color, square)
        }
        val result = mutableListOf<Move>()
        board.forEachPiece(color) { pieceSquare, _ ->
            result += board.getAvailableMovesInternal(color, pieceSquare)
        }
        return result
    }

    /**
     * Same as checking that [getAvailableMoves] is not empty, but stops on the first available move.
     */
    fun hasAvailableMoves(
        board: Board,
        color: Piece.Color,
    ): Boolean {
        board.forEachPiece(color) { pieceSquare, _ ->
            if (board.getAvailableMovesInternal(color, pieceSquare, stopOnFirst = true).isNotEmpty()) {
                return true
            }
        }
        return false
    }

    private fun Board.getAvailableMovesInternal(
        color: Piece.Color,
        square: Square,
        stopOnFirst: Boolean = false,
    ): List<Move> {
        val piece = get(square)
        if (piece == null || piece.color != color) {
            return emptyList()
        }
        val result = mutableListOf<Move>()

        fun tryMove(move: Move): Boolean {
            val moveResult = moveDelegate.moveDryRun(
                board = this,
                move = move,
                color = color,
                tempBoard = tempBoard,
            )
            if (moveResult !is MoveResult.Success) {
                return false
            }
            // move with unknown capture state is replaced with the resolved one
            result += if (move.isCapture == null && move is Move.GeneralMove) moveResult.move else move
            return stopOnFirst
        }

        for (file in 0..7) {
            for (rank in 0..7) {
                // squares that the piece can't reach by its geometry can't be valid moves
                if (!canReach(piece, square, file, rank)) {
                    continue
                }
                val toPiece = get(file, rank)
                val isPawnDiagonalMoveToEmptySquare = piece.type == Piece.Type.Pawn &&
                    square.file != file &&
                    toPiece == null
                val move = Move.GeneralMove(
                    piece = piece.type,
                    fromFile = square.file,
                    fromRank = square.rank,
                    toFile = file,
                    toRank = rank,
                    // for pawn diagonal move to empty square it is not known if it is en passant capture
                    // so move delegate decides
                    isCapture = if (isPawnDiagonalMoveToEmptySquare) null else toPiece != null
                )
                if (tryMove(move)) {
                    return result
                }
            }
        }
        if (piece.type == Piece.Type.King) {
            for (castleType in Move.CastleMove.CastleType.entries) {
                if (tryMove(Move.CastleMove(castleType))) {
                    return result
                }
            }
        }
        if (piece.type == Piece.Type.Pawn) {
            val prePromotionRank = when (color) {
                Piece.Color.White -> 6
                Piece.Color.Black -> 1
            }
            if (square.rank == prePromotionRank) {
                val promotionRank = when (color) {
                    Piece.Color.White -> 7
                    Piece.Color.Black -> 0
                }
                for (promotionPiece in PROMOTION_PIECES) {
                    for (fileDiff in -1..1) {
                        val toFile = square.file + fileDiff
                        if (toFile !in 0..7) {
                            continue
                        }
                        val move = Move.PromotionMove(
                            fromFile = square.file,
                            toFile = toFile,
                            toRank = promotionRank,
                            promotionPiece = promotionPiece,
                            isCapture = null
                        )
                        if (tryMove(move)) {
                            return result
                        }
                    }
                }
            }
        }

        return result
    }

    private companion object {
        val PROMOTION_PIECES =
            listOf(Piece.Type.Rook, Piece.Type.Knight, Piece.Type.Bishop, Piece.Type.Queen)

        fun canReach(piece: Piece, from: Square, toFile: Int, toRank: Int): Boolean {
            val fileDistance = abs(toFile - from.file)
            val rankDiff = toRank - from.rank
            val rankDistance = abs(rankDiff)
            val isDiagonal = fileDistance == rankDistance && fileDistance != 0
            val isStraight = (fileDistance == 0) != (rankDistance == 0)
            return when (piece.type) {
                Piece.Type.Pawn -> {
                    val forward = if (piece.color == Piece.Color.White) rankDiff else -rankDiff
                    fileDistance == 0 && (forward == 1 || forward == 2) ||
                        fileDistance == 1 && forward == 1
                }
                Piece.Type.Knight ->
                    fileDistance == 1 && rankDistance == 2 || fileDistance == 2 && rankDistance == 1
                Piece.Type.Bishop -> isDiagonal
                Piece.Type.Rook -> isStraight
                Piece.Type.Queen -> isDiagonal || isStraight
                Piece.Type.King -> fileDistance <= 1 && rankDistance <= 1 && (fileDistance + rankDistance) != 0
            }
        }
    }
}
