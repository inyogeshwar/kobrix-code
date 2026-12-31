package com.kobrix.code.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.AiModelSpec
import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.ConfiguredProviderEntry
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.ui.theme.LocalKobrixPalette

private enum class ProviderCatalogTab(val label: String) {
    ALL("All"),
    ACTIVE("Active / Keys"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectModelSheet(
    providers: List<AiProviderSpec>,
    configuredProviders: List<ConfiguredProviderEntry>,
    fetchStatusByProvider: Map<String, String>,
    getApiKey: (String) -> String,
    selectedProviderId: String,
    selectedModelId: String,
    reasoningEffort: ReasoningEffort,
    agentMode: AgentMode,
    onSelectModel: (providerId: String, modelId: String) -> Unit,
    onActivateProviderModel: (provider: AiProviderSpec, modelId: String) -> Unit,
    onFetchModels: (providerId: String) -> Unit,
    onOpenProvidersSettings: () -> Unit,
    onSelectEffort: (ReasoningEffort) -> Unit,
    onSelectMode: (AgentMode) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullCatalog by remember { mutableStateOf(false) }
    var drillingProviderId by remember { mutableStateOf<String?>(null) }
    var providerSearch by remember { mutableStateOf("") }
    var modelSearch by remember { mutableStateOf("") }
    var providerTab by remember { mutableStateOf(ProviderCatalogTab.ALL) }
    var showEffortOptions by remember { mutableStateOf(false) }
    var showModeOptions by remember { mutableStateOf(false) }

    val configuredMap = remember(configuredProviders) { configuredProviders.associateBy { it.id } }
    val enabledIds = remember(configuredProviders) {
        configuredProviders.filter { it.enabled }.map { it.id }.toSet()
    }
    val activeProvider = providers.firstOrNull { it.id == selectedProviderId && (it.id in enabledIds || getApiKey(it.id).isNotBlank()) }
        ?: providers.firstOrNull { it.id in enabledIds || getApiKey(it.id).isNotBlank() }
    var activeFilterProviderId by remember { mutableStateOf("all") }

    val configuredActiveProviders = remember(providers, enabledIds) {
        providers.filter { it.id in enabledIds || getApiKey(it.id).isNotBlank() }
    }

    val quickModels: List<Pair<AiProviderSpec, AiModelSpec>> = remember(configuredActiveProviders, activeFilterProviderId, selectedModelId) {
        val list = mutableListOf<Pair<AiProviderSpec, AiModelSpec>>()
        val targets = if (activeFilterProviderId == "all") configuredActiveProviders
        else configuredActiveProviders.filter { it.id == activeFilterProviderId }
        targets.forEach { prov ->
            val prioritized = prov.models.sortedByDescending {
                when {
                    prov.id == selectedProviderId && it.id == selectedModelId -> 3
                    it.isFree -> 2
                    it.supportsReasoning -> 1
                    else -> 0
                }
            }
            prioritized.take(if (activeFilterProviderId == "all") 8 else 60).forEach { list.add(prov to it) }
        }
        list.distinctBy { "${it.first.id}:${it.second.id}" }
    }

    val currentModelName = activeProvider?.models?.firstOrNull { it.id == selectedModelId }?.displayName
        ?: selectedModelId.ifBlank { "No model selected" }
    val drillingProvider = remember(providers, drillingProviderId) {
        drillingProviderId?.let { id -> providers.firstOrNull { it.id == id } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bgCanvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    when {
                        drillingProviderId != null -> {
                            drillingProviderId = null
                            modelSearch = ""
                        }
                        showFullCatalog -> showFullCatalog = false
                        else -> onDismiss()
                    }
                }) {
                    Icon(
                        if (showFullCatalog) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                        contentDescription = "Back",
                        tint = p.textPrimary
                    )
                }
                Text(
                    text = when {
                        drillingProvider != null -> drillingProvider.name
                        showFullCatalog -> "All providers (${providers.size})"
                        else -> "Select model"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showFullCatalog && drillingProviderId == null) {
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        modifier = Modifier.clickable {
                            onDismiss()
                            onOpenProvidersSettings()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Keys", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (!showFullCatalog) {
                // Provider Filter Chips (when user has added 2+ providers)
                if (configuredActiveProviders.size >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val allSel = activeFilterProviderId == "all"
                        Surface(
                            shape = CircleShape,
                            color = if (allSel) p.crimsonSoft else p.cardBg,
                            border = BorderStroke(1.dp, if (allSel) p.crimsonPrimary else p.cardStroke),
                            modifier = Modifier.clickable { activeFilterProviderId = "all" }
                        ) {
                            Text("All", fontSize = 12.sp, fontWeight = if (allSel) FontWeight.Bold else FontWeight.Medium, color = if (allSel) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        configuredActiveProviders.forEach { prov ->
                            val sel = activeFilterProviderId == prov.id
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardBg,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable { activeFilterProviderId = prov.id }
                            ) {
                                Text(prov.name, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }

                // Quick Active Provider Models Card OR clean empty state
                if (configuredActiveProviders.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("No providers added yet", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = p.textPrimary)
                            Text(
                                "Search & add any AI provider (or custom OpenAI/Anthropic endpoint) and enter your API key to load live models.",
                                fontSize = 12.5.sp,
                                color = p.textMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Surface(
                                shape = CircleShape,
                                color = p.crimsonPrimary,
                                modifier = Modifier.clickable {
                                    onDismiss()
                                    onOpenProvidersSettings()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Provider & API Key", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    LazyColumn(modifier = Modifier.heightIn(max = 270.dp)) {
                        items(quickModels, key = { "${it.first.id}:${it.second.id}" }) { (prov, model) ->
                            val selected = prov.id == selectedProviderId && model.id == selectedModelId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) p.crimsonSoft.copy(alpha = 0.45f) else p.cardBg)
                                    .clickable {
                                        onSelectModel(prov.id, model.id)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = model.displayName,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (model.isFree) {
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = p.cardElevated,
                                                border = BorderStroke(1.dp, p.cardStroke)
                                            ) {
                                                Text(
                                                    "Free",
                                                    fontSize = 11.sp,
                                                    color = p.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (model.isFree) "${prov.name} · ${model.contextWindow / 1000}k ctx · Free" else "${prov.name} · ${model.contextWindow / 1000}k ctx",
                                        fontSize = 12.5.sp,
                                        color = p.textMuted
                                    )
                                }
                                if (selected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(20.dp))
                                }
                            }
                            HorizontalDivider(color = p.dividerHairline)
                        }
                    }
                }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Only models from providers you added are shown here. Tap More models to browse or search.",
                    fontSize = 12.5.sp,
                    color = p.textMuted,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Spacer(Modifier.height(12.dp))

                SheetSettingRow(
                    title = "Effort",
                    badgeText = if (reasoningEffort.recommended) "Recommended" else null,
                    valueText = reasoningEffort.label,
                    onClick = { showEffortOptions = !showEffortOptions }
                )
                AnimatedVisibility(visible = showEffortOptions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReasoningEffort.entries.forEach { eff ->
                            val sel = eff == reasoningEffort
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardBg,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onSelectEffort(eff)
                                        showEffortOptions = false
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        eff.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) p.crimsonPrimary else p.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                SheetSettingRow(
                    title = "More models",
                    badgeText = "${providers.size} providers",
                    valueText = currentModelName,
                    onClick = {
                        showFullCatalog = true
                        drillingProviderId = null
                    }
                )

                Spacer(Modifier.height(10.dp))

                SheetSettingRow(
                    title = "Mode",
                    badgeText = null,
                    valueText = agentMode.label,
                    onClick = { showModeOptions = !showModeOptions }
                )
                AnimatedVisibility(visible = showModeOptions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AgentMode.entries.forEach { m ->
                            val sel = m == agentMode
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardBg,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onSelectMode(m)
                                        showModeOptions = false
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        m.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) p.crimsonPrimary else p.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (drillingProvider == null) {
                // Quick horizontal active/configured provider chips
                val pinnedChips = remember(providers, configuredMap) {
                    providers.filter { configuredMap[it.id]?.enabled == true || getApiKey(it.id).isNotBlank() }
                }
                if (pinnedChips.isNotEmpty()) {
                    Text(
                        text = "Tap a provider to browse its models:",
                        fontSize = 12.sp,
                        color = p.textMuted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pinnedChips.forEach { prov ->
                            val isCur = prov.id == selectedProviderId
                            Surface(
                                shape = CircleShape,
                                color = if (isCur) p.crimsonSoft else p.cardBg,
                                border = BorderStroke(1.dp, if (isCur) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable {
                                    drillingProviderId = prov.id
                                    modelSearch = ""
                                }
                            ) {
                                Text(
                                    text = prov.name,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCur) p.crimsonPrimary else p.textPrimary,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Level 1: Provider-First Catalog List (tap Nvidia -> shows ONLY Nvidia's models!)
                OutlinedTextField(
                    value = providerSearch,
                    onValueChange = { providerSearch = it },
                    placeholder = { Text("Search provider (e.g. Nvidia, OpenRouter, DeepSeek)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderCatalogTab.entries.forEach { tab ->
                        val sel = providerTab == tab
                        Surface(
                            shape = CircleShape,
                            color = if (sel) p.crimsonSoft else p.cardBg,
                            border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                            modifier = Modifier.clickable { providerTab = tab }
                        ) {
                            Text(
                                tab.label,
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) p.crimsonPrimary else p.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                val filteredProviders = remember(providers, configuredMap, providerSearch, providerTab) {
                    val q = providerSearch.trim().lowercase()
                    providers.filter { prov ->
                        val cfg = configuredMap[prov.id]
                        val matchesTab = when (providerTab) {
                            ProviderCatalogTab.ALL -> true
                            ProviderCatalogTab.ACTIVE -> cfg?.enabled == true || getApiKey(prov.id).isNotBlank()
                            ProviderCatalogTab.CUSTOM -> cfg?.isCustom == true
                        }
                        val matchesSearch = q.isEmpty() ||
                            prov.name.lowercase().contains(q) ||
                            prov.id.lowercase().contains(q) ||
                            prov.api.lowercase().contains(q)
                        matchesTab && matchesSearch
                    }.sortedByDescending { prov ->
                        val cfg = configuredMap[prov.id]
                        when {
                            prov.id == selectedProviderId -> 4
                            cfg?.isCustom == true -> 3
                            cfg?.enabled == true -> 2
                            getApiKey(prov.id).isNotBlank() -> 1
                            else -> 0
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 390.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredProviders, key = { it.id }) { prov ->
                        val cfg = configuredMap[prov.id]
                        val hasKey = getApiKey(prov.id).isNotBlank()
                        val isActive = prov.id == selectedProviderId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    drillingProviderId = prov.id
                                    modelSearch = ""
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isActive) p.crimsonSoft.copy(alpha = 0.55f) else p.cardBg,
                            border = BorderStroke(1.dp, if (isActive) p.crimsonPrimary else p.cardStroke)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    color = p.crimsonSoft
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            prov.name.firstOrNull()?.uppercase() ?: "P",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = p.crimsonPrimary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            prov.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cfg?.isCustom == true) {
                                            Surface(shape = CircleShape, color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                                Text("Custom", fontSize = 10.sp, color = p.textSecondary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                        if (hasKey || cfg?.enabled == true) {
                                            Surface(shape = CircleShape, color = p.emeraldSoft) {
                                                Text(
                                                    if (hasKey) "Key ready" else "ON",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = p.emeraldBadge,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        "${prov.models.size} models · ${prov.api.removePrefix("https://")}",
                                        fontSize = 11.5.sp,
                                        color = p.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                            }
                        }
                    }
                }
            } else {
                // Level 2: Models of ONLY the Selected Provider (e.g. Nvidia ONLY!)
                val hasKey = getApiKey(drillingProvider.id).isNotBlank()
                val fetchMsg = fetchStatusByProvider[drillingProvider.id]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        modifier = Modifier.clickable { onFetchModels(drillingProvider.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Fetch live models", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (hasKey) p.emeraldSoft else p.cardBg,
                        border = BorderStroke(1.dp, if (hasKey) p.emeraldBadge.copy(alpha = 0.4f) else p.cardStroke),
                        modifier = Modifier.clickable {
                            onDismiss()
                            onOpenProvidersSettings()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (hasKey) p.emeraldBadge else p.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (hasKey) "Key saved" else "Set API Key",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (hasKey) p.emeraldBadge else p.textPrimary
                            )
                        }
                    }
                }
                if (!fetchMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(fetchMsg, fontSize = 11.5.sp, color = p.crimsonPrimary)
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = modelSearch,
                    onValueChange = { modelSearch = it },
                    placeholder = { Text("Search ${drillingProvider.name} (${drillingProvider.models.size} models) or type model ID") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                val q = modelSearch.trim()
                val qLower = q.lowercase()
                val providerModels = remember(drillingProvider, qLower) {
                    drillingProvider.models.filter { m ->
                        qLower.isEmpty() || m.displayName.lowercase().contains(qLower) || m.id.lowercase().contains(qLower)
                    }
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (q.isNotEmpty() && providerModels.none { it.id.equals(q, ignoreCase = true) }) {
                        item(key = "custom_typed_model") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onActivateProviderModel(drillingProvider, q)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = p.crimsonSoft,
                                border = BorderStroke(1.dp, p.crimsonPrimary)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Use custom model ID: $q", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.crimsonPrimary)
                                        Text("On ${drillingProvider.name}", fontSize = 11.5.sp, color = p.textSecondary)
                                    }
                                }
                            }
                        }
                    }

                    items(providerModels, key = { it.id }) { model ->
                        val selected = drillingProvider.id == selectedProviderId && model.id == selectedModelId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onActivateProviderModel(drillingProvider, model.id)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) p.crimsonSoft else p.cardBg,
                            border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            model.displayName,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (model.isFree) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(shape = CircleShape, color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                                Text("Free", fontSize = 10.sp, color = p.textSecondary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    Text(
                                        "${model.id} · ${model.contextWindow / 1000}k ctx",
                                        fontSize = 11.5.sp,
                                        color = p.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSettingRow(
    title: String,
    badgeText: String?,
    valueText: String,
    onClick: () -> Unit
) {
    val p = LocalKobrixPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = p.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = p.cardElevated,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    Text(
                        badgeText,
                        fontSize = 11.sp,
                        color = p.textSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = valueText,
                fontSize = 13.5.sp,
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(120.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(19.dp))
        }
    }
}
