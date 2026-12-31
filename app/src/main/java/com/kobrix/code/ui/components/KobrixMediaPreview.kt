package com.kobrix.code.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kobrix.code.ui.theme.LocalKobrixPalette
import java.io.File

private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif")
private val VIDEO_EXTS = setOf("mp4", "webm", "mkv", "mov")

private val mediaPathRegex = Regex(
    """(?i)(?:^|[\s`"'\[\(:])((?:/[^\s`"'\)\]]+|[\w./\\-]+)\.(?:png|jpe?g|webp|gif|mp4|webm|mkv|mov))"""
)

fun isImagePath(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in IMAGE_EXTS
fun isVideoPath(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in VIDEO_EXTS

/**
 * Finds real, existing image/video files referenced in a chat message or tool output
 * relative to the active workspace root directory.
 */
fun resolveInlineMediaFiles(
    workspaceRootPath: String,
    text: String,
    extraPaths: List<String> = emptyList()
): List<File> {
    if (workspaceRootPath.isBlank()) return emptyList()
    val root = File(workspaceRootPath)
    val candidates = linkedSetOf<String>()
    extraPaths.forEach { if (it.isNotBlank()) candidates += it.trim() }
    mediaPathRegex.findAll(text).forEach { m ->
        val raw = m.groupValues[1].trim()
        if (!raw.startsWith("http://", true) && !raw.startsWith("https://", true)) {
            candidates += raw
        }
    }
    return candidates.mapNotNull { relOrAbs ->
        val f = if (relOrAbs.startsWith("/")) File(relOrAbs) else File(root, relOrAbs)
        if (f.exists() && f.isFile && (isImagePath(f.name) || isVideoPath(f.name))) f else null
    }.distinctBy { it.canonicalPath }.take(6)
}

@Composable
fun InlineMediaCard(
    file: File,
    modifier: Modifier = Modifier
) {
    if (isImagePath(file.name)) {
        InlineImageCard(file = file, modifier = modifier)
    } else if (isVideoPath(file.name)) {
        InlineVideoCard(file = file, modifier = modifier)
    }
}

@Composable
fun InlineImageCard(
    file: File,
    modifier: Modifier = Modifier
) {
    val p = LocalKobrixPalette.current
    var fullscreen by remember { mutableStateOf(false) }
    val bitmap = remember(file.absolutePath, file.lastModified()) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 1280) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }

    if (bitmap == null) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { fullscreen = true },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column {
            Image(
                bitmap = bitmap,
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 300.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Color(0xFF111216))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = file.name,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text("${(file.length() / 1024).coerceAtLeast(1)} KB", fontSize = 10.5.sp, color = p.textMuted)
            }
        }
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = file.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
                IconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(18.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun InlineVideoCard(
    file: File,
    modifier: Modifier = Modifier
) {
    val p = LocalKobrixPalette.current
    var playing by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column {
            if (!playing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(Color(0xFF101218))
                        .clickable { playing = true },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = p.crimsonPrimary,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                        }
                        Text("Tap to play inline", color = Color(0xFFE5E7EB), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(Color.Black),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val mc = MediaController(ctx)
                            mc.setAnchorView(this)
                            setMediaController(mc)
                            setVideoURI(Uri.fromFile(file))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    onRelease = { vv ->
                        runCatching { vv.stopPlayback() }
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = file.name,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (playing) "Playing" else "${(file.length() / 1024).coerceAtLeast(1)} KB",
                    fontSize = 10.5.sp,
                    color = if (playing) p.emeraldBadge else p.textMuted
                )
            }
        }
    }
}
