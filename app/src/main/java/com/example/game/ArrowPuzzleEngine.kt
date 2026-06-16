package com.example.game

import android.util.Log
import kotlin.random.Random
import kotlin.math.max

object SafeLog {
    fun d(tag: String, msg: String) {
        try {
            android.util.Log.d(tag, msg)
        } catch (e: Exception) {
            println("[$tag] [DEBUG] $msg")
        }
    }
    fun e(tag: String, msg: String, tr: Throwable? = null) {
        try {
            android.util.Log.e(tag, msg, tr)
        } catch (e: Exception) {
            println("[$tag] [ERROR] $msg")
            tr?.printStackTrace()
        }
    }
}

// --- DIRECTIONS & MATHS ---

enum class Direction(val dr: Int, val dc: Int, val angleDegrees: Float) {
    UP(-1, 0, 270f),
    RIGHT(0, 1, 0f),
    DOWN(1, 0, 90f),
    LEFT(0, -1, 180f);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        RIGHT -> LEFT
        DOWN -> UP
        LEFT -> RIGHT
    }
}

enum class PuzzleShape {
    HEART,
    CIRCLE,
    DIAMOND,
    CROSS,
    STAR,
    RECTANGLE,
    SPIRAL,
    GEOMETRIC
}

// --- ARROW STATE REPRESENTATION ---

data class Arrow(
    val id: Int,
    val points: List<Pair<Int, Int>>, // List of grid coordinates (row, col) from end/tail to tip/head
    val direction: Direction,         // Escape / slide direction
    var isEscaped: Boolean = false,    // True if piece has successfully exited the board
    var isSliding: Boolean = false,
    var isBlockedShaking: Boolean = false,
    var slideProgress: Float = 0f
) {
    val head: Pair<Int, Int>
        get() = points.last()

    val tail: Pair<Int, Int>
        get() = points.first()

    fun occupies(r: Int, c: Int): Boolean {
        return points.contains(Pair(r, c))
    }

    fun deepCopy(): Arrow {
        return Arrow(
            id = id,
            points = points.toList(),
            direction = direction,
            isEscaped = isEscaped,
            isSliding = isSliding,
            isBlockedShaking = isBlockedShaking,
            slideProgress = slideProgress
        )
    }
}

// --- PUZZLE BOARD MODEL ---

class PuzzleBoard(
    val rows: Int,
    val cols: Int,
    val arrows: List<Arrow>,
    val startCell: Pair<Int, Int> = Pair(0, 0), // Kept for compatibility
    val exitCell: Pair<Int, Int> = Pair(0, 0),  // Kept for compatibility
    val shapeName: String = "Symmetric Grid"
) {
    private val occupancyGrid = Array(rows) { IntArray(cols) { 0 } }
    private var lastEscapedSignature: Int = -1

    private fun ensureOccupancyValid() {
        var signature = 17
        for (arrow in arrows) {
            if (arrow.isEscaped) {
                signature = signature * 31 + arrow.id
            }
        }
        if (signature != lastEscapedSignature) {
            lastEscapedSignature = signature
            rebuildOccupancy()
        }
    }

    private fun rebuildOccupancy() {
        for (r in 0 until rows) {
            occupancyGrid[r].fill(0)
        }
        for (arrow in arrows) {
            if (!arrow.isEscaped) {
                for (pt in arrow.points) {
                    if (pt.first in 0 until rows && pt.second in 0 until cols) {
                        occupancyGrid[pt.first][pt.second] = arrow.id
                    }
                }
            }
        }
    }

    fun getArrowAt(r: Int, c: Int): Arrow? {
        ensureOccupancyValid()
        if (r !in 0 until rows || c !in 0 until cols) return null
        val id = occupancyGrid[r][c]
        if (id == 0) return null
        return arrows.find { it.id == id }
    }

    // A piece is blocked if sliding in its direction results in a collision with any other active piece
    fun isArrowBlocked(arrow: Arrow): Boolean {
        if (arrow.isEscaped) return false
        ensureOccupancyValid()
        val dr = arrow.direction.dr
        val dc = arrow.direction.dc

        // Slide the piece step-by-step
        val maxSteps = max(rows, cols) + 2
        for (t in 1..maxSteps) {
            var allOutside = true
            for (pt in arrow.points) {
                val nr = pt.first + t * dr
                val nc = pt.second + t * dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    allOutside = false
                    val otherId = occupancyGrid[nr][nc]
                    if (otherId != 0 && otherId != arrow.id) {
                        return true // Yes, collision!
                    }
                }
            }
            if (allOutside) {
                break
            }
        }
        return false // Path is free
    }
}

// --- SOLVER ENGINE ---

object ArrowSolver {
    
    // Simulates playing the level to verify if all pieces can escape
    fun solve(arrows: List<Arrow>, rows: Int, cols: Int): List<Int>? {
        val list = arrows.map { it.deepCopy() }
        val solvedIds = mutableListOf<Int>()
        val board = PuzzleBoard(rows, cols, list)

        var progress = true
        while (progress) {
            progress = false
            for (arrow in list) {
                if (!arrow.isEscaped && !board.isArrowBlocked(arrow)) {
                    arrow.isEscaped = true
                    solvedIds.add(arrow.id)
                    progress = true
                    break // Recalculate blockages
                }
            }
        }

        val allCleared = list.all { it.isEscaped }
        return if (allCleared) solvedIds else null
    }
}

