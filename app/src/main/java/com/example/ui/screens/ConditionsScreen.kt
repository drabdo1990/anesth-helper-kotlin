package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.calc.searchConditions
import com.example.data.ConditionRecord
import com.example.state.AppViewModel
import com.example.state.EmergencyKind
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette

@Composable
fun ConditionsScreen(vm: AppViewModel) {
    val p = LocalClinicalPalette.current
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val allConditions = vm.dataset.conditions.conditions
    val categories = remember(allConditions) {
        listOf("All", "Emergencies", "Stoelting 8e", "Subspecialty")
    }

    val filtered = remember(query, categoryFilter, allConditions) {
        val searched = searchConditions(query, allConditions)
        when (categoryFilter) {
            "Emergencies" -> searched.filter { it.category == "Acute Intraoperative Emergencies" }
            "Stoelting 8e" -> searched.filter { it.chapter != null }
            "Subspecialty" -> searched.filter { it.chapter == null && it.category != "Acute Intraoperative Emergencies" }
            else -> searched
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Co-Existing Diseases & Emergencies (${allConditions.size})",
            style = MaterialTheme.typography.titleLarge,
            color = p.textPrimary,
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search 185 conditions, aliases, abbreviations (e.g. MH, HCM, DKA)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("diseases_search_input"),
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = categoryFilter == cat,
                    onClick = { categoryFilter = cat },
                    label = { Text(cat) },
                )
            }
        }

        Text(
            "Showing ${filtered.size} of ${allConditions.size} offline records",
            style = MaterialTheme.typography.labelSmall,
            color = p.textMuted,
        )

        if (filtered.isEmpty()) {
            ClinicalCard {
                Text("No matching conditions found for \"$query\".", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
            }
        } else {
            // Render up to 60 at once with "Show more" if unfiltered to keep scrolling instant
            var visibleLimit by remember(query, categoryFilter) { mutableIntStateOf(40) }
            val shown = filtered.take(visibleLimit)

            shown.forEach { cond ->
                val isExpanded = expandedId == cond.id
                ConditionItemCard(
                    condition = cond,
                    expanded = isExpanded,
                    vm = vm,
                    onToggle = { expandedId = if (isExpanded) null else cond.id },
                )
            }

            if (filtered.size > visibleLimit) {
                OutlinedButton(
                    onClick = { visibleLimit += 60 },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Show more (${filtered.size - visibleLimit} remaining)")
                }
            }
        }
    }
}

@Composable
private fun ConditionItemCard(
    condition: ConditionRecord,
    expanded: Boolean,
    vm: AppViewModel,
    onToggle: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    val isEmergency = condition.category == "Acute Intraoperative Emergencies" || condition.crisis != null
    val subtitle = when {
        condition.category != null -> condition.category
        condition.chapter != null -> {
            val chName = vm.dataset.conditions.stoeltingChapters[condition.chapter.toString()] ?: ""
            "Stoelting Ch. ${condition.chapter}${if (chName.isNotEmpty()) " · $chName" else ""}"
        }
        else -> "Clinical Reference"
    }

    ClinicalCard(
        borderColor = when {
            isEmergency -> p.redBorder
            expanded -> p.cyanBorder
            else -> p.border
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(condition.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (isEmergency) p.red else p.textMuted)
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = p.textMuted,
            )
        }

        if (expanded) {
            // Direct links to SOS or QRH crisis checklists
            if (condition.crisis != null || condition.checklistId != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    condition.crisis?.let { c ->
                        val kind = if (c == "mh") EmergencyKind.MH else EmergencyKind.LAST
                        Button(
                            onClick = { vm.openEmergency(kind) },
                            colors = ButtonDefaults.buttonColors(containerColor = p.red),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open SOS > ${kind.label}")
                        }
                    }
                    condition.checklistId?.let { cid ->
                        FilledTonalButton(
                            onClick = { vm.openChecklist(cid) },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Open Crisis Checklist")
                        }
                    }
                }
            }

            val plan = condition.plan
            if (plan == null) {
                NoSourceNotice("Perioperative plan for ${condition.name}")
            } else {
                PlanSectionBlock("Pre-op", plan.preop, p.cyan)
                PlanSectionBlock("Intra-op", plan.intraop, p.emerald)
                PlanSectionBlock("Avoid", plan.avoid, p.red)
                PlanSectionBlock("Post-op", plan.postop, p.amber)
            }

            if (condition.aliases.isNotEmpty()) {
                Text(
                    "Also known as: ${condition.aliases.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                )
            }
            SourceBadgeRow(condition.sourceIds, vm.dataset)
        }
    }
}

@Composable
private fun PlanSectionBlock(title: String, items: List<String>, accent: Color) {
    if (items.isEmpty()) return
    val p = LocalClinicalPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = p.cardElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = accent)
            items.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodySmall, color = p.textPrimary)
            }
        }
    }
}
