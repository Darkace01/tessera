package dev.tessera.launcher

import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.recordScore
import dev.tessera.launcher.games.Blocks
import dev.tessera.launcher.games.Bricks
import dev.tessera.launcher.games.DotGame
import dev.tessera.launcher.games.GameKind
import dev.tessera.launcher.games.Invaders
import dev.tessera.launcher.games.Pong
import dev.tessera.launcher.games.Snake
import dev.tessera.launcher.games.Turn
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GamesTest {
    private fun DotGame.play(seconds: Int, each: () -> Unit = {}) = repeat(seconds * 60) {
        each()
        step(1 / 60f)
    }

    @Test
    fun everyGameSurvivesRandomPlayAndEndsWhenLivesRunOut() {
        GameKind.entries.forEach { kind ->
            repeat(20) { seed ->
                val random = Random(seed)
                val game = kind.create(Random(seed))
                game.play(240) {
                    if (random.nextInt(12) == 0) game.steer(random.nextFloat())
                    if (random.nextInt(12) == 0) game.turn(Turn.entries.random(random))
                    game.draw { _, _, _ -> }
                }
                assertTrue(kind.name, game.score >= 0)
                assertTrue(kind.name, game.over || game.lives > 0)
            }
        }
    }

    @Test
    fun pongRewardsReturnsAndTakesLivesForMisses() {
        val good = Pong(Random(1))
        good.play(60) { good.steer(good.x / good.columns) }
        assertTrue(good.score > 5)
        assertEquals(3, good.lives)
        val idle = Pong(Random(1))
        idle.play(240) { idle.steer(if (idle.x > idle.columns / 2) 0f else 1f) }
        assertTrue(idle.over)
        assertEquals(0, idle.lives)
    }

    @Test
    fun snakeGrowsWhenItEatsAndDiesAtTheWall() {
        val snake = Snake(Random(3))
        repeat(20_000) {
            if (snake.score >= 3 || snake.over) return@repeat
            val (x, y) = snake.body.first()
            val (fx, fy) = snake.food
            if (fy != y) snake.turn(if (fy < y) Turn.Up else Turn.Down) else snake.turn(if (fx < x) Turn.Left else Turn.Right)
            snake.step(1 / 60f)
        }
        assertEquals(3, snake.score)
        assertEquals(6, snake.body.size)
        val straight = Snake(Random(3))
        straight.turn(Turn.Left)
        straight.play(30)
        assertTrue(straight.over)
    }

    @Test
    fun bricksCanBeClearedAndRebuilt() {
        val game = Bricks(Random(5))
        val start = game.left
        var cleared = false
        val random = Random(2)
        var lean = 0f
        repeat(60 * 1_200) {
            if (cleared) return@repeat
            if (it % 40 == 0) lean = random.nextFloat() * 4 - 2
            game.steer((game.x + lean) / game.columns)
            game.step(1 / 60f)
            if (game.score >= start) cleared = true
        }
        assertTrue(cleared)
        assertFalse(game.over)
    }

    @Test
    fun blocksClearFullLines() {
        val game = Blocks(Random(4))
        game.fill(game.rows - 1, gap = 0)
        repeat(4) { game.turn(Turn.Left) }
        var tries = 0
        while (game.score < 10 && !game.over && tries++ < 40) {
            repeat(10) { game.turn(Turn.Left) }
            game.turn(Turn.Up)
            repeat(10) { game.turn(Turn.Left) }
            game.turn(Turn.Down)
        }
        assertTrue(game.score >= 10)
    }

    @Test
    fun blocksStayOnTheBoard() {
        val game = Blocks(Random(9))
        repeat(30) { game.turn(Turn.Right) }
        assertEquals(game.columns - 1, game.cells().maxOf { it.first })
        repeat(30) { game.turn(Turn.Left) }
        assertEquals(0, game.cells().minOf { it.first })
    }

    @Test
    fun invadersFallToSteadyFire() {
        val game = Invaders(Random(6))
        var place = 0f
        game.play(40) {
            place = (place + 0.004f) % 1f
            game.steer(place)
        }
        assertTrue(game.score > 5)
    }

    @Test
    fun onlyBetterScoresAreKept() {
        val state = LauncherState().recordScore("Snake", 7)
        assertEquals(7, state.scores["Snake"])
        assertSame(state, state.recordScore("Snake", 7))
        assertEquals(9, state.recordScore("Snake", 9).scores["Snake"])
        assertTrue(LauncherState().recordScore("Snake", 0).scores.isEmpty())
    }
}
