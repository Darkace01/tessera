package dev.tessera.launcher.games

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.random.Random

enum class Turn { Left, Up, Down, Right }

enum class Shade { Soft, Ink, Accent }

enum class GameKind(val title: String, val help: String, val picture: List<String>, val create: (Random) -> DotGame) {
    Pong("Ping pong", "Slide to move your bat", listOf("..aaaa..", "........", ".....#..", "........", "...#....", "........", "..aaaa.."), ::Pong),
    Snake("Snake", "Swipe to turn", listOf("........", ".####...", "....#...", "....#..a", "....##..", "........", "........"), ::Snake),
    Bricks("Bricks", "Slide to move your bat", listOf("##.##.##", ".##.##.#", "........", "...a....", "........", "........", "..aaaa.."), ::Bricks),
    Blocks("Blocks", "Swipe sideways to move, up to turn, down to drop", listOf("...aa...", "....a...", "....a...", "........", "#......#", "##.##.##", "##.#####"), ::Blocks),
    Invaders("Invaders", "Slide to move, firing is automatic", listOf("#.#.#.#.", "########", ".#...#..", "...a....", "........", "...a....", "..aaa..."), ::Invaders),
}

abstract class DotGame(val columns: Int, val rows: Int, lives: Int) {
    var score = 0
        protected set
    var lives = lives
        protected set
    var over = false
        protected set
    open val buttons: List<Turn> = emptyList()

    fun step(seconds: Float) {
        if (!over) advance(seconds.coerceIn(0f, 0.1f))
    }

    protected abstract fun advance(seconds: Float)

    abstract fun draw(plot: (Int, Int, Shade) -> Unit)

    open fun steer(position: Float) {}

    open fun turn(turn: Turn) {}

    protected fun loseLife() {
        lives--
        if (lives <= 0) over = true
    }
}

private const val SERVE_WAIT = 0.8f

private inline fun fine(speed: Float, seconds: Float, move: (Float) -> Unit) {
    val parts = ceil(speed * seconds / 0.5f).toInt().coerceAtLeast(1)
    repeat(parts) { move(seconds / parts) }
}

class Pong(private val random: Random = Random.Default) : DotGame(24, 34, 3) {
    var x = columns / 2f
        private set
    var y = rows / 2f
        private set
    var bat = columns / 2f
        private set
    private var rival = columns / 2f
    private var speed = START
    private var vx = 0f
    private var vy = 0f
    private var wait = 0f

    init {
        serve()
    }

    private fun serve() {
        x = columns / 2f
        y = rows / 2f
        speed = START
        vx = (random.nextFloat() - 0.5f) * speed
        vy = sqrt(speed * speed - vx * vx)
        wait = SERVE_WAIT
    }

    override fun steer(position: Float) {
        bat = (position * columns).coerceIn(HALF, columns - HALF)
    }

    override fun advance(seconds: Float) {
        if (wait > 0) {
            wait -= seconds
            return
        }
        val reach = (8f + score * 0.12f).coerceAtMost(17f) * seconds
        rival = (rival + (x - rival).coerceIn(-reach, reach)).coerceIn(HALF, columns - HALF)
        fine(speed, seconds, ::move)
    }

    private fun move(seconds: Float) {
        if (wait > 0) return
        x += vx * seconds
        y += vy * seconds
        if (x < 0) {
            x = -x
            vx = abs(vx)
        } else if (x >= columns) {
            x = 2 * columns - x - 0.001f
            vx = -abs(vx)
        }
        if (vy > 0 && y >= rows - 2 && y < rows - 1 && abs(x - bat) <= HALF + 0.5f) {
            score++
            bounce(bat, -1)
        } else if (vy < 0 && y <= 2 && y > 1 && abs(x - rival) <= HALF + 0.5f) {
            bounce(rival, 1)
        }
        if (y >= rows) {
            loseLife()
            serve()
        } else if (y < 0) {
            score += 5
            serve()
        }
    }

    private fun bounce(centre: Float, way: Int) {
        speed = (speed * 1.04f).coerceAtMost(34f)
        vx = ((x - centre) / HALF).coerceIn(-1f, 1f) * speed * 0.8f
        vy = way * sqrt(speed * speed - vx * vx)
    }

