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
import androidx.compose.material.icons.filled.Lock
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
import java.util.Locale
import kotlin.math.roundToInt

private val PREOP_STEPS = listOf("Assess", "Medications", "Fasting", "Note")

@Composable
fun PreopScreen(
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
    record: RecordSnapshot,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepFrameHeader(
            stepTitles = PREOP_STEPS,
            currentIndex = session.preopStepIndex,
            onSelectStep = vm::setPreopStep,
        )

        when (session.preopStepIndex) {
            0 -> PreopAssessStep(vm, session, prefs)
            1 -> PreopMedsStep(vm, session)
            2 -> PreopFastingStep(vm, prefs)
            3 -> PreopNoteStep(vm, session, record)
        }

        StepFrameFooter(
            currentIndex = session.preopStepIndex,
            totalSteps = PREOP_STEPS.size,
            onBack = { vm.setPreopStep(session.preopStepIndex - 1) },
            onNext = { vm.setPreopStep(session.preopStepIndex + 1) },
        )
    }
}

@Composable
private fun PreopAssessStep(vm: AppViewModel, session: SessionState, prefs: PersistedPrefs) {
    val p = LocalClinicalPalette.current
    val unit = prefs.creatinineUnit
    var crInput by remember(unit, session.patient.creatinineUmolL) {
        mutableStateOf(
            session.patient.creatinineUmolL?.let {
                formatCompact(creatinineFromUmol(it, unit))
            } ?: ""
        )
    }

    val crcl = remember(session.patient) { calculateCrCl(session.patient) }
    val bmi = remember(session.patient) {
        val w = session.patient.tbwKg
        val h = session.patient.heightCm
        if (w != null && h != null && h > 0) calculateBmi(w, h) else null
    }
    val scoreCtx = remember(session.patient, bmi) {
        ScoreContext(session.patient.ageYears, session.patient.sex, bmi, session.patient.creatinineUmolL)
    }

    // Serum Creatinine + Cockcroft-Gault CrCl Card
    ClinicalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Renal Function (Cockcroft-Gault)", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("mgdl" to "mg/dL", "umol" to "µmol/L").forEach { (u, lbl) ->
                    FilterChip(
                        selected = unit == u,
                        onClick = { vm.updatePrefs { it.copy(creatinineUnit = u) } },
                        label = { Text(lbl) },
                    )
                }
            }
        }
        OutlinedTextField(
            value = crInput,
            onValueChange = { s ->
                if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) {
                    crInput = s
                    val v = s.toDoubleOrNull()
                    vm.updatePatient { it.copy(creatinineUmolL = v?.let { d -> creatinineToUmol(d, unit) }) }
                }
            },
            label = { Text("Serum creatinine (${if (unit == "mgdl") "mg/dL" else "µmol/L"})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("creatinine_input"),
        )
        when (crcl) {
            is CrclResult.Ok -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.cyanBg)
                        .border(1.dp, p.cyanBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Creatinine Clearance", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text("Actual body weight (DOAC convention)", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    }
                    Text(
                        "${crcl.mlPerMin.roundToInt()} mL/min",
                        style = MonoNumberStyle.copy(fontSize = 22.sp),
                        color = p.cyan,
                    )
                }
            }
            is CrclResult.Incomplete -> {
                Text(
                    "Needs ${crcl.missing.joinToString(", ")} to calculate CrCl.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                )
            }
        }
        SourceBadgeRow(listOf("cockcroft-gault-1976"), vm.dataset)
    }

    // RCRI and STOP-Bang Risk Score Cards
    vm.dataset.assessments.riskScores.forEach { score ->
        RiskScoreCard(
            score = score,
            answers = session.scoreAnswers,
            ctx = scoreCtx,
            dataset = vm.dataset,
            onToggle = vm::toggleScoreItem,
        )
    }
}

