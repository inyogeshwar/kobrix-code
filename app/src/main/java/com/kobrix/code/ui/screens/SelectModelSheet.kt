package com.kobrix.code.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectModelSheet(
    providers: List<AiProviderSpec>,
    configuredProviders: List<ConfiguredProviderEntry>,
    selectedProviderId: String,
    selectedModelId: String,
    reasoningEffort: ReasoningEffort,
    agentMode: AgentMode,
    onSelectModel: (providerId: String, modelId: String) -> Unit,
    onSelectEffort: (ReasoningEffort) -> Unit,
    onSelectMode: (AgentMode) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullCatalog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEffortOptions by remember { mutableStateOf(false) }
    var showModeOptions by remember { mutableStateOf(false) }

    val activeProvider = providers.firstOrNull { it.id == selectedProviderId } ?: providers.firstOrNull()
    val enabledIds = remember(configuredProviders) {
        configuredProviders.filter { it.enabled }.map { it.id }.toSet()
    }

    // Featured quick-pick models from active/enabled providers
    val quickModels: List<Pair<AiProviderSpec, AiModelSpec>> = remember(providers, selectedProviderId, enabledIds) {
        val list = mutableListOf<Pair<AiProviderSpec, AiModelSpec>>()
        if (activeProvider != null) {
            val prioritized = activeProvider.models.sortedByDescending {
                when {
                    it.id == selectedModelId -> 3
                    it.isFree -> 2
                    it.supportsReasoning -> 1
                    else -> 0
                }
            }
            prioritized.take(6).forEach { list.add(activeProvider to it) }
        }
        providers.filter { it.id in enabledIds && it.id != selectedProviderId }.forEach { prov ->
            prov.models.take(3).forEach { list.add(prov to it) }
        }
        list.distinctBy { "${it.first.id}:${it.second.id}" }.take(10)
    }

    val currentModelName = activeProvider?.models?.firstOrNull { it.id == selectedModelId }?.displayName ?: selectedModelId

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
                    if (showFullCatalog) showFullCatalog = false else onDismiss()
                }) {
                    Icon(
                        if (showFullCatalog) Icons.Rounded.ArrowBack else Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = p.textPrimary
                    )
                }
                Text(
                    text = if (showFullCatalog) "All providers & models" else "Select model",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(6.dp))

            if (!showFullCatalog) {
                // Quick Active Provider Models Card (Batch 3 Image 1)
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
                                        text = if (model.isFree) "Free model · ${prov.name}" else "${prov.name} · ${model.contextWindow / 1000}k ctx",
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

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Quick models from active providers. Use More models for the full list.",
                    fontSize = 12.5.sp,
                    color = p.textMuted,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                Spacer(Modifier.height(12.dp))

                // Effort Row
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

                // More models Row
                SheetSettingRow(
                    title = "More models",
                    badgeText = null,
                    valueText = currentModelName,
                    onClick = { showFullCatalog = true }
                )

                Spacer(Modifier.height(10.dp))

                // Mode Row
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
            } else {
                // Full searchable catalog across all 212+ providers & 5800+ models
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search any provider or model (e.g. claude, deepseek, qwen)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val matches = remember(providers, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    providers.flatMap { prov ->
                        prov.models.filter { m ->
                            q.isEmpty() ||
                                m.displayName.lowercase().contains(q) ||
                                m.id.lowercase().contains(q) ||
                                prov.name.lowercase().contains(q)
                        }.take(if (q.isEmpty()) 3 else 15).map { prov to it }
                    }.take(80)
                }
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(matches, key = { "${it.first.id}:${it.second.id}" }) { (prov, model) ->
                        val selected = prov.id == selectedProviderId && model.id == selectedModelId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable {
                                    onSelectModel(prov.id, model.id)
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
                                    Text(
                                        model.displayName,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${prov.name} · ${model.id}",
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