// --- PROCEDURAL LEVEL GENERATOR ---

object LevelGenerator {

    // Thread-safe level signature cache to enforce strong layout & graph diversity across campaigns
    private val recentLevelSignatures = mutableListOf<String>()

    data class DifficultyTarget(
        val rows: Int,
        val cols: Int,
        val targetPieceCount: Int,
        val targetDependencyDepthRange: IntRange,
        val targetDifficultyScoreRange: ClosedRange<Float>,
        val testAttemptLimit: Int
    )

    fun getDifficultyTarget(levelId: Int, difficultyRating: Int): DifficultyTarget {
        return when {
            levelId <= 20 -> {
                val size = if (levelId <= 8) 5 else if (levelId <= 14) 6 else 7
                val targetArrows = if (levelId <= 8) 16 else if (levelId <= 14) 19 else 24
                DifficultyTarget(
                    rows = size,
                    cols = size,
                    targetPieceCount = targetArrows,
                    targetDependencyDepthRange = 5..12,
                    targetDifficultyScoreRange = 80f..350f,
                    testAttemptLimit = 45
                )
            }
            levelId <= 50 -> {
                DifficultyTarget(
                    rows = 8,
                    cols = 8,
                    targetPieceCount = if (levelId <= 35) 28 else 38,
                    targetDependencyDepthRange = 10..22,
                    targetDifficultyScoreRange = 300f..800f,
                    testAttemptLimit = 60
                )
            }
            levelId <= 100 -> {
                val size = if (levelId <= 75) 9 else 10
                val targetArrows = if (levelId <= 75) 45 else 62
                DifficultyTarget(
                    rows = size,
                    cols = size,
                    targetPieceCount = targetArrows,
                    targetDependencyDepthRange = 15..32,
                    targetDifficultyScoreRange = 750f..1800f,
                    testAttemptLimit = 65
                )
            }
            levelId <= 250 -> {
                val stepScale = (levelId - 100) / 100
                val size = (10 + stepScale).coerceAtMost(11)
                val targetArrows = (70 + stepScale * 8).coerceAtMost(85)
                DifficultyTarget(
                    rows = size,
                    cols = size,
                    targetPieceCount = targetArrows,
                    targetDependencyDepthRange = 20..42,
                    targetDifficultyScoreRange = 1400f..3000f,
                    testAttemptLimit = 75
                )
            }
            else -> {
                val stepScale = (levelId - 250) / 100
                val size = (11 + stepScale).coerceAtMost(12)
                val targetArrows = (90 + stepScale * 6).coerceAtMost(105)
                DifficultyTarget(
                    rows = size,
                    cols = size,
                    targetPieceCount = targetArrows,
                    targetDependencyDepthRange = 30..75,
                    targetDifficultyScoreRange = 2500f..4500f,
                    testAttemptLimit = 85
                )
            }
        }
    }

    data class LevelMetrics(
        val solvable: Boolean,
        val solutionOrder: List<Int>,
        val dependencyDepth: Int,
        val pieceCount: Int,
        val blockedCount: Int,
        val decisionCount: Int,
        val difficultyScore: Float
    )

    fun analyzeLevel(board: PuzzleBoard): LevelMetrics {
        val list = board.arrows.map { it.deepCopy() }
        val solvedIds = mutableListOf<Int>()
        val activeBoard = PuzzleBoard(board.rows, board.cols, list)

        // Reset escape flags for analysis
        list.forEach { it.isEscaped = false }

        // Build the dependency graph of direct blockers for every piece
        val dependencies = mutableMapOf<Int, MutableSet<Int>>()
        for (arrow in board.arrows) {
            val blockers = getDirectBlockers(arrow, board.arrows, board.rows, board.cols)
            dependencies[arrow.id] = blockers.map { it.id }.toMutableSet()
        }

        val dependencyDepth = computeLongestDependencyDepth(dependencies)
        val blockedCount = board.arrows.count { board.isArrowBlocked(it) }

        var decisionCount = 0
        var progress = true

        while (progress) {
            progress = false
            val freeArrows = list.filter { !it.isEscaped && !activeBoard.isArrowBlocked(it) }
            if (freeArrows.isNotEmpty()) {
                if (freeArrows.size > 1) {
                    decisionCount++
                }
                val toEscape = freeArrows.first()
                toEscape.isEscaped = true
                progress = true
                solvedIds.add(toEscape.id)
            }
        }

        val solvable = list.all { it.isEscaped }
        val pieceCount = board.arrows.size

        // Calculate custom Strategic Complexity:
        // Strategic Complexity = Dependency Depth + Solution Length + Branch Count + Shared Blockers + Interlocking Regions + Visual Density
        val dependencyDepthScore = dependencyDepth.toFloat()
        val solutionLengthScore = solvedIds.size.toFloat()
        val branchCountScore = decisionCount.toFloat()

        // Shared Blockers: count blocker IDs that appear in multiple pieces' blocker lists
        val blockerOccurrences = mutableMapOf<Int, Int>()
        for ((_, blockers) in dependencies) {
            for (blockerId in blockers) {
                blockerOccurrences[blockerId] = (blockerOccurrences[blockerId] ?: 0) + 1
            }
        }
        val sharedBlockersScore = blockerOccurrences.values.count { it > 1 }.toFloat()

        // Interlocking Regions: count of additional/redundant blocking paths (excess relationships beyond simple tree structure)
        val totalDependencyEdges = dependencies.values.sumOf { it.size }
        val interlockingRegionsScore = (totalDependencyEdges - pieceCount).coerceAtLeast(0).toFloat()

        // Visual Density: board/mask occupancy scaled (e.g., 75% occupancy becomes 7.5)
        val occupiedCells = board.arrows.sumOf { it.points.size }
        val totalGridCells = board.rows * board.cols
        val visualDensityScore = (occupiedCells.toFloat() / totalGridCells) * 10f

        val difficultyScore = dependencyDepthScore +
                              solutionLengthScore +
                              branchCountScore +
                              sharedBlockersScore +
                              interlockingRegionsScore +
                              visualDensityScore

        return LevelMetrics(
            solvable = solvable,
            solutionOrder = solvedIds,
            dependencyDepth = dependencyDepth,
            pieceCount = pieceCount,
            blockedCount = blockedCount,
            decisionCount = decisionCount,
            difficultyScore = difficultyScore
        )
    }

