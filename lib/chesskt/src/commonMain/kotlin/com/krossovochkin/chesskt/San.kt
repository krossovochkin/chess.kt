package com.krossovochkin.chesskt

/**
 * Standard Algebraic Notation of the move without check and mate marks, e.g. `Nbd2`, `exd5`, `e8=Q`, `O-O`.
 *
 * @param availableMoves result of [Game.availableMoves] for the whole position, which this move is taken from.
 * Needed to tell apart pieces of the same type that can move to the same square.
 */
fun Move.toSan(availableMoves: List<Move>): String {
    return when (this) {
        is Move.CastleMove -> toString()
        is Move.PromotionMove -> "${pawnSan(fromFile, toFile, toRank)}=${promotionPiece.value}"
        is Move.GeneralMove -> if (piece == Piece.Type.Pawn) {
            pawnSan(fromFile, toFile, toRank)
        } else {
            val capture = if (isCapture == true) "x" else ""
            "${piece.value}${disambiguation(availableMoves)}$capture${Square(toFile, toRank)}"
        }
    }
}

// pawn changes file only when capturing
private fun pawnSan(fromFile: Int?, toFile: Int, toRank: Int): String {
    val capture = if (fromFile != null && fromFile != toFile) "${fromFile.toFileChar()}x" else ""
    return "$capture${Square(toFile, toRank)}"
}

private fun Move.GeneralMove.disambiguation(availableMoves: List<Move>): String {
    val others = availableMoves.filterIsInstance<Move.GeneralMove>().filter {
        it.piece == piece && it.toFile == toFile && it.toRank == toRank &&
            (it.fromFile != fromFile || it.fromRank != fromRank)
    }
    val file = fromFile.toFileChar()?.toString().orEmpty()
    val rank = fromRank.toRankChar()?.toString().orEmpty()
    return when {
        others.isEmpty() -> ""
        others.none { it.fromFile == fromFile } -> file
        others.none { it.fromRank == fromRank } -> rank
        else -> file + rank
    }
}
