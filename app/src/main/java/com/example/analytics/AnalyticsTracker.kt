package com.example.analytics

import android.util.Log

object AnalyticsTracker {

    private const val TAG = "ArrowFlowAnalytics"

    fun logSessionStart() {
        Log.i(TAG, "EVENT: Session_Start | Timestamp: ${System.currentTimeMillis()}")
    }

    fun logLevelStart(levelId: Int, difficultyRating: Int) {
        Log.i(TAG, "EVENT: Level_Start | Level ID: $levelId | Difficulty Rating: $difficultyRating")
    }

    fun logLevelCompleted(levelId: Int, stars: Int, matchDurationSec: Long, retries: Int, parentHintUsed: Boolean) {
        Log.i(TAG, "EVENT: Level_Complete | Level ID: $levelId | Stars: $stars | Frame Time: ${matchDurationSec}s | Tries: $retries | Hint Used: $parentHintUsed")
    }

    fun logLevelFailed(levelId: Int, countAt: Int) {
        Log.i(TAG, "EVENT: Level_Failed | Level ID: $levelId | Attempt: $countAt")
    }

    fun logHintUsed(levelId: Int, stage: Int) {
        Log.i(TAG, "EVENT: Hint_Used | Level ID: $levelId | Hint Stage Type: $stage")
    }

    fun logAdTriggered(adType: String, isSuccess: Boolean) {
        Log.i(TAG, "EVENT: Ad_Triggered | Type: $adType | Load Success: $isSuccess")
    }

    fun logDailyChallengeCompleted(dayKey: String, finalStreak: Int) {
        Log.i(TAG, "EVENT: Daily_Challenge_Success | Date: $dayKey | Unified Streak: $finalStreak")
    }

    fun logDifficultyAdoption(oldRating: Int, newRating: Int) {
        Log.i(TAG, "EVENT: Difficulty_Adapted | Old rating: $oldRating | Adapted: $newRating")
    }

    fun logTutorialStart() {
        Log.i(TAG, "EVENT: Tutorial_Start | Timestamp: ${System.currentTimeMillis()}")
    }

    fun logTutorialStepCompleted(step: Int) {
        Log.i(TAG, "EVENT: Tutorial_Step_Complete | Step: $step | Timestamp: ${System.currentTimeMillis()}")
    }

    fun logTutorialComplete(durationSec: Long) {
        Log.i(TAG, "EVENT: Tutorial_Complete | Duration: ${durationSec}s | Timestamp: ${System.currentTimeMillis()}")
    }

    fun logTutorialDropOff(step: Int) {
        Log.i(TAG, "EVENT: Tutorial_Drop_Off | Abandoned Step: $step | Timestamp: ${System.currentTimeMillis()}")
    }
}
