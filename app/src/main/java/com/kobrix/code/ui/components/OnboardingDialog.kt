package com.kobrix.code.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kobrix.code.ui.theme.KobrixPalette

private data class OnboardingStep(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val body: String
)

private val ONBOARDING_STEPS = listOf(
    OnboardingStep(
        icon = Icons.Rounded.AutoAwesome,
        badge = "1 / 4 · WELCOME",
        title = "Kobrix Code",
        body = "An autonomous AI coding agent, multi-tab code editor, browser & Linux/SSH studio — packed into a tiny 2.97 MB Android app."
    ),
    OnboardingStep(
        icon = Icons.Rounded.Key,
        badge = "2 / 4 · BYOK PRIVACY",
        title = "Connect your own API key",
        body = "Open Settings → AI models & providers to add OpenAI, Anthropic, OpenRouter, or any custom endpoint. Your keys and chats stay strictly on your phone."
    ),
    OnboardingStep(
        icon = Icons.Rounded.FolderOpen,
        badge = "3 / 4 · WORKSPACES",
        title = "Work in real folders",
        body = "Pick any project folder on your phone. Every read, edit, diff checkpoint, and 1-tap revert stays scoped strictly inside your active folder."
    ),
    OnboardingStep(
        icon = Icons.Rounded.Extension,
        badge = "4 / 4 · EXTEND",
        title = "Skills, MCP & Linux/SSH",
        body = "Install global skills or create agent personas once and reuse them in every project. Test MCP servers live, switch between 13 languages (+ RTL), or connect to an SSH VPS."
    )
)

@Composable
fun OnboardingDialog(
    palette: KobrixPalette,
    onDismiss: () -> Unit
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = ONBOARDING_STEPS[stepIndex]
    val isLast = stepIndex == ONBOARDING_STEPS.lastIndex

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.cardStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.crimsonSoft,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = step.icon,
                            contentDescription = null,
                            tint = palette.crimsonPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = CircleShape,
                    color = palette.cardElevated,
                    border = BorderStroke(1.dp, palette.cardStroke)
                ) {
                    Text(
                        step.badge,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.crimsonPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    step.title,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    step.body,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = palette.textMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                // Progress dots
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ONBOARDING_STEPS.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (idx == stepIndex) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (idx == stepIndex) palette.crimsonPrimary else palette.cardStroke)
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIndex > 0) {
                        TextButton(onClick = { stepIndex-- }) {
                            Text("Back", color = palette.textMuted, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("Skip", color = palette.textMuted, fontWeight = FontWeight.Medium)
                        }
                    }
                    Button(
                        onClick = {
                            if (isLast) onDismiss() else stepIndex++
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.crimsonPrimary)
                    ) {
                        Text(
                            if (isLast) "Get started" else "Next",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