    override fun draw(plot: (Int, Int, Shade) -> Unit) {
        for (column in 0 until columns step 2) plot(column, rows / 2, Shade.Soft)
        for (cell in 0 until WIDTH) {
            plot((rival - HALF).toInt() + cell, 1, Shade.Ink)
            plot((bat - HALF).toInt() + cell, rows - 2, Shade.Accent)
        }
        plot(x.toInt(), y.toInt(), Shade.Ink)
    }

    private companion object {
        const val WIDTH = 6
        const val HALF = WIDTH / 2f
        const val START = 15f
    }
}

class Snake(private val random: Random = Random.Default) : DotGame(20, 28, 1) {
    private val cells = ArrayDeque(listOf(10 to 14, 9 to 14, 8 to 14))
    val body: List<Pair<Int, Int>> get() = cells
    var food = place()
        private set
    private var heading = Turn.Right
    private val turns = ArrayDeque<Turn>()
    private var clock = 0f

    override val buttons = listOf(Turn.Left, Turn.Up, Turn.Down, Turn.Right)

    private fun place(): Pair<Int, Int> {
        val free = (0 until columns * rows).map { it % columns to it / columns }.filter { it !in cells }
        return if (free.isEmpty()) -1 to -1 else free[random.nextInt(free.size)]
    }

    override fun turn(turn: Turn) {
        val last = turns.lastOrNull() ?: heading
        val sideways = turn == Turn.Left || turn == Turn.Right
        if (sideways == (last == Turn.Left || last == Turn.Right) || turns.size >= 2) return
        turns.addLast(turn)
    }

    override fun advance(seconds: Float) {
        clock += seconds
        val pace = (0.19f - score * 0.003f).coerceAtLeast(0.08f)
        while (clock >= pace && !over) {
            clock -= pace
            crawl()
        }
    }

    private fun crawl() {
        turns.removeFirstOrNull()?.let { heading = it }
        val (x, y) = cells.first()
        val head = when (heading) {
            Turn.Left -> x - 1 to y
            Turn.Right -> x + 1 to y
            Turn.Up -> x to y - 1
            Turn.Down -> x to y + 1
        }
        val eats = head == food
        if (!eats) cells.removeLast()
        if (head.first !in 0 until columns || head.second !in 0 until rows || head in cells) {
            loseLife()
            return
        }
        cells.addFirst(head)
        if (eats) {
            score++
            food = place()
            if (food.first < 0) over = true
        }
    }

    override fun draw(plot: (Int, Int, Shade) -> Unit) {
        cells.forEach { (x, y) -> plot(x, y, Shade.Ink) }
        plot(food.first, food.second, Shade.Accent)
    }
}

class Bricks(private val random: Random = Random.Default) : DotGame(24, 34, 3) {
    private val wall = HashSet<Pair<Int, Int>>()
    val left: Int get() = wall.size
    var x = 0f
        private set
    var y = 0f
        private set
    var bat = columns / 2f
        private set
    private var level = 0
    private var speed = 0f
    private var vx = 0f
    private var vy = 0f
    private var wait = 0f

    init {
        build()
    }

    private fun build() {
        level++
        for (row in 0 until LAYERS) for (column in 0 until columns / BRICK) wall += column to row
        serve()
    }

    private fun serve() {
        x = columns / 2f
        y = rows * 0.6f
        speed = (13f + level * 2).coerceAtMost(26f)
        vx = (random.nextFloat() - 0.5f) * speed
        vy = sqrt(speed * speed - vx * vx)
        wait = SERVE_WAIT
    }

    override fun steer(position: Float) {
        bat = (position * columns).coerceIn(HALF, columns - HALF)
    }

    override fun advance(seconds: Float) {
        if (wait > 0) {
            wait -= seconds
            return
        }
        fine(speed, seconds, ::move)
    }

    private fun move(seconds: Float) {
        if (wait > 0) return
        x += vx * seconds
        y += vy * seconds
        if (x < 0) {
            x = -x
            vx = abs(vx)
        } else if (x >= columns) {
            x = 2 * columns - x - 0.001f
            vx = -abs(vx)
        }
        if (y < 0) {
            y = -y
            vy = abs(vy)
        }
        val row = y.toInt() - TOP
        if (row >= 0 && row % 2 == 0 && wall.remove(x.toInt() / BRICK to row / 2)) {
            score++
            vy = -vy
            if (wall.isEmpty()) {
                build()
                return
            }
        }
        if (vy > 0 && y >= rows - 2 && y < rows - 1 && abs(x - bat) <= HALF + 0.5f) {
            speed = (speed * 1.01f).coerceAtMost(28f)
            vx = ((x - bat) / HALF).coerceIn(-1f, 1f) * speed * 0.8f
            vy = -sqrt(speed * speed - vx * vx)
        }
        if (y >= rows) {
            loseLife()
            serve()
        }
    }

