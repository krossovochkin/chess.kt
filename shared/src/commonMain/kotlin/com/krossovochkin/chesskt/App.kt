package com.krossovochkin.chesskt

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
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
        var playerColor by remember { mutableStateOf(Piece.Color.White) }
        var startFen: String? by remember { mutableStateOf(null) }
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            // new key drops the whole game state, including a pending opponent request
            key(gameNumber) {
                Game(
                    startFen = startFen,
                    playerColor = playerColor,
                    opponent = opponent,
                    onNewGame = {
                        startFen = null
                        playerColor = playerColor.invert()
                        gameNumber++
                    },
                    onLoadFen = { fen ->
                        val loaded = Game.create(fen)
                        if (loaded != null) {
                            startFen = fen
                            // player continues with the side to move
                            playerColor = if (loaded.isWhiteTurn) Piece.Color.White else Piece.Color.Black
                            gameNumber++
                        }
                        loaded != null
                    },
                )
            }
        }
    }
}

@Composable
private fun Game(
    startFen: String?,
    playerColor: Piece.Color,
    opponent: Opponent,
    onNewGame: () -> Unit,
    onLoadFen: (String) -> Boolean,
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

    val game = remember { startFen?.let { Game.create(it) } ?: Game.create()!! }
    var pieces: Map<Square, Piece> by remember { mutableStateOf(game.getPieces()) }
    var pendingMoveData: MoveData? by remember { mutableStateOf(null) }
    var isResigned by remember { mutableStateOf(false) }
    var isOpponentFailed by remember { mutableStateOf(false) }
    var opponentError: String? by remember { mutableStateOf(null) }
    var selectedSquare: Square? by remember { mutableStateOf(null) }
    var lastMove: Pair<Square, Square>? by remember { mutableStateOf(null) }
    var isFenDialogShown by remember { mutableStateOf(false) }

    val flipped = playerColor == Piece.Color.Black
    fun isPlayerTurn() = game.isWhiteTurn == (playerColor == Piece.Color.White)
    fun canPlay() = !isResigned && !game.isGameOver && isPlayerTurn()
    fun targetsFrom(from: Square) = game.availableMoves(from).map { it.squares(playerColor).second }.toSet()

    fun invokeMove(moveData: MoveData) {
        if (!canPlay() || moveData.toSquare !in targetsFrom(moveData.fromSquare)) return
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
            ).also { isMoved ->
                if (isMoved) {
                    lastMove = moveData.fromSquare to moveData.toSquare
                    pieces = game.getPieces()
                }
            }
        }
    }

    fun onTap(square: Square) {
        if (!canPlay()) return
        pendingMoveData = null
        val from = selectedSquare
        if (game.getPiece(square)?.color == playerColor) {
            selectedSquare = square.takeIf { it != from }
        } else if (from != null) {
            selectedSquare = null
            game.getPiece(from)?.let { invokeMove(MoveData(it, from, square, null)) }
        }
    }

    // `pieces` changes after every move, so these are re-read after every move
    // a position loaded from FEN can be already over, the library reports the result only after a move
    val hasNoMoves = remember(pieces) { game.availableMoves().isEmpty() }
    val isFinished = isResigned || game.isGameOver || hasNoMoves
    val isOpponentTurn = !isFinished && !isPlayerTurn()

    LaunchedEffect(pieces, isOpponentTurn, isOpponentFailed) {
        if (!isOpponentTurn || isOpponentFailed) return@LaunchedEffect
        val fen = game.fen
        // applying the move is inside too: an uncaught exception would freeze the whole UI
        try {
            val color = if (game.isWhiteTurn) Piece.Color.White else Piece.Color.Black
            val move = checkNotNull(opponent.nextMove(game)) { "no move in response" }
            check(game.move(move)) { "illegal move $move" }
            lastMove = move.squares(color)
            pieces = game.getPieces()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            println("Opponent failed, fen: $fen, error: ${e.stackTraceToString()}")
            opponentError = "${e.message}\n$fen"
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
            val selected = selectedSquare.takeIf { !isFinished && !isOpponentTurn }
            val targets = remember(pieces, selected) { selected?.let { targetsFrom(it) } ?: emptySet() }
            Box(
                modifier = Modifier.size(config.cellSize * 8)
                    .pointerInput(config.cellSize) {
                        detectTapGestures { offset ->
                            val column = (offset.x / config.cellSize.toPx()).toInt().coerceIn(0, 7)
                            val row = (offset.y / config.cellSize.toPx()).toInt().coerceIn(0, 7)
                            onTap(
                                Square(
                                    file = if (flipped) 7 - column else column,
                                    rank = if (flipped) row else 7 - row,
                                )
                            )
                        }
                    }
            ) {
                Board(
                    config = config,
                    pieces = pieces,
                    flipped = flipped,
                    lastMove = lastMove,
                    selected = selected,
                    targets = targets,
                )
                Pieces(
                    config = config,
                    pieces = pieces,
                    flipped = flipped,
                    onDragStart = { square ->
                        if (canPlay() && game.getPiece(square)?.color == playerColor) {
                            pendingMoveData = null
                            selectedSquare = square
                        }
                    },
                    onMove = { piece, fromSquare, toSquare ->
                        // dropping the piece back keeps it selected for a tap move
                        if (fromSquare != toSquare) {
                            selectedSquare = null
                            invokeMove(MoveData(piece, fromSquare, toSquare, null))
                        }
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
                isOpponentFailed -> "Opponent failed: $opponentError"
                isOpponentTurn -> "Opponent is thinking..."
                game.isCheck -> "Check!"
                else -> "Your turn"
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onClick = onNewGame) { Text("New game") }
            Button(
                onClick = {
                    pendingMoveData = null
                    isResigned = true
                },
                enabled = !isFinished,
            ) { Text("Resign") }
            Button(onClick = { isFenDialogShown = true }) { Text("FEN") }
            if (isOpponentFailed && !isFinished) {
                Button(onClick = { isOpponentFailed = false }) { Text("Retry") }
            }
        }
    }

    if (isFenDialogShown) {
        FenDialog(
            currentFen = game.fen,
            onLoad = onLoadFen,
            onDismiss = { isFenDialogShown = false },
        )
    }
}

private fun resultMessage(game: Game, playerColor: Piece.Color, isResigned: Boolean): String {
    return when {
        isResigned -> "You resigned"
        game.isCheckmate ->
            if (game.winner == playerColor) "Checkmate! You win" else "Checkmate! You lose"
        // loaded position without available moves
        !game.isGameOver -> when {
            !game.isCheck -> "Draw: stalemate"
            game.isWhiteTurn == (playerColor == Piece.Color.White) -> "Checkmate! You lose"
            else -> "Checkmate! You win"
        }
        game.isStalemate -> "Draw: stalemate"
        game.isThreefoldRepetition -> "Draw: threefold repetition"
        game.isInsufficientMaterial -> "Draw: insufficient material"
        else -> "Draw: fifty-move rule"
    }
}

@Composable
private fun FenDialog(
    currentFen: String,
    onLoad: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    // prefilled with the current position, so it can be copied
    var fen by remember { mutableStateOf(currentFen) }
    var isInvalid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("FEN") },
        text = {
            Column {
                OutlinedTextField(
                    value = fen,
                    onValueChange = {
                        fen = it
                        isInvalid = false
                    },
                    isError = isInvalid,
                )
                if (isInvalid) {
                    Text("Invalid FEN", color = MaterialTheme.colors.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { isInvalid = !onLoad(fen.trim()) }) { Text("Load") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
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
private fun Board(
    config: Config,
    pieces: Map<Square, Piece>,
    flipped: Boolean,
    lastMove: Pair<Square, Square>?,
    selected: Square?,
    targets: Set<Square>,
) {
    Column {
        for (rank in if (flipped) 0..7 else 7 downTo 0) {
            Row {
                for (file in if (flipped) 7 downTo 0 else 0..7) {
                    val square = Square(file = file, rank = rank)
                    Box(
                        modifier = Modifier.size(config.cellSize)
                            .background(if (square.isLight) config.theme.lightColor else config.theme.darkColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (square == lastMove?.first || square == lastMove?.second) {
                            Box(Modifier.fillMaxSize().background(lastMoveColor))
                        }
                        if (square == selected) {
                            Box(Modifier.fillMaxSize().background(selectedColor))
                        }
                        if (square in targets) {
                            if (square in pieces) {
                                Box(Modifier.fillMaxSize().border(config.cellSize / 12, targetColor, CircleShape))
                            } else {
                                Box(Modifier.size(config.cellSize / 3).background(targetColor, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

private val lastMoveColor = Color(0x669BC700)
private val selectedColor = Color(0x8014551E)
private val targetColor = Color(0x6614551E)

private fun Move.squares(color: Piece.Color): Pair<Square, Square> {
    return when (this) {
        is Move.GeneralMove ->
            Square(file = fromFile!!, rank = fromRank!!) to Square(file = toFile, rank = toRank)
        is Move.PromotionMove ->
            Square(file = fromFile!!, rank = if (toRank == 7) 6 else 1) to Square(file = toFile, rank = toRank)
        is Move.CastleMove -> {
            val rank = if (color == Piece.Color.White) 0 else 7
            val toFile = if (type == Move.CastleMove.CastleType.Short) 6 else 2
            Square(file = 4, rank = rank) to Square(file = toFile, rank = rank)
        }
    }
}

@Composable
private inline fun Pieces(
    config: Config,
    pieces: Map<Square, Piece>,
    flipped: Boolean,
    crossinline onDragStart: (Square) -> Unit,
    crossinline onMove: (piece: Piece, fromSquare: Square, toSquare: Square) -> Unit
) {
    Column {
        for (rank in if (flipped) 0..7 else 7 downTo 0) {
            Row {
                for (file in if (flipped) 7 downTo 0 else 0..7) {
                    val square = Square(file = file, rank = rank)
                    val piece = pieces[square]
                    if (piece != null) {
                        Piece(
                            config = config,
                            piece = piece,
                            square = square,
                            flipped = flipped,
                            onDragStart = { onDragStart(it) },
                            onMove = { fromSquare, toSquare -> onMove(piece, fromSquare, toSquare) },
                        )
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
    crossinline onDragStart: (Square) -> Unit,
    crossinline onMove: (fromSquare: Square, toSquare: Square) -> Unit,
) {
    var offsetPx by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier.width(config.cellSize).height(config.cellSize)
            .offset { IntOffset(offsetPx.x.roundToInt(), offsetPx.y.roundToInt()) }
            .pointerInput(piece, square, config.cellSize) {
                detectDragGestures(
                    onDragStart = { onDragStart(square) },
                    onDragCancel = { offsetPx = Offset.Zero },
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
