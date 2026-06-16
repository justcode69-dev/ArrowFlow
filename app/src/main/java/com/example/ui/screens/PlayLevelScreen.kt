package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.GameAudioManager
import com.example.game.*
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.PI

@Composable
fun PlayLevelScreen(
    viewModel: GameViewModel,
    onBackToMenu: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val profile by viewModel.userProfile.collectAsState()
    val state by viewModel.playState.collectAsState()

    val board = state.board

    val handleBack = {
        viewModel.exitTutorial()
        onBackToMenu()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC)) // Polar Snow minimal clean workspace
            .testTag("play_level_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. HEADER HUD STATUS CARD
            PlayHUDHeader(
                levelNum = if (state.gameMode is GameMode.Campaign) state.levelId else 999,
                gameMode = state.gameMode,
                hints = profile.hintsCount,
                score = profile.score,
                rankPoints = profile.rankPoints,
                onBack = handleBack,
                onPauseToggle = { viewModel.setPauseState(true) },
                board = board,
                state = state
            )

            // 2. MAIN CENTERED GAMEPLAY MAZE OR CONTAINER
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (board != null) {
                    GameBoardWidget(
                        board = board,
                        state = state,
                        viewModel = viewModel
                    )
                } else {
                    CircularProgressIndicator(color = Color(0xFF2FA4FF))
                }
            }

            // 3. BOTTOM CONTROL BUTTONS (Hidden during onboarding)
            if (state.gameMode !is GameMode.Tutorial) {
                PlayBottomControls(
                    isSimulating = state.isSimulating,
                    hintsCount = profile.hintsCount,
                    onHintRequest = { viewModel.requestHint() },
                    onRestart = { viewModel.loadLevel(state.levelId, profile.rankPoints) }
                )
            } else {
                Spacer(modifier = Modifier.height(60.dp))
            }
        }

        // --- PAUSE MENU MODAL ---
        if (state.showPauseMenu) {
            PauseMenuOverlay(
                sfxEnabled = profile.sfxEnabled,
                musicEnabled = profile.musicEnabled,
                onDismiss = { viewModel.setPauseState(false) },
                onToggleSfx = { viewModel.toggleSfx() },
                onToggleMusic = { viewModel.toggleMusic() },
                onResume = { viewModel.setPauseState(false) },
                onRestart = {
                    viewModel.loadLevel(state.levelId, profile.rankPoints)
                },
                onExit = onBackToMenu
            )
        }

        // --- GAME OVER MODAL ---
        if (state.showGameOverOverlay) {
            GameOverOverlay(
                onWatchAd = { viewModel.watchAdToRevive() },
                onRestart = { viewModel.loadLevel(state.levelId, profile.rankPoints) },
                onExit = onBackToMenu
            )
        }

        // --- WINNER RESULTS OVERLAY ---
        if (state.showResultsOverlay) {
            ResultsOverlayWidget(
                isWin = true,
                attempts = state.attempts,
                gameMode = state.gameMode,
                onNext = {
                    if (state.gameMode is GameMode.Campaign) {
                        viewModel.loadLevel(state.levelId + 1, profile.rankPoints)
                    } else if (state.gameMode is GameMode.Tutorial) {
                        viewModel.loadLevel(1, profile.rankPoints)
                    } else {
                        onBackToMenu()
                    }
                },
                onExit = onBackToMenu
            )
        }
    }
}

// --- SUB SCREEN LAYOUTS ---

