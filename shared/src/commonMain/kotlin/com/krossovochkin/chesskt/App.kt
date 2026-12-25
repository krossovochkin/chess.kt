package com.krossovochkin.chesskt

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import chesskt.shared.generated.resources.*
import kotlin.coroutines.cancellation.CancellationException
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

private data class Config(
    val theme: BoardTheme,
    val cellSize: Dp,
) {
    data class BoardTheme(
        val lightColor: Color,
        val darkColor: Color,
    )
}

@Composable
@Preview
fun App() {
    MaterialTheme {
        val opponent = remember { Opponent() }
        DisposableEffect(opponent) { onDispose { opponent.close() } }

        var gameNumber by remember { mutableStateOf(0) }
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            // new key drops the whole game state, including a pending opponent request
            key(gameNumber) {
                Game(
                    playerColor = if (gameNumber % 2 == 0) Piece.Color.White else Piece.Color.Black,
                    opponent = opponent,
                    onNewGame = { gameNumber++ },
                )
            }
        }
    }
}

@Composable
private fun Game(
    playerColor: Piece.Color,
    opponent: Opponent,
    onNewGame: () -> Unit,
) {
    fun Game.getPieces(): Map<Square, Piece> {
        val map = mutableMapOf<Square, Piece>()
        for (rank in 0 until 8) {
            for (file in 0 until 8) {
                val square = Square(file = file, rank = rank)
                val piece = this.getPiece(square)
                if (piece != null) {
                    map[square] = piece
                }
            }
        }
        return map
    }

    val game = remember { Game.create()!! }
    var pieces: Map<Square, Piece> by remember { mutableStateOf(game.getPieces()) }
    var pendingMoveData: MoveData? by remember { mutableStateOf(null) }
    var isResigned by remember { mutableStateOf(false) }
    var isOpponentFailed by remember { mutableStateOf(false) }

    val flipped = playerColor == Piece.Color.Black
    fun isPlayerTurn() = game.isWhiteTurn == (playerColor == Piece.Color.White)

    fun invokeMove(moveData: MoveData) {
        if (isResigned || !isPlayerTurn()) return
        if (moveData.requiresPromotion) {
            pendingMoveData = moveData
        } else {
            pendingMoveData = null
            game.move(
                with(moveData) {
                    Move.create(
                        piece = piece,
                        from = fromSquare,
                        to = toSquare,
                        promotionPiece = promotionPiece,
                    )
                }
            ).also { isMoved -> if (isMoved) pieces = game.getPieces() }
        }
    }

    // `pieces` changes after every move, so these are re-read after every move
    val isFinished = pieces.isNotEmpty() && (isResigned || game.isGameOver)
    val isOpponentTurn = !isFinished && !isPlayerTurn()

    LaunchedEffect(pieces, isOpponentTurn, isOpponentFailed) {
        if (!isOpponentTurn || isOpponentFailed) return@LaunchedEffect
        val move = try {
            opponent.nextMove(game)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (move != null && game.move(move)) {
            pieces = game.getPieces()
        } else {
            isOpponentFailed = true
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // controls below are measured first, the board takes the full width if the rest of height allows
        BoxWithConstraints(modifier = Modifier.weight(1f, fill = false)) {
            val config = Config(
                theme = Config.BoardTheme(
                    lightColor = Color(0xFFF0D9B5),
                    darkColor = Color(0xFFB58863),
                ),
                cellSize = minOf(maxWidth, maxHeight) / 8,
            )
            Box(modifier = Modifier.size(config.cellSize * 8)) {
                Board(config = config)
                Pieces(
                    config = config,
                    pieces = pieces,
                    flipped = flipped,
                    onMove = { piece, fromSquare, toSquare ->
                        invokeMove(MoveData(piece, fromSquare, toSquare, null))
                    }
                )
                if (!isFinished) {
                    PromotionSelector(config, pendingMoveData) { invokeMove(it) }
                } else {
                    Message(resultMessage(game, playerColor, isResigned))
                }
            }
        }
        Text(
            when {
                isFinished -> "Game over"
                isOpponentFailed -> "Opponent is unavailable"
                isOpponentTurn -> "Opponent is thinking..."
                game.isCheck -> "Check!"
                else -> "Your turn"
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onNewGame) { Text("New game") }
            Button(
                onClick = {
                    pendingMoveData = null
                    isResigned = true
                },
                enabled = !isFinished,
            ) { Text("Resign") }
            if (isOpponentFailed && !isFinished) {
                Button(onClick = { isOpponentFailed = false }) { Text("Retry") }
            }
        }
    }
}

private fun resultMessage(game: Game, playerColor: Piece.Color, isResigned: Boolean): String {
    return when {
        isResigned -> "You resigned"
        game.isCheckmate ->
            if (game.winner == playerColor) "Checkmate! You win" else "Checkmate! You lose"
        game.isStalemate -> "Draw: stalemate"
        game.isThreefoldRepetition -> "Draw: threefold repetition"
        game.isInsufficientMaterial -> "Draw: insufficient material"
        else -> "Draw: fifty-move rule"
    }
}

@Composable
private fun Message(text: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(elevation = 8.dp) {
            Text(text = text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.h6)
        }
    }
}

private data class MoveData(
    val piece: Piece,
    val fromSquare: Square,
    val toSquare: Square,
    val promotionPiece: Piece.Type?
) {
    val requiresPromotion: Boolean
        get() {
            if (piece.type == Piece.Type.Pawn) {
                val promotionRank = when (piece.color) {
                    Piece.Color.White -> 7
                    Piece.Color.Black -> 0
                }
                if (toSquare.rank == promotionRank) {
                    return promotionPiece == null
                }
            }
            return false
        }
}

@Composable
private fun PromotionSelector(config: Config, promotionData: MoveData?, onSelected: (MoveData) -> Unit) {
    if (promotionData != null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.background(Color.LightGray)
                    .padding(8.dp),
            ) {
                listOf(Piece.Type.Rook, Piece.Type.Knight, Piece.Type.Bishop, Piece.Type.Queen)
                    .forEach { type ->
                        val piece = Piece(type, promotionData.piece.color)
                        Image(
                            modifier = Modifier
                                .width(config.cellSize).height(config.cellSize)
                                .clickable {
                                    onSelected(promotionData.copy(promotionPiece = type))
                                },
                            painter = painterResource(piece.drawableResource),
                            contentDescription = piece.contentDescription
                        )
                    }
            }
        }
    }
}

