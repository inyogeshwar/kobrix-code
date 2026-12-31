package com.kobrix.code.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.ConfiguredProviderEntry
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette

@Composable
fun ProvidersScreen(
    configuredProviders: List<ConfiguredProviderEntry>,
    allCatalogProviders: List<AiProviderSpec>,
    fetchStatusByProvider: Map<String, String>,
    selectedProviderId: String = "",
    getApiKey: (String) -> String,
    getBaseUrl: (String) -> String,
    onBack: () -> Unit,
    onToggleProvider: (String, Boolean) -> Unit,
    onSaveProviderCredentials: (id: String, name: String, baseUrl: String, kind: String, apiKey: String, customModelsCsv: String) -> Unit,
    onAddCustomProvider: (name: String, baseUrl: String, kind: String, apiKey: String, customModelsCsv: String) -> Unit,
    onFetchModels: (String) -> Unit,
    onMoveFallbackPriority: (String, Int) -> Unit = { _, _ -> },
    onDeleteProvider: (String) -> Unit,
    onActivateFromCatalog: (AiProviderSpec) -> Unit,
    onExportProviders: (Uri) -> Unit = {},
    onShareProviders: () -> Unit = {},
    onImportProviders: (Uri) -> Unit = {}
) {
    val p = LocalKobrixPalette.current
    val clipboard = LocalClipboardManager.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingKeysFor by remember { mutableStateOf<ConfiguredProviderEntry?>(null) }
    var editingEndpointFor by remember { mutableStateOf<ConfiguredProviderEntry?>(null) }
    var showCatalogBrowser by remember { mutableStateOf(true) }
    var catalogQuery by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportProviders(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportProviders(uri)
    }

    KobrixAuraBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar matching Batch 3 Image 2
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.textPrimary)
                    }
                    Text(
                        text = "AI models & providers",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.crimsonPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        modifier = Modifier.clickable { showAddDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                }
            }

            // Section Header & Description matching Batch 3 Image 2
            item {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(16.dp)
                                .background(p.crimsonPrimary, CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "PROVIDERS & API KEYS",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = p.crimsonPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Add several providers at once. Turn ON the toggle of the provider you want to work with - the other keys stay saved. \"Fetch models\" loads new models.",
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = p.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Backup your providers and keys to a file, or share them across devices.",
                        fontSize = 12.sp,
                        color = p.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Export" to { exportLauncher.launch("kobrix_providers.json") },
                            "Share" to onShareProviders,
                            "Import" to { importLauncher.launch(arrayOf("application/json", "*/*")) }
                        ).forEach { (label, action) ->
                            Surface(
                                shape = CircleShape,
                                color = p.cardBg,
                                border = BorderStroke(1.dp, p.cardStroke),
                                modifier = Modifier.clickable(onClick = action)
                            ) {
                                Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                            }
                        }
                    }
                }
            }

            // Configured Provider Cards
            items(configuredProviders, key = { it.id }) { entry ->
                val rawKey = getApiKey(entry.id)
                val hasKey = rawKey.isNotBlank()
                val maskedKey = if (rawKey.length > 8) "${rawKey.take(5)}...${rawKey.takeLast(4)}" else if (hasKey) "••••" else ""
                val effectiveUrl = getBaseUrl(entry.id).ifBlank { entry.baseUrl }
                val fetchMsg = fetchStatusByProvider[entry.id]
                val styleLabel = when {
                    entry.kind.equals("anthropic", true) -> "Anthropic"
                    entry.kind.equals("responses", true) -> "Response"
                    else -> "Chat"
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, if (entry.enabled) p.crimsonPrimary.copy(alpha = 0.4f) else p.cardStroke)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = p.crimsonSoft
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = entry.name.firstOrNull()?.uppercase() ?: "P",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = p.crimsonPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = entry.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasKey) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Configured",
                                            tint = p.emeraldBadge,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append(if (entry.isCustom) "Custom ($styleLabel)" else styleLabel)
                                        if (maskedKey.isNotEmpty()) append(" · Key: $maskedKey")
                                        else append(" · $effectiveUrl")
                                    },
                                    fontSize = 12.sp,
                                    color = p.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!fetchMsg.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(fetchMsg, fontSize = 11.5.sp, color = if (fetchMsg.startsWith("✓")) p.emeraldBadge else p.crimsonPrimary)
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Switch(
                                checked = entry.enabled,
                                onCheckedChange = { onToggleProvider(entry.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = p.crimsonPrimary,
                                    uncheckedThumbColor = p.textMuted,
                                    uncheckedTrackColor = p.cardElevated
                                )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    entry.enabled && entry.id == selectedProviderId -> "ON · in use"
                                    entry.enabled -> "ON"
                                    else -> "OFF"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (entry.enabled) p.crimsonPrimary else p.textMuted
                            )

                            Spacer(Modifier.weight(1f))

                            Text(
                                text = "Keys",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.crimsonPrimary,
                                modifier = Modifier
                                    .clickable { editingKeysFor = entry }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .clickable { onFetchModels(entry.id) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Fetch models", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.crimsonPrimary)
                            }

                            IconButton(onClick = { editingEndpointFor = entry }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                            }

                            IconButton(onClick = { onDeleteProvider(entry.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Auto-switch (Fallback order)
            val enabledFallback = configuredProviders.filter { it.enabled }
            if (enabledFallback.size >= 2) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Auto-switch (Fallback order)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.textPrimary)
                            Text(
                                "If the active provider hits a 429 rate limit or quota error, Kobrix automatically switches in this order.",
                                fontSize = 12.sp,
                                color = p.textMuted
                            )
                            enabledFallback.forEachIndexed { idx, entry ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = p.cardElevated,
                                    border = BorderStroke(1.dp, p.cardStroke)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("#${idx + 1}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = p.crimsonPrimary)
                                        Spacer(Modifier.width(10.dp))
                                        Text(entry.name, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { onMoveFallbackPriority(entry.id, -1) },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = if (idx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { onMoveFallbackPriority(entry.id, 1) },
                                            enabled = idx < enabledFallback.lastIndex,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = if (idx < enabledFallback.lastIndex) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Add from Built-in 335+ Catalog (Nvidia, Gemini, Groq, etc.)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCatalogBrowser = !showCatalogBrowser },
                    shape = RoundedCornerShape(20.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = p.crimsonPrimary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Built-in catalog (${allCatalogProviders.size} providers)",
                                fontWeight = FontWeight.SemiBold,
                                color = p.textPrimary
                            )
                            Text("Nvidia NIM, OpenRouter, Gemini, Groq, xAI, Ollama, DeepSeek…", fontSize = 12.sp, color = p.textMuted)
                        }
                    }
                }

                AnimatedVisibility(visible = showCatalogBrowser) {
                    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = catalogQuery,
                            onValueChange = { catalogQuery = it },
                            placeholder = { Text("Search ${allCatalogProviders.size} providers (e.g. Nvidia, OpenRouter)...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val q = catalogQuery.trim().lowercase()
                        allCatalogProviders.filter {
                            q.isEmpty() || it.name.lowercase().contains(q) || it.id.lowercase().contains(q)
                        }.take(40).forEach { spec ->
                            val isAdded = configuredProviders.any { it.id == spec.id }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onActivateFromCatalog(spec)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = p.cardBg,
                                border = BorderStroke(1.dp, p.cardStroke)
                            ) {
                                Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(spec.name, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                        Text("${spec.models.size} models · ${spec.api}", fontSize = 11.5.sp, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(if (isAdded) "Active ✓" else "+ Enable", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (isAdded) p.emeraldBadge else p.crimsonPrimary)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var baseUrl by remember { mutableStateOf("https://") }
        var apiKey by remember { mutableStateOf("") }
        var customModelsCsv by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("openai") }
        val gatewayTemplates = remember {
            listOf(
                Triple("OmniRoute", "http://127.0.0.1:20128/v1", "openai"),
                Triple("9Router", "http://127.0.0.1:20128/v1", "openai"),
                Triple("FreeLLM API", "http://127.0.0.1:3000/v1", "openai"),
                Triple("Ollama", "http://127.0.0.1:11434/v1", "openai"),
                Triple("LM Studio", "http://127.0.0.1:1234/v1", "openai"),
                Triple("Custom API", "https://", "openai")
            )
        }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = p.cardBg,
            title = { Text("Add custom provider / gateway", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Quick gateway templates", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        gatewayTemplates.forEach { (tplName, tplUrl, tplKind) ->
                            val selected = name == tplName && baseUrl == tplUrl
                            Surface(
                                shape = CircleShape,
                                color = if (selected) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable {
                                    name = if (tplName == "Custom API") "" else tplName
                                    baseUrl = tplUrl
                                    kind = tplKind
                                }
                            ) {
                                Text(
                                    tplName,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) p.crimsonPrimary else p.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "Connect OmniRoute, 9Router, FreeLLM API, Ollama, or any OpenAI/Anthropic-compatible endpoint. Models auto-fetch on save.",
                        fontSize = 11.sp,
                        color = p.textMuted
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Provider name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL (e.g. .../v1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("API style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("openai" to "Chat", "responses" to "Response", "anthropic" to "Anthropic").forEach { (k, label) ->
                            Surface(
                                shape = CircleShape,
                                color = if (kind == k) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (kind == k) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable { kind = k }
                            ) {
                                Text(label, fontSize = 12.sp, color = if (kind == k) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customModelsCsv,
                        onValueChange = { customModelsCsv = it },
                        label = { Text("Manual Model IDs (optional)") },
                        placeholder = { Text("Auto-fetched if left blank") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (optional for local)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleanUrl = baseUrl.trim()
                    val hasHost = cleanUrl.removePrefix("https://").removePrefix("http://").isNotBlank()
                    if (name.isNotBlank() && hasHost) {
                        onAddCustomProvider(name.trim(), cleanUrl, kind, apiKey.trim(), customModelsCsv.trim())
                        showAddDialog = false
                    }
                }) { Text("Save & fetch", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    editingKeysFor?.let { entry ->
        var keyDraft by remember(entry.id) { mutableStateOf(getApiKey(entry.id)) }
        var showKey by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingKeysFor = null },
            containerColor = p.cardBg,
            title = { Text("${entry.name} API Key", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Encrypted Key") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = if (showKey) "Hide" else "Show",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.crimsonPrimary,
                            modifier = Modifier.clickable { showKey = !showKey }
                        )
                        Text(
                            text = "Paste",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.crimsonPrimary,
                            modifier = Modifier.clickable {
                                clipboard.getText()?.text?.let { keyDraft = it.trim() }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveProviderCredentials(entry.id, entry.name, getBaseUrl(entry.id).ifBlank { entry.baseUrl }, entry.kind, keyDraft.trim(), entry.customModelsCsv)
                    editingKeysFor = null
                }) { Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { editingKeysFor = null }) { Text("Cancel") } }
        )
    }

    editingEndpointFor?.let { entry ->
        var nameDraft by remember(entry.id) { mutableStateOf(entry.name) }
        var urlDraft by remember(entry.id) { mutableStateOf(getBaseUrl(entry.id).ifBlank { entry.baseUrl }) }
        var kindDraft by remember(entry.id) { mutableStateOf(entry.kind) }
        var modelsCsvDraft by remember(entry.id) { mutableStateOf(entry.customModelsCsv) }
        var keyDraft by remember(entry.id) { mutableStateOf(getApiKey(entry.id)) }
        val checkStatus = fetchStatusByProvider[entry.id]
        AlertDialog(
            onDismissRequest = { editingEndpointFor = null },
            containerColor = p.cardBg,
            title = { Text("Provider edit · ${entry.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = nameDraft, onValueChange = { nameDraft = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = urlDraft, onValueChange = { urlDraft = it }, label = { Text("Base URL") }, singleLine = true)
                    Text("API style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("openai" to "Chat", "responses" to "Response", "anthropic" to "Anthropic").forEach { (k, label) ->
                            Surface(
                                shape = CircleShape,
                                color = if (kindDraft == k) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (kindDraft == k) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable { kindDraft = k }
                            ) {
                                Text(label, fontSize = 12.sp, color = if (kindDraft == k) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = modelsCsvDraft,
                        onValueChange = { modelsCsvDraft = it },
                        label = { Text("Model IDs (comma separated)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        modifier = Modifier.clickable {
                            onSaveProviderCredentials(entry.id, nameDraft.trim(), urlDraft.trim(), kindDraft, keyDraft.trim(), modelsCsvDraft.trim())
                            onFetchModels(entry.id)
                        }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Fetch models & check", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                    if (!checkStatus.isNullOrBlank()) {
                        Text(checkStatus, fontSize = 11.5.sp, color = if (checkStatus.startsWith("✓")) p.emeraldBadge else p.crimsonPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveProviderCredentials(entry.id, nameDraft.trim(), urlDraft.trim(), kindDraft, keyDraft.trim(), modelsCsvDraft.trim())
                    editingEndpointFor = null
                }) { Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { editingEndpointFor = null }) { Text("Cancel") } }
        )
    }
}
