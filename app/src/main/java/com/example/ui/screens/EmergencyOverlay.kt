package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calc.*
import com.example.data.*
import com.example.state.AppViewModel
import com.example.state.EmergencyKind
import com.example.state.SessionState
import com.example.state.TimerState
import com.example.ui.components.*
import com.example.ui.theme.AnesthAssistTheme
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EmergencyOverlay(
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
) {
    Dialog(
        onDismissRequest = vm::closeEmergency,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        // Emergency SOS overlay is ALWAYS forced dark for instant high-contrast OR readability.
        AnesthAssistTheme(forceDark = true) {
            BackHandler { vm.closeEmergency() }
            val p = LocalClinicalPalette.current

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = p.bg,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    // Red Crisis Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.redBg)
                            .border(1.dp, p.redBorder)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.Emergency,
                                contentDescription = null,
                                tint = p.red,
                                modifier = Modifier.size(24.dp),
                            )
                            Column {
                                Text(
                                    "EMERGENCY CRISIS AID",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.red,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    session.patient.tbwKg?.let { "Weight: ${formatCompact(it)} kg TBW" } ?: "Weight not entered",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textSecondary,
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = vm::closeEmergency,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("sos_close_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close SOS overlay")
                            Spacer(Modifier.width(4.dp))
                            Text("Close")
                        }
                    }

                    // LAST / MH / CICO Switcher
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        SegmentedPillBar(
                            options = EmergencyKind.entries.map { it.id to it.label },
                            selectedId = session.emergencyKind.id,
                            onSelect = { id ->
                                EmergencyKind.entries.firstOrNull { it.id == id }?.let(vm::setEmergencyKind)
                            },
                        )
                    }

                    // Scrollable Crisis Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (session.emergencyKind) {
                            EmergencyKind.LAST -> LastCrisisContent(vm, session)
                            EmergencyKind.MH -> MhCrisisContent(vm, session, prefs)
                            EmergencyKind.CICO -> CicoCrisisContent(vm, session)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LastCrisisContent(vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val weightKg = session.patient.tbwKg

    ClinicalCard(borderColor = p.redBorder) {
        Text("20% Lipid Emulsion (ASRA LAST)", style = MaterialTheme.typography.titleMedium, color = p.red)
        if (weightKg == null || weightKg <= 0.0) {
            WarningBanner(
                text = "Enter actual patient weight (kg) in the main header to calculate exact 20% lipid emulsion bolus, infusion, and 12 mL/kg ceiling.",
                tone = BannerTone.AMBER,
            )
            Text(
                "Quick rule: >= 70 kg -> 100 mL bolus over 2–3 min, then 250 mL over 15–20 min. < 70 kg -> 1.5 mL/kg bolus, then 0.25 mL/kg/min.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textSecondary,
            )
        } else {
            val plan = remember(weightKg) { calculateLipidPlan(weightKg) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(
                    label = "INITIAL BOLUS (2-3 min)",
                    value = "${plan.bolusMl.roundToInt()} mL",
                    modifier = Modifier.weight(1f),
                    accent = p.red,
                )
                MetricBox(
                    label = if (plan.under70) "INFUSION RATE" else "INFUSION (15-20 min)",
                    value = if (plan.under70) {
                        "${String.format(Locale.US, "%.1f", plan.infusionMlPerMin ?: 0.0)} mL/min"
                    } else {
                        "${(plan.infusionTotalMl ?: 250.0).roundToInt()} mL"
                    },
                    sub = if (plan.under70) "${(plan.infusionMlPerHr ?: 0.0).roundToInt()} mL/hr" else "Repeat once if unstable",
                    modifier = Modifier.weight(1f),
                    accent = p.cyan,
                )
            }
            if (plan.under70 && plan.doubledInfusionMlPerMin != null) {
                Text(
                    "If unstable: repeat bolus 1–2x and double infusion to ${String.format(Locale.US, "%.1f", plan.doubledInfusionMlPerMin)} mL/min.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.amber,
                )
            }

            HorizontalDivider(color = p.border)
            val pct = (session.lipidGivenMl / plan.maxCumulativeMl).coerceAtLeast(0.0)
            val overLimit = session.lipidGivenMl >= plan.maxCumulativeMl
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Cumulative 20% Lipid Given", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Text(
                        "${session.lipidGivenMl.roundToInt()} / ${plan.maxCumulativeMl.roundToInt()} mL max (12 mL/kg)",
                        style = MonoNumberStyle.copy(fontSize = 18.sp),
                        color = if (overLimit) p.red else p.textPrimary,
                    )
                }
                if (session.lipidGivenMl > 0) {
                    TextButton(onClick = vm::resetLipid) { Text("Reset") }
                }
            }
            LinearProgressIndicator(
                progress = { pct.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = if (overLimit) p.red else if (pct >= 0.75) p.amber else p.cyan,
                trackColor = p.border,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val bolusAdd = plan.bolusMl.roundToInt().toDouble()
                Button(
                    onClick = { vm.addLipid(bolusAdd) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("lipid_add_bolus"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("+${bolusAdd.roundToInt()} mL Bolus")
                }
                OutlinedButton(
                    onClick = { vm.addLipid(250.0) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("lipid_add_250"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("+250 mL Bag")
                }
            }
        }
    }

    ClinicalTimerCard(
        timerId = "sos-last",
        label = "LAST Resuscitation Timer",
        alertOptions = listOf(120, 300),
        timerState = session.timers["sos-last"] ?: TimerState(),
        nowMs = session.nowMs,
        onStart = { vm.timerStart("sos-last") },
        onPause = { vm.timerPause("sos-last") },
        onReset = { vm.timerReset("sos-last") },
        onSelectAlert = { vm.setTimerAlertEvery("sos-last", it) },
    )

    EmergencyStepList(
        title = "LAST Action Checklist",
        steps = vm.dataset.emergencies.lastSteps,
        checks = session.emergencyChecks,
        dataset = vm.dataset,
        onToggle = vm::toggleEmergencyCheck,
    )
}

@Composable
private fun MhCrisisContent(vm: AppViewModel, session: SessionState, prefs: PersistedPrefs) {
    val p = LocalClinicalPalette.current
    val context = LocalContext.current
    val weightKg = session.patient.tbwKg

    ClinicalCard(borderColor = p.redBorder) {
        Text("Dantrolene Sodium (2.5 mg/kg IV)", style = MaterialTheme.typography.titleMedium, color = p.red)
        if (session.mhContact.isNotBlank()) {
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
                    Text("Local MH Hotline", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    Text(session.mhContact, style = MonoNumberStyle.copy(fontSize = 16.sp), color = p.cyan)
                }
                Button(
                    onClick = {
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(session.mhContact)}"))
                        runCatching { context.startActivity(dial) }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mh_dial_btn"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dial")
                }
            }
        }

        if (weightKg == null || weightKg <= 0.0) {
            WarningBanner(
                text = "Enter actual patient weight (kg) in the header to calculate initial 2.5 mg/kg dantrolene dose and exact vial counts for Ryanodex and Dantrium/Revonto.",
                tone = BannerTone.AMBER,
            )
        } else {
            val initialMg = 2.5 * weightKg
            val cautionMg = 10.0 * weightKg
            MetricBox(
                label = "INITIAL BOLUS (2.5 mg/kg TBW)",
                value = "${initialMg.roundToInt()} mg IV",
                sub = "Repeat every 5–10 min until signs subside (review diagnosis if > ${cautionMg.roundToInt()} mg / 10 mg/kg)",
                accent = p.red,
                modifier = Modifier.fillMaxWidth(),
            )

            DANTROLENE_FORMULATIONS.forEach { form ->
                val plan = dantroleneVialsFor(initialMg, form)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.cardElevated)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(form.name, style = MaterialTheme.typography.labelLarge, color = p.textPrimary)
                        Text(
                            "Reconstitute with ${plan.diluentMl} mL sterile water (no bacteriostatic agent)",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted,
                        )
                    }
                    Text(
                        "${plan.vials} ${if (plan.vials == 1) "vial" else "vials"}",
                        style = MonoNumberStyle.copy(fontSize = 18.sp),
                        color = p.cyan,
                    )
                }
            }

            HorizontalDivider(color = p.border)
            val overCaution = session.dantroleneGivenMg >= cautionMg
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Cumulative Dantrolene Given", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Text(
                        "${session.dantroleneGivenMg.roundToInt()} mg (${String.format(Locale.US, "%.1f", session.dantroleneGivenMg / weightKg)} mg/kg)",
                        style = MonoNumberStyle.copy(fontSize = 18.sp),
                        color = if (overCaution) p.amber else p.textPrimary,
                    )
                }
                if (session.dantroleneGivenMg > 0) {
                    TextButton(onClick = vm::resetDantrolene) { Text("Reset") }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.addDantrolene(initialMg) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("mh_add_bolus"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("+${initialMg.roundToInt()} mg (2.5/kg)")
                }
                OutlinedButton(
                    onClick = { vm.addDantrolene(weightKg) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("mh_add_1mgkg"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("+${weightKg.roundToInt()} mg (1/kg)")
                }
            }
        }
    }

    ClinicalTimerCard(
        timerId = "sos-mh",
        label = "MH Crisis Timer",
        alertOptions = listOf(300, 600),
        timerState = session.timers["sos-mh"] ?: TimerState(),
        nowMs = session.nowMs,
        onStart = { vm.timerStart("sos-mh") },
        onPause = { vm.timerPause("sos-mh") },
        onReset = { vm.timerReset("sos-mh") },
        onSelectAlert = { vm.setTimerAlertEvery("sos-mh", it) },
    )

    EmergencyStepList(
        title = "Malignant Hyperthermia Action Checklist",
        steps = vm.dataset.emergencies.mhSteps,
        checks = session.emergencyChecks,
        dataset = vm.dataset,
        onToggle = vm::toggleEmergencyCheck,
    )
}

