package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.state.AppTab
import com.example.state.AppViewModel
import com.example.state.IntraopView
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette

private val PLAN_PHASE_ORDER = listOf(
    "preop" to "Pre-op",
    "induction" to "Induction and airway",
    "maintenance" to "Maintenance",
    "emergence" to "Emergence",
    "redFlags" to "Red flags",
)

@Composable
fun PlansScreen(vm: AppViewModel) {
    val p = LocalClinicalPalette.current
    val cards = vm.dataset.checklists.planCards
    var selectedCardId by remember { mutableStateOf(cards.firstOrNull()?.id ?: "") }
    val selectedCard = cards.firstOrNull { it.id == selectedCardId } ?: cards.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Rapid Case-Type Plans", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
        SegmentedPillBar(
            options = cards.map { it.id to it.title.substringBefore(":") },
            selectedId = selectedCardId,
            onSelect = { selectedCardId = it },
            scrollable = true,
        )

        if (selectedCard != null) {
            ClinicalCard(borderColor = p.cyanBorder) {
                Text(selectedCard.title, style = MaterialTheme.typography.titleLarge, color = p.cyan)
                Text(selectedCard.population, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                Text(selectedCard.why, style = MaterialTheme.typography.bodySmall, color = p.textMuted)

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selectedCard.links.dosing == true) {
                        FilledTonalButton(
                            onClick = {
                                vm.setActiveTab(AppTab.INTRAOP)
                                vm.setIntraopView(IntraopView.DOSING)
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Dosing") }
                    }
                    if (selectedCard.links.airway == true) {
                        FilledTonalButton(
                            onClick = {
                                vm.setActiveTab(AppTab.INTRAOP)
                                vm.setIntraopView(IntraopView.AIRWAY)
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Airway") }
                    }
                    selectedCard.links.ventScenarioId?.let { vid ->
                        FilledTonalButton(
                            onClick = { vm.openVentScenario(vid) },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Vent") }
                    }
                    if (selectedCard.links.references == true) {
                        FilledTonalButton(
                            onClick = { vm.setReferencesOpen(true) },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("References") }
                    }
                    if (selectedCard.links.lists == true) {
                        FilledTonalButton(
                            onClick = {
                                vm.setActiveTab(AppTab.INTRAOP)
                                vm.setIntraopView(IntraopView.LISTS)
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Lists") }
                    }
                }
            }

            PLAN_PHASE_ORDER.forEach { (phaseKey, phaseLabel) ->
                val itemIds = selectedCard.phases[phaseKey].orEmpty()
                ClinicalCard {
                    Text(phaseLabel, style = MaterialTheme.typography.titleMedium, color = p.cyan)
                    if (itemIds.isEmpty()) {
                        NoSourceNotice("$phaseLabel for ${selectedCard.title}")
                    } else {
                        itemIds.forEach { id ->
                            val item = vm.dataset.checklistItemById[id]
                            if (item != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("• ${item.text}", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                                    SourceBadgeRow(item.sourceIds, vm.dataset)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
