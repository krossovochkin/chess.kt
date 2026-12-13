package com.krossovochkin.chesskt

internal class Board {
    private val board: Array<Array<Piece?>> = arrayOf(
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null),
        arrayOf(null, null, null, null, null, null, null, null)
    )

    fun set(square: Square, piece: Piece?) {
        board[square.rank][square.file] = piece
    }

    fun clear(square: Square) {
        set(square, null)
    }

    fun get(square: Square): Piece? {
        return board[square.rank][square.file]
    }

    fun get(file: Int, rank: Int): Piece? {
        return board[rank][file]
    }

    fun copyInto(destination: Board) {
        for (rank in this.board.indices) {
            this.board[rank].copyInto(destination.board[rank])
        }
    }

    fun findFromSquares(
        piece: Piece, move: Move.GeneralMove
    ): List<Square> {
        val fromFile = move.fromFile
        val fromRank = move.fromRank
        var squares: MutableList<Square>? = null
        for (rank in 7 downTo 0) {
            if (fromRank != null && fromRank != rank) {
                continue
            }
            for (file in 0..7) {
                if (fromFile != null && fromFile != file) {
                    continue
                }
                if (board[rank][file] == piece) {
                    val result = squares ?: mutableListOf<Square>().also { squares = it }
                    result.add(Square(file = file, rank = rank))
                }
            }
        }
        return squares ?: emptyList()
    }

    fun findSquares(piece: Piece): List<Square> {
        val squares = mutableListOf<Square>()
        for (rank in 7 downTo 0) {
            for (file in 0..7) {
                if (board[rank][file] == piece) {
                    squares.add(Square(file = file, rank = rank))
                }
            }
        }
        return squares
    }

    fun findKing(color: Piece.Color): Square {
        var kingSquare: Square? = null
        var count = 0
        for (rank in 7 downTo 0) {
            for (file in 0..7) {
                val piece = board[rank][file]
                if (piece != null && piece.type == Piece.Type.King && piece.color == color) {
                    kingSquare = Square(file = file, rank = rank)
                    count++
                }
            }
        }
        check(count == 1)
        return kingSquare!!
    }

    inline fun forEachPiece(color: Piece.Color, action: (Square, Piece) -> Unit) {
        for (rank in 7 downTo 0) {
            for (file in 0..7) {
                val piece = get(file, rank)
                if (piece != null && piece.color == color) {
                    action(Square(file = file, rank = rank), piece)
                }
            }
        }
    }

    inline fun findPiecesSquares(predicate: (Piece) -> Boolean): Map<Square, Piece> {
        val result = mutableMapOf<Square, Piece>()
        for (rank in 7 downTo 0) {
            for (file in 0..7) {
                val square = Square(file = file, rank = rank)
                val pieceOnBoard = get(square)

                if (pieceOnBoard != null && predicate(pieceOnBoard)) {
                    result[square] = pieceOnBoard
                }
            }
        }
        return result
    }
}