@Composable
private fun CicoCrisisContent(vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val plans = vm.dataset.emergencies.cicoPlans
    val activePlan = plans.firstOrNull { it.id == session.cicoPlan } ?: plans.firstOrNull()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { vm.setCicoHelpCalled(!session.cicoHelpCalled) },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (session.cicoHelpCalled) p.emerald else p.red,
            ),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("cico_help_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(
                if (session.cicoHelpCalled) Icons.Default.CheckCircle else Icons.Default.Campaign,
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (session.cicoHelpCalled) "Senior Help & Surgical Airway Called" else "DECLARE EMERGENCY — CALL FOR HELP",
                fontWeight = FontWeight.Bold,
            )
        }
    }

    ClinicalTimerCard(
        timerId = "sos-cico",
        label = "CICO / Apnoea Timer",
        alertOptions = listOf(60, 120, 180),
        timerState = session.timers["sos-cico"] ?: TimerState(),
        nowMs = session.nowMs,
        onStart = { vm.timerStart("sos-cico") },
        onPause = { vm.timerPause("sos-cico") },
        onReset = { vm.timerReset("sos-cico") },
        onSelectAlert = { vm.setTimerAlertEvery("sos-cico", it) },
    )

    SegmentedPillBar(
        options = plans.map { it.id to "Plan ${it.id}" },
        selectedId = session.cicoPlan,
        onSelect = vm::setCicoPlan,
    )

    if (activePlan != null) {
        ClinicalCard(borderColor = if (activePlan.id == "D") p.redBorder else p.border) {
            Text(activePlan.title, style = MaterialTheme.typography.titleMedium, color = if (activePlan.id == "D") p.red else p.textPrimary)
            if (activePlan.failureCriteria.isNotEmpty()) {
                WarningBanner(
                    title = "Declare Failure & Escalate If:",
                    text = activePlan.failureCriteria.joinToString("\n• ", prefix = "• "),
                    tone = BannerTone.RED,
                )
            }
            activePlan.steps.forEach { step ->
                EmergencyStepRow(
                    step = step,
                    checked = session.emergencyChecks[step.id] == true,
                    dataset = vm.dataset,
                    onToggle = { vm.toggleEmergencyCheck(step.id) },
                )
            }
        }
    }
}