@Composable
fun PlayHUDHeader(
    levelNum: Int,
    gameMode: GameMode,
    hints: Int,
    score: Int,
    rankPoints: Int,
    onBack: () -> Unit,
    onPauseToggle: () -> Unit,
    board: PuzzleBoard?,
    state: PlayState
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack, 
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color(0xFFF1F5F9), CircleShape)
                        .testTag("play_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        tint = Color(0xFF1E293B)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = (board?.shapeName ?: "Symmetric Grid").uppercase(),
                        fontSize = 11.sp,
                        color = Color(0xFF2FA4FF),
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = if (gameMode is GameMode.Campaign) "Level $levelNum" else if (gameMode is GameMode.Tutorial) "How to Play" else "Daily Puzzle",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0F172A)
                    )
                }

                IconButton(
                    onClick = onPauseToggle, 
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color(0xFFF1F5F9), CircleShape)
                        .testTag("pause_toggle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Pause",
                        tint = Color(0xFF1E293B),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0xFFE2E8F0))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Remaining Arrows Count indicator
                val total = board?.arrows?.size ?: 0
                val escaped = board?.arrows?.count { it.isEscaped } ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow, 
                        contentDescription = "Arrows Left", 
                        tint = Color(0xFF2FA4FF), 
                        modifier = Modifier.size(18.dp).rotate(-45f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${total - escaped} Left", 
                        color = Color(0xFF334155), 
                        fontSize = 14.sp, 
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // High-fidelity dynamic graphic hearts lives block
                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (i in 1..3) {
                        Icon(
                            imageVector = Icons.Default.Favorite, 
                            contentDescription = "Lives Heart", 
                            tint = if (i <= state.hearts) Color(0xFFFF4B4B) else Color(0xFFCBD5E1), 
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                }

                // ELO rating badge
                Box(
                    modifier = Modifier
                        .background(Color(0xFFE0F2FE), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "RATING: $rankPoints", 
                        color = Color(0xFF0369A1), 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

// GPU optimized procedural particle structure
data class FXParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val size: Float,
    val maxLife: Int,
    val life: Int,
    val alpha: Float = 1.0f,
    val gravity: Float = 0f,
    val isConfetti: Boolean = false,
    val rotation: Float = 0f,
    val rotSpeed: Float = 0f
)

data class ComboBadge(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val life: Float, // 1f down to 0f
    val vx: Float,
    val vy: Float,
    val color: Color
)

fun interpolatePath(points: List<Offset>, progress: Float): Offset? {
    if (points.isEmpty()) return null
    if (points.size == 1) return points[0]
    
    val totalSegments = points.size - 1
    val segmentProgress = progress * totalSegments
    val segmentIndex = segmentProgress.toInt().coerceIn(0, totalSegments - 1)
    val localProgress = segmentProgress - segmentIndex
    
    val start = points[segmentIndex]
    val end = points[segmentIndex + 1]
    
    return Offset(
        x = start.x + (end.x - start.x) * localProgress,
        y = start.y + (end.y - start.y) * localProgress
    )
}

fun easeOutCubic(t: Float): Float {
    val f = 1f - t
    return 1f - f * f * f
}

fun DrawScope.drawArrowBodyLineScaled(
    orderedPoints: List<Pair<Int, Int>>,
    cellW: Float,
    cellH: Float,
    scaleFactor: Float,
    start: Offset,
    end: Offset,
    offsetX: Float,
    offsetY: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        if (orderedPoints.size > 2) {
            for (i in 1 until orderedPoints.size - 1) {
                val p = orderedPoints[i]
                val rawX = (p.second + 0.5f) * cellW + offsetX
                val rawY = (p.first + 0.5f) * cellH + offsetY
                
                val tail = orderedPoints.first()
                val head = orderedPoints.last()
                val arrowCenterX = (tail.second + head.second) * 0.5f + 0.5f
                val arrowCenterY = (tail.first + head.first) * 0.5f + 0.5f
                val cxPx = arrowCenterX * cellW + offsetX
                val cyPx = arrowCenterY * cellH + offsetY
                
                val finalX = cxPx + (rawX - cxPx) * scaleFactor
                val finalY = cyPx + (rawY - cyPx) * scaleFactor
                
                lineTo(finalX, finalY)
            }
        }
        lineTo(end.x, end.y)
    }
    
    val cornerRadius = cellW * 0.38f
    val pathEffect = if (orderedPoints.size > 2) PathEffect.cornerPathEffect(cornerRadius) else null
    
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidth * scaleFactor,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = pathEffect
        )
    )
}

