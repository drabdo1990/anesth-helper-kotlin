package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.data.*
import com.example.state.AppViewModel
import com.example.state.SessionState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle

@Composable
fun PostopScreen(
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
    record: RecordSnapshot,
) {
    val p = LocalClinicalPalette.current
    val context = LocalContext.current
    val bmi = remember(session.patient) {
        val w = session.patient.tbwKg
        val h = session.patient.heightCm
        if (w != null && h != null && h > 0) calculateBmi(w, h) else null
    }
    val scoreCtx = remember(session.patient, bmi) {
        ScoreContext(session.patient.ageYears, session.patient.sex, bmi, session.patient.creatinineUmolL)
    }

    var section by remember { mutableStateOf("scores") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedPillBar(
            options = listOf(
                "scores" to "PONV & PACU",
                "emergence" to "Emergence",
                "handoff" to "Handoff",
                "record" to "Record",
            ),
            selectedId = section,
            onSelect = { section = it },
            scrollable = true,
        )

        when (section) {
            "scores" -> {
                // Apfel PONV Risk Score
                vm.dataset.assessments.postopScores.forEach { score ->
                    RiskScoreCard(
                        score = score,
                        answers = session.scoreAnswers,
                        ctx = scoreCtx,
                        dataset = vm.dataset,
                        onToggle = vm::toggleScoreItem,
                    )
                }

                // ASER 2025 PONV Prophylaxis Guidance
                val ponv = vm.dataset.assessments.ponvPlan
                if (ponv.adults.headline.isNotBlank()) {
                    ClinicalCard(borderColor = p.cyanBorder.copy(alpha = 0.7f)) {
                        Text("PONV Prophylaxis Plan", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(ponv.adults.headline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = p.cyan)
                        ponv.adults.riskReduction.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                        }
                        if (ponv.adults.doseNote.isNotBlank()) {
                            Text(ponv.adults.doseNote, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                        }
                        if (ponv.children.isNotBlank()) {
                            HorizontalDivider(color = p.border)
                            Text("Pediatric PONV", style = MaterialTheme.typography.labelMedium, color = p.textPrimary)
                            Text(ponv.children, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                        }
                        SourceBadgeRow(ponv.sourceIds, vm.dataset)
                    }
                }

                // Modified Aldrete, PADSS, and 4AT Delirium Choice Scores
                vm.dataset.assessments.choiceScores.forEach { score ->
                    ChoiceScoreCard(
                        score = score,
                        answers = session.choiceAnswers,
                        dataset = vm.dataset,
                        onSelect = vm::setChoiceAnswer,
                    )
                }
            }

            "emergence" -> {
                val postopLists = remember(vm.dataset) { vm.dataset.listsForPhase("postop") }
                postopLists.forEach { checklist ->
                    ChecklistCard(
                        checklist = checklist,
                        checks = prefs.checks,
                        dataset = vm.dataset,
                        onToggle = vm::toggleCheck,
                        onReset = vm::resetChecks,
                        initiallyExpanded = true,
                    )
                }
            }

            "handoff" -> {
                AnonymousHandoffCard(
                    options = vm.dataset.checklists.handoffOptions,
                    handoff = session.handoff,
                    onUpdate = vm::updateHandoff,
                    onCopy = {
                        copyToClipboard(context, "Anonymous Handoff", buildHandoffSummary(session.handoff))
                    },
                )
            }

            "record" -> {
                AnesthesiaRecordPanel(
                    sections = listOf("postop"),
                    vm = vm,
                    record = record,
                )
            }
        }
    }
}

@Composable
fun ChoiceScoreCard(
    score: ChoiceScore,
    answers: Map<String, Int>,
    dataset: ClinicalDataset,
    onSelect: (String, Int) -> Unit,
) {
    val p = LocalClinicalPalette.current
    val result = remember(score, answers) { evaluateChoiceScore(score, answers) }

    ClinicalCard {
        Text(score.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
        score.why?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }

        when (result) {
            is ScoreResult.Ok -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.cyanBg)
                        .border(1.dp, p.cyanBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(result.band.label, style = MaterialTheme.typography.titleSmall, color = p.cyan)
                        result.band.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textPrimary) }
                    }
                    Text(
                        "${result.points}/${result.max}",
                        style = MonoNumberStyle.copy(fontSize = 22.sp),
                        color = p.cyan,
                    )
                }
            }
            is ScoreResult.Incomplete -> {
                Text(
                    "Select all ${score.items.size} domains to calculate score (${result.missing.size} remaining).",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                )
            }
            is ScoreResult.NotApplicable -> {
                WarningBanner(text = result.reason, tone = BannerTone.AMBER)
            }
        }

        score.items.forEach { item ->
            val selectedIdx = answers[item.id]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.cardElevated)
                    .border(1.dp, p.border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(item.label, style = MaterialTheme.typography.labelLarge, color = p.textPrimary)
                item.prompt?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
                item.options.forEachIndexed { idx, opt ->
                    val active = selectedIdx == idx
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) p.cyanBg else p.card,
                        border = BorderStroke(1.dp, if (active) p.cyanBorder else p.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable { onSelect(item.id, idx) }
                            .testTag("choice_${item.id}_$idx"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                opt.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (active) p.cyan else p.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "+${opt.points}",
                                style = MonoNumberStyle.copy(fontSize = 13.sp),
                                color = if (active) p.cyan else p.textMuted,
                            )
                        }
                    }
                }
            }
        }

        score.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
        SourceBadgeRow(score.sourceIds, dataset)
    }
}

