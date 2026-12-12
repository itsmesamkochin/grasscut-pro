package com.grasscut.pro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun FlipClockDisplay(
    elapsedSec: Long,
    isRunning: Boolean,
    isPaused: Boolean
) {
    val p = LocalAppPalette.current
    val hrs = String.format(Locale.US, "%02d", elapsedSec / 3600)
    val mins = String.format(Locale.US, "%02d", (elapsedSec % 3600) / 60)
    val secs = String.format(Locale.US, "%02d", elapsedSec % 60)

    val digitColor = when {
        isRunning -> p.accentHi
        isPaused -> p.amber
        else -> p.text
    }
    val cardBorder = when {
        isRunning -> p.borderHi
        isPaused -> p.amber.copy(alpha = 0.45f)
        else -> p.border
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlipUnit(value = hrs, label = "HRS", digitColor = digitColor, borderColor = cardBorder)
        FlipColon(color = if (isRunning) p.accentHi else if (isPaused) p.amber else p.muted)
        FlipUnit(value = mins, label = "MIN", digitColor = digitColor, borderColor = cardBorder)
        FlipColon(color = if (isRunning) p.accentHi else if (isPaused) p.amber else p.muted)
        FlipUnit(value = secs, label = "SEC", digitColor = digitColor, borderColor = cardBorder)
    }
}

@Composable
private fun FlipColon(color: Color) {
    Text(
        text = ":",
        color = color,
        fontSize = 30.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 0.dp).offset(y = (-10).dp)
    )
}

@Composable
private fun FlipUnit(
    value: String,
    label: String,
    digitColor: Color,
    borderColor: Color
) {
    val p = LocalAppPalette.current
    var prevValue by remember { mutableStateOf(value) }
    val flipAnim = remember { Animatable(0f) }

    LaunchedEffect(value) {
        if (value != prevValue) {
            flipAnim.snapTo(0f)
            flipAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
            prevValue = value
        }
    }

    val rotation = (1f - flipAnim.value) * -90f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.size(width = 86.dp, height = 82.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            0.0f to p.flipTop,
                            0.49f to p.flipTop.copy(alpha = 0.85f),
                            0.51f to p.flipBot,
                            1.0f to p.flipBot.copy(alpha = 0.95f)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = value,
                    color = digitColor,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp,
                    modifier = Modifier.graphicsLayer {
                        if (flipAnim.isRunning) {
                            rotationX = rotation * 0.45f
                            cameraDistance = 12f * density
                        }
                    }
                )
                // Mechanical center split line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color.Black.copy(alpha = 0.78f))
                        .align(Alignment.Center)
                )
                // Left & right hinge notches
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 2.dp)
                        .size(width = 4.dp, height = 10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .size(width = 4.dp, height = 10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            color = p.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp
        )
    }
}