@Composable
private fun EmergencyStepList(
    title: String,
    steps: List<EmergencyStep>,
    checks: Map<String, Boolean>,
    dataset: ClinicalDataset,
    onToggle: (String) -> Unit,
) {
    val p = LocalClinicalPalette.current
    ClinicalCard {
        Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
        steps.forEach { step ->
            EmergencyStepRow(
                step = step,
                checked = checks[step.id] == true,
                dataset = dataset,
                onToggle = { onToggle(step.id) },
            )
        }
    }
}

@Composable
private fun EmergencyStepRow(
    step: EmergencyStep,
    checked: Boolean,
    dataset: ClinicalDataset,
    onToggle: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    val bg = when {
        checked -> p.emeraldBg.copy(alpha = 0.45f)
        step.critical == true -> p.redBg.copy(alpha = 0.55f)
        else -> p.cardElevated
    }
    val border = when {
        checked -> p.emeraldBorder
        step.critical == true -> p.redBorder
        else -> p.border
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .defaultMinSize(minHeight = 48.dp)
            .padding(10.dp)
            .testTag("sos_step_${step.id}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                step.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (step.critical == true) FontWeight.Bold else FontWeight.Normal,
                color = p.textPrimary,
            )
            step.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
            SourceBadgeRow(step.sourceIds, dataset)
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    sub: String? = null,
) {
    val p = LocalClinicalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardElevated)
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
        Text(value, style = MonoNumberStyle.copy(fontSize = 22.sp), color = accent)
        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
    }
}