@Composable
fun GameBoardWidget(
    board: PuzzleBoard,
    state: PlayState,
    viewModel: GameViewModel
) {
    val density = LocalDensity.current.density
    val rows = board.rows
    val cols = board.cols

    // Advanced Tactile & Visual Feedback States
    var particles by remember { mutableStateOf(listOf<FXParticle>()) }
    var combos by remember { mutableStateOf(listOf<ComboBadge>()) }
    val activePulses = remember { mutableStateMapOf<Int, Float>() } // ArrowId -> pulseProgress (0f..1f)
    val previousBlockedStates = remember { mutableStateMapOf<Int, Boolean>() }
    val previousSlidingStates = remember { mutableStateMapOf<Int, Boolean>() }
    val arrowScales = remember { mutableStateMapOf<Int, Float>() } // ArrowId -> baseScale
    val arrowheadPath = remember { Path() }

    // Camera shake/nudge systems
    var cameraShakeEnergy by remember { mutableStateOf(0f) }
    var cameraOffsetX by remember { mutableStateOf(0f) }
    var cameraOffsetY by remember { mutableStateOf(0f) }

    // Board level clear flash systems
    var boardFlashAlpha by remember { mutableStateOf(0f) }
    var clearedTriggered by remember { mutableStateOf(false) }

    // Touch inputs tracker
    var pressedArrowId by remember { mutableStateOf<Int?>(null) }
    var isPressActive by remember { mutableStateOf(false) }

    // Active touch scaling
    val pressingScale by animateFloatAsState(
        targetValue = if (isPressActive) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Float.MIN_VALUE, // Pure elastic snapping back
            stiffness = Spring.StiffnessLow
        ),
        label = "pressingScale"
    )

    // Zoom on clear state
    val boardScale by animateFloatAsState(
        targetValue = if (state.isLevelCleared) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "boardScale"
    )

    // Flowing hint pulse directional trail helper progress meter
    val hintFlowTime = rememberInfiniteTransition(label = "hintFlow")
    val hintFlowProgress by hintFlowTime.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hintFlowProgress"
    )

    // Glowing victory path transition and progress
    val victoryGlowAlpha by animateFloatAsState(
        targetValue = if (state.isLevelCleared) 1f else 0f,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "victoryGlowAlpha"
    )
    val victoryFlowTransition = rememberInfiniteTransition(label = "victoryFlow")
    val victoryFlowProgress by victoryFlowTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "victoryFlowProgress"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .scale(boardScale)
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White, RoundedCornerShape(32.dp))
            .border(4.dp, Color.White, RoundedCornerShape(32.dp))
            .padding(16.dp)
            .testTag("game_arena_board")
    ) {
        val cellWidthPx = constraints.maxWidth.toFloat() / cols
        val cellHeightPx = constraints.maxHeight.toFloat() / rows

        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val pulseScale by infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulseScale"
        )

        // Continuous Physics + Animation Frame Loop
        LaunchedEffect(board, state.isLevelCleared) {
            // Track initial status for combos & chain indicators
            previousBlockedStates.clear()
            previousSlidingStates.clear()
            board.arrows.forEach {
                previousBlockedStates[it.id] = board.isArrowBlocked(it)
                previousSlidingStates[it.id] = it.isSliding
            }

            var lastTimeNanos = System.nanoTime()
            while (true) {
                withFrameNanos { frameTimeNanos ->
                    val dt = ((frameTimeNanos - lastTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    lastTimeNanos = frameTimeNanos

                    // Reset when not cleared
                    if (!state.isLevelCleared) {
                        clearedTriggered = false
                    }

                    // 1. Full Board Flash logic
                    if (boardFlashAlpha > 0f) {
                        boardFlashAlpha = (boardFlashAlpha - dt * 2.5f).coerceAtLeast(0f)
                    }

                    // 2. Camera feedback shakes (Disabled for a smooth, calm, premium and non-distracting visual gameplay)
                    cameraOffsetX = 0f
                    cameraOffsetY = 0f
                    cameraShakeEnergy = 0f

                    // 3. Ambient near-completion visual tension sparkles (Disabled for a clean, non-distracting aesthetic)

                    // 4. Update existing system particles
                    particles = particles.mapNotNull { p ->
                        val nextLife = p.life - 1
                        if (nextLife <= 0) null
                        else {
                            p.copy(
                                x = p.x + p.vx,
                                y = p.y + p.vy,
                                vy = p.vy + p.gravity,
                                life = nextLife,
                                alpha = nextLife.toFloat() / p.maxLife,
                                rotation = p.rotation + p.rotSpeed
                            )
                        }
                    }

                    // 5. Update rising Combo badge texts (Disabled to keep gameplay calm and clutter-free)
                    combos = emptyList()

                    // 6. Monitor slide transitions to issue camera nudges (Disabled camera shaking)

                    // 7. Client side ripple pulses update (Crucial for satisfying chain feedback)
                    activePulses.keys.toList().forEach { id ->
                        val progress = activePulses[id] ?: 0f
                        val next = progress + dt * 2.5f
                        if (next >= 1f) {
                            activePulses.remove(id)
                        } else {
                            activePulses[id] = next
                        }
                    }

                    // 8. Monitor newly unlocked items (Chain reactions are kept for satisfaction, but with NO shake or sparkles)
                    var newlyUnlockedCount = 0
                    board.arrows.forEach { arrow ->
                        if (!arrow.isEscaped) {
                            val wasBlocked = previousBlockedStates[arrow.id] ?: true
                            val isBlockedNow = board.isArrowBlocked(arrow)
                            if (wasBlocked && !isBlockedNow) {
                                activePulses[arrow.id] = 0f // Spark pulsing glow
                                newlyUnlockedCount++
                            }
                            previousBlockedStates[arrow.id] = isBlockedNow
                        }
                    }

                    // 9. Piece scale tracking with NO escape blast particles
                    board.arrows.forEach { arrow ->
                        if (arrow.isSliding) {
                            arrowScales[arrow.id] = 1.0f
                        } else if (arrow.isEscaped) {
                            val prevScale = arrowScales[arrow.id] ?: 1f
                            if (prevScale > 0f) {
                                arrowScales[arrow.id] = (prevScale - dt * 4.5f).coerceAtLeast(0f)
                            }
                        } else {
                            arrowScales[arrow.id] = 1f
                        }
                    }

                    // 10. Win flash & central shockwave particle explosion (Simplified to light, gentle falling confetti)
                    if (state.isLevelCleared && !clearedTriggered) {
                        clearedTriggered = true
                        boardFlashAlpha = 0.5f

                        val confettiColors = listOf(
                            Color(0xFF60A5FA), Color(0xFFFFB300), Color(0xFF34D399),
                            Color(0xFFF43F5E), Color(0xFFA78BFA), Color(0xFF06B6D4)
                        )

                        // Spawn gentle drifting confetti from the top
                        repeat(18) {
                            val rx = (Math.random() * constraints.maxWidth).toFloat()
                            val ry = (-20f - Math.random() * 40f).toFloat()
                            particles = particles + FXParticle(
                                x = rx,
                                y = ry,
                                vx = (Math.random() * 2f - 1f).toFloat() * density,
                                vy = (Math.random() * 2.5f + 1.5f).toFloat() * density,
                                color = confettiColors.shuffled().first(),
                                size = (Math.random() * 8f + 4f).toFloat() * density,
                                maxLife = 150,
                                life = 150,
                                gravity = 0.03f * density,
                                isConfetti = true,
                                rotation = (Math.random() * 360f).toFloat(),
                                rotSpeed = (Math.random() * 4f - 2f).toFloat()
                            )
                        }
                    }

                    // Constant light confetti streams if victory state remains active
                    if (state.isLevelCleared) {
                        if (Math.random() < 0.22) {
                            val confColors = listOf(
                                Color(0xFF60A5FA), Color(0xFFFFB300), Color(0xFF34D399),
                                Color(0xFFF43F5E), Color(0xFFA78BFA)
                            )
                            val startX = (Math.random() * constraints.maxWidth).toFloat()
                            particles = particles + FXParticle(
                                x = startX,
                                y = -20f,
                                vx = (Math.random() * 1.5f - 0.75f).toFloat() * density,
                                vy = (Math.random() * 2f + 1.5f).toFloat() * density,
                                color = confColors.shuffled().first(),
                                size = (Math.random() * 8f + 4f).toFloat() * density,
                                maxLife = 140,
                                life = 140,
                                gravity = 0.03f * density,
                                isConfetti = true,
                                rotation = (Math.random() * 360f).toFloat(),
                                rotSpeed = (Math.random() * 4f - 2f).toFloat()
                            )
                        }
                    }
                }
            }
        }

        // Find closest grid coordinate
        fun findClosestCell(offsetX: Float, offsetY: Float): Pair<Int, Int>? {
            var minDistance = Float.MAX_VALUE
            var closestCell: Pair<Int, Int>? = null
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val cx = (c + 0.5f) * cellWidthPx
                    val cy = (r + 0.5f) * cellHeightPx
                    val dist = sqrt((offsetX - cx) * (offsetX - cx) + (offsetY - cy) * (offsetY - cy))
                    if (dist < minDistance) {
                        minDistance = dist
                        closestCell = Pair(r, c)
                    }
                }
            }
            val maxAllowedDist = cellWidthPx * 1.15f
            return if (minDistance < maxAllowedDist) closestCell else null
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(board) {
                    detectTapGestures(
                        onPress = { offset ->
                            val cell = findClosestCell(offset.x, offset.y)
                            val arrow = cell?.let { board.getArrowAt(it.first, it.second) }
                            if (arrow != null && !arrow.isSliding && !arrow.isBlockedShaking) {
                                pressedArrowId = arrow.id
                                isPressActive = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isPressActive = false
                                    viewModel.tapArrow(cell.first, cell.second)
                                    pressedArrowId = null
                                }
                            }
                        }
                    )
                }
        ) {
            // 1. DRAW SUBTLE SPHERICAL / DOT MATRIX GRID PLACEMENTS
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    drawCircle(
                        color = Color(0xFFF1F5F9),
                        radius = 3.dp.toPx(),
                        center = Offset((c + 0.5f) * cellWidthPx, (r + 0.5f) * cellHeightPx)
                    )
                }
            }

            // 1b. Glowing solution path drawing removed for a clean, minimalist appearance

            // 2. DRAW EACH UNIQUE ARROW / SLIDER PIECE
            val maxExitDist = maxOf(rows, cols) * cellWidthPx

            val escapedCount = board.arrows.count { it.isEscaped }
            val isNearCompletion = board.arrows.size > 1 && (escapedCount.toFloat() / board.arrows.size) >= 0.75f

            for (arrow in board.arrows) {
                if (arrow.isEscaped) continue

                val progress = arrow.slideProgress
                val isSliding = arrow.isSliding

                var slideX = 0f
                var slideY = 0f
                var stretchFactor = 1.0f
                val angleWobble = 0f
                val energyWaveProgress = -1f

                if (isSliding) {
                    // Instantly slide along the arrow direction with subtle Ease-Out Cubic interpolation
                    val easedProg = easeOutCubic(progress)
                    slideX = arrow.direction.dc * maxExitDist * easedProg
                    slideY = arrow.direction.dr * maxExitDist * easedProg
                }

                // Subtle, calm directional wiggle/nudge for blocked pieces
                val shakeAmount = if (arrow.isBlockedShaking) {
                    val angle = (System.currentTimeMillis() % 1000) * 0.04
                    (sin(angle) * 3f * density).toFloat()
                } else 0f
                val shakeX = arrow.direction.dc * shakeAmount
                val shakeY = arrow.direction.dr * shakeAmount

                val isHinted = state.highlightedHintCell != null && arrow.occupies(state.highlightedHintCell.first, state.highlightedHintCell.second)

                // No cartoon bounce effects on hints for high visual quality
                val bounceX = 0f
                val bounceY = 0f

                val baseColor = when {
                    isSliding -> Color(0xFF60A5FA) // Highlight selected/sliding piece light blue
                    isHinted -> Color(0xFF60A5FA)  // Highlight suggested piece softly in light-blue
                    else -> Color(0xFF1E2233)     // Uniform dark navy charcoal base
                }

                val tail = arrow.points.first()
                val head = arrow.points.last()

                // Gentle breathing scale pulse for hinted pieces
                val hintScalePulse = if (isHinted) {
                    1.03f + 0.05f * sin(hintFlowProgress * 2 * PI.toFloat())
                } else 1.0f

                // Scaled base accounting for pointer pressed state and charging tension
                val arrowScale = (arrowScales[arrow.id] ?: 1f) * (if (arrow.id == pressedArrowId) pressingScale else 1f) * stretchFactor * hintScalePulse

                fun getScaledOffset(r: Float, c: Float): Offset {
                    val rawX = (c + 0.5f) * cellWidthPx + slideX + shakeX + bounceX + cameraOffsetX
                    val rawY = (r + 0.5f) * cellHeightPx + slideY + shakeY + bounceY + cameraOffsetY

                    val arrowCenterX = (tail.second + head.second) * 0.5f + 0.5f
                    val arrowCenterY = (tail.first + head.first) * 0.5f + 0.5f
                    val cxPx = arrowCenterX * cellWidthPx + slideX + shakeX + bounceX + cameraOffsetX
                    val cyPx = arrowCenterY * cellHeightPx + slideY + shakeY + bounceY + cameraOffsetY

                    return Offset(
                        x = cxPx + (rawX - cxPx) * arrowScale,
                        y = cyPx + (rawY - cyPx) * arrowScale
                    )
                }

                val orderedPoints = if (arrow.points.size > 1) {
                    val tailCoord = arrow.points.first()
                    val headCoord = arrow.points.last()
                    val dr = arrow.direction.dr
                    val dc = arrow.direction.dc
                    val projFirst = tailCoord.first * dr + tailCoord.second * dc
                    val projLast = headCoord.first * dr + headCoord.second * dc
                    if (projFirst > projLast) arrow.points.reversed() else arrow.points
                } else {
                    arrow.points
                }

                val startOffset = if (orderedPoints.size == 1) {
                    getScaledOffset(
                        orderedPoints.first().first.toFloat() - arrow.direction.dr * 0.25f,
                        orderedPoints.first().second.toFloat() - arrow.direction.dc * 0.25f
                    )
                } else {
                    getScaledOffset(orderedPoints.first().first.toFloat(), orderedPoints.first().second.toFloat())
                }

                val endOffset = if (orderedPoints.size == 1) {
                    getScaledOffset(
                        orderedPoints.first().first.toFloat() + arrow.direction.dr * 0.25f,
                        orderedPoints.first().second.toFloat() + arrow.direction.dc * 0.25f
                    )
                } else {
                    getScaledOffset(orderedPoints.last().first.toFloat(), orderedPoints.last().second.toFloat())
                }

                val headDirection = if (orderedPoints.size >= 2) {
                    val tipCoord = orderedPoints.last()
                    val secondLast = orderedPoints[orderedPoints.size - 2]
                    val sDr = tipCoord.first - secondLast.first
                    val sDc = tipCoord.second - secondLast.second
                    getDirectionFromVector(sDr, sDc)
                } else {
                    arrow.direction
                }

                val strokePx = 3.6f.dp.toPx()
                val currentStrokeWidth = strokePx * arrowScale
                val headLen = currentStrokeWidth * 2.3f
                val hAngleRad = headDirection.angleDegrees * (PI / 180.0)
                val hCos = cos(hAngleRad).toFloat()
                val hSin = sin(hAngleRad).toFloat()

                // Shorten the body end offset so the line terminates perfectly inside the arrowhead
                val bodyEndOffset = Offset(
                    x = endOffset.x - headLen * hCos,
                    y = endOffset.y - headLen * hSin
                )

                // Static coordinates mapped for sweeps (kept for compatibility)
                val arrowScreenPoints = arrow.points.map { pt ->
                    Offset((pt.second + 0.5f) * cellWidthPx, (pt.first + 0.5f) * cellHeightPx)
                }

                // Rotational transform wrapper for flight variations
                val pivotCenter = Offset(
                    x = ((tail.second + head.second) * 0.5f + 0.5f) * cellWidthPx + slideX + shakeX + bounceX + cameraOffsetX,
                    y = ((tail.first + head.first) * 0.5f + 0.5f) * cellHeightPx + slideY + shakeY + bounceY + cameraOffsetY
                )

                drawContext.canvas.save()
                drawContext.transform.rotate(angleWobble, pivotCenter)
                with(this) {
                    // Base piece fade-out multiplier while leaving off-screen
                    val fadeAlpha = if (arrow.isSliding) (1f - progress * 0.35f).coerceIn(0f, 1f) else 1f

                    if (isHinted) {
                        // Draw thin outline for hinted arrow piece (drawn behind the main body)
                        val outlineColor = Color(0xFF93C5FD).copy(alpha = fadeAlpha)
                        val extraStrokeWidth = 1.6f.dp.toPx()
                        drawArrowBodyLineScaled(
                            orderedPoints = orderedPoints,
                            cellW = cellWidthPx,
                            cellH = cellHeightPx,
                            scaleFactor = arrowScale,
                            start = startOffset,
                            end = bodyEndOffset,
                            offsetX = 0f,
                            offsetY = 0f,
                            color = outlineColor,
                            strokeWidth = strokePx + extraStrokeWidth
                        )
                        drawArrowhead(
                            tip = endOffset,
                            direction = headDirection,
                            color = outlineColor,
                            strokeWidth = currentStrokeWidth + extraStrokeWidth * arrowScale,
                            path = arrowheadPath
                        )
                    }

                    // Draw main body line with uniform stroke width
                    drawArrowBodyLineScaled(
                        orderedPoints = orderedPoints,
                        cellW = cellWidthPx,
                        cellH = cellHeightPx,
                        scaleFactor = arrowScale,
                        start = startOffset,
                        end = bodyEndOffset,
                        offsetX = 0f,
                        offsetY = 0f,
                        color = baseColor.copy(alpha = baseColor.alpha * fadeAlpha),
                        strokeWidth = strokePx
                    )

                    // Draw solid filled triangular arrowhead centered perfectly on the endpoint
                    drawArrowhead(
                        tip = endOffset,
                        direction = headDirection,
                        color = baseColor.copy(alpha = baseColor.alpha * fadeAlpha),
                        strokeWidth = currentStrokeWidth,
                        path = arrowheadPath
                    )
                }
                drawContext.canvas.restore()
            }

            // 4. DRAW SYSTEM PARTICLES OVER COMPOSABLES
            particles.forEach { p ->
                if (p.isConfetti) {
                    val halfSize = p.size / 2f
                    val path = Path().apply {
                        val angleRad = Math.toRadians(p.rotation.toDouble())
                        val cosA = Math.cos(angleRad).toFloat()
                        val sinA = Math.sin(angleRad).toFloat()

                        val cx1 = -halfSize; val cy1 = -halfSize
                        val cx2 = halfSize; val cy2 = -halfSize
                        val cx3 = halfSize; val cy3 = halfSize
                        val cx4 = -halfSize; val cy4 = halfSize

                        moveTo(p.x + (cx1 * cosA - cy1 * sinA), p.y + (cx1 * sinA + cy1 * cosA))
                        lineTo(p.x + (cx2 * cosA - cy2 * sinA), p.y + (cx2 * sinA + cy2 * cosA))
                        lineTo(p.x + (cx3 * cosA - cy3 * sinA), p.y + (cx3 * sinA + cy3 * cosA))
                        lineTo(p.x + (cx4 * cosA - cy4 * sinA), p.y + (cx4 * sinA + cy4 * cosA))
                        close()
                    }
                    drawPath(path = path, color = p.color.copy(alpha = p.alpha))
                } else {
                    drawCircle(
                        color = p.color.copy(alpha = p.alpha),
                        radius = p.size,
                        center = Offset(p.x, p.y)
                    )
                }
            }

            // 5. Board Clear White Flash Effect Overlay
            if (boardFlashAlpha > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = boardFlashAlpha),
                    size = this.size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(32.dp.toPx(), 32.dp.toPx())
                )
            }
        }

        // Overlay Box for floating/rising Combo text alerts
        combos.forEach { combo ->
            val scaleAnim = 0.8f + 0.4f * sin(combo.life * Math.PI.toFloat()).toFloat()
            Text(
                text = combo.text,
                color = combo.color.copy(alpha = combo.life),
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(
                        x = with(LocalDensity.current) { combo.x.toDp() },
                        y = with(LocalDensity.current) { combo.y.toDp() }
                    )
                    .scale(scaleAnim)
            )
        }

        if (state.gameMode is GameMode.Tutorial) {
            val cellWidthDp = maxWidth / cols
            val cellHeightDp = maxHeight / rows

            val activeTutorialCell = when (state.tutorialStep) {
                1 -> Pair(0, 1) // Piece 1
                2 -> Pair(1, 2) // Piece 2
                3 -> if (state.isBlockedTapped) Pair(2, 2) else Pair(2, 1) // Piece 4 or Piece 3
                4 -> Pair(2, 1) // Piece 3
                else -> null
            }

            if (activeTutorialCell != null) {
                val centerRow = activeTutorialCell.first
                val centerCol = activeTutorialCell.second

                Box(
                    modifier = Modifier
                        .size(cellWidthDp)
                        .offset(x = cellWidthDp * centerCol, y = cellHeightDp * centerRow)
                        .background(Color(0x1600FFCC), CircleShape)
                        .border(2.dp, Color(0xFF00FFCC).copy(alpha = pulseScale), CircleShape)
                )

                val handTransition = rememberInfiniteTransition(label = "handAnim")
                val handScale by handTransition.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 0.82f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "handScale"
                )
                val handTranslateY by handTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 10f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "handTranslateY"
                )

                val handOffsetX = cellWidthDp * (centerCol + 0.5f) - 16.dp
                val handOffsetY = cellHeightDp * (centerRow + 0.5f) - 16.dp

                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Hand Pointer Indicator",
                    tint = Color(0xFFFF0066),
                    modifier = Modifier
                        .size(42.dp)
                        .offset(x = handOffsetX, y = handOffsetY + handTranslateY.dp)
                        .scale(handScale)
                )
            }

            val tutorialText = when (state.tutorialStep) {
                1 -> "TAP on the highlighted arrow! Arrows slide out of the board in the direction they point."
                2 -> "Superb! Tapping arrows starts their movement. Try tapping this next piece!"
                3 -> if (!state.isBlockedTapped)
                    "Blocked arrows CANNOT move. Try tapping this blocked piece to see what happens!"
                    else "Blocked! Arrows can't cross paths. Tap the highlighted helper arrow to clear its path!"
                4 -> "That freed the path! Now tap this newly unlocked piece to escape!"
                else -> "Awesome puzzle! Complete the board now to finish."
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .testTag("tutorial_speech_bubble"),
                colors = CardDefaults.cardColors(containerColor = Color(0xE60F172A)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Tutorial Guidance",
                        tint = Color(0xFF00FFCC),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = tutorialText,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}



/**
 * Helper function to obtain cardinal direction from segment delta coordinates.
 */
fun getDirectionFromVector(dr: Int, dc: Int): Direction {
    return when {
        dr == -1 && dc == 0 -> Direction.UP
        dr == 1 && dc == 0 -> Direction.DOWN
        dr == 0 && dc == -1 -> Direction.LEFT
        dr == 0 && dc == 1 -> Direction.RIGHT
        else -> Direction.RIGHT
    }
}

// Elegant, solid filled, razor-sharp triangular arrowhead perfectly centered on the final segment
fun DrawScope.drawArrowhead(
    tip: Offset,
    direction: Direction,
    color: Color,
    strokeWidth: Float,
    path: Path
) {
    val headLength = strokeWidth * 2.3f
    val headWidth = strokeWidth * 2.3f
    val halfW = headWidth / 2f

    val angleRad = direction.angleDegrees * (PI / 180.0)
    val cosA = cos(angleRad).toFloat()
    val sinA = sin(angleRad).toFloat()

    // Base point of the arrowhead (back along the arrow axis)
    val backX = tip.x - headLength * cosA
    val backY = tip.y - headLength * sinA

    // Left and right corners of the arrowhead base
    val leftX = backX - halfW * sinA
    val leftY = backY + halfW * cosA

    val rightX = backX + halfW * sinA
    val rightY = backY - halfW * cosA

    path.reset()
    path.moveTo(tip.x, tip.y)
    path.lineTo(leftX, leftY)
    path.lineTo(rightX, rightY)
    path.close()

    drawPath(
        path = path,
        color = color,
        style = androidx.compose.ui.graphics.drawscope.Fill
    )
}

@Composable
fun PlayBottomControls(
    isSimulating: Boolean,
    hintsCount: Int,
    onHintRequest: () -> Unit,
    onRestart: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // HINT BUTTON
        Box(contentAlignment = Alignment.TopEnd) {
            IconButton(
                onClick = onHintRequest,
                enabled = !isSimulating,
                modifier = Modifier
                    .size(60.dp)
                    .background(Color.White, CircleShape)
                    .border(1.5.dp, Color(0xFFE2E8F0), CircleShape)
                    .testTag("hint_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = "Hint",
                    tint = Color(0xFFEAB308),
                    modifier = Modifier.size(26.dp)
                )
            }
            // Token Count Badge
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(Color(0xFF2FA4FF), CircleShape)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$hintsCount",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.width(36.dp))

        // RELOAD/RESTART BUTTON
        IconButton(
            onClick = onRestart,
            enabled = !isSimulating,
            modifier = Modifier
                .size(60.dp)
                .background(Color.White, CircleShape)
                .border(1.5.dp, Color(0xFFE2E8F0), CircleShape)
                .testTag("restart_level_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Restart",
                tint = Color(0xFF475569),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

// --- FLOATING POPUPS & SYSTEM OVERLAYS ---

@Composable
fun PauseMenuOverlay(
    sfxEnabled: Boolean,
    musicEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleMusic: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x76090D16))
            .clickable { onDismiss() }
            .testTag("pause_menu_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .background(Color.White, RoundedCornerShape(28.dp))
                .clickable(enabled = false) { }
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "PUZZLE PAUSED",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF2FA4FF),
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Take a Breath",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF0F172A)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AudioToggleButtonLight(
                    label = "SOUNDS",
                    enabled = sfxEnabled,
                    onClick = onToggleSfx,
                    icon = Icons.Default.VolumeUp,
                    modifier = Modifier.weight(1f)
                )

                AudioToggleButtonLight(
                    label = "MUSIC",
                    enabled = musicEnabled,
                    onClick = onToggleMusic,
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LightMenuBtn(text = "Resume", isPrimary = true, testTag = "resume_btn", onClick = onResume)
                LightMenuBtn(text = "Restart Level", isPrimary = false, testTag = "restart_btn", onClick = onRestart)
                LightMenuBtn(text = "Main Menu", isPrimary = false, testTag = "exit_to_menu_btn", onClick = onExit)
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    onWatchAd: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990F172A))
            .testTag("game_over_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .background(Color.White, RoundedCornerShape(28.dp))
                .border(2.dp, Color(0xFFEF4444).copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.FavoriteBorder,
                contentDescription = "Broken Heart",
                tint = Color(0xFFFF4B4B),
                modifier = Modifier.size(54.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "OUT OF LIVES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFF4B4B),
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Don't Give Up!",
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF0F172A)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onWatchAd,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)), // Forest Emerald Ad-recovery
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("revive_via_ad_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.PlayCircle, contentDescription = "Video Ad Icon")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Revive +3 Hearts (Ad)", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExit,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1f)
                        .testTag("exit_gameover_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(text = "Menu", color = Color(0xFF475569), fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2FA4FF), contentColor = Color.White),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1.2f)
                        .testTag("restart_gameover_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(text = "Restart", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AudioToggleButtonLight(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) Color(0xFFE0F2FE) else Color(0xFFF1F5F9)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) Color(0xFF0284C7) else Color(0xFF64748B),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                color = if (enabled) Color(0xFF0369A1) else Color(0xFF64748B),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
fun LightMenuBtn(
    text: String,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) Color(0xFF2FA4FF) else Color(0xFFF1F5F9),
            contentColor = if (isPrimary) Color.White else Color(0xFF334155)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun ResultsOverlayWidget(
    isWin: Boolean,
    attempts: Int,
    gameMode: GameMode,
    onNext: () -> Unit,
    onExit: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    // Playful spring entry pop scale animation
    val popScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.4f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "popScale"
    )

    // Running counter animation for ELO rating difference increase
    var animatedRatingChange by remember { mutableStateOf(0) }
    LaunchedEffect(isVisible) {
        if (isVisible) {
            val duration = 750L
            val steps = 25
            for (i in 1..steps) {
                animatedRatingChange = (100 * (i.toFloat() / steps)).toInt()
                delay(duration / steps)
            }
        }
    }

    // Button Entry Bounce scaling
    var startBounce by remember { mutableStateOf(false) }
    LaunchedEffect(isVisible) {
        if (isVisible) {
            delay(1100)
            startBounce = true
        }
    }
    val buttonScale by animateFloatAsState(
        targetValue = if (startBounce) 1.0f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "buttonScaleBounce"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99090D16))
            .testTag("results_overlay_window"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .scale(popScale)
                .background(Color.White, RoundedCornerShape(32.dp))
                .border(2.dp, Color(0xFFE2E8F0), RoundedCornerShape(32.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (gameMode is GameMode.Tutorial) "TUTORIAL COMPLETED!" else "BOARD CLEARED!",
                color = Color(0xFF2FA4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (gameMode is GameMode.Tutorial) "Great Job!" else "STUNNING!",
                color = Color(0xFF0F172A),
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )

            if (gameMode is GameMode.Tutorial) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You are ready to play.",
                    color = Color(0xFF475569),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Star, 
                    contentDescription = "Star 1", 
                    tint = Color(0xFFFBBF24), 
                    modifier = Modifier.size(42.dp)
                )
                Icon(
                    imageVector = Icons.Default.Star, 
                    contentDescription = "Star 2", 
                    tint = if (gameMode is GameMode.Tutorial || attempts <= 3) Color(0xFFFBBF24) else Color(0xFFE2E8F0), 
                    modifier = Modifier.size(54.dp)
                )
                Icon(
                    imageVector = Icons.Default.Star, 
                    contentDescription = "Star 3", 
                    tint = if (gameMode is GameMode.Tutorial || attempts <= 1) Color(0xFFFBBF24) else Color(0xFFE2E8F0), 
                    modifier = Modifier.size(42.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Premium Level Progression Bar
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (gameMode is GameMode.Tutorial) "TUTORIAL PROGRESS" else "LEVEL PROGRESSION", 
                        fontSize = 10.sp, 
                        color = Color(0xFF64748B), 
                        fontWeight = FontWeight.Bold, 
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "100%", 
                        fontSize = 10.sp, 
                        color = Color(0xFF2FA4FF), 
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                var barProgress by remember { mutableStateOf(0.15f) }
                LaunchedEffect(isVisible) {
                    if (isVisible) {
                        delay(500)
                        androidx.compose.animation.core.animate(
                            initialValue = 0.15f,
                            targetValue = 1.0f,
                            animationSpec = tween(1000, easing = FastOutSlowInEasing)
                        ) { value, _ ->
                            barProgress = value
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(Color(0xFFE2E8F0), CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(barProgress)
                            .background(
                                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF60A5FA), Color(0xFF2FA4FF))
                                ),
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                if (gameMode is GameMode.Tutorial) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "REWARD", fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                        Text(text = "+2 Hints", fontSize = 18.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                    }

                    Divider(modifier = Modifier.height(28.dp).width(1.dp), color = Color(0xFFE2E8F0))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "BONUS", fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                        Text(text = "100 Pts", fontSize = 18.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "TAPS NEEDED", fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                        Text(text = "$attempts", fontSize = 18.sp, color = Color(0xFF0F172A), fontWeight = FontWeight.Black)
                    }

                    Divider(modifier = Modifier.height(28.dp).width(1.dp), color = Color(0xFFE2E8F0))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "RATING DIFF", fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                        Text(text = "+$animatedRatingChange", fontSize = 18.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Black)
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onExit,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    modifier = Modifier
                        .height(52.dp)
                        .weight(1f)
                        .testTag("exit_win_btn"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(text = "Menu", color = Color(0xFF475569), fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onNext,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2FA4FF), contentColor = Color.White),
                    modifier = Modifier
                        .height(52.dp)
                        .weight(1.5f)
                        .scale(buttonScale)
                        .testTag("next_level_btn"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (gameMode is GameMode.Campaign) "Next Level" else if (gameMode is GameMode.Tutorial) "Start Game!" else "Done",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
