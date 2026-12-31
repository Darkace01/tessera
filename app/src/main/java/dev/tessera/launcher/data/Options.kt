package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

@Serializable
enum class TileSize(val title: String, val columns: Int, val rows: Int) {
    Normal("Normal", 1, 1), Wide("Wide", 2, 1), Tall("Tall", 1, 2), Large("Large", 2, 2), Banner("Banner", 4, 2)
}

data class TileCell(val column: Int, val row: Int, val columns: Int, val rows: Int)

fun packTiles(sizes: List<TileSize>, columns: Int): List<TileCell> {
    val taken = ArrayList<BooleanArray>()
    fun free(row: Int, column: Int) = taken.getOrNull(row)?.get(column) != true
    return sizes.map { size ->
        val width = size.columns.coerceAtMost(columns)
        var row = 0
        var column = 0
        while ((0 until size.rows).any { y -> (0 until width).any { x -> !free(row + y, column + x) } }) {
            column++
            if (column + width > columns) {
                column = 0
                row++
            }
        }
        while (taken.size < row + size.rows) taken += BooleanArray(columns)
        repeat(size.rows) { y -> repeat(width) { x -> taken[row + y][column + x] = true } }
        TileCell(column, row, width, size.rows)
    }
}

@Serializable
enum class CalendarDesign(val title: String) {
    List("List"), Agenda("Agenda"), Today("Big date"), Week("Week"), Month("Month"), Planner("Month with events")
}

@Serializable
enum class EventColour(val title: String) { Primary("Primary colour"), Calendar("From your calendars"), Custom("Your own colour") }

@Serializable
enum class WeatherDesign(val title: String) { Detailed("Detailed"), Graph("Graph"), Minimal("Minimal") }

@Serializable
enum class DrawerStyle(val title: String) { Card("Card"), Plain("Plain text"), Filled("Filled") }

@Serializable
enum class SwipeUpAction(val title: String) { Apps("All apps"), Search("Search"), Notifications("Notifications"), Nothing("Nothing") }

@Serializable
data class FeedSource(val url: String, val title: String)
