package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.PersistedPrefs
import com.example.data.RecordSnapshot
import com.example.state.AppViewModel
import com.example.state.SessionState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette

@Composable
fun ListsScreen(
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
    record: RecordSnapshot,
) {
    val p = LocalClinicalPalette.current
    val intraopLists = remember(vm.dataset) { vm.dataset.listsForPhase("intraop") }
    val groups = remember(intraopLists, vm.dataset) {
        val available = intraopLists.map { it.group }.toSet()
        listOf("All") + vm.dataset.checklists.groups.filter { it in available }
    }

    var selectedGroup by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var highlightedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(session.requestedChecklistId) {
        val req = session.requestedChecklistId
        if (req != null) {
            selectedGroup = "All"
            search = ""
            highlightedId = req
            vm.clearRequestedChecklist()
        }
    }

    val filteredLists = remember(intraopLists, selectedGroup, search, highlightedId) {
        val q = search.trim().lowercase()
        val list = intraopLists.filter { c ->
            val groupOk = selectedGroup == "All" || c.group == selectedGroup
            val queryOk = q.isEmpty() || c.title.lowercase().contains(q) ||
                c.group.lowercase().contains(q) ||
                c.items.any { it.text.lowercase().contains(q) }
            groupOk && queryOk
        }
        if (highlightedId != null) {
            list.sortedBy { if (it.id == highlightedId) 0 else 1 }
        } else list
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Search & Group filter
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search checklists & QRH crisis guides...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("lists_search_input"),
            shape = RoundedCornerShape(12.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            groups.forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { selectedGroup = group },
                    label = { Text(group) },
                    modifier = Modifier.testTag("lists_group_${group.lowercase().replace(" ", "_")}"),
                )
            }
        }

        if (filteredLists.isEmpty()) {
            ClinicalCard {
                Text(
                    "No checklists match your filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted,
                )
            }
        } else {
            filteredLists.forEachIndexed { idx, checklist ->
                val shouldExpand = checklist.id == highlightedId ||
                    (highlightedId == null && (selectedGroup != "All" || search.isNotBlank() || idx < 2))
                ChecklistCard(
                    checklist = checklist,
                    checks = prefs.checks,
                    dataset = vm.dataset,
                    onToggle = vm::toggleCheck,
                    onReset = vm::resetChecks,
                    initiallyExpanded = shouldExpand,
                )
            }
        }

        // Intra-op 24-hour Anesthesia Record section
        AnesthesiaRecordPanel(
            sections = listOf("induction", "maintenance", "events", "emergence"),
            vm = vm,
            record = record,
        )
    }
}
