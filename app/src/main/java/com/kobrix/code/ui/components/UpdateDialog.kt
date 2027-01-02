package com.kobrix.code.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kobrix.code.BuildConfig
import com.kobrix.code.engine.update.KobrixAppUpdater
import com.kobrix.code.engine.update.KobrixUpdateState
import com.kobrix.code.ui.theme.LocalKobrixPalette
import kotlinx.coroutines.launch

/**
 * Animated in-app update modal for Kobrix Code showing version jump, release notes,
 * live APK download progress, and one-tap Install / Skip / Later actions.
 */
@Composable
fun KobrixUpdateDialog(
    state: KobrixUpdateState,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = LocalKobrixPalette.current
    val successColor = Color(0xFF10B981)
    val release = when (state) {
        is KobrixUpdateState.Available -> state.release
        is KobrixUpdateState.Downloading -> state.release
        is KobrixUpdateState.ReadyToInstall -> state.release
        else -> return
    }

    val pulse = rememberInfiniteTransition(label = "kobrixUpdPulse")
    val logoScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "logoScale"
    )

    Dialog(
        onDismissRequest = { if (state !is KobrixUpdateState.Downloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = p.cardBg,
            border = BorderStroke(1.dp, p.cardStroke),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .scale(logoScale)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xFF14161F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("K", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "New update ready",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.textPrimary
                        )
                        if (release.publishedAt.isNotBlank()) {
                            Text(
                                "Released ${release.publishedAt}",
                                fontSize = 11.5.sp,
                                color = p.textMuted
                            )
                        }
                    }
                }

                // Version jump pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(successColor.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        color = p.textMuted
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(14.dp), tint = successColor)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        release.tag,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = successColor
                    )
                    if (release.apkSizeBytes > 0L) {
                        Text(
                            "  ·  ${formatMb(release.apkSizeBytes)}",
                            fontSize = 11.5.sp,
                            color = p.textMuted
                        )
                    }
                }

                // Release notes
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.cardElevated,
                    border = BorderStroke(1.dp, p.cardStroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp, max = 260.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            "What's new",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.crimsonPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            release.notes,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = p.textPrimary
                        )
                    }
                }

                // Download progress
                if (state is KobrixUpdateState.Downloading) {
                    val progress = if (state.totalBytes > 0L) {
                        (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = p.crimsonPrimary,
                            trackColor = p.cardStroke,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            if (state.totalBytes > 0L) {
                                "Downloading… ${formatMb(state.downloadedBytes)} / ${formatMb(state.totalBytes)} (${(progress * 100).toInt()}%)"
                            } else {
                                "Downloading… ${formatMb(state.downloadedBytes)}"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = p.textMuted
                        )
                    }
                }

                // Actions
                when (state) {
                    is KobrixUpdateState.ReadyToInstall -> {
                        Button(
                            onClick = { KobrixAppUpdater.installApk(ctx, state.apkFile) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                        ) {
                            Icon(Icons.Outlined.InstallMobile, null, Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Install ${release.tag}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    is KobrixUpdateState.Downloading -> {
                        OutlinedButton(
                            onClick = { KobrixAppUpdater.openReleasePage(ctx, release.htmlUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, p.cardStroke)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, null, Modifier.size(16.dp), tint = p.textPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Open on GitHub", color = p.textPrimary)
                        }
                    }
                    else -> {
                        Button(
                            onClick = {
                                scope.launch { KobrixAppUpdater.downloadAndInstall(ctx, release) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                        ) {
                            Icon(Icons.Outlined.Download, null, Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (release.apkUrl.isNotBlank()) "Update now" else "Open release",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (state !is KobrixUpdateState.Downloading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { KobrixAppUpdater.skipVersion(ctx, release.version) }) {
                            Text("Skip version", color = p.textMuted)
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Later", color = p.textPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

private fun formatMb(bytes: Long): String =
    String.format("%.2f MB", bytes / (1024.0 * 1024.0))