@Composable
private fun AnonymousHandoffCard(
    options: HandoffOptions,
    handoff: HandoffInput,
    onUpdate: ((HandoffInput) -> HandoffInput) -> Unit,
    onCopy: () -> Unit,
) {
    val p = LocalClinicalPalette.current

    ClinicalCard {
        Text("Anonymous PACU Handoff Builder", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
        WarningBanner(
            text = "Pick-list & numeric summary only — never add names, room numbers, or hospital IDs.",
            tone = BannerTone.INFO,
        )

        PickChipRow(
            label = "Procedure category",
            items = options.procedureCategories,
            selected = handoff.procedureCategory,
            onSelect = { v -> onUpdate { it.copy(procedureCategory = if (it.procedureCategory == v) "" else v) } },
        )
        PickChipRow(
            label = "ASA status",
            items = options.asaStatus,
            selected = handoff.asaStatus,
            onSelect = { v -> onUpdate { it.copy(asaStatus = if (it.asaStatus == v) "" else v) } },
        )
        PickChipRow(
            label = "Airway",
            items = options.airway,
            selected = handoff.airway,
            onSelect = { v -> onUpdate { it.copy(airway = if (it.airway == v) "" else v) } },
        )
        PickChipRow(
            label = "Maintenance",
            items = options.maintenance,
            selected = handoff.maintenance,
            onSelect = { v -> onUpdate { it.copy(maintenance = if (it.maintenance == v) "" else v) } },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = handoff.fluidsMl,
                onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onUpdate { it.copy(fluidsMl = s) } },
                label = { Text("Fluids (mL)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("handoff_fluids_input"),
            )
            OutlinedTextField(
                value = handoff.bloodLossMl,
                onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onUpdate { it.copy(bloodLossMl = s) } },
                label = { Text("Blood loss (mL)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("handoff_ebl_input"),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = handoff.ventTidalVolumeMl,
                onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onUpdate { it.copy(ventTidalVolumeMl = s) } },
                label = { Text("VT (mL)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = handoff.ventRespiratoryRate,
                onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onUpdate { it.copy(ventRespiratoryRate = s) } },
                label = { Text("RR") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = handoff.ventPeepCmH2O,
                onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onUpdate { it.copy(ventPeepCmH2O = s) } },
                label = { Text("PEEP") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }

        val preview = remember(handoff) { buildHandoffSummary(handoff) }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = p.cardElevated,
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                preview,
                style = MonoNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                color = p.textSecondary,
                modifier = Modifier.padding(10.dp),
            )
        }

        Button(
            onClick = onCopy,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("copy_handoff_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy anonymous handoff")
        }
    }
}

@Composable
private fun PickChipRow(
    label: String,
    items: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val p = LocalClinicalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { opt ->
                FilterChip(
                    selected = selected == opt,
                    onClick = { onSelect(opt) },
                    label = { Text(opt) },
                )
            }
        }
    }
}