    override fun draw(plot: (Int, Int, Shade) -> Unit) {
        wall.forEach { (column, row) ->
            for (cell in 0 until BRICK - 1) plot(column * BRICK + cell, TOP + row * 2, if (row % 2 == 0) Shade.Accent else Shade.Ink)
        }
        for (cell in 0 until WIDTH) plot((bat - HALF).toInt() + cell, rows - 2, Shade.Accent)
        plot(x.toInt(), y.toInt(), Shade.Ink)
    }

    private companion object {
        const val BRICK = 4
        const val LAYERS = 5
        const val TOP = 3
        const val WIDTH = 6
        const val HALF = WIDTH / 2f
    }
}

class Blocks(private val random: Random = Random.Default) : DotGame(10, 20, 1) {
    private val stack = Array(rows) { BooleanArray(columns) }
    private val bag = ArrayDeque<Int>()
    private var piece = emptyList<Pair<Int, Int>>()
    private var px = 0
    private var py = 0
    private var clock = 0f
    private var cleared = 0

    override val buttons = listOf(Turn.Left, Turn.Up, Turn.Down, Turn.Right)

    init {
        next()
    }

    fun fill(row: Int, gap: Int) = stack[row].indices.forEach { stack[row][it] = it != gap }

    fun filled(): Int = stack.sumOf { line -> line.count { it } }

    fun cells(): List<Pair<Int, Int>> = piece.map { (x, y) -> x + px to y + py }

    private fun next() {
        if (bag.isEmpty()) bag.addAll(SHAPES.indices.shuffled(random))
        piece = SHAPES[bag.removeFirst()]
        px = (columns - piece.maxOf { it.first } - 1) / 2
        py = 0
        if (!fits(piece, px, py)) loseLife()
    }

    private fun fits(shape: List<Pair<Int, Int>>, x: Int, y: Int) =
        shape.all { (cx, cy) -> cx + x in 0 until columns && cy + y in 0 until rows && !stack[cy + y][cx + x] }

    override fun turn(turn: Turn) {
        if (over) return
        when (turn) {
            Turn.Left -> if (fits(piece, px - 1, py)) px--
            Turn.Right -> if (fits(piece, px + 1, py)) px++
            Turn.Up -> {
                val height = piece.maxOf { it.second }
                val turned = piece.map { (x, y) -> height - y to x }
                listOf(0, -1, 1, -2, 2).firstOrNull { fits(turned, px + it, py) }?.let {
                    piece = turned
                    px += it
                }
            }
            Turn.Down -> {
                while (fits(piece, px, py + 1)) py++
                settle()
            }
        }
    }

    override fun advance(seconds: Float) {
        clock += seconds
        val pace = (0.65f - cleared / 8 * 0.06f).coerceAtLeast(0.09f)
        if (clock < pace) return
        clock = 0f
        if (fits(piece, px, py + 1)) py++ else settle()
    }

    private fun settle() {
        cells().forEach { (x, y) -> stack[y][x] = true }
        val kept = stack.filterNot { line -> line.all { it } }
        val gone = rows - kept.size
        if (gone > 0) {
            val lines = List(gone) { BooleanArray(columns) } + kept
            lines.forEachIndexed { row, line -> stack[row] = line }
            cleared += gone
        }
        score += 1 + listOf(0, 10, 30, 50, 80)[gone]
        clock = 0f
        next()
    }

    override fun draw(plot: (Int, Int, Shade) -> Unit) {
        stack.forEachIndexed { y, line -> line.forEachIndexed { x, on -> if (on) plot(x, y, Shade.Ink) } }
        if (!over) {
            var shadow = py
            while (fits(piece, px, shadow + 1)) shadow++
            piece.forEach { (x, y) -> plot(x + px, y + shadow, Shade.Soft) }
        }
        cells().forEach { (x, y) -> plot(x, y, Shade.Accent) }
    }

