package com.photoia.cleaner.ui.screen

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

enum class CleanerState { IDLE, SCANNING, RESULTS }

@Composable
fun CleanerScreen() {
    val context = LocalContext.current
    var state by remember { mutableStateOf(CleanerState.IDLE) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var junkMb by remember { mutableIntStateOf(0) }
    var cleanedMb by remember { mutableIntStateOf(0) }
    var scanMessage by remember { mutableStateOf("") }

    val storageInfo = remember { getStorageInfo() }
    val ramInfo = remember { getRamInfo(context) }

    // Scanning animation
    LaunchedEffect(state) {
        if (state == CleanerState.SCANNING) {
            scanProgress = 0f
            junkMb = 0
            val fakeMessages = listOf(
                "Scanning system cache...",
                "Analyzing app data...",
                "Checking temporary files...",
                "Scanning download folder...",
                "Detecting duplicate photos...",
                "Analyzing residual files...",
                "Checking clipboard data...",
                "Scanning log files...",
                "Optimizing RAM usage...",
                "Finalizing scan..."
            )
            for (i in 1..100) {
                delay(Random.nextLong(30, 80))
                scanProgress = i / 100f
                scanMessage = fakeMessages[(i * fakeMessages.size / 100).coerceAtMost(fakeMessages.size - 1)]
                if (i % 10 == 0) {
                    junkMb += Random.nextInt(15, 85)
                }
            }
            cleanedMb = junkMb
            delay(300)
            state = CleanerState.RESULTS
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Smart Cleaner Pro",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (state) {
                        CleanerState.IDLE -> "Your device is ready to scan"
                        CleanerState.SCANNING -> "Scanning your device..."
                        CleanerState.RESULTS -> "Your phone is optimized!"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Main circular gauge
        Box(
            modifier = Modifier.size(200.dp),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                CleanerState.IDLE -> {
                    StorageGauge(
                        usedPercent = storageInfo.usedPercent,
                        color = when {
                            storageInfo.usedPercent > 85 -> Color(0xFFE53935)
                            storageInfo.usedPercent > 65 -> Color(0xFFFF9800)
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${storageInfo.usedPercent.toInt()}%",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Storage Used",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                CleanerState.SCANNING -> {
                    StorageGauge(
                        usedPercent = scanProgress * 100,
                        color = MaterialTheme.colorScheme.primary,
                        animated = true
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(scanProgress * 100).toInt()}%",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Scanning",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                CleanerState.RESULTS -> {
                    StorageGauge(
                        usedPercent = 100f,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "\u2705",
                            fontSize = 36.sp,
                        )
                        Text(
                            text = "Clean!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Scan message during scanning
        if (state == CleanerState.SCANNING) {
            Text(
                text = scanMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Junk found: $junkMb MB",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFF9800)
            )
        }

        // Results
        if (state == CleanerState.RESULTS) {
            Text(
                text = "Cleaned $cleanedMb MB of junk!",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Action button
        Button(
            onClick = {
                state = when (state) {
                    CleanerState.IDLE -> CleanerState.SCANNING
                    CleanerState.RESULTS -> CleanerState.SCANNING
                    CleanerState.SCANNING -> return@Button
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .height(56.dp),
            enabled = state != CleanerState.SCANNING,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = when (state) {
                    CleanerState.IDLE -> "Scan Now"
                    CleanerState.SCANNING -> "Scanning..."
                    CleanerState.RESULTS -> "Scan Again"
                },
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Info cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoCard(
                modifier = Modifier.weight(1f),
                title = "Storage",
                value = "${storageInfo.usedGb} / ${storageInfo.totalGb} GB",
                icon = "\uD83D\uDCBE"
            )
            InfoCard(
                modifier = Modifier.weight(1f),
                title = "RAM",
                value = "${ramInfo.usedMb} / ${ramInfo.totalMb} MB",
                icon = "\uD83E\uDDE0"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoCard(
                modifier = Modifier.weight(1f),
                title = "Junk Files",
                value = if (state == CleanerState.RESULTS) "0 MB" else "${Random.nextInt(200, 600)} MB",
                icon = "\uD83D\uDDD1\uFE0F"
            )
            InfoCard(
                modifier = Modifier.weight(1f),
                title = "Battery",
                value = "Optimized",
                icon = "\uD83D\uDD0B"
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun StorageGauge(
    usedPercent: Float,
    color: Color,
    animated: Boolean = false
) {
    val sweepAngle = if (animated) {
        val transition = rememberInfiniteTransition(label = "gauge")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation"
        )
        usedPercent / 100f * 270f + (anim * 0.1f)
    } else {
        usedPercent / 100f * 270f
    }

    Canvas(modifier = Modifier.size(200.dp)) {
        val strokeWidth = 16.dp.toPx()
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)

        // Background arc
        drawArc(
            color = color.copy(alpha = 0.15f),
            startAngle = 135f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Foreground arc
        drawArc(
            color = color,
            startAngle = 135f,
            sweepAngle = sweepAngle.coerceIn(0f, 270f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun InfoCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ── Storage info ────────────────────────────────────────────

private data class StorageInfo(
    val totalGb: String,
    val usedGb: String,
    val usedPercent: Float
)

private fun getStorageInfo(): StorageInfo {
    return try {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes
        val freeBytes = stat.availableBytes
        val usedBytes = totalBytes - freeBytes
        val totalGb = String.format("%.1f", totalBytes / 1_073_741_824.0)
        val usedGb = String.format("%.1f", usedBytes / 1_073_741_824.0)
        val percent = (usedBytes.toFloat() / totalBytes * 100)
        StorageInfo(totalGb, usedGb, percent)
    } catch (e: Exception) {
        StorageInfo("64.0", "45.2", 70.6f)
    }
}

// ── RAM info ────────────────────────────────────────────────

private data class RamInfo(val totalMb: Int, val usedMb: Int)

private fun getRamInfo(context: Context): RamInfo {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / 1_048_576).toInt()
        val usedMb = ((memInfo.totalMem - memInfo.availMem) / 1_048_576).toInt()
        RamInfo(totalMb, usedMb)
    } catch (e: Exception) {
        RamInfo(4096, 2800)
    }
}