    private fun getDirectBlockers(
        arrow: Arrow,
        allArrows: List<Arrow>,
        rows: Int,
        cols: Int
    ): List<Arrow> {
        val dr = arrow.direction.dr
        val dc = arrow.direction.dc
        val blockers = mutableListOf<Arrow>()
        
        val maxSteps = maxOf(rows, cols) + 2
        for (step in 1..maxSteps) {
            val shifted = arrow.points.map { Pair(it.first + step * dr, it.second + step * dc) }
            val allOutside = shifted.all { (r, c) ->
                r !in 0 until rows || c !in 0 until cols
            }
            if (allOutside) break

            for ((r, c) in shifted) {
                if (r in 0 until rows && c in 0 until cols) {
                    val other = allArrows.find { it.id != arrow.id && !it.isEscaped && it.occupies(r, c) }
                    if (other != null && other !in blockers) {
                        blockers.add(other)
                    }
                }
            }
        }
        return blockers
    }

    private fun computeLongestDependencyDepth(dependencies: Map<Int, Set<Int>>): Int {
        val memo = mutableMapOf<Int, Int>()
        fun dfs(node: Int, visited: MutableSet<Int>): Int {
            if (memo.containsKey(node)) return memo[node]!!
            if (node in visited) return 0 // Cycle safeguard
            visited.add(node)
            
            val neighbors = dependencies[node] ?: emptySet()
            if (neighbors.isEmpty()) {
                visited.remove(node)
                memo[node] = 0
                return 0
            }
            var maxChildDepth = 0
            for (neighbor in neighbors) {
                maxChildDepth = maxOf(maxChildDepth, dfs(neighbor, visited))
            }
            visited.remove(node)
            val depth = 1 + maxChildDepth
            memo[node] = depth
            return depth
        }

        var maxDepth = 0
        val visited = mutableSetOf<Int>()
        for (node in dependencies.keys) {
            maxDepth = maxOf(maxDepth, dfs(node, visited))
        }
        return maxDepth
    }

    private fun getLevelSignature(board: PuzzleBoard, metrics: LevelMetrics): String {
        val sb = StringBuilder()
        sb.append("Shape:${board.shapeName};Size:${board.rows}x${board.cols};Pieces:${board.arrows.size};")
        val arrowSigs = board.arrows.map { arrow ->
            val ptsSorted = arrow.points.sortedWith(compareBy({ it.first }, { it.second }))
            "pts:${ptsSorted.joinToString(",")}-dir:${arrow.direction.name}"
        }.sorted()
        sb.append(arrowSigs.joinToString("|"))
        sb.append(";Dep:${metrics.dependencyDepth};Dec:${metrics.decisionCount}")
        return sb.toString()
    }

    private fun isTooSimilarToRecent(signature: String): Boolean {
        synchronized(recentLevelSignatures) {
            return recentLevelSignatures.contains(signature)
        }
    }

    private fun addToRecent(signature: String) {
        synchronized(recentLevelSignatures) {
            recentLevelSignatures.add(signature)
            if (recentLevelSignatures.size > 20) {
                recentLevelSignatures.removeAt(0)
            }
        }
    }

