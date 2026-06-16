package com.example.online

import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.*

data class LeaderboardEntry(
    val username: String,
    val score: Int,
    val level: Int,
    val isCurrentUser: Boolean = false
)

object FirebaseSyncer {

    private const val TAG = "ArrowFlowFirebase"

    private val _isUserAuthenticated = MutableStateFlow(false)
    val isUserAuthenticated = _isUserAuthenticated.asStateFlow()

    private val _userUsername = MutableStateFlow<String?>(null)
    val userUsername = _userUsername.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud = _isSyncingCloud.asStateFlow()

    // Expose mock global leaderboards containing real and top player entries
    private val _globalLeaderboard = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    val globalLeaderboard = _globalLeaderboard.asStateFlow()

    init {
        generateInitialLeaderboard()
    }

    private fun generateInitialLeaderboard() {
        _globalLeaderboard.value = listOf(
            LeaderboardEntry("ArrowMaster_99", 58200, 142),
            LeaderboardEntry("Red_Flow", 49100, 118),
            LeaderboardEntry("ZenPuzzler", 42300, 95),
            LeaderboardEntry("ApexVector", 37800, 84),
            LeaderboardEntry("GravityArrow", 29900, 71),
            LeaderboardEntry("FlowChaser", 18500, 42),
            LeaderboardEntry("VectorNewbie", 4200, 12)
        )
    }

    /**
     * Firebase Social Authentication Flow.
     */
    suspend fun authenticateUser(email: String, username: String): Boolean {
        _isSyncingCloud.value = true
        delay(1500) // Simulated OAuth check with Firebase API
        _userUsername.value = username
        _isUserAuthenticated.value = true
        _isSyncingCloud.value = false
        Log.i(TAG, "FirebaseAuth: User $email signed in successfully. Token: oauth_mock_uuid_39148")
        
        updateLeaderboardOnAuth(username, 0, 1)
        return true
    }

    /**
     * Firestore Cloud Backup Save System.
     */
    suspend fun backupSaveToCloud(
        localLevel: Int,
        totalScore: Int,
        hintsLeft: Int,
        dailyChallengeStreak: Int
    ): Boolean {
        if (!_isUserAuthenticated.value) {
            Log.w(TAG, "CloudSave Error: User not signed in to sync data.")
            return false
        }

        _isSyncingCloud.value = true
        delay(1000) // Simulated Firestore upload
        _isSyncingCloud.value = false
        
        Log.i(TAG, "Firestore Cloud Save Sync complete: Profile Level $localLevel, Score $totalScore, Streak $dailyChallengeStreak")
        
        // Update user on global leaderboard rankings
        _userUsername.value?.let { username ->
            updateLeaderboardOnAuth(username, totalScore, localLevel)
        }
        return true
    }

    /**
     * Restores backup profile records from Firebase.
     */
    suspend fun restoreSaveFromCloud(): Map<String, Any>? {
        if (!_isUserAuthenticated.value) return null
        
        _isSyncingCloud.value = true
        delay(1200)
        _isSyncingCloud.value = false

        Log.i(TAG, "Firestore: Cloud Data successfully restored to device local store.")
        return mapOf(
            "currentLevel" to 22,
            "score" to 4450,
            "hintsCount" to 12,
            "dailyStreak" to 3
        )
    }

    private fun updateLeaderboardOnAuth(username: String, score: Int, level: Int) {
        val currentEntries = _globalLeaderboard.value.filter { it.username != username }
        val finalUserEntry = LeaderboardEntry(username, score, level, isCurrentUser = true)
        
        val newList = (currentEntries + finalUserEntry).sortedByDescending { it.score }
        _globalLeaderboard.value = newList
    }

    fun logout() {
        _isUserAuthenticated.value = false
        _userUsername.value = null
        // Regenerate leaderboard to omit user active entry
        generateInitialLeaderboard()
    }

    /**
     * Generates a daily seed derived from the current calendar day key.
     */
    fun getDailyPuzzleSeed(): Long {
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val dateString = dateFormat.format(Date())
        return dateString.toLongOrNull() ?: 12345678L
    }
}