    private companion object {
        val SHAPES = listOf("####", "##/##", ".#./###", "#../###", "..#/###", ".##/##.", "##./.##").map { shape ->
            shape.split('/').flatMapIndexed { y, line -> line.mapIndexedNotNull { x, cell -> if (cell == '#') x to y else null } }
        }
    }
}

class Invaders(private val random: Random = Random.Default) : DotGame(24, 34, 3) {
    private val fleet = HashSet<Pair<Int, Int>>()
    val left: Int get() = fleet.size
    private val shots = ArrayList<FloatArray>()
    private val bombs = ArrayList<FloatArray>()
    var ship = columns / 2f
        private set
    private var offset = 0
    private var drop = 2
    private var way = 1
    private var wave = 0
    private var march = 0f
    private var reload = 0f
    private var threat = 0f
    private var shield = 0f

    init {
        launch()
    }

    private fun launch() {
        wave++
        for (row in 0 until 4) for (column in 0 until 5) fleet += column to row
        offset = 0
        drop = 2
        way = 1
        bombs.clear()
        shots.clear()
    }

    override fun steer(position: Float) {
        ship = (position * columns).coerceIn(1.5f, columns - 1.5f)
    }

    override fun advance(seconds: Float) {
        march += seconds
        reload += seconds
        threat += seconds
        shield -= seconds
        if (reload >= 0.42f) {
            reload = 0f
            shots += floatArrayOf(ship, rows - 4f)
        }
        if (march >= (0.12f + fleet.size * 0.024f - wave * 0.03f).coerceAtLeast(0.07f)) {
            march = 0f
            step()
        }
        if (over) return
        if (threat >= (1.3f - wave * 0.12f).coerceAtLeast(0.45f) && fleet.isNotEmpty()) {
            threat = 0f
            val (column, row) = fleet.elementAt(random.nextInt(fleet.size))
            bombs += floatArrayOf(offset + column * 4 + 1.5f, drop + row * 3 + 2f)
        }
        fine(SHOT_SPEED, seconds) { part -> fly(part) }
        if (fleet.isEmpty()) launch()
    }

    private fun step() {
        val low = fleet.minOf { it.first } * 4 + offset
        val high = fleet.maxOf { it.first } * 4 + 2 + offset
        if ((way > 0 && high >= columns - 1) || (way < 0 && low <= 0)) {
            way = -way
            drop++
            if (drop + fleet.maxOf { it.second } * 3 + 1 >= rows - 4) over = true
        } else {
            offset += way
        }
    }

    private fun fly(seconds: Float) {
        shots.removeAll { shot ->
            shot[1] -= SHOT_SPEED * seconds
            shot[1] < 0 || hit(shot[0].toInt(), shot[1].toInt())
        }
        var struck = false
        bombs.removeAll { bomb ->
            bomb[1] += 11f * seconds
            val hits = bomb[1] >= rows - 3 && bomb[1] < rows - 1 && abs(bomb[0] - ship) <= 1.5f
            if (hits) struck = true
            hits || bomb[1] >= rows
        }
        if (struck && shield <= 0) {
            loseLife()
            shield = 1.5f
            bombs.clear()
        }
    }

    private fun hit(x: Int, y: Int): Boolean {
        val across = x - offset
        val down = y - drop
        if (across < 0 || down < 0 || across % 4 == 3 || down % 3 == 2) return false
        if (!fleet.remove(across / 4 to down / 3)) return false
        score++
        return true
    }

    override fun draw(plot: (Int, Int, Shade) -> Unit) {
        fleet.forEach { (column, row) ->
            val x = offset + column * 4
            val y = drop + row * 3
            for (cell in 0..2) plot(x + cell, y, Shade.Ink)
            plot(x + if (offset % 2 == 0) 0 else 1, y + 1, Shade.Ink)
            if (offset % 2 == 0) plot(x + 2, y + 1, Shade.Ink)
        }
        shots.forEach { plot(it[0].toInt(), it[1].toInt(), Shade.Accent) }
        bombs.forEach { plot(it[0].toInt(), it[1].toInt(), Shade.Ink) }
        val body = if (shield > 0 && (shield * 8).toInt() % 2 == 0) Shade.Soft else Shade.Accent
        val centre = ship.toInt()
        plot(centre, rows - 3, body)
        for (cell in -1..1) plot(centre + cell, rows - 2, body)
    }

    private companion object {
        const val SHOT_SPEED = 26f
    }
}