@Composable
private fun Board(config: Config) {
    Column {
        for (rank in 0 until 8) {
            Row {
                for (file in 0 until 8) {
                    Surface(
                        modifier = Modifier.width(config.cellSize).height(config.cellSize),
                        color = if ((rank + file) % 2 == 0) config.theme.lightColor else config.theme.darkColor
                    ) {}
                }
            }
        }
    }
}

@Composable
private inline fun Pieces(
    config: Config,
    pieces: Map<Square, Piece>,
    flipped: Boolean,
    crossinline onMove: (piece: Piece, fromSquare: Square, toSquare: Square) -> Unit
) {
    Column {
        for (rank in if (flipped) 0..7 else 7 downTo 0) {
            Row {
                for (file in if (flipped) 7 downTo 0 else 0..7) {
                    val square = Square(file = file, rank = rank)
                    val piece = pieces[square]
                    if (piece != null) {
                        Piece(config, piece, square, flipped) { fromSquare, toSquare ->
                            onMove(piece, fromSquare, toSquare)
                        }
                    } else {
                        Box(modifier = Modifier.width(config.cellSize).height(config.cellSize))
                    }
                }
            }
        }
    }
}

@Composable
private inline fun Piece(
    config: Config,
    piece: Piece,
    square: Square,
    flipped: Boolean,
    crossinline onMove: (fromSquare: Square, toSquare: Square) -> Unit,
) {
    var offsetPx by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier.width(config.cellSize).height(config.cellSize)
            .offset { IntOffset(offsetPx.x.roundToInt(), offsetPx.y.roundToInt()) }
            .pointerInput(piece, square, config.cellSize) {
                detectDragGestures(
                    onDragEnd = {
                        val cellDiffX = (offsetPx.x / config.cellSize.toPx()).roundToInt()
                        val cellDiffY = (offsetPx.y / config.cellSize.toPx()).roundToInt()

                        val direction = if (flipped) -1 else 1

                        runCatching {
                            Square(
                                file = square.file + direction * cellDiffX,
                                rank = square.rank - direction * cellDiffY,
                            )
                        }.getOrNull()?.let { toSquare ->
                            onMove(square, toSquare)
                        }

                        offsetPx = Offset.Zero
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx += dragAmount
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            modifier = Modifier.width(config.cellSize).height(config.cellSize),
            painter = painterResource(piece.drawableResource),
            contentDescription = piece.contentDescription
        )
    }
}

private val Piece.drawableResource: DrawableResource
    get() = when (color) {
        Piece.Color.White -> when (type) {
            Piece.Type.Pawn -> Res.drawable.piece_white_pawn
            Piece.Type.Knight -> Res.drawable.piece_white_knight
            Piece.Type.Bishop -> Res.drawable.piece_white_bishop
            Piece.Type.Rook -> Res.drawable.piece_white_rook
            Piece.Type.Queen -> Res.drawable.piece_white_queen
            Piece.Type.King -> Res.drawable.piece_white_king
        }
        Piece.Color.Black -> when (type) {
            Piece.Type.Pawn -> Res.drawable.piece_black_pawn
            Piece.Type.Knight -> Res.drawable.piece_black_knight
            Piece.Type.Bishop -> Res.drawable.piece_black_bishop
            Piece.Type.Rook -> Res.drawable.piece_black_rook
            Piece.Type.Queen -> Res.drawable.piece_black_queen
            Piece.Type.King -> Res.drawable.piece_black_king
        }
    }

private val Piece.contentDescription: String
    get() = "${color.toString().lowercase()} ${type.toString().lowercase()}"
