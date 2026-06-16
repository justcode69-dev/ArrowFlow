package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserProfile
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    profile: UserProfile,
    onNavigateToPlay: () -> Unit,
    onNavigateToDaily: () -> Unit,
    onNavigateToLeaderboard: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    // Elegant background animation coordinates
    val infiniteTransition = rememberInfiniteTransition()
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(40000, easing = LinearEasing)
        )
    )

    val pulsingRadius by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = SineToSinusoidalEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080D))
            .testTag("main_menu_screen")
    ) {
        // --- AMBIENT PLASMA COSMIC DUST CANVAS BACKING ---
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerX = width / 2
            val centerY = height * 0.45f
            
            // Draw radial dark space glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1B00FFCC), Color(0x000F1016)),
                    center = Offset(centerX, centerY),
                    radius = width * 0.8f * pulsingRadius
                ),
                center = Offset(centerX, centerY),
                radius = width * 0.8f * pulsingRadius
            )

            // Draw glowing node dots revolving in deep space orbits
            val rads = Math.toRadians(rotationAngle.toDouble())
            val orbits = listOf(
                Pair(width * 0.35f, 0.4),
                Pair(width * 0.55f, -0.6),
                Pair(width * 0.75f, 0.2)
            )

            for ((dist, speedFactor) in orbits) {
                val theta = rads * speedFactor
                val dotX = centerX + dist * cos(theta).toFloat()
                val dotY = centerY + dist * sin(theta).toFloat()
                drawCircle(
                    color = Color(0xFF00FFCC).copy(alpha = 0.5f),
                    radius = 4.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
                // Draw connecting orbital alignment vectors
                drawCircle(
                    color = Color(0x0900FFCC),
                    radius = dist,
                    center = Offset(centerX, centerY),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --- HEADER TITLE SECTIONS ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingFlat,
                        contentDescription = "Arrow Right Dec",
                        tint = Color(0xFFFF0066),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "V E C T O R  S Y N C",
                        color = Color(0xFFFF0066),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "ARROW FLOW",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 44.sp
                )

                Text(
                    text = "REDIRECTION PUZZLE SYSTEM",
                    color = Color.Gray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // --- MAIN INTERACTIVE BUTTON LIST ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MenuButton(
                    text = "PLAY CAMPAIGN",
                    subText = "Level ${profile.currentLevel} | Rating ${profile.rankPoints}",
                    icon = Icons.Default.PlayArrow,
                    colorAccent = Color(0xFF00FFCC),
                    testTag = "play_campaign_button",
                    onClick = onNavigateToPlay
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SquareIconButton(
                            text = "DAILY TASK",
                            subText = if (profile.dailyStreak > 0) "Streak: ${profile.dailyStreak}d" else "Play Daily",
                            icon = Icons.Default.CalendarToday,
                            colorAccent = Color(0xFFFFCC00),
                            testTag = "daily_task_menu_button",
                            onClick = onNavigateToDaily
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SquareIconButton(
                            text = "STANDINGS",
                            subText = "Global Ranks",
                            icon = Icons.Default.Leaderboard,
                            colorAccent = Color(0xFF9933FF),
                            testTag = "leaderboard_menu_button",
                            onClick = onNavigateToLeaderboard
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SquareIconButton(
                            text = "PROFILE",
                            subText = "${profile.score} PTS",
                            icon = Icons.Default.Person,
                            colorAccent = Color(0xFF0099FF),
                            testTag = "profile_menu_button",
                            onClick = onNavigateToProfile
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SquareIconButton(
                            text = "AUDIO / INFO",
                            subText = "Sound Control",
                            icon = Icons.Default.Settings,
                            colorAccent = Color(0xFFBEBEBE),
                            testTag = "settings_menu_button",
                            onClick = onNavigateToSettings
                        )
                    }
                }
            }

            // --- BOTTOM STATISTICS PREVIEW CARD ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
                    .background(Color(0x13FFFFFF), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                StatusItem(label = "ENERGY", value = "${profile.energy}%", icon = Icons.Default.Bolt, tint = Color(0xFFFF9900))
                StatusItem(label = "HINTS", value = "${profile.hintsCount}", icon = Icons.Default.Lightbulb, tint = Color(0xFFFFCC00))
                StatusItem(label = "RETRIES", value = "${profile.retriesCount}", icon = Icons.Default.Refresh, tint = Color(0xFFE0E0E0))
            }
        }
    }
}

// Private timing helper for back animations
private val SineToSinusoidalEasing = Easing { fraction ->
    sin(fraction * Math.PI - Math.PI / 2).toFloat() * 0.5f + 0.5f
}

// --- COMPOSE CUSTOM STYLISH BUTTONS CONFIGS ---

@Composable
fun MenuButton(
    text: String,
    subText: String,
    icon: ImageVector,
    colorAccent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = Color(0x1BFFFFFF)),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(colorAccent.copy(alpha = 0.5f), Color.Transparent))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(colorAccent.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = text,
                        tint = colorAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = text,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = subText,
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Forward Action",
                tint = Color.Gray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SquareIconButton(
    text: String,
    subText: String,
    icon: ImageVector,
    colorAccent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = Color(0x15FFFFFF)),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.verticalGradient(listOf(colorAccent.copy(alpha = 0.3f), Color.Transparent))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = colorAccent,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = subText,
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun StatusItem(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(
                text = label,
                color = Color.Gray,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = value,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
