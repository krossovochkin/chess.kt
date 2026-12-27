package com.krossovochkin.chesskt.mcp

import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequest
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

fun main() {
    // stdout belongs to the protocol, anything else printed there (e.g. by logging) goes to stderr
    val stdout = System.out
    System.setOut(System.err)

    val server = Server(
        Implementation(
            name = "chesskt",
            version = object {}.javaClass.`package`.implementationVersion ?: "dev",
        ),
        ServerOptions(
            capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = false)),
        ),
    )
    server.registerTools()

    val transport = StdioServerTransport(
        input = System.`in`.asSource().buffered(),
        output = stdout.asSink().buffered(),
    )
    runBlocking {
        val session = server.createSession(transport)
        val done = Job()
        session.onClose { done.complete() }
        done.join()
    }
}

private fun Server.registerTools() {
    addTool(
        name = "legal_moves",
        description = "List all legal chess moves (SAN) in the position after the given moves.",
        inputSchema = schema(),
    ) { request ->
        respond {
            val position = request.position()
            buildJsonObject {
                put("turn", position.turn)
                putJsonArray("moves") { position.legalMoves.forEach { add(it) } }
            }
        }
    }
    addTool(
        name = "make_move",
        description = "Validate and play one move. Returns the new state. " +
            "Append the move to 'moves' in later calls.",
        inputSchema = schema(withMove = true),
    ) { request ->
        respond {
            val move = requireNotNull(request.arguments?.get("move")) { "'move' is required" }
            request.position(extra = move.jsonPrimitive.content).toJson()
        }
    }
    addTool(
        name = "get_state",
        description = "Get FEN, side to move, check, checkmate and draw status after the given moves.",
        inputSchema = schema(),
    ) { request ->
        respond { request.position().toJson() }
    }
}

private fun schema(withMove: Boolean = false): ToolSchema {
    return ToolSchema(
        properties = buildJsonObject {
            putJsonObject("fen") {
                put("type", "string")
                put("description", "Starting position in FEN. Omit for the standard initial position.")
            }
            putJsonObject("moves") {
                put("type", "array")
                putJsonObject("items") { put("type", "string") }
                put("description", "All moves played from the starting position, in SAN, e.g. [\"e4\", \"e5\"]")
            }
            if (withMove) {
                putJsonObject("move") {
                    put("type", "string")
                    put("description", "Move to play, in SAN, e.g. \"Nf3\"")
                }
            }
        },
        required = if (withMove) listOf("move") else emptyList(),
    )
}

private fun CallToolRequest.position(extra: String? = null): Position {
    val fen = arguments?.get("fen")?.jsonPrimitive?.content
    val moves = arguments?.get("moves")?.jsonArray.orEmpty()
        .map { it.jsonPrimitive.content }
    return replay(fen, moves + listOfNotNull(extra))
}

private fun Position.toJson(): JsonObject {
    return buildJsonObject {
        put("fen", fen)
        put("turn", turn)
        put("check", isCheck)
        put("checkmate", isCheckmate)
        put("draw", isDraw)
    }
}

private fun respond(block: () -> JsonObject): CallToolResult {
    return try {
        CallToolResult(content = listOf(TextContent(block().toString())))
    } catch (e: IllegalArgumentException) {
        CallToolResult(content = listOf(TextContent(e.message ?: "Invalid input")), isError = true)
    }
}
