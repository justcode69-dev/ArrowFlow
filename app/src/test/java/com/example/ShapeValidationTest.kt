package com.example

import com.example.game.Direction
import com.example.game.LevelGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeValidationTest {

    // Identical arrowhead direction calculation matching the custom rendering mechanics
    fun computeArrowheadDirection(points: List<Pair<Int, Int>>, direction: Direction): Direction {
        val orderedPoints = if (points.size > 1) {
            val tailCoord = points.first()
            val headCoord = points.last()
            val dr = direction.dr
            val dc = direction.dc
            val projFirst = tailCoord.first * dr + tailCoord.second * dc
            val projLast = headCoord.first * dr + headCoord.second * dc
            if (projFirst > projLast) points.reversed() else points
        } else {
            points
        }
        
        return if (orderedPoints.size >= 2) {
            val tipCoord = orderedPoints.last()
            val secondLast = orderedPoints[orderedPoints.size - 2]
            val sDr = tipCoord.first - secondLast.first
            val sDc = tipCoord.second - secondLast.second
            
            when {
                sDr == -1 && sDc == 0 -> Direction.UP
                sDr == 1 && sDc == 0 -> Direction.DOWN
                sDr == 0 && sDc == -1 -> Direction.LEFT
                sDr == 0 && sDc == 1 -> Direction.RIGHT
                else -> Direction.RIGHT
            }
        } else {
            direction
        }
    }

    @Test
    fun testPieceShapesArrowheadDirectionAlignment() {
        val shapes = mapOf(
            "L-Shape" to listOf(Pair(0, 0), Pair(0, 1), Pair(1, 1)),
            "U-Shape" to listOf(Pair(0, 0), Pair(1, 0), Pair(1, 1), Pair(1, 2), Pair(0, 2)),
            "Curved" to listOf(Pair(0, 0), Pair(0, 1), Pair(1, 1), Pair(1, 2)),
            "Complex" to listOf(Pair(0, 0), Pair(1, 0), Pair(1, 1), Pair(2, 1), Pair(2, 2))
        )

        for ((shapeName, points) in shapes) {
            var hasAlignedDirection = false
            for (direction in Direction.values()) {
                val headDir = computeArrowheadDirection(points, direction)
                if (headDir == direction) {
                    hasAlignedDirection = true
                }
            }
            
            // Assert that every existing shape possesses at least one valid direction where its movement aligns with arrowhead
            assertTrue(
                "Shape '$shapeName' with points $points does not have any movement vector " +
                "matching its terminal arrowhead direction!",
                hasAlignedDirection
            )
        }
    }

    @Test
    fun testRealGameProgression() {
        var currentRankPoints = 100
        for (levelId in 1..50) {
            val board = LevelGenerator.generateLevel(levelId, currentRankPoints)
            currentRankPoints += 28
        }
    }

    @Test
    fun testGeneratedLevelsArrowheadDiscrepancies() {
        // Generates and validates levels 1 through 50 to confirm there are zero discrepant pieces
        for (levelId in 1..50) {
            val board = LevelGenerator.generateLevel(levelId, 100 + levelId * 5)
            for (arrow in board.arrows) {
                val computedArrowhead = computeArrowheadDirection(arrow.points, arrow.direction)
                assertEquals(
                    "Mismatched Arrow representation in Level $levelId! " +
                    "Arrow ID ${arrow.id} has movement vector ${arrow.direction} but its visual arrowhead " +
                    "points to $computedArrowhead for points: ${arrow.points}",
                    arrow.direction,
                    computedArrowhead
                )
            }
        }
    }
}