@Composable
fun RiskScoreCard(
    score: RiskScore,
    answers: Map<String, Boolean>,
    ctx: ScoreContext,
    dataset: ClinicalDataset,
    onToggle: (String) -> Unit,
) {
    val p = LocalClinicalPalette.current
    val result = remember(score, answers, ctx) { evaluateRiskScore(score, answers, ctx) }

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
                WarningBanner(
                    text = "Enter ${result.missing.joinToString(", ")} in the header to complete this score.",
                    tone = BannerTone.INFO,
                )
            }
            is ScoreResult.NotApplicable -> {
                WarningBanner(text = result.reason, tone = BannerTone.AMBER)
            }
        }

        score.items.forEach { item ->
            val isDerived = item.derive != null
            val checked = riskScoreItemChecked(item, answers, ctx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (checked) p.cyanBg.copy(alpha = 0.5f) else p.cardElevated)
                    .border(1.dp, if (checked) p.cyanBorder else p.border, RoundedCornerShape(10.dp))
                    .clickable(enabled = !isDerived) { onToggle(item.id) }
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = if (isDerived) null else { _ -> onToggle(item.id) },
                    enabled = !isDerived,
                )
                Text(item.label, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
                if (isDerived) {
                    Icon(Icons.Default.Lock, contentDescription = "Auto-filled from patient biometrics", tint = p.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        score.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
        SourceBadgeRow(score.sourceIds, dataset)
    }
}

@Composable
private fun PreopMedsStep(vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val crcl = remember(session.patient) { calculateCrCl(session.patient) }
    val crclMl = (crcl as? CrclResult.Ok)?.mlPerMin
    val grouped = remember(vm.dataset.assessments.periopRules) {
        vm.dataset.assessments.periopRules.groupBy { it.section }
    }

    Text(
        "Tick medications the patient takes to include their cited guidance in the Pre-op Note.",
        style = MaterialTheme.typography.bodySmall,
        color = p.textMuted,
    )

    grouped.forEach { (section, rules) ->
        Text(section, style = MaterialTheme.typography.titleSmall, color = p.cyan, modifier = Modifier.padding(top = 4.dp))
        rules.forEach { rule ->
            val taken = session.medsTaken[rule.id] == true
            val actionColor = when (rule.action) {
                "hold" -> p.red
                "continue" -> p.emerald
                "modify" -> p.amber
                else -> p.cyan
            }
            ClinicalCard(borderColor = if (taken) p.cyanBorder else p.border) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.toggleMedTaken(rule.id) }
                        .defaultMinSize(minHeight = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = taken, onCheckedChange = { vm.toggleMedTaken(rule.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.drugClass, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(rule.summary, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = actionColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            rule.action.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = actionColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                if (taken) {
                    rule.why?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
                    rule.cautions.forEach { c -> WarningBanner(text = c, tone = BannerTone.AMBER) }
                    if (rule.id == "glp1ra") {
                        OutlinedButton(
                            onClick = { vm.setReferencesOpen(true) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Compare GLP-1 Protocols in References")
                        }
                    }
                    rule.drugs.forEach { drug ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.cardElevated)
                                .border(1.dp, p.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(drug.name, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                            matchPeriopTimings(drug, crclMl).forEach { mt ->
                                val highlight = mt.match == TimingMatch.YES
                                val dimmed = mt.match == TimingMatch.NO
                                val txtColor = when {
                                    highlight -> p.cyan
                                    dimmed -> p.textMuted
                                    else -> p.textPrimary
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (highlight) p.cyanBg else p.cardElevated)
                                        .padding(if (highlight) 6.dp else 2.dp),
                                ) {
                                    mt.timing.conditionLabel?.let { cond ->
                                        Text(
                                            cond + if (highlight && crclMl != null) " (Matches CrCl ${String.format(Locale.US, "%.0f", crclMl)})" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = txtColor,
                                        )
                                    }
                                    Text(mt.timing.text, style = MaterialTheme.typography.bodySmall, color = txtColor)
                                }
                            }
                            drug.catheter.forEach { cat ->
                                Text("Catheter: $cat", style = MaterialTheme.typography.bodySmall, color = p.amber)
                            }
                            drug.restart?.let { rst ->
                                Text("Restart: $rst", style = MaterialTheme.typography.bodySmall, color = p.emerald)
                            }
                            SourceBadgeRow(listOf(drug.sourceId), vm.dataset)
                        }
                    }
                    SourceBadgeRow(rule.sourceIds, vm.dataset)
                }
            }
        }
    }
}

@Composable
private fun PreopFastingStep(vm: AppViewModel, prefs: PersistedPrefs) {
    val fastingLists = remember(vm.dataset) { vm.dataset.listsForPhase("preop") }
    fastingLists.forEach { checklist ->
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

@Composable
private fun PreopNoteStep(vm: AppViewModel, session: SessionState, record: RecordSnapshot) {
    val p = LocalClinicalPalette.current
    val context = LocalContext.current
    val noteText = remember(
        session.patient,
        session.asaClass,
        session.asaEmergency,
        session.fastingStatus,
        session.scoreAnswers,
        session.medsTaken,
    ) { vm.buildCurrentPreopNote() }

    ClinicalCard {
        Text("ASA Physical Status", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ASA_CLASSES.forEach { cls ->
                FilterChip(
                    selected = session.asaClass == cls,
                    onClick = { vm.setAsaClass(if (session.asaClass == cls) null else cls) },
                    label = { Text("ASA $cls") },
                )
            }
            FilterChip(
                selected = session.asaEmergency,
                onClick = { vm.setAsaEmergency(!session.asaEmergency) },
                label = { Text("Emergency (-E)") },
            )
        }

        Text("Fasting Status", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FASTING_STATUSES.forEach { st ->
                FilterChip(
                    selected = session.fastingStatus == st,
                    onClick = { vm.setFastingStatus(if (session.fastingStatus == st) null else st) },
                    label = { Text(st) },
                )
            }
        }

        HorizontalDivider(color = p.border)
        Text("Anonymous Pre-op Note Preview", style = MaterialTheme.typography.titleSmall, color = p.cyan)
        Surface(
            color = p.cardElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                noteText,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                color = p.textSecondary,
                modifier = Modifier.padding(10.dp),
            )
        }
        Button(
            onClick = { copyToClipboard(context, "Pre-op Note", noteText) },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("copy_preop_note_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy Pre-op Note")
        }
    }

    AnesthesiaRecordPanel(sections = listOf("preop"), vm = vm, record = record)
}
