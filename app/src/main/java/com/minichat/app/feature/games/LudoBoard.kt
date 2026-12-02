package com.minichat.app.feature.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * Geometry of the classic 15×15 Ludo board.
 *
 * The database only stores step counters (`-1` in base, `0..50` on the ring, `51..55` in the home
 * lane, `56` home), so the mapping from step → cell lives here and nowhere else. Both the drawing
 * pass and the tap hit-test use it, which keeps the board and the rules in sync.
 */
object LudoGeometry {

    val ring: List<Pair<Int, Int>> = buildList {
        for (c in 1..5) add(6 to c)
        for (r in 5 downTo 0) add(r to 6)
        add(0 to 7)
        for (r in 0..5) add(r to 8)
        for (c in 9..14) add(6 to c)
        add(7 to 14)
        for (c in 14 downTo 9) add(8 to c)
        for (r in 9..14) add(r to 8)
        add(14 to 7)
        for (r in 14 downTo 9) add(r to 6)
        for (c in 5 downTo 0) add(8 to c)
        add(7 to 0)
        add(6 to 0)
    }

    val safeSteps = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val startOffset = mapOf("red" to 0, "green" to 13, "yellow" to 26, "blue" to 39)

    /** Top-left cell of each 6×6 base. */
    val baseCorner = mapOf(
        "red" to (0 to 0),
        "green" to (0 to 9),
        "yellow" to (9 to 9),
        "blue" to (9 to 0),
    )

    val homeLane: Map<String, List<Pair<Int, Int>>> = mapOf(
        "red" to (1..5).map { 7 to it },
        "green" to (1..5).map { it to 7 },
        "yellow" to (13 downTo 9).map { 7 to it },
        "blue" to (13 downTo 9).map { it to 7 },
    )

    /** Absolute ring index for a step of a colour. */
    fun ringIndex(color: String, step: Int): Int {
        val start = startOffset[color] ?: 0
        val raw = (start + step) % 52
        return if (raw < 0) raw + 52 else raw
    }

    fun isSafe(color: String, step: Int): Boolean {
        if (step < 0 || step > 50) return false
        return safeSteps.contains(ringIndex(color, step))
    }

    /** Centre of a token in grid units (row, col), where 1 unit = one board cell. */
    fun tokenCentre(color: String, tokenIndex: Int, step: Int): Pair<Float, Float> {
        if (step < 0) {
            val (br, bc) = baseCorner.getValue(color)
            val dx = if (tokenIndex % 2 == 0) 1.7f else 4.0f
            val dy = if (tokenIndex < 2) 1.7f else 4.0f
            return (br + dy) to (bc + dx)
        }
        if (step >= 56) {
            val angle = when (color) {
                "red" -> 225f; "green" -> 315f; "yellow" -> 45f; else -> 135f
            }
            val rad = Math.toRadians(angle.toDouble())
            val r = 0.9f + tokenIndex * 0.12f
            return (7.5f + kotlin.math.sin(rad).toFloat() * r) to (7.5f + kotlin.math.cos(rad).toFloat() * r)
        }
        if (step >= 51) {
            val lane = homeLane.getValue(color)
            val (r, c) = lane[(step - 51).coerceIn(0, lane.lastIndex)]
            return (r + 0.5f) to (c + 0.5f)
        }
        val (r, c) = ring[ringIndex(color, step)]
        val jitter = 0.14f * (tokenIndex - 1.5f)
        return (r + 0.5f + jitter) to (c + 0.5f + jitter)
    }
}

private val BoardCream = Color(0xFFF7F1E1)
private val BoardLine = Color(0xFFD9CFB5)
private val HomeRed = Color(0xFFE4572E)
private val HomeGreen = Color(0xFF2E9E5B)
private val HomeYellow = Color(0xFFE8B30B)
private val HomeBlue = Color(0xFF2F7FE0)

fun ludoColor(name: String): Color = when (name.lowercase()) {
    "red" -> HomeRed
    "green" -> HomeGreen
    "yellow" -> HomeYellow
    "blue" -> HomeBlue
    else -> Color.Gray
}

/**
 * Draws the board and hit-tests taps on tokens. Tokens include their own step, so the board is a
 * pure function of server state.
 */
