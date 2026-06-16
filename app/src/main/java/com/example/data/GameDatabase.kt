package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- ENTITIES ---

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val userId: String = "local_player",
    val currentLevel: Int = 1,
    val score: Int = 0,
    val energy: Int = 100,
    val hintsCount: Int = 5,
    val retriesCount: Int = 0,
    val totalPlayTimeSec: Long = 0,
    val totalHintsUsed: Int = 0,
    val isAdFree: Boolean = false,
    val selectedTheme: String = "Default",
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val lastDailyChallengeTimestamp: Long = 0,
    val dailyStreak: Int = 0,
    val rankPoints: Int = 100, // ELO/Rating points for Adaptive Difficulty
    val tutorialCompleted: Boolean = false
)

@Entity(tableName = "levels_completed")
data class LevelCompletion(
    @PrimaryKey val levelId: Int,
    val stars: Int,
    val completionTimeMs: Long,
    val attempts: Int,
    val hintUsed: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_challenges")
data class DailyChallenge(
    @PrimaryKey val dateStr: String, // format YYYY-MM-DD
    val puzzleSeed: Long,
    val completed: Boolean = false,
    val scoreRewarded: Int = 200,
    val attemptCount: Int = 0
)

// --- DAO ---

@Dao
interface GameDao {
    @Query("SELECT * FROM user_profile WHERE userId = :userId LIMIT 1")
    fun getUserProfile(userId: String = "local_player"): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE userId = :userId LIMIT 1")
    suspend fun getUserProfileSync(userId: String = "local_player"): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateProfile(profile: UserProfile)

    @Query("SELECT * FROM levels_completed ORDER BY levelId ASC")
    fun getAllCompletedLevels(): Flow<List<LevelCompletion>>

    @Query("SELECT * FROM levels_completed WHERE levelId = :levelId LIMIT 1")
    suspend fun getLevelCompletion(levelId: Int): LevelCompletion?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLevelCompletion(completion: LevelCompletion)

    @Query("SELECT * FROM daily_challenges WHERE dateStr = :dateStr LIMIT 1")
    fun getDailyChallengeFlow(dateStr: String): Flow<DailyChallenge?>

    @Query("SELECT * FROM daily_challenges WHERE dateStr = :dateStr LIMIT 1")
    suspend fun getDailyChallengeSync(dateStr: String): DailyChallenge?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyChallenge(challenge: DailyChallenge)

    @Query("DELETE FROM levels_completed")
    suspend fun clearAllCompletedLevels()
}

// --- DATABASE ---

@Database(
    entities = [UserProfile::class, LevelCompletion::class, DailyChallenge::class],
    version = 2,
    exportSchema = false
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: GameDatabase? = null

        fun getDatabase(context: Context): GameDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "arrow_flow_game_db"
                )
                .fallbackToDestructiveMigration() // Version Migration Strategy
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// --- REPOSITORY ---

class GameRepository(private val gameDao: GameDao) {

    val userProfile: Flow<UserProfile?> = gameDao.getUserProfile()
    val completedLevels: Flow<List<LevelCompletion>> = gameDao.getAllCompletedLevels()

    suspend fun getOrCreateUserProfile(): UserProfile {
        return gameDao.getUserProfileSync() ?: UserProfile().also {
            gameDao.insertOrUpdateProfile(it)
        }
    }

    suspend fun updateProfile(profile: UserProfile) {
        gameDao.insertOrUpdateProfile(profile)
    }

    suspend fun completeLevel(levelId: Int, stars: Int, completionTimeMs: Long, attempts: Int, hintUsed: Boolean) {
        val completion = LevelCompletion(
            levelId = levelId,
            stars = stars,
            completionTimeMs = completionTimeMs,
            attempts = attempts,
            hintUsed = hintUsed
        )
        gameDao.insertLevelCompletion(completion)

        val profile = getOrCreateUserProfile()
        val nextLevel = if (levelId >= profile.currentLevel) levelId + 1 else profile.currentLevel
        val pointsToAdd = stars * 100 + (if (!hintUsed) 50 else 0)
        
        // Update user stats
        val updatedProfile = profile.copy(
            currentLevel = nextLevel,
            score = profile.score + pointsToAdd,
            energy = (profile.energy + 10).coerceAtMost(100),
            rankPoints = profile.rankPoints + (stars * 10) - (attempts * 2) // Rating system adjustments
        )
        gameDao.insertOrUpdateProfile(updatedProfile)
    }

    suspend fun consumeEnergy(amount: Int): Boolean {
        val profile = getOrCreateUserProfile()
        if (profile.energy >= amount) {
            gameDao.insertOrUpdateProfile(profile.copy(energy = profile.energy - amount))
            return true
        }
        return false
    }

    suspend fun earnHints(amount: Int) {
        val profile = getOrCreateUserProfile()
        gameDao.insertOrUpdateProfile(profile.copy(hintsCount = profile.hintsCount + amount))
    }

    suspend fun useHint(): Boolean {
        val profile = getOrCreateUserProfile()
        if (profile.hintsCount > 0) {
            gameDao.insertOrUpdateProfile(profile.copy(
                hintsCount = profile.hintsCount - 1,
                totalHintsUsed = profile.totalHintsUsed + 1
            ))
            return true
        }
        return false
    }

    fun getDailyChallenge(dateStr: String): Flow<DailyChallenge?> = gameDao.getDailyChallengeFlow(dateStr)

    suspend fun getOrCreateDailyChallenge(dateStr: String, seed: Long): DailyChallenge {
        val existing = gameDao.getDailyChallengeSync(dateStr)
        if (existing != null) return existing
        val newChallenge = DailyChallenge(dateStr = dateStr, puzzleSeed = seed)
        gameDao.insertDailyChallenge(newChallenge)
        return newChallenge
    }

    suspend fun completeDailyChallenge(dateStr: String) {
        val challenge = gameDao.getDailyChallengeSync(dateStr) ?: return
        if (!challenge.completed) {
            gameDao.insertDailyChallenge(challenge.copy(completed = true))
            val profile = getOrCreateUserProfile()
            
            // Check daily streak logic
            val currentTime = System.currentTimeMillis()
            val dayMillis = 24 * 60 * 60 * 1000L
            val lastChallenge = profile.lastDailyChallengeTimestamp
            val streakVal = if (currentTime - lastChallenge in (dayMillis..2 * dayMillis)) {
                profile.dailyStreak + 1
            } else if (currentTime - lastChallenge > 2 * dayMillis) {
                1
            } else {
                profile.dailyStreak
            }

            gameDao.insertOrUpdateProfile(profile.copy(
                score = profile.score + challenge.scoreRewarded,
                hintsCount = profile.hintsCount + 1, // Reward with hints
                lastDailyChallengeTimestamp = currentTime,
                dailyStreak = streakVal
            ))
        }
    }

    suspend fun increaseRetries() {
        val profile = getOrCreateUserProfile()
        gameDao.insertOrUpdateProfile(profile.copy(retriesCount = profile.retriesCount + 1))
    }

    suspend fun clearProgress() {
        gameDao.clearAllCompletedLevels()
        gameDao.insertOrUpdateProfile(UserProfile())
    }
}