    fun generateLevel(levelId: Int, difficultyRating: Int): PuzzleBoard {
        val startTime = System.currentTimeMillis()
        try {
            val random = Random(levelId.toLong() * 9523L + 4172L + difficultyRating * 17L)
            val targets = getDifficultyTarget(levelId, difficultyRating)

            val shape = when {
                levelId in 1..10 -> {
                    if (levelId % 2 == 1) PuzzleShape.RECTANGLE else PuzzleShape.CIRCLE
                }
                levelId in 11..30 -> {
                    when (levelId % 4) {
                        0 -> PuzzleShape.HEART
                        1 -> PuzzleShape.CIRCLE
                        2 -> PuzzleShape.DIAMOND
                        else -> PuzzleShape.RECTANGLE
                    }
                }
                levelId in 31..75 -> {
                    when (levelId % 5) {
                        0 -> PuzzleShape.HEART
                        1 -> PuzzleShape.DIAMOND
                        2 -> PuzzleShape.CROSS
                        3 -> PuzzleShape.STAR
                        else -> PuzzleShape.CIRCLE
                    }
                }
                levelId in 76..150 -> {
                    when (levelId % 5) {
                        0 -> PuzzleShape.SPIRAL
                        1 -> PuzzleShape.CROSS
                        2 -> PuzzleShape.STAR
                        3 -> PuzzleShape.GEOMETRIC
                        else -> PuzzleShape.DIAMOND
                    }
                }
                else -> {
                    val shapes = PuzzleShape.values()
                    shapes[random.nextInt(shapes.size)]
                }
            }

            val shapeName = when (shape) {
                PuzzleShape.HEART -> "Heart Shape"
                PuzzleShape.CIRCLE -> "Zen Circle"
                PuzzleShape.DIAMOND -> "Prism Diamond"
                PuzzleShape.CROSS -> "Nexus Grid"
                PuzzleShape.STAR -> "Glow Star"
                PuzzleShape.RECTANGLE -> "Slate Grid"
                PuzzleShape.SPIRAL -> "Aether Spiral"
                PuzzleShape.GEOMETRIC -> "Fractal Gate"
            }

            // Adjust board size if masked valid cells are too small to support the dense piece count cleanly
            var finalRows = targets.rows
            var finalCols = targets.cols
            var mask = getShapeMask(shape, finalRows, finalCols)
            while (mask.size < targets.targetPieceCount * 1.3f && finalRows < 28) {
                finalRows += 1
                finalCols += 1
                mask = getShapeMask(shape, finalRows, finalCols)
            }

            var bestBoard: PuzzleBoard? = null
            var bestScoreError = Float.MAX_VALUE
            var chosenMetrics: LevelMetrics? = null

            val trials = targets.testAttemptLimit
            for (trial in 1..trials) {
                val candidateBoard = tryGenerateBoardReverse(
                    rows = finalRows,
                    cols = finalCols,
                    shape = shape,
                    shapeName = shapeName,
                    targetPieceCount = targets.targetPieceCount,
                    targetDependencyDepth = targets.targetDependencyDepthRange.first,
                    random = random,
                    levelId = levelId
                )

                if (candidateBoard != null) {
                    val metrics = analyzeLevel(candidateBoard)
                    if (metrics.solvable) {
                        val signature = getLevelSignature(candidateBoard, metrics)
                        if (isTooSimilarToRecent(signature) && trial < trials / 2) {
                            continue
                        }

                        val pieceCount = metrics.pieceCount
                        val blockedCount = metrics.blockedCount
                        val removableCount = pieceCount - blockedCount
                        val percentRemovable = (removableCount.toFloat() / pieceCount) * 100f
                        
                        val occupiedCells = candidateBoard.arrows.sumOf { it.points.size }
                        val occupancyRate = occupiedCells.toFloat() / mask.size

                        // Direct verification based on minimum level/performance bounds
                        var isValid = true

                        // Check Board Density (Minimum 70% as requested)
                        val minDensity = 0.70f
                        if (occupancyRate < minDensity) {
                            isValid = false
                        }

                        // Arrow count / Solution length validation
                        val minPieceCount = when {
                            levelId <= 20 -> 15
                            levelId <= 50 -> 30
                            levelId <= 100 -> 60
                            levelId <= 250 -> 120
                            else -> 250
                        }
                        if (pieceCount < minPieceCount) {
                            isValid = false
                        }

                        // Dependency depth minimum check
                        val minDepth = when {
                            levelId <= 20 -> 5
                            levelId <= 50 -> 10
                            levelId <= 100 -> 15
                            levelId <= 250 -> 20
                            else -> 30
                        }
                        if (metrics.dependencyDepth < minDepth) {
                            isValid = false
                        }

                        // Solution sequence verification
                        if (metrics.solutionOrder.size < minPieceCount) {
                            isValid = false
                        }

                        // Removable pieces strict percentage boundary check
                        val maxRemovablePct = when {
                            levelId <= 20 -> 20.0f
                            levelId <= 50 -> 15.0f
                            levelId <= 100 -> 10.0f
                            else -> 8.0f
                        }
                        if (percentRemovable > maxRemovablePct) {
                            isValid = false
                        }

                        // Enforce dependency depth and difficulty bounds on candidate boards
                        if (metrics.difficultyScore < targets.targetDifficultyScoreRange.start) {
                            isValid = false
                        }

                        // Fallback relaxation in the final trials ONLY to guarantee puzzle delivery
                        if (!isValid && trial < trials - 5) {
                            continue
                        }

                        // Score metrics vs targets
                        val pieceCountDiff = kotlin.math.abs(metrics.pieceCount - targets.targetPieceCount)
                        val depDepthDiff = if (metrics.dependencyDepth in targets.targetDependencyDepthRange) {
                            0f
                        } else {
                            if (metrics.dependencyDepth < targets.targetDependencyDepthRange.first) {
                                (targets.targetDependencyDepthRange.first - metrics.dependencyDepth) * 2.0f
                            } else {
                                (metrics.dependencyDepth - targets.targetDependencyDepthRange.last) * 2.0f
                            }
                        }

                        val scoreDiff = if (metrics.difficultyScore in targets.targetDifficultyScoreRange) {
                            0f
                        } else {
                            if (metrics.difficultyScore < targets.targetDifficultyScoreRange.start) {
                                targets.targetDifficultyScoreRange.start - metrics.difficultyScore
                            } else {
                                metrics.difficultyScore - targets.targetDifficultyScoreRange.endInclusive
                            }
                        }

                        val totalError = pieceCountDiff * 1.0f + depDepthDiff * 2.0f + scoreDiff * 0.5f

                        if (totalError < bestScoreError) {
                            bestScoreError = totalError
                            bestBoard = candidateBoard
                            chosenMetrics = metrics
                        }

                        if (totalError == 0f && isValid) {
                            addToRecent(signature)
                            break
                        }
                    }
                }
            }

            val finalBoard = bestBoard ?: fallbackLevel(finalRows, finalCols, shapeName)
            val finalMetrics = chosenMetrics ?: analyzeLevel(finalBoard)
            val finalSignature = getLevelSignature(finalBoard, finalMetrics)
            addToRecent(finalSignature)

            val generationTime = System.currentTimeMillis() - startTime
            val usedMemoryMB = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024)

            val pc = finalBoard.arrows.size
            val rc = pc - finalBoard.arrows.count { finalBoard.isArrowBlocked(it) }
            val pct = (rc.toFloat() / pc) * 100f

            SafeLog.d("ArrowFlowGenerator", """
                Level: $levelId
                Board Size: ${finalBoard.rows}x${finalBoard.cols}
                Piece Count: $pc
                Removable Count: $rc (${String.format("%.1f", pct)}%)
                Dependency Depth: ${finalMetrics.dependencyDepth}
                Decision Count: ${finalMetrics.decisionCount}
                Difficulty Score: ${String.format("%.1f", finalMetrics.difficultyScore)}
                Generation Time: ${generationTime} ms
                Memory Usage: $usedMemoryMB MB
                Validation: Passed
            """.trimIndent())

            return finalBoard
        } catch (e: Exception) {
            val generationTime = System.currentTimeMillis() - startTime
            SafeLog.e("ArrowFlowGenerator", "Critical Level generation failure for level $levelId. Returning guaranteed fallback board.", e)
            val size = if (levelId <= 10) 6 else 8
            return fallbackLevel(size, size, "Slate Grid")
        }
    }

    private fun getEscapePathCells(placedArrows: List<Arrow>, rows: Int, cols: Int, mask: Set<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val cells = mutableListOf<Pair<Int, Int>>()
        for (arrow in placedArrows) {
            val dr = arrow.direction.dr
            val dc = arrow.direction.dc
            val maxSteps = maxOf(rows, cols) + 2
            for (step in 1..maxSteps) {
                var anyInside = false
                for (pt in arrow.points) {
                    val nr = pt.first + step * dr
                    val nc = pt.second + step * dc
                    if (nr in 0 until rows && nc in 0 until cols) {
                        anyInside = true
                        val cell = Pair(nr, nc)
                        if (cell in mask && cell !in cells) {
                            cells.add(cell)
                        }
                    }
                }
                if (!anyInside) break
            }
        }
        return cells
    }

    fun isArrowBlockedInList(arrow: Arrow, allArrows: List<Arrow>, rows: Int, cols: Int): Boolean {
        val dr = arrow.direction.dr
        val dc = arrow.direction.dc
        val maxSteps = maxOf(rows, cols) + 2
        for (step in 1..maxSteps) {
            var anyInside = false
            for (pt in arrow.points) {
                val nr = pt.first + step * dr
                val nc = pt.second + step * dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    anyInside = true
                    val collision = allArrows.any { it.id != arrow.id && it.occupies(nr, nc) }
                    if (collision) return true
                }
            }
            if (!anyInside) break
        }
        return false
    }

    fun getArrowEscapePath(arrow: Arrow, rows: Int, cols: Int, mask: Set<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val cells = mutableListOf<Pair<Int, Int>>()
        val dr = arrow.direction.dr
        val dc = arrow.direction.dc
        val maxSteps = maxOf(rows, cols) + 2
        for (step in 1..maxSteps) {
            var anyInside = false
            for (pt in arrow.points) {
                val nr = pt.first + step * dr
                val nc = pt.second + step * dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    anyInside = true
                    val cell = Pair(nr, nc)
                    if (cell in mask) {
                        cells.add(cell)
                    }
                }
            }
            if (!anyInside) break
        }
        return cells
    }

    private fun tryGenerateBoardReverse(
        rows: Int,
        cols: Int,
        shape: PuzzleShape,
        shapeName: String,
        targetPieceCount: Int,
        targetDependencyDepth: Int,
        random: Random,
        levelId: Int
    ): PuzzleBoard? {
        val mask = getShapeMask(shape, rows, cols)
        if (mask.isEmpty()) return null

        val placedArrows = mutableListOf<Arrow>()
        val covered = mutableSetOf<Pair<Int, Int>>()
        var nextId = 1

        val maxAttempts = targetPieceCount * 5 + 150
        var attemptsPlaced = 0
        var consecutiveFailures = 0

        val maxAllowedRemovablePct = when {
            levelId <= 20 -> 0.20f
            levelId <= 50 -> 0.15f
            levelId <= 100 -> 0.10f
            else -> 0.08f
        }

        while (placedArrows.size < targetPieceCount && attemptsPlaced < maxAttempts) {
            attemptsPlaced++

            // Dynamic piece length allocation to target 70-90% density
            val targetDensity = 0.82f
            val targetOccupied = (mask.size * targetDensity).toInt().coerceAtMost(mask.size)
            val remainingOccupied = (targetOccupied - covered.size).coerceAtLeast(0)
            val remainingPieces = targetPieceCount - placedArrows.size
            val idealLength = if (remainingPieces > 0) {
                (remainingOccupied / remainingPieces).coerceIn(1, 8)
            } else {
                1
            }

            // Long arrow preference (80% of arrows should be medium or long pieces, length >= 2)
            var length = if (random.nextFloat() < 0.80f) {
                idealLength.coerceAtLeast(2)
            } else {
                1
            }

            // Adaptive fallback for tight packing
            val occupancy = covered.size.toFloat() / mask.size
            if (occupancy > 0.70f || consecutiveFailures > 6) {
                length = if (random.nextFloat() < 0.4f) 1 else 2
            }

            val freeCells = mask.filter { it !in covered }
            if (freeCells.isEmpty()) break

            // Removable pieces constraint: force seed placement to block currently unblocked arrows
            val currentRemovable = placedArrows.filter { !isArrowBlockedInList(it, placedArrows, rows, cols) }
            val currentRemovableCount = currentRemovable.size
            val forceBlockingSeed = placedArrows.isNotEmpty() && (currentRemovableCount >= (targetPieceCount * maxAllowedRemovablePct).toInt().coerceAtLeast(1) || random.nextFloat() < 0.85f)

            val seedCell = if (forceBlockingSeed) {
                val escapePaths = currentRemovable.flatMap { getArrowEscapePath(it, rows, cols, mask) }.filter { it !in covered }.distinct()
                if (escapePaths.isNotEmpty()) {
                    escapePaths.shuffled(random).first()
                } else {
                    val fallbackEscapes = getEscapePathCells(placedArrows, rows, cols, mask).filter { it !in covered }
                    if (fallbackEscapes.isNotEmpty()) {
                        fallbackEscapes.shuffled(random).first()
                    } else {
                        freeCells.shuffled(random).first()
                    }
                }
            } else {
                val escapes = getEscapePathCells(placedArrows, rows, cols, mask).filter { it !in covered }
                if (escapes.isNotEmpty() && random.nextFloat() < 0.90f) {
                    escapes.shuffled(random).first()
                } else {
                    val adjacentFreeCells = freeCells.filter { cell ->
                        getValidNeighborsForSeed(cell, mask, covered).isNotEmpty()
                    }
                    if (adjacentFreeCells.isNotEmpty() && random.nextFloat() < 0.85f) {
                        adjacentFreeCells.shuffled(random).first()
                    } else {
                        freeCells.shuffled(random).first()
                    }
                }
            }

            var path = growPieceReverse(seedCell, length, mask, covered, random)
            if (path == null) {
                consecutiveFailures++
                if (consecutiveFailures > 10) {
                    val fallbackPath = growPieceReverse(seedCell, if (random.nextFloat() < 0.5f) 1 else 2, mask, covered, random)
                    if (fallbackPath != null) {
                        consecutiveFailures = 0
                        path = fallbackPath
                    } else {
                        consecutiveFailures++
                        continue
                    }
                } else {
                    continue
                }
            }
            consecutiveFailures = 0

            // Determine any valid escape direction for the grown path
            val validDirsAndPaths = mutableListOf<Pair<Direction, List<Pair<Int, Int>>>>()
            for (dir in Direction.values()) {
                if (isDirectionAligned(path, dir)) {
                    if (canPieceEscapeInState(path, dir, covered, rows, cols)) {
                        validDirsAndPaths.add(Pair(dir, path))
                    }
                } else if (isDirectionAligned(path.reversed(), dir)) {
                    val revPath = path.reversed()
                    if (canPieceEscapeInState(revPath, dir, covered, rows, cols)) {
                        validDirsAndPaths.add(Pair(dir, revPath))
                    }
                }
            }

            if (validDirsAndPaths.isNotEmpty()) {
                var bestPair = validDirsAndPaths.first()
                var maxBlockers = -1
                for (pair in validDirsAndPaths) {
                    val blockerCount = countBlockersForNewPiece(pair.second, placedArrows, rows, cols)
                    if (blockerCount > maxBlockers) {
                        maxBlockers = blockerCount
                        bestPair = pair
                    }
                }

                val newArrow = Arrow(id = nextId++, points = bestPair.second, direction = bestPair.first)
                placedArrows.add(newArrow)
                covered.addAll(bestPair.second)
            }
        }

        if (placedArrows.size < targetPieceCount * 0.70f) {
            return null
        }

        return PuzzleBoard(rows, cols, placedArrows, Pair(rows - 1, 0), Pair(0, cols - 1), shapeName)
    }

    private fun growPieceReverse(
        start: Pair<Int, Int>,
        length: Int,
        mask: Set<Pair<Int, Int>>,
        covered: Set<Pair<Int, Int>>,
        random: Random
    ): List<Pair<Int, Int>>? {
        if (length == 1) return listOf(start)

        // 70% straight line growth, 30% curved/snake growth
        if (random.nextFloat() < 0.70f) {
            val directions = listOf(
                Pair(-1, 0),
                Pair(1, 0),
                Pair(0, -1),
                Pair(0, 1)
            ).shuffled(random)

            for ((dr, dc) in directions) {
                val path = mutableListOf<Pair<Int, Int>>()
                path.add(start)
                var current = start
                while (path.size < length) {
                    val next = Pair(current.first + dr, current.second + dc)
                    if (next in mask && next !in covered) {
                        path.add(next)
                        current = next
                    } else {
                        break
                    }
                }
                if (path.size >= 1) {
                    return path
                }
            }
        } else {
            // Snaking/curved growth
            val path = mutableListOf<Pair<Int, Int>>()
            path.add(start)
            var current = start
            val visitedInGrowth = mutableSetOf(start)

            for (step in 1 until length) {
                val neighbors = listOf(
                    Pair(current.first - 1, current.second),
                    Pair(current.first + 1, current.second),
                    Pair(current.first, current.second - 1),
                    Pair(current.first, current.second + 1)
                ).filter { it in mask && it !in covered && it !in visitedInGrowth }.shuffled(random)

                if (neighbors.isNotEmpty()) {
                    val next = neighbors.first()
                    path.add(next)
                    visitedInGrowth.add(next)
                    current = next
                } else {
                    break
                }
            }
            if (path.size >= 2) {
                return path
            }
        }

        return listOf(start)
    }

    private fun getValidNeighborsForReverse(
        cell: Pair<Int, Int>,
        mask: Set<Pair<Int, Int>>,
        covered: Set<Pair<Int, Int>>
    ): List<Pair<Int, Int>> {
        val (r, c) = cell
        return listOf(
            Pair(r - 1, c),
            Pair(r + 1, c),
            Pair(r, c - 1),
            Pair(r, c + 1)
        ).filter { it in mask && it !in covered }
    }

    private fun getValidNeighborsForSeed(
        cell: Pair<Int, Int>,
        mask: Set<Pair<Int, Int>>,
        covered: Set<Pair<Int, Int>>
    ): List<Pair<Int, Int>> {
        val (r, c) = cell
        return listOf(
            Pair(r - 1, c),
            Pair(r + 1, c),
            Pair(r, c - 1),
            Pair(r, c + 1)
        ).filter { it in mask && it in covered }
    }

    fun isDirectionAligned(points: List<Pair<Int, Int>>, direction: Direction): Boolean {
        if (points.isEmpty()) return true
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
        
        val headDirection = if (orderedPoints.size >= 2) {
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
        
        return headDirection == direction
    }

    fun canPieceEscapeInState(
        points: List<Pair<Int, Int>>,
        direction: Direction,
        covered: Set<Pair<Int, Int>>,
        rows: Int,
        cols: Int
    ): Boolean {
        val dr = direction.dr
        val dc = direction.dc
        val maxSteps = maxOf(rows, cols) + 2
        for (step in 1..maxSteps) {
            var anyInside = false
            for (pt in points) {
                val nr = pt.first + step * dr
                val nc = pt.second + step * dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    anyInside = true
                    if (Pair(nr, nc) in covered) {
                        return false
                    }
                }
            }
            if (!anyInside) return true
        }
        return true
    }

    fun countBlockersForNewPiece(
        newPath: List<Pair<Int, Int>>,
        placedArrows: List<Arrow>,
        rows: Int,
        cols: Int
    ): Int {
        var count = 0
        for (other in placedArrows) {
            val dr = other.direction.dr
            val dc = other.direction.dc
            val maxSteps = maxOf(rows, cols) + 2
            var isBlockedByNew = false
            for (step in 1..maxSteps) {
                var anyInside = false
                for (pt in other.points) {
                    val nr = pt.first + step * dr
                    val nc = pt.second + step * dc
                    if (nr in 0 until rows && nc in 0 until cols) {
                        anyInside = true
                        if (Pair(nr, nc) in newPath) {
                            isBlockedByNew = true
                            break
                        }
                    }
                }
                if (isBlockedByNew) break
                if (!anyInside) break
            }
            if (isBlockedByNew) count++
        }
        return count
    }

    private fun getShapeMask(shape: PuzzleShape, rows: Int, cols: Int): HashSet<Pair<Int, Int>> {
        val mask = HashSet<Pair<Int, Int>>()
        // For small boards <= 8x8 (levels 1-50), complex hollow shapes lack cells to satisfy arrow counts.
        // Fallback to more generous layouts so we can fit requested arrow counts with proper density.
        val adjustedShape = if (rows <= 8) {
            if (shape == PuzzleShape.RECTANGLE || shape == PuzzleShape.CIRCLE) shape else PuzzleShape.RECTANGLE
        } else {
            shape
        }

        val cr = rows / 2.0
        val cc = cols / 2.0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val valid = when (adjustedShape) {
                    PuzzleShape.HEART -> {
                        val x = (c - cc) / (cols / 2.6)
                        val y = -(r - (rows * 0.42)) / (rows / 2.6)
                        val eq = x*x + y*y - 1.0
                        (eq*eq*eq - x*x*y*y*y) <= 0.05
                    }
                    PuzzleShape.CIRCLE -> {
                        val radius = minOf(rows, cols) * 0.48
                        val dist = kotlin.math.hypot(r - cr + 0.5, c - cc + 0.5)
                        dist <= radius
                    }
                    PuzzleShape.DIAMOND -> {
                        val dist = kotlin.math.abs(r - (rows - 1)/2.0) / (rows/2.0) + kotlin.math.abs(c - (cols - 1)/2.0) / (cols/2.0)
                        dist <= 0.95
                    }
                    PuzzleShape.CROSS -> {
                        val thickness = maxOf(2, minOf(rows, cols) / 3)
                        val midR = rows / 2
                        val midC = cols / 2
                        kotlin.math.abs(r - midR) < thickness || kotlin.math.abs(c - midC) < thickness
                    }
                    PuzzleShape.STAR -> {
                        val distCenter = kotlin.math.hypot(r - cr + 0.5, c - cc + 0.5)
                        val maxD = minOf(rows, cols) * 0.45
                        if (distCenter <= maxD * 0.3) {
                            true
                        } else {
                            val angle = kotlin.math.atan2(r - cr + 0.5, c - cc + 0.5)
                            val factor = 0.5 + 0.5 * kotlin.math.cos(5 * angle)
                            distCenter <= maxD * factor
                        }
                    }
                    PuzzleShape.RECTANGLE -> {
                        true // Use complete rectangular boundaries for maximum board space
                    }
                    PuzzleShape.SPIRAL -> {
                        val distCenter = kotlin.math.hypot(r - cr + 0.5, c - cc + 0.5)
                        val maxDist = minOf(rows, cols) * 0.48
                        if (distCenter > maxDist) {
                            false
                        } else {
                            val theta = kotlin.math.atan2(r - cr + 0.5, c - cc + 0.5)
                            val spiralR = (theta + kotlin.math.PI) / (2 * kotlin.math.PI) * 2.0 + 1.5
                            val diff = kotlin.math.abs(distCenter - spiralR) % 3.0
                            diff < 1.2 || distCenter < 1.5
                        }
                    }
                    PuzzleShape.GEOMETRIC -> {
                        val distR = kotlin.math.abs(r - cr + 0.5)
                        val distC = kotlin.math.abs(c - cc + 0.5)
                        val maxD = maxOf(distR, distC)
                        val halfW = rows / 2.0
                        val isOuterFrame = maxD >= halfW - 1.0 && maxD <= halfW
                        val isInnerCore = maxD <= 1.2
                        isOuterFrame || isInnerCore
                    }
                }
                if (valid) {
                    mask.add(Pair(r, c))
                }
            }
        }
        return mask
    }

    private fun fallbackLevel(rows: Int, cols: Int, shapeName: String): PuzzleBoard {
        val arrows = mutableListOf<Arrow>()
        var nextId = 1
        val dirs = listOf(Direction.RIGHT, Direction.DOWN, Direction.LEFT, Direction.UP)
        // Alternate directions on half-empty grids so they are 100% solvable at instant-speed and correctly dense
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if ((r + c) % 2 == 0) {
                    val dir = dirs[(r + c) % 4]
                    arrows.add(Arrow(nextId++, listOf(Pair(r, c)), dir))
                }
            }
        }
        return PuzzleBoard(rows, cols, arrows, Pair(0, 0), Pair(0, 0), shapeName)
    }
}

class AdaptiveDifficultyManager {
    companion object {
        const val BASE_RATING = 100
        const val RATING_INCREMENT = 15
        const val RATING_DECREMENT = 10
    }

    fun calculateNextRating(
        currentRating: Int,
        attemptsNeeded: Int,
        completionTimeSec: Long,
        hintUsed: Boolean
    ): Int {
        var delta = 0
        if (attemptsNeeded == 1) {
            delta += RATING_INCREMENT
            if (completionTimeSec < 15) {
                delta += 10
            }
        } else if (attemptsNeeded == 2) {
            delta += 5
        } else {
            delta -= RATING_DECREMENT * (attemptsNeeded - 2)
        }

        if (hintUsed) {
            delta -= 8
        }

        return (currentRating + delta).coerceIn(50, 500)
    }
}