@Composable
fun LudoBoard(
    seats: List<String>,
    tokens: Map<String, List<Int>>,
    turnColor: String?,
    myColor: String?,
    interactive: Boolean,
    movableTokens: Set<Int>,
    onTokenTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colours = if (seats.isEmpty()) listOf("red", "green", "yellow", "blue") else seats
    val tokenCentres: List<Triple<String, Int, Pair<Float, Float>>> = colours.flatMap { color ->
        val list = tokens[color] ?: listOf(-1, -1, -1, -1)
        list.mapIndexed { index, step -> Triple(color, index, LudoGeometry.tokenCentre(color, index, step)) }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(tokenCentres, interactive, movableTokens) {
                if (!interactive) return@pointerInput
                detectTapGestures { offset ->
                    val cell = size.width / 15f
                    val tapX = offset.x / cell
                    val tapY = offset.y / cell
                    var best: Pair<Int, Float>? = null
                    tokenCentres.forEach { (color, index, centre) ->
                        if (myColor != null && !color.equals(myColor, ignoreCase = true)) return@forEach
                        if (movableTokens.isNotEmpty() && !movableTokens.contains(index)) return@forEach
                        val distance = hypot(centre.first - tapY, centre.second - tapX)
                        if (distance < 1.1f && (best == null || distance < best!!.second)) {
                            best = index to distance
                        }
                    }
                    best?.let { onTokenTap(it.first) }
                }
            },
    ) {
        val cell = size.width / 15f
        val radius = cell * 0.34f

        drawRect(color = BoardCream, size = Size(size.width, size.height))

        // Bases -----------------------------------------------------------------
        LudoGeometry.baseCorner.forEach { (color, corner) ->
            val (br, bc) = corner
            val tint = ludoColor(color)
            drawRect(
                color = tint.copy(alpha = 0.16f),
                topLeft = Offset(bc * cell, br * cell),
                size = Size(cell * 6, cell * 6),
            )
            drawRect(
                color = tint,
                topLeft = Offset((bc + 0.9f) * cell, (br + 0.9f) * cell),
                size = Size(cell * 4.2f, cell * 4.2f),
                style = Stroke(width = cell * 0.12f),
            )
        }

        // Ring cells ------------------------------------------------------------
        LudoGeometry.ring.forEachIndexed { index, (r, c) ->
            val isSafe = LudoGeometry.safeSteps.contains(index)
            drawRect(
                color = Color.White,
                topLeft = Offset(c * cell + cell * 0.06f, r * cell + cell * 0.06f),
                size = Size(cell * 0.88f, cell * 0.88f),
            )
            if (isSafe) {
                drawCircle(
                    color = HomeYellow.copy(alpha = 0.85f),
                    radius = cell * 0.16f,
                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                )
            } else {
                drawRect(
                    color = BoardLine,
                    topLeft = Offset(c * cell + cell * 0.06f, r * cell + cell * 0.06f),
                    size = Size(cell * 0.88f, cell * 0.88f),
                    style = Stroke(width = cell * 0.06f),
                )
            }
        }

        // Home lanes ------------------------------------------------------------
        LudoGeometry.homeLane.forEach { (color, lane) ->
            lane.forEach { (r, c) ->
                drawRect(
                    color = ludoColor(color),
                    topLeft = Offset(c * cell + cell * 0.06f, r * cell + cell * 0.06f),
                    size = Size(cell * 0.88f, cell * 0.88f),
                )
            }
        }

        // Centre ----------------------------------------------------------------
        drawRect(
            color = Color(0xFF2A2A24),
            topLeft = Offset(cell * 6, cell * 6),
            size = Size(cell * 3, cell * 3),
        )
        drawCircle(
            color = HomeYellow,
            radius = cell * 0.45f,
            center = Offset(cell * 7.5f, cell * 7.5f),
        )

        // Tokens ----------------------------------------------------------------
        tokenCentres.forEach { (color, index, centre) ->
            val centreOffset = Offset(centre.second * cell, centre.first * cell)
            val isMovable = interactive && movableTokens.contains(index) &&
                myColor != null && color.equals(myColor, ignoreCase = true)
            val isTurn = turnColor != null && color.equals(turnColor, ignoreCase = true)
            drawCircle(
                color = Color(0xFF1A1A14).copy(alpha = 0.22f),
                radius = radius * 1.12f,
                center = centreOffset + Offset(cell * 0.05f, cell * 0.07f),
            )
            drawCircle(color = ludoColor(color), radius = radius, center = centreOffset)
            drawCircle(
                color = Color.White,
                radius = radius,
                center = centreOffset,
                style = Stroke(width = cell * 0.07f),
            )
            if (isMovable) {
                drawCircle(
                    color = HomeYellow,
                    radius = radius * 1.35f,
                    center = centreOffset,
                    style = Stroke(width = cell * 0.09f),
                )
            } else if (isTurn) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = radius * 1.28f,
                    center = centreOffset,
                    style = Stroke(width = cell * 0.06f),
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = 0.7f),
                radius = radius * 0.22f,
                center = centreOffset,
            )
        }
    }
}

/** Unicode die face for one to six. */
fun diceGlyph(value: Int?): String = when (value) {
    1 -> "⚀"
    2 -> "⚁"
    3 -> "⚂"
    4 -> "⚃"
    5 -> "⚄"
    6 -> "⚅"
    else -> "🎲"
}
