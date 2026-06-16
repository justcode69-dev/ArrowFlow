package com.example.ui.screens

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsTracker
import com.example.audio.GameAudioManager
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.UserProfile
import com.example.game.*
import com.example.monetization.AdManager
import com.example.online.FirebaseSyncer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed class GameMode {
    object Campaign : GameMode()
    object DailyChallenge : GameMode()
    object Tutorial : GameMode()
}

data class PlayState(
    val levelId: Int = 1,
    val gameMode: GameMode = GameMode.Campaign,
    val board: PuzzleBoard? = null,
    val isSimulating: Boolean = false,
    val attempts: Int = 1,
    val startTime: Long = 0,
    val hintStage: Int = 0,
    val highlightedHintCell: Pair<Int, Int>? = null,
    val showPauseMenu: Boolean = false,
    val showResultsOverlay: Boolean = false,
    val showGameOverOverlay: Boolean = false, // Out of lives modal
    val isLevelCleared: Boolean = false,
    val currentPath: List<Pair<Int, Int>> = emptyList(), // Compatibility path
    val isErrorState: Boolean = false,
    val errorCell: Pair<Int, Int>? = null,
    val hearts: Int = 3, // 3 Hearts lives system
    val tutorialStep: Int = 1,
    val isBlockedTapped: Boolean = false,
    val isTutorialComplete: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val database = GameDatabase.getDatabase(application)
    private val repository = GameRepository(database.gameDao())
    private val audioManager = GameAudioManager.getInstance(application)

    // Reactive streams from database local stores
    val userProfile: StateFlow<UserProfile> = repository.userProfile
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserProfile()
        )

    val completedLevels = repository.completedLevels.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _playState = MutableStateFlow(PlayState())
    val playState = _playState.asStateFlow()

    // AdMob overlays & mock trackers
    val isShowingAd = AdManager.isShowingAd
    val activeAdType = AdManager.currentActiveAdType

    private var animationJob: Job? = null

    init {
        // First startup telemetry
        AnalyticsTracker.logSessionStart()
        viewModelScope.launch {
            // Load or create local user profile settings
            val profile = repository.getOrCreateUserProfile()
            audioManager.isSfxEnabled = profile.sfxEnabled
            audioManager.isMusicEnabled = profile.musicEnabled
            
            // Generate standard first level
            loadLevel(profile.currentLevel, profile.rankPoints)
        }
    }

    // --- GAME CONTROL LIFECYCLE ---

    fun loadLevel(levelId: Int, difficultyRating: Int) {
        animationJob?.cancel()
        
        viewModelScope.launch {
            _playState.update {
                it.copy(
                    levelId = levelId,
                    gameMode = GameMode.Campaign,
                    board = LevelGenerator.generateLevel(levelId, difficultyRating),
                    isSimulating = false,
                    attempts = 1,
                    startTime = System.currentTimeMillis(),
                    hintStage = 0,
                    highlightedHintCell = null,
                    showPauseMenu = false,
                    showResultsOverlay = false,
                    showGameOverOverlay = false,
                    isLevelCleared = false,
                    currentPath = emptyList(),
                    isErrorState = false,
                    errorCell = null,
                    hearts = 3
                )
            }
            AnalyticsTracker.logLevelStart(levelId, difficultyRating)
        }
    }

    fun loadDailyChallenge() {
        animationJob?.cancel()
        val seed = FirebaseSyncer.getDailyPuzzleSeed()
        val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        
        viewModelScope.launch {
            val challenge = repository.getOrCreateDailyChallenge(dayKey, seed)
            val dailyBoard = LevelGenerator.generateLevel(seed.toInt(), 220)

            _playState.update {
                it.copy(
                    levelId = seed.toInt(),
                    gameMode = GameMode.DailyChallenge,
                    board = dailyBoard,
                    isSimulating = false,
                    attempts = challenge.attemptCount + 1,
                    startTime = System.currentTimeMillis(),
                    hintStage = 0,
                    highlightedHintCell = null,
                    showPauseMenu = false,
                    showResultsOverlay = false,
                    showGameOverOverlay = false,
                    isLevelCleared = false,
                    currentPath = emptyList(),
                    isErrorState = false,
                    errorCell = null,
                    hearts = 3
                )
            }
        }
    }

    fun startTutorial() {
        animationJob?.cancel()
        viewModelScope.launch {
            val arrows = listOf(
                Arrow(id = 1, points = listOf(Pair(0, 1)), direction = Direction.UP),
                Arrow(id = 2, points = listOf(Pair(1, 2)), direction = Direction.RIGHT),
                Arrow(id = 3, points = listOf(Pair(2, 1)), direction = Direction.RIGHT),
                Arrow(id = 4, points = listOf(Pair(2, 2)), direction = Direction.DOWN)
            )
            val tutorialBoard = PuzzleBoard(
                rows = 4,
                cols = 4,
                arrows = arrows,
                shapeName = "Tutorial Grid"
            )

            _playState.update {
                it.copy(
                    levelId = 0,
                    gameMode = GameMode.Tutorial,
                    board = tutorialBoard,
                    isSimulating = false,
                    attempts = 1,
                    startTime = System.currentTimeMillis(),
                    hintStage = 0,
                    highlightedHintCell = null,
                    showPauseMenu = false,
                    showResultsOverlay = false,
                    showGameOverOverlay = false,
                    isLevelCleared = false,
                    currentPath = emptyList(),
                    isErrorState = false,
                    errorCell = null,
                    hearts = 3,
                    tutorialStep = 1,
                    isBlockedTapped = false,
                    isTutorialComplete = false
                )
            }
            AnalyticsTracker.logTutorialStart()
        }
    }

    private fun handleTutorialTap(arrow: Arrow, row: Int, col: Int) {
        val state = _playState.value
        val board = state.board ?: return

        when (state.tutorialStep) {
            1 -> {
                if (arrow.id != 1) return
                triggerTutorialEscape(arrow, 2)
            }
            2 -> {
                if (arrow.id != 2) return
                triggerTutorialEscape(arrow, 3)
            }
            3 -> {
                if (arrow.id == 3) {
                    audioManager.playLoopError()
                    viewModelScope.launch {
                        arrow.isBlockedShaking = true
                        _playState.update { it.copy(isErrorState = true, errorCell = Pair(row, col)) }
                        delay(200)
                        arrow.isBlockedShaking = false
                        _playState.update { it.copy(isErrorState = false, errorCell = null, isBlockedTapped = true) }
                    }
                } else if (arrow.id == 4) {
                    triggerTutorialEscape(arrow, 4)
                }
            }
            4 -> {
                if (arrow.id != 3) return
                triggerTutorialEscape(arrow, 5)
            }
        }
    }

    private fun triggerTutorialEscape(arrow: Arrow, nextStep: Int) {
        audioManager.playTap()
        viewModelScope.launch {
            arrow.isSliding = true
            val steps = 8
            for (i in 1..steps) {
                val progress = i.toFloat() / steps
                _playState.update { st ->
                    st.copy(board = st.board?.apply {
                        arrows.find { it.id == arrow.id }?.slideProgress = progress
                    })
                }
                delay(12)
            }
            arrow.isEscaped = true
            arrow.isSliding = false
            arrow.slideProgress = 1f

            audioManager.playLaserPropagation()
            _playState.update { st ->
                st.copy(
                    board = st.board,
                    tutorialStep = nextStep,
                    isLevelCleared = nextStep == 5,
                    showResultsOverlay = nextStep == 5
                )
            }
            AnalyticsTracker.logTutorialStepCompleted(nextStep - 1)
            if (nextStep == 5) {
                handleTutorialVictory()
            }
        }
    }

    private fun handleTutorialVictory() {
        audioManager.playVictory()
        viewModelScope.launch {
            val elapsedMs = System.currentTimeMillis() - _playState.value.startTime
            val durationSec = elapsedMs / 1000
            
            val profile = repository.getOrCreateUserProfile()
            repository.updateProfile(
                profile.copy(
                    tutorialCompleted = true,
                    hintsCount = profile.hintsCount + 2,
                    score = profile.score + 100
                )
            )
            _playState.update { it.copy(isTutorialComplete = true) }
            AnalyticsTracker.logTutorialComplete(durationSec)
        }
    }

    fun exitTutorial() {
        if (_playState.value.gameMode == GameMode.Tutorial && !_playState.value.isTutorialComplete) {
            AnalyticsTracker.logTutorialDropOff(_playState.value.tutorialStep)
        }
    }

    // Tapping / clicking on an arrow at cell (row, col)
    fun tapArrow(row: Int, col: Int) {
        val state = _playState.value
        val board = state.board ?: return
        if (state.isLevelCleared || state.showGameOverOverlay) return

        val arrow = board.getArrowAt(row, col) ?: return
        if (arrow.isSliding || arrow.isBlockedShaking) return

        if (state.gameMode == GameMode.Tutorial) {
            handleTutorialTap(arrow, row, col)
            return
        }

        val isBlocked = board.isArrowBlocked(arrow)
        if (!isBlocked) {
            // Path is free, trigger sliding animation escape!
            audioManager.playTap()
            viewModelScope.launch {
                arrow.isSliding = true
                // Responsive and fast animation for premium gameplay: 8 steps at ~12ms
                val steps = 8
                for (i in 1..steps) {
                    val progress = i.toFloat() / steps
                    _playState.update { st ->
                        st.copy(board = st.board?.apply {
                            arrows.find { it.id == arrow.id }?.slideProgress = progress
                        })
                    }
                    delay(12) // Highly optimized, matches 60 FPS minimum responsiveness
                }
                _playState.update { st ->
                    arrow.isEscaped = true
                    arrow.isSliding = false
                    arrow.slideProgress = 1f

                    // If they cleared the hint, reset the highlight
                    val isMatchedHint = st.highlightedHintCell != null && arrow.occupies(st.highlightedHintCell.first, st.highlightedHintCell.second)
                    val nextHintStage = if (isMatchedHint) 0 else st.hintStage
                    val nextHintCell = if (nextHintStage == 0) null else st.highlightedHintCell

                    st.copy(
                        board = st.board,
                        hintStage = nextHintStage,
                        highlightedHintCell = nextHintCell
                    )
                }
                audioManager.playLaserPropagation() // Laser POP sound for escaping arrows!
                checkWinState()
            }
        } else {
            // Blocked collision! Shake the arrow in place, flash red, and lose a heart!
            audioManager.playLoopError()
            
            viewModelScope.launch {
                arrow.isBlockedShaking = true
                _playState.update { st ->
                    st.copy(
                        isErrorState = true,
                        errorCell = Pair(row, col),
                        attempts = st.attempts + 1,
                        hearts = (st.hearts - 1).coerceAtLeast(0)
                    )
                }

                val steps = 8
                for (i in 1..steps) {
                    _playState.update { st -> st.copy(board = st.board) } // Force redrawing of frames
                    delay(22)
                }

                arrow.isBlockedShaking = false
                _playState.update { st ->
                    val nextGameOver = st.hearts <= 0
                    st.copy(
                        isErrorState = false,
                        errorCell = null,
                        showGameOverOverlay = nextGameOver,
                        board = st.board
                    )
                }
            }
        }
    }

    // Compatibility tracers mapping to tapArrow to support click-dragging on grid cells safely
    fun startTrace(row: Int, col: Int) {
        tapArrow(row, col)
    }

    fun extendTrace(row: Int, col: Int) {
        tapArrow(row, col)
    }

    fun rotateArrow(row: Int, col: Int) {
        tapArrow(row, col)
    }

    private fun checkWinState() {
        val board = _playState.value.board ?: return
        val allEscaped = board.arrows.all { it.isEscaped }
        if (allEscaped) {
            handleVictory()
        }
    }

    private fun handleVictory() {
        audioManager.playVictory()
        _playState.update { it.copy(isLevelCleared = true, showResultsOverlay = true) }
        
        val elapsedMs = System.currentTimeMillis() - _playState.value.startTime
        val durationSec = elapsedMs / 1000
        val attempts = _playState.value.attempts

        viewModelScope.launch {
            if (_playState.value.gameMode is GameMode.Campaign) {
                val stars = when {
                    attempts <= 1 -> 3
                    attempts <= 3 -> 2
                    else -> 1
                }
                
                val ratingManager = AdaptiveDifficultyManager()
                val profile = userProfile.value
                
                val newRank = ratingManager.calculateNextRating(
                    profile.rankPoints,
                    attempts,
                    durationSec,
                    _playState.value.hintStage > 0
                )

                // Persist stats locally
                repository.completeLevel(_playState.value.levelId, stars, elapsedMs, attempts, _playState.value.hintStage > 0)
                
                // Analytics stats telemetry
                AnalyticsTracker.logLevelCompleted(_playState.value.levelId, stars, durationSec, attempts, _playState.value.hintStage > 0)
                AnalyticsTracker.logDifficultyAdoption(profile.rankPoints, newRank)

                // Sync to cloud if online
                if (FirebaseSyncer.isUserAuthenticated.value) {
                     FirebaseSyncer.backupSaveToCloud(
                          userProfile.value.currentLevel,
                          userProfile.value.score,
                          userProfile.value.hintsCount,
                          userProfile.value.dailyStreak
                     )
                }
            } else {
                val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                repository.completeDailyChallenge(dayKey)
                AnalyticsTracker.logDailyChallengeCompleted(dayKey, userProfile.value.dailyStreak)
            }

            // Ads capping interstitial
            if (_playState.value.levelId % 3 == 0) {
                 AdManager.showInterstitial(getApplication(), userProfile.value.isAdFree)
            }
        }
    }

    // --- LIFE SYSTEM CONTINUANCE & REWIND ads ---

    fun watchAdToRevive() {
        AdManager.showRewardedAd(getApplication()) {
            viewModelScope.launch {
                _playState.update {
                    it.copy(
                        hearts = 3,
                        showGameOverOverlay = false
                    )
                }
                audioManager.playUnlock()
            }
        }
    }

    fun requestHint() {
        val state = _playState.value
        val board = state.board ?: return
        if (state.isSimulating || state.isLevelCleared || state.showGameOverOverlay) return

        viewModelScope.launch {
            val canUse = repository.useHint()
            if (!canUse) {
                // Instantly play a rewarded ad to get a reward hint token
                AdManager.showRewardedAd(getApplication()) {
                    viewModelScope.launch {
                        repository.earnHints(1)
                        requestHint()
                    }
                }
                return@launch
            }

            val nextStage = (state.hintStage + 1).coerceAtMost(3)
            
            // Get actual remaining active pieces on board
            val activeArrows = board.arrows.filter { !it.isEscaped }
            val solvedSequence = ArrowSolver.solve(activeArrows, board.rows, board.cols)
            
            if (solvedSequence != null && solvedSequence.isNotEmpty()) {
                val bestArrowId = solvedSequence.first()
                val targetArrow = board.arrows.find { it.id == bestArrowId }
                if (targetArrow != null) {
                    val highlightCell = targetArrow.points.last() // Accentuate the head arrowhead!
                    _playState.update {
                        it.copy(
                            hintStage = nextStage,
                            highlightedHintCell = highlightCell
                        )
                    }
                    audioManager.playLaserPropagation()
                    AnalyticsTracker.logHintUsed(state.levelId, nextStage)
                }
            } else {
                // No moves possible or already solved, highlight any arbitrary cell
                _playState.update {
                    it.copy(hintStage = nextStage, highlightedHintCell = Pair(0, 0))
                }
            }
        }
    }

    // Resetting, theme toggles, and music
    fun triggerLaserLaunch() {
        val levelId = _playState.value.levelId
        val rating = userProfile.value.rankPoints
        loadLevel(levelId, rating)
    }

    fun purchaseAdFree() {
        viewModelScope.launch {
            val p = userProfile.value
            repository.updateProfile(p.copy(isAdFree = true))
            audioManager.playUnlock()
        }
    }

    fun handleAdCompletion(success: Boolean) {
        AdManager.handleMockAdClosed(success)
    }

    fun setPauseState(show: Boolean) {
        _playState.update { it.copy(showPauseMenu = show) }
    }

    fun toggleSfx() {
        viewModelScope.launch {
            val profile = userProfile.value
            val nextSfx = !profile.sfxEnabled
            audioManager.isSfxEnabled = nextSfx
            repository.updateProfile(profile.copy(sfxEnabled = nextSfx))
            if (nextSfx) audioManager.playTap()
        }
    }

    fun toggleMusic() {
        viewModelScope.launch {
            val profile = userProfile.value
            val nextMusic = !profile.musicEnabled
            audioManager.isMusicEnabled = nextMusic
            repository.updateProfile(profile.copy(musicEnabled = nextMusic))
            if (nextMusic) {
                audioManager.startAmbientBackgroundMusic()
            } else {
                audioManager.stopAmbientBackgroundMusic()
            }
        }
    }

    fun earnRewardFromAd() {
        viewModelScope.launch {
            repository.earnHints(2)
            audioManager.playUnlock()
        }
    }

    fun resetGameProgress() {
        viewModelScope.launch {
            repository.clearProgress()
            val profile = repository.getOrCreateUserProfile()
            loadLevel(1, profile.rankPoints)
        }
    }

    fun playMusicIfEnabled() {
        viewModelScope.launch {
            val profile = repository.getOrCreateUserProfile()
            if (profile.musicEnabled) {
                audioManager.startAmbientBackgroundMusic()
            }
        }
    }

    fun stopMusic() {
        audioManager.stopAmbientBackgroundMusic()
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.stopAmbientBackgroundMusic()
    }
}
