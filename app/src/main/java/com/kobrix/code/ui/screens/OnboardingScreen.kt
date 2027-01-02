package com.kobrix.code.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.ui.components.KobrixEmblem
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.KobrixPalette
import com.kobrix.code.ui.theme.LocalKobrixPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ONBOARDING_STEPS = 3

private data class KobrixPhonePerm(
    val id: String,
    val title: String,
    val why: String,
    val granted: Boolean
)

private fun readPhonePerms(ctx: Context): List<KobrixPhonePerm> = buildList {
    val filesGranted = if (Build.VERSION.SDK_INT >= 30) {
        runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    } else {
        ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
    add(
        KobrixPhonePerm(
            id = "files",
            title = "All files access",
            why = "Open and edit real project folders anywhere on your phone.",
            granted = filesGranted
        )
    )
    if (Build.VERSION.SDK_INT >= 33) {
        add(
            KobrixPhonePerm(
                id = "notify",
                title = "Notifications",
                why = "See build progress and get notified when a task completes.",
                granted = ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )
        )
    }
    val batteryGranted = runCatching {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(ctx.packageName)
    }.getOrDefault(false)
    add(
        KobrixPhonePerm(
            id = "battery",
            title = "Run in background",
            why = "Keep long coding tasks and builds alive with the screen off.",
            granted = batteryGranted
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    providers: List<AiProviderSpec>,
    fetchStatusByProvider: Map<String, String>,
    autoApproveSafe: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onSaveProviderCredentials: (id: String, name: String, baseUrl: String, kind: String, apiKey: String, customModelsCsv: String) -> Unit,
    onActivateProvider: (AiProviderSpec) -> Unit,
    onFetchModels: (String) -> Unit,
    onSelectModel: (providerId: String, modelId: String) -> Unit,
    onOpenProvidersSettings: () -> Unit,
    onDone: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ONBOARDING_STEPS })
    val step = pagerState.currentPage

    BackHandler(enabled = step > 0) {
        scope.launch { pagerState.animateScrollToPage((step - 1).coerceAtLeast(0)) }
    }

    // Provider state lifted & rememberSaveable so saving/fetching NEVER resets or jumps to another provider!
    val preferredIds = remember {
        listOf("openrouter", "openai", "anthropic", "google", "gemini", "groq", "nvidia", "deepseek")
    }
    val quickProviders = remember(providers) {
        val picked = preferredIds.mapNotNull { pid -> providers.firstOrNull { it.id.equals(pid, true) } }
        (picked + providers.filterNot { it in picked }).take(6)
    }
    var selectedSpecId by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(quickProviders) {
        if (selectedSpecId.isBlank() && quickProviders.isNotEmpty()) {
            selectedSpecId = quickProviders.first().id
        }
    }
    val activeSpec = providers.firstOrNull { it.id == selectedSpecId } ?: quickProviders.firstOrNull()
    var apiKey by rememberSaveable { mutableStateOf("") }
    var connected by rememberSaveable { mutableStateOf(false) }
    var pickedModel by rememberSaveable { mutableStateOf("") }
    var modelQuery by rememberSaveable { mutableStateOf("") }
    val statusMsg = activeSpec?.let { fetchStatusByProvider[it.id] }.orEmpty()
    val isFetching = statusMsg.contains("Fetching", ignoreCase = true) || statusMsg.contains("Loading", ignoreCase = true)

    // Permissions state (live refreshed on resume)
    var permTick by remember { mutableIntStateOf(0) }
    @Suppress("DEPRECATION")
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) permTick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val perms = remember(permTick) { readPhonePerms(ctx) }
    val remainingPerms = perms.count { !it.granted }

    KobrixAuraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar with animated progress dots & Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    KobrixEmblem(size = 28.dp, withRing = false)
                    Spacer(Modifier.width(10.dp))
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = if (step > 0) Arrangement.Start else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(ONBOARDING_STEPS) { i ->
                        val w by animateFloatAsState(if (i == step) 24f else 7f, label = "onbDot")
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(7.dp)
                                .width(w.dp)
                                .clip(CircleShape)
                                .background(if (i <= step) p.crimsonPrimary else p.cardStroke)
                                .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                        )
                    }
                }
                if (step == 1) {
                    TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(2) } }) {
                        Text("Skip", color = p.textMuted, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Swipeable Pager Body (scrollable internally per page, CTA stays pinned at bottom!)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                ) {
                    when (page) {
                        0 -> WelcomeStepContent(p = p)
                        1 -> ModelConnectStepContent(
                            p = p,
                            quickProviders = quickProviders,
                            activeSpec = activeSpec,
                            apiKey = apiKey,
                            connected = connected,
                            pickedModel = pickedModel,
                            modelQuery = modelQuery,
                            statusMsg = statusMsg,
                            onSelectProvider = { item ->
                                if (item.id != selectedSpecId) {
                                    selectedSpecId = item.id
                                    apiKey = ""
                                    connected = false
                                    pickedModel = item.models.firstOrNull()?.id.orEmpty()
                                    modelQuery = ""
                                }
                            },
                            onApiKeyChange = { apiKey = it },
                            onPickedModelChange = { pickedModel = it },
                            onModelQueryChange = { modelQuery = it },
                            onOpenAdvanced = {
                                onDone()
                                onOpenProvidersSettings()
                            }
                        )
                        else -> PermissionsStepContent(
                            p = p,
                            perms = perms,
                            autoApproveSafe = autoApproveSafe,
                            onToggleAutoApprove = onToggleAutoApprove,
                            onPermTick = { permTick++ }
                        )
                    }
                }
            }

            // PINNED Bottom CTA Bar — ALWAYS visible without scrolling!
            Surface(
                color = p.cardBg.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, p.dividerHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = 560.dp)
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (step) {
                        0 -> {
                            Button(
                                onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) {
                                Text("Get started", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = onDone) {
                                    Text("Explore first", color = p.textMuted, fontWeight = FontWeight.Medium)
                                }
                                Text(
                                    "Swipe left to continue →",
                                    fontSize = 11.5.sp,
                                    color = p.textMuted
                                )
                            }
                        }
                        1 -> {
                            if (!connected) {
                                Button(
                                    enabled = activeSpec != null && apiKey.isNotBlank() && !isFetching,
                                    onClick = {
                                        val spec = activeSpec ?: return@Button
                                        val modelsCsv = spec.models.joinToString(",") { it.id }
                                        val firstModel = spec.models.firstOrNull()?.id.orEmpty()
                                        selectedSpecId = spec.id
                                        onActivateProvider(spec)
                                        onSaveProviderCredentials(
                                            spec.id,
                                            spec.name,
                                            spec.api,
                                            spec.kind,
                                            apiKey.trim(),
                                            modelsCsv
                                        )
                                        if (firstModel.isNotBlank()) {
                                            pickedModel = firstModel
                                            onSelectModel(spec.id, firstModel)
                                        }
                                        onFetchModels(spec.id)
                                        connected = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                                ) {
                                    if (isFetching) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Text("Save & connect", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    }
                                }
                                TextButton(
                                    onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Skip for now — I'll add one later", color = p.textMuted)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val spec = activeSpec
                                        if (spec != null && pickedModel.isNotBlank()) {
                                            onSelectModel(spec.id, pickedModel)
                                        }
                                        scope.launch { pagerState.animateScrollToPage(2) }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                                ) {
                                    Text("Continue with model →", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = onDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) {
                                Text(
                                    text = if (remainingPerms == 0) "Start building" else "Start building ($remainingPerms optional left)",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStepContent(p: KobrixPalette) {
    val pulse = rememberInfiniteTransition(label = "kobrixWelcomeGlow")
    val glowScale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "glowScale"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .scale(glowScale)
                .clip(CircleShape)
                .background(p.crimsonPrimary.copy(alpha = 0.10f))
                .border(1.dp, p.crimsonPrimary.copy(alpha = 0.25f), CircleShape)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            KobrixEmblem(size = 56.dp, withRing = true)
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = CircleShape,
            color = p.crimsonSoft,
            border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.25f))
        ) {
            Text(
                text = "Kobrix Code · Mobile AI Studio",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.crimsonPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Meet Kobrix Code",
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            color = p.textPrimary,
            letterSpacing = (-0.7).sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Build apps, run Linux & SSH commands, browse the web, and ship real code — right from your phone.",
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = p.textMuted,
            textAlign = TextAlign.Center
        )
    }

    Spacer(Modifier.height(14.dp))
    KobrixAgentDemo(p = p)
    Spacer(Modifier.height(12.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OnboardingTip(
            p = p,
            icon = Icons.Outlined.Terminal,
            title = "Linux Bootstrap & SSH VPS",
            body = "Optional 158 MB slim Linux shell plus ed25519 SSH chat and terminal."
        )
        OnboardingTip(
            p = p,
            icon = Icons.Outlined.Language,
            title = "Interactive Browser & Scoped Files",
            body = "Every read, edit, diff checkpoint, and revert stays inside your chosen folder."
        )
        OnboardingTip(
            p = p,
            icon = Icons.Outlined.TravelExplore,
            title = "BYOK, Skills, MCP & 13 Languages",
            body = "Bring your own API key, reuse global skills everywhere, and test MCP tools live."
        )
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun KobrixAgentDemo(p: KobrixPalette, modifier: Modifier = Modifier) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            step = 0
            delay(650)
            for (i in 1..6) {
                step = i
                delay(if (i == 5) 1400 else 720)
            }
            delay(2400)
        }
    }
    val successColor = Color(0xFF10B981)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(p.cardBg)
            .border(1.dp, p.cardStroke, RoundedCornerShape(18.dp))
            .padding(13.dp)
            .heightIn(min = 196.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf(Color(0xFFEF4444), Color(0xFFF59E0B), successColor).forEach { c ->
                Box(
                    modifier = Modifier
                        .padding(end = 5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(c.copy(alpha = 0.78f))
                )
            }
            Spacer(Modifier.width(6.dp))
            Text("~/projects/game-app", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                text = "Add dark mode to the app",
                fontSize = 12.5.sp,
                color = p.textPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp))
                    .background(p.crimsonSoft)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }
        DemoLine(p, step >= 1, Icons.Outlined.Search, "grep \"theme\" **/*.css")
        DemoLine(p, step >= 2, Icons.Outlined.Description, "read styles.css")
        DemoLine(p, step >= 3, Icons.Outlined.EditNote, "edit styles.css  +18 -2")
        AnimatedVisibility(step >= 4, enter = fadeIn() + expandVertically()) {
            Text(
                text = "+ @media (prefers-color-scheme: dark) {\n+   :root { --bg: #0f1115; --fg: #f4f4f5; }\n+ }",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = successColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.cardElevated)
                    .border(1.dp, p.cardStroke, RoundedCornerShape(10.dp))
                    .padding(9.dp)
            )
        }
        AnimatedVisibility(step >= 6, enter = fadeIn()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.size(15.dp), tint = successColor)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Done. Dark mode follows system theme.",
                    fontSize = 12.sp,
                    color = p.textPrimary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DemoLine(p: KobrixPalette, visible: Boolean, icon: ImageVector, text: String) {
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(14.dp), tint = p.textMuted)
            Spacer(Modifier.width(8.dp))
            Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = p.textMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelConnectStepContent(
    p: KobrixPalette,
    quickProviders: List<AiProviderSpec>,
    activeSpec: AiProviderSpec?,
    apiKey: String,
    connected: Boolean,
    pickedModel: String,
    modelQuery: String,
    statusMsg: String,
    onSelectProvider: (AiProviderSpec) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onPickedModelChange: (String) -> Unit,
    onModelQueryChange: (String) -> Unit,
    onOpenAdvanced: () -> Unit
) {
    val ctx = LocalContext.current
    val successColor = Color(0xFF10B981)
    val keyUrl = when {
        activeSpec == null -> null
        activeSpec.id.contains("openrouter", true) -> "https://openrouter.ai/keys"
        activeSpec.id.contains("openai", true) -> "https://platform.openai.com/api-keys"
        activeSpec.id.contains("anthropic", true) -> "https://console.anthropic.com/settings/keys"
        activeSpec.id.contains("google", true) || activeSpec.id.contains("gemini", true) -> "https://aistudio.google.com/app/apikey"
        activeSpec.id.contains("groq", true) -> "https://console.groq.com/keys"
        activeSpec.id.contains("nvidia", true) -> "https://build.nvidia.com/"
        else -> null
    }

    Text(
        text = "Connect a model",
        fontSize = 25.sp,
        fontWeight = FontWeight.ExtraBold,
        color = p.textPrimary,
        letterSpacing = (-0.6).sp
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "Bring your own API key. It stays encrypted locally on your device and is only sent directly to your chosen provider.",
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = p.textMuted
    )
    Spacer(Modifier.height(14.dp))

    if (quickProviders.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickProviders.forEach { item ->
                val selected = item.id == activeSpec?.id
                FilterChip(
                    selected = selected,
                    onClick = { onSelectProvider(item) },
                    label = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = p.crimsonSoft,
                        selectedLabelColor = p.crimsonPrimary,
                        labelColor = p.textPrimary
                    )
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    if (activeSpec != null) {
        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text("${activeSpec.name} API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.crimsonPrimary,
                unfocusedBorderColor = p.cardStroke,
                focusedLabelColor = p.crimsonPrimary
            )
        )
        if (keyUrl != null) {
            TextButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(keyUrl))) }
            }) {
                Text("Get a free/paid API key →", color = p.crimsonPrimary, fontWeight = FontWeight.Medium)
            }
        }

        if (statusMsg.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusMsg,
                fontSize = 12.5.sp,
                color = if (statusMsg.contains("error", true) || statusMsg.contains("fail", true)) {
                    Color(0xFFEF4444)
                } else {
                    successColor
                }
            )
        }

        if (connected) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = successColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Connected to ${activeSpec.name} — pick your default model",
                    color = successColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            if (activeSpec.models.size > 6) {
                OutlinedTextField(
                    value = modelQuery,
                    onValueChange = onModelQueryChange,
                    placeholder = { Text("Search models (e.g. free, coder)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(6.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activeSpec.models
                    .filter { modelQuery.isBlank() || it.id.contains(modelQuery, true) }
                    .take(20)
                    .forEach { m ->
                        val isPicked = pickedModel == m.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isPicked) p.crimsonSoft else p.cardBg)
                                .border(1.dp, if (isPicked) p.crimsonPrimary.copy(alpha = 0.5f) else p.cardStroke, RoundedCornerShape(10.dp))
                                .clickable { onPickedModelChange(m.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                m.id,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPicked) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = p.crimsonPrimary)
                        }
                    }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    TextButton(onClick = onOpenAdvanced, modifier = Modifier.fillMaxWidth()) {
        Text("Custom endpoint or advanced setup", color = p.textPrimary, fontWeight = FontWeight.Medium)
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun PermissionsStepContent(
    p: KobrixPalette,
    perms: List<KobrixPhonePerm>,
    autoApproveSafe: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onPermTick: () -> Unit
) {
    val ctx = LocalContext.current
    val successColor = Color(0xFF10B981)
    val runtimeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onPermTick()
    }
    fun launchSafe(intent: Intent, fallback: Intent? = null) {
        runCatching { ctx.startActivity(intent) }.onFailure {
            fallback?.let { fb -> runCatching { ctx.startActivity(fb) } }
        }
    }
    val pkgUri = Uri.parse("package:" + ctx.packageName)
    fun ask(id: String) = when (id) {
        "files" -> if (Build.VERSION.SDK_INT >= 30) {
            launchSafe(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri),
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            )
        } else {
            runtimeLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        "notify" -> runtimeLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        "battery" -> @Suppress("BatteryLife") launchSafe(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
        else -> Unit
    }

    Text(
        text = "Almost done",
        fontSize = 25.sp,
        fontWeight = FontWeight.ExtraBold,
        color = p.textPrimary,
        letterSpacing = (-0.6).sp
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "Choose how much the agent may do on its own. Phone access is optional — you can change all of this anytime in Settings.",
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = p.textMuted
    )

    Spacer(Modifier.height(18.dp))
    Text("While coding, the agent should…", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
    Spacer(Modifier.height(8.dp))

    ApprovalOptionRow(
        p = p,
        title = "Auto-approve reads & safe actions",
        desc = "Runs file reads and safe checks automatically; still asks before risky changes.",
        selected = autoApproveSafe,
        onClick = { onToggleAutoApprove(true) }
    )
    ApprovalOptionRow(
        p = p,
        title = "Ask before every action",
        desc = "Review and approve tool calls manually for maximum control.",
        selected = !autoApproveSafe,
        onClick = { onToggleAutoApprove(false) }
    )

    Spacer(Modifier.height(18.dp))
    Text("Phone access", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
    Spacer(Modifier.height(8.dp))

    perms.forEach { perm ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(p.cardBg)
                .border(1.dp, p.cardStroke, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(perm.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Text(perm.why, fontSize = 12.sp, lineHeight = 16.sp, color = p.textMuted)
            }
            Spacer(Modifier.width(10.dp))
            if (perm.granted) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Allowed", tint = successColor, modifier = Modifier.size(26.dp))
            } else {
                FilledTonalButton(onClick = { ask(perm.id) }, shape = CircleShape) {
                    Text("Allow", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ApprovalOptionRow(
    p: KobrixPalette,
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) p.crimsonSoft.copy(alpha = 0.55f) else p.cardBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) p.crimsonPrimary else p.cardStroke,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = p.crimsonPrimary)
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            Text(desc, fontSize = 12.sp, lineHeight = 16.sp, color = p.textMuted)
        }
    }
}

@Composable
private fun OnboardingTip(
    p: KobrixPalette,
    icon: ImageVector,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.cardBg)
            .border(1.dp, p.cardStroke, RoundedCornerShape(14.dp))
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(p.crimsonSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(19.dp), tint = p.crimsonPrimary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            Text(body, fontSize = 12.sp, lineHeight = 16.sp, color = p.textMuted)
        }
    }
}
