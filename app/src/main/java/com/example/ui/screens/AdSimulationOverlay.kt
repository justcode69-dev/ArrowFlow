package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AdSimulationOverlay(
    adType: String,
    onComplete: (Boolean) -> Unit
) {
    var secondsLeft by remember { mutableStateOf(5) }
    var adClaimable by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        adClaimable = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE005050A))
            .testTag("ad_simulation_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF161925), Color(0xFF0F1016))
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircleFilled,
                    contentDescription = "Ad Icon",
                    tint = Color(0xFF00FFCC),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (adType == "REWARDED") "SPONSOR REWARD VIDEO" else "SPONSOR ANNOUNCEMENT",
                    color = Color.LightGray,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Pulse progress ring
            Text(
                text = if (secondsLeft > 0) "$secondsLeft" else "🌟",
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                color = if (secondsLeft > 0) Color(0xFFFF0066) else Color(0xFF00FFCC)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (secondsLeft > 0) "Generating your reward..." else "Ad completed!",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )

            if (adType == "REWARDED") {
                Text(
                    text = "Watch 5 seconds to earn +2 Hints!",
                    color = Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            LinearProgressIndicator(
                progress = { (5f - secondsLeft) / 5f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .testTag("ad_progress"),
                color = Color(0xFF00FFCC),
                trackColor = Color(0x24FFFFFF)
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = { onComplete(secondsLeft == 0) },
                enabled = adClaimable || adType == "INTERSTITIAL", // interstitials can be skipped, rewards must satisfy timer
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (adClaimable) Color(0xFF00FFCC) else Color(0xFF2E3347),
                    contentColor = if (adClaimable) Color.Black else Color.Gray
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ad_action_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Skip Action"
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (adClaimable) "Claim & Return" else if (adType == "INTERSTITIAL") "Skip Announcement" else "Reward Locked",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}
