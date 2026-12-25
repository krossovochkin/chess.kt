package com.krossovochkin.chesskt

import com.krossovochkin.chesskt.Square.Companion.asSquare
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess

private const val URL = "https://chess-api.com/v1"

// shallow and short search: opponent is weak and cheap
private const val DEPTH = 5
private const val MAX_THINKING_TIME_MS = 10
private const val TIMEOUT_MS = 10_000L

private val moveRegex = Regex(""""move"\s*:\s*"([a-h][1-8][a-h][1-8][qrbn]?)"""")

internal class Opponent {

    private val client = HttpClient {
        install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS }
    }

    suspend fun nextMove(game: Game): Move? {
        val response = client.post(URL) {
            contentType(ContentType.Application.Json)
            setBody("""{"fen":"${game.fen}","depth":$DEPTH,"maxThinkingTime":$MAX_THINKING_TIME_MS}""")
        }
        if (!response.status.isSuccess()) return null

        val uci = moveRegex.find(response.bodyAsText())?.groupValues?.get(1) ?: return null
        val from = uci.substring(0, 2).asSquare() ?: return null
        val to = uci.substring(2, 4).asSquare() ?: return null
        val piece = game.getPiece(from) ?: return null
        val promotionPiece = when (uci.getOrNull(4)) {
            'q' -> Piece.Type.Queen
            'r' -> Piece.Type.Rook
            'b' -> Piece.Type.Bishop
            'n' -> Piece.Type.Knight
            else -> null
        }
        return Move.create(piece, from, to, promotionPiece)
    }

    fun close() = client.close()
}
