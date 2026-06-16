package com.example.monetization

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object AdManager {

    private const val TAG = "ArrowFlowAds"
    
    // Manage interstitial triggers to avoid spoiling player flow
    private var lastInterstitialTimeMs: Long = 0
    private const val INTERSTITIAL_COOLDOWN_MS = 40000 // 40-seconds frequency threshold

    // Ad states exposed to Jetpack Compose for mock interactive triggers
    private val _isShowingAd = MutableStateFlow(false)
    val isShowingAd = _isShowingAd.asStateFlow()

    private val _currentActiveAdType = MutableStateFlow<String?>(null)
    val currentActiveAdType = _currentActiveAdType.asStateFlow()

    private var onAdSuccessRewardCallback: (() -> Unit)? = null

    fun initialize(context: Context) {
        Log.i(TAG, "AdMob SDK - Initializing Google Mobile Ads Service...")
    }

    /**
     * Attempts to trigger an interstitial ad (level transitions, etc.)
     * Returns true if ad display loop launched, false if skipped by frequency limits or user rank.
     */
    fun showInterstitial(context: Context, isAdFree: Boolean): Boolean {
        if (isAdFree) {
            Log.d(TAG, "Interstitial requested but user is Ad-Free (Pro tier). Skipping.")
            return false
        }

        val now = System.currentTimeMillis()
        if (now - lastInterstitialTimeMs < INTERSTITIAL_COOLDOWN_MS) {
            Log.d(TAG, "Interstitial requested but skipped due to throttling cooldown.")
            return false
        }

        lastInterstitialTimeMs = now
        Log.i(TAG, "Triggering Interstitial Ad Placement...")
        
        // Launch fullscreen interactive screen simulation in UI
        _currentActiveAdType.value = "INTERSTITIAL"
        _isShowingAd.value = true
        return true
    }

    /**
     * Launches a dynamic Rewarded Video Ad. Gives hints/energy on completion.
     */
    fun showRewardedAd(context: Context, onRewardEarned: () -> Unit) {
        Log.i(TAG, "Launching Rewarded Ad Placement...")
        onAdSuccessRewardCallback = onRewardEarned
        
        _currentActiveAdType.value = "REWARDED"
        _isShowingAd.value = true
    }

    fun handleMockAdClosed(rewardEarned: Boolean) {
        _isShowingAd.value = false
        if (rewardEarned && _currentActiveAdType.value == "REWARDED") {
            onAdSuccessRewardCallback?.invoke()
            onAdSuccessRewardCallback = null
        }
        _currentActiveAdType.value = null
    }
}
