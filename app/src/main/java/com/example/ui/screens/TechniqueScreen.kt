package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.data.*
import com.example.state.AppViewModel
import com.example.state.EmergencyKind
import com.example.state.SessionState
import com.example.state.TimerState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle

@Composable
fun TechniqueScreen(
    techniqueId: String,
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
) {
    val p = LocalClinicalPalette.current
    val technique = vm.dataset.techniqueById[techniqueId] ?: return
    val autoPop = defaultPopulation(session.patient.ageYears)
    val displayedPop = session.techniquePopulationOverride[techniqueId] ?: autoPop
    val stepIndex = (session.techniqueStepIndex[techniqueId] ?: 0).coerceIn(0, (technique.phases.size - 1).coerceAtLeast(0))
    val currentPhase = technique.phases.getOrNull(stepIndex)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Adult / Pediatric switch
        SegmentedPillBar(
            options = listOf("adult" to "Adult", "pediatric" to "Pediatric"),
            selectedId = displayedPop,
            onSelect = { vm.setTechniquePopulation(techniqueId, it) },
        )

        // Pin case-wide LA summary on every step for Neuraxial and Block
        if (techniqueId == "neuraxial" || techniqueId == "block") {
            LaCaseSummaryBanner(
                session = session,
                dataset = vm.dataset,
                displayedPopulation = displayedPop,
                onRemove = vm::removeLaAdmin,
                onClear = vm::clearLaAdmins,
                onOpenLastSos = { vm.openEmergency(EmergencyKind.LAST) },
            )
        }

        StepFrameHeader(
            stepTitles = technique.phases.map { it.title },
            currentIndex = stepIndex,
            onSelectStep = { vm.setTechniqueStep(techniqueId, it) },
        )

        // Timers (always visible on Monitor step, or whenever running)
        technique.timers.forEach { t ->
            val tState = session.timers[t.id] ?: TimerState()
            if (currentPhase?.id == "monitor" || tState.running) {
                ClinicalTimerCard(
                    timerId = t.id,
                    label = t.label,
                    alertOptions = t.alertOptions,
                    timerState = tState,
                    nowMs = session.nowMs,
                    onStart = { vm.timerStart(t.id) },
                    onPause = { vm.timerPause(t.id) },
                    onReset = { vm.timerReset(t.id) },
                    onSelectAlert = { vm.setTimerAlertEvery(t.id, it) },
                )
            }
        }

        // Technique-specific interactive tools per step
        when (techniqueId) {
            "neuraxial" -> NeuraxialStepTools(currentPhase?.id ?: "", displayedPop, vm, session)
            "block" -> BlockStepTools(currentPhase?.id ?: "", displayedPop, vm, session)
            "sedation" -> SedationStepTools(currentPhase?.id ?: "", displayedPop, vm, session)
            "tiva" -> TivaStepTools(currentPhase?.id ?: "", displayedPop, vm, session)
        }

        // Guided checklist steps for this phase
        if (currentPhase != null) {
            val stepsForPop = currentPhase.steps.filter { it.population == "both" || it.population == displayedPop }
            if (stepsForPop.isNotEmpty()) {
                ClinicalCard {
                    Text("${technique.title} — ${currentPhase.title}", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                    stepsForPop.forEach { st ->
                        val checked = prefs.checks[st.id] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        checked -> p.emeraldBg.copy(alpha = 0.45f)
                                        st.critical == true -> p.amberBg.copy(alpha = 0.35f)
                                        else -> p.cardElevated
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (st.critical == true && !checked) p.amberBorder else p.border,
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { vm.toggleCheck(st.id) },
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    st.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (st.critical == true) FontWeight.SemiBold else FontWeight.Normal,
                                    color = p.textPrimary,
                                )
                                st.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
                                SourceBadgeRow(st.sourceIds, vm.dataset)
                            }
                        }
                    }
                }
            }
        }

        StepFrameFooter(
            currentIndex = stepIndex,
            totalSteps = technique.phases.size,
            onBack = { vm.setTechniqueStep(techniqueId, stepIndex - 1) },
            onNext = { vm.setTechniqueStep(techniqueId, stepIndex + 1) },
        )
    }
}

@Composable
private fun NeuraxialStepTools(phaseId: String, pop: String, vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val tech = vm.dataset.techniques
    val weightKg = session.patient.tbwKg

    when (phaseId) {
        "perform" -> {
            // Regimens + quick LA logger
            if (pop == "adult") {
                ClinicalCard {
                    Text("Adult Neuraxial Reference (70 kg reference, never scaled)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                    tech.neuraxialAdult.forEach { r ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.cardElevated)
                                .border(1.dp, p.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                "${r.route.uppercase()} · ${r.agent} (${r.concLabel})${r.baricity?.let { " · $it" } ?: ""}",
                                style = MaterialTheme.typography.titleSmall,
                                color = p.textPrimary,
                            )
                            Text(
                                "Vol: ${r.volumeMl.joinToString("–") { formatCompact(it) }} mL · Dose: ${r.totalDoseMg.joinToString("–") { formatCompact(it) }} mg${r.durationMin?.let { " · Dur ${it.joinToString("–") { d -> formatCompact(d) }} min" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.cyan,
                            )
                            r.discrepancy?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
                            SourceBadgeRow(r.sourceIds, vm.dataset)
                        }
                    }
                }
            } else {
                ClinicalCard {
                    Text("Pediatric Spinal / Caudal / Epidural Regimens", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                    tech.neuraxialPeds.forEach { r ->
                        val weightFits = weightKg == null ||
                            ((r.minKg == null || weightKg > r.minKg) && (r.maxKg == null || weightKg <= r.maxKg))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (weightFits) p.cardElevated else p.bg)
                                .border(1.dp, if (weightFits) p.cyanBorder.copy(alpha = 0.5f) else p.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text("${r.route.uppercase()} · ${r.agent}", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                            if (weightKg != null && weightKg > 0 && weightFits) {
                                val volText = r.mlPerKg?.let { m ->
                                    val lo = m[0] * weightKg
                                    val hi = m.last() * weightKg
                                    val str = if (lo == hi) "${formatCompact(lo)} mL" else "${formatCompact(lo)}–${formatCompact(hi)} mL"
                                    val capWarn = if (r.maxMl != null && hi > r.maxMl) " (MAX ${formatCompact(r.maxMl)} mL)" else ""
                                    "Calc volume: $str$capWarn"
                                }
                                val mgText = if (r.concentrationVaries != true) {
                                    r.mgPerKg?.let { m ->
                                        val lo = m[0] * weightKg
                                        val hi = m.last() * weightKg
                                        if (lo == hi) "Calc dose: ${formatCompact(lo)} mg" else "Calc dose: ${formatCompact(lo)}–${formatCompact(hi)} mg"
                                    }
                                } else null
                                listOfNotNull(volText, mgText).forEach {
                                    Text(it, style = MonoNumberStyle.copy(fontSize = 13.sp), color = p.emerald)
                                }
                            }
                            r.ageNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
                            SourceBadgeRow(r.sourceIds, vm.dataset)
                        }
                    }
                }
            }
            TechniqueLaLogForm(labelPrefix = "Neuraxial", vm = vm, session = session, noEpi = false)
        }
        "monitor" -> {
            // Surgical dermatomal targets + live sensory block height tracker
            ClinicalCard {
                Text("Sensory Block-Height Tracker", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                var selectedLevel by remember { mutableStateOf("T10") }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DERMATOMES.reversed().forEach { d ->
                        FilterChip(
                            selected = selectedLevel == d,
                            onClick = { selectedLevel = d },
                            label = { Text(d) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.addBlockReading(selectedLevel) },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Record $selectedLevel") }
                    if (session.blockReadings.isNotEmpty()) {
                        OutlinedButton(
                            onClick = vm::undoBlockReading,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) { Text("Undo") }
                    }
                }
                if (session.blockReadings.isNotEmpty()) {
                    val last = session.blockReadings.last()
                    val trend = blockTrend(session.blockReadings)
                    if (isCervicalDermatome(last.level)) {
                        WarningBanner(
                            text = "CERVICAL BLOCK (${last.level}): High / total spinal risk — prepare airway & hemodynamic support immediately.",
                            tone = BannerTone.RED,
                        )
                    }
                    Text(
                        "Latest: ${last.level} (${formatHhMm(last.atMs)}) · Trend: $trend",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (trend == "rising") p.amber else p.emerald,
                    )
                    Text(
                        session.blockReadings.joinToString(" → ") { "${it.level} (${formatHhMm(it.atMs)})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted,
                    )
                }
            }

            ClinicalCard {
                Text("Target Sensory Dermatomes", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                tech.neuraxialTargets.forEach { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(t.surgery, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.weight(1f))
                        Text(t.level, style = MonoNumberStyle.copy(fontSize = 14.sp), color = p.cyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockStepTools(phaseId: String, pop: String, vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val blocks = vm.dataset.techniques.blocks
    val selectedBlock = blocks.firstOrNull { it.id == session.selectedBlockId } ?: blocks.firstOrNull()
    val weightKg = session.patient.tbwKg

    if (phaseId == "prepare" || phaseId == "perform") {
        ClinicalCard(borderColor = p.cyanBorder) {
            Text("Ultrasound-Guided Nerve Block (${blocks.size} blocks)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                blocks.forEach { b ->
                    FilterChip(
                        selected = b.id == selectedBlock?.id,
                        onClick = { vm.selectBlock(b.id) },
                        label = { Text(b.name) },
                    )
                }
            }

            if (selectedBlock != null) {
                Text("Region: ${selectedBlock.region} · ${selectedBlock.indications.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)

                val volRange = blockVolumeMl(selectedBlock, pop, weightKg)
                if (volRange != null) {
                    val perSide = if (pop == "adult") selectedBlock.adultPerSide == true else selectedBlock.pedsPerSide == true
                    val vText = if (volRange.first == volRange.second) "${formatCompact(volRange.first)} mL" else "${formatCompact(volRange.first)}–${formatCompact(volRange.second)} mL"
                    Text(
                        "Cited single-shot volume: $vText${if (perSide) " per side" else ""}",
                        style = MonoNumberStyle.copy(fontSize = 16.sp),
                        color = p.emerald,
                    )
                } else {
                    NoSourceNotice("${selectedBlock.name} $pop volume (or enter weight)")
                }

                if (selectedBlock.noEpinephrine == true) {
                    WarningBanner(text = "Epinephrine is contraindicated for this block.", tone = BannerTone.RED)
                }
                selectedBlock.cautions.forEach { c -> WarningBanner(text = c, tone = BannerTone.AMBER) }

                HorizontalDivider(color = p.border)
                Text("Side & Stop Before You Block (Mandatory)", style = MaterialTheme.typography.titleSmall, color = p.amber)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Left", "Right", "Both").forEach { side ->
                        FilterChip(
                            selected = session.selectedBlockSide == side,
                            onClick = { vm.selectBlockSide(side) },
                            label = { Text(side) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = session.stopBeforeBlockConfirmed,
                        onCheckedChange = vm::setStopBeforeBlockConfirmed,
                        enabled = session.selectedBlockSide != null,
                    )
                    Text(
                        "Stop before you block confirmed (consent, site mark, side ${session.selectedBlockSide ?: "not selected"}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textPrimary,
                    )
                }
                SourceBadgeRow(selectedBlock.sourceIds, vm.dataset)
            }
        }

        if (phaseId == "perform" && selectedBlock != null) {
            if (session.selectedBlockSide == null || !session.stopBeforeBlockConfirmed) {
                WarningBanner(
                    text = "Select side (Left / Right / Both) and confirm \"Stop before you block\" above before logging this block.",
                    tone = BannerTone.AMBER,
                )
            } else {
                TechniqueLaLogForm(
                    labelPrefix = "Block: ${selectedBlock.name} (${session.selectedBlockSide})",
                    vm = vm,
                    session = session,
                    noEpi = selectedBlock.noEpinephrine == true,
                    onLogged = { vm.setStopBeforeBlockConfirmed(false) },
                )
            }
        }
    }
}

@Composable
private fun TechniqueLaLogForm(
    labelPrefix: String,
    vm: AppViewModel,
    session: SessionState,
    noEpi: Boolean,
    onLogged: () -> Unit = {},
) {
    val p = LocalClinicalPalette.current
    val agents = vm.dataset.medications.localAnesthetics
    var agentId by remember { mutableStateOf("ropivacaine") }
    val agent = agents.firstOrNull { it.id == agentId } ?: agents.first()
    var conc by remember(agent.id) { mutableDoubleStateOf(agent.concentrationsPercent.firstOrNull() ?: 0.5) }
    var epi by remember(noEpi) { mutableStateOf(false) }
    var volText by remember { mutableStateOf("15") }

    ClinicalCard {
        Text("Log Local Anesthetic into Case Total", style = MaterialTheme.typography.titleSmall, color = p.cyan)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            agents.forEach { a ->
                FilterChip(selected = a.id == agent.id, onClick = { agentId = a.id }, label = { Text(a.name) })
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            agent.concentrationsPercent.forEach { c ->
                FilterChip(selected = conc == c, onClick = { conc = c }, label = { Text("${formatCompact(c)}%") })
            }
            if (!noEpi) {
                FilterChip(selected = epi, onClick = { epi = !epi }, label = { Text("+ Epi") })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = volText,
                onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) volText = it },
                label = { Text("Volume (mL)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val v = volText.toDoubleOrNull()
                    if (v != null && v > 0) {
                        vm.addLaEntry(agent.id, conc, v, if (noEpi) false else epi, labelPrefix)
                        onLogged()
                    }
                },
                enabled = (volText.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Log") }
        }
    }
}

@Composable
private fun SedationStepTools(phaseId: String, pop: String, vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val tech = vm.dataset.techniques

    if (phaseId == "prepare" || phaseId == "monitor") {
        ClinicalCard {
            Text("ASA Sedation Continuum Depth", style = MaterialTheme.typography.titleMedium, color = p.cyan)
            SegmentedPillBar(
                options = tech.sedationDepths.map { it.id to it.label },
                selectedId = session.selectedSedationDepth,
                onSelect = vm::setSedationDepth,
            )
            val depth = tech.sedationDepths.firstOrNull { it.id == session.selectedSedationDepth }
            if (depth != null) {
                Text(depth.description, style = MaterialTheme.typography.bodySmall, color = p.textPrimary)
                Text("Required Monitoring:", style = MaterialTheme.typography.labelMedium, color = p.amber)
                depth.monitoring.forEach { m -> Text("• $m", style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
                SourceBadgeRow(depth.sourceIds, vm.dataset)
            }
        }
    }

    if (phaseId == "perform") {
        infusionPopulationBanner(pop, session.patient.ageYears)?.let {
            WarningBanner(text = it, tone = BannerTone.AMBER)
        }
        val regimens = tech.infusionRegimens.filter { it.use == "sedation" && it.population == pop }
        regimens.forEach { reg -> InfusionRegimenCard(reg, vm, session) }
        NoSourceNotice("Dexmedetomidine standard concentration & pediatric propofol/remifentanil sedation")
    }
}

@Composable
private fun TivaStepTools(phaseId: String, pop: String, vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val tech = vm.dataset.techniques

    if (phaseId == "perform") {
        WarningBanner(
            title = "Manual TBW Infusion Only",
            text = "TCI models (Marsh, Schnider, Eleveld) are NOT included in this version. All pump rates below are calculated strictly on Actual Body Weight (TBW).",
            tone = BannerTone.INFO,
        )
        infusionPopulationBanner(pop, session.patient.ageYears)?.let {
            WarningBanner(text = it, tone = BannerTone.AMBER)
        }

        // Cited induction boluses
        val boluses = tech.tivaInductionDoses.filter { it.population == pop }
        if (boluses.isNotEmpty()) {
            ClinicalCard {
                Text("TIVA Induction Bolus Reference ($pop)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                boluses.forEach { b ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${b.drug}: ${b.doseText}", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                        b.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
                        b.discrepancy?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
                        SourceBadgeRow(b.sourceIds, vm.dataset)
                    }
                    HorizontalDivider(color = p.border)
                }
            }
        }

        val regimens = tech.infusionRegimens.filter { it.use == "tiva-maintenance" && it.population == pop }
        regimens.forEach { reg -> InfusionRegimenCard(reg, vm, session) }
    }
}

@Composable
private fun InfusionRegimenCard(reg: InfusionRegimen, vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val weightKg = session.patient.tbwKg
    val age = session.patient.ageYears
    val minR = reg.range.firstOrNull() ?: reg.defaultRate
    val maxR = reg.range.lastOrNull() ?: reg.defaultRate
    val currentRate = session.infusionRates[reg.id] ?: reg.defaultRate
    val concIdx = (session.infusionConcIndex[reg.id] ?: 0).coerceIn(0, (reg.concentrations.size - 1).coerceAtLeast(0))
    val conc = reg.concentrations.getOrNull(concIdx)
    val step = when {
        maxR - minR <= 0.2 -> 0.025
        maxR - minR <= 1.0 -> 0.05
        maxR - minR <= 15.0 -> 0.5
        else -> 5.0
    }

    ClinicalCard(borderColor = p.cyanBorder.copy(alpha = 0.7f)) {
        Text("${reg.drug} Maintenance (${formatCompact(minR)}–${formatCompact(maxR)} ${reg.unit})", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)

        if (reg.minAgeYears != null) {
            if (age == null) {
                reg.minAgeMissingNote?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
            } else if (age < reg.minAgeYears) {
                reg.minAgeNote?.let { WarningBanner(text = it, tone = BannerTone.RED) }
            }
        }
        reg.pedsCaution?.let { pc -> WarningBanner(title = pc.title, text = pc.body, tone = BannerTone.AMBER) }

        NumericStepper(
            label = "Rate (${reg.unit})",
            value = currentRate,
            unit = reg.unit,
            min = minR,
            max = maxR,
            step = step,
            onChange = { vm.setInfusionRate(reg.id, it) },
        )

        if (reg.concentrations.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                reg.concentrations.forEachIndexed { i, c ->
                    FilterChip(
                        selected = i == concIdx,
                        onClick = { vm.setInfusionConcIndex(reg.id, i) },
                        label = { Text(c.label) },
                    )
                }
            }
        }

        if (weightKg == null || weightKg <= 0.0) {
            WarningBanner(text = "Enter actual weight (TBW) in the header to calculate pump rate (mL/h).", tone = BannerTone.AMBER)
        } else if (conc != null) {
            val mgH = mgPerHour(currentRate, reg.unit, weightKg)
            val mlH = mlPerHour(currentRate, reg.unit, weightKg, conc.mgPerMl)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.cyanBg)
                    .border(1.dp, p.cyanBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Mass Rate (TBW ${formatCompact(weightKg)} kg)", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    Text("${mgH?.let { formatInfusionRate(it) } ?: "—"} mg/h", style = MonoNumberStyle.copy(fontSize = 18.sp), color = p.textPrimary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Pump (${conc.label})", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    Text("${mlH?.let { formatInfusionRate(it) } ?: "—"} mL/h", style = MonoNumberStyle.copy(fontSize = 22.sp), color = p.cyan)
                }
            }
        }

        reg.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
        reg.discrepancy?.let { WarningBanner(title = "Source discrepancy", text = it, tone = BannerTone.AMBER) }
        SourceBadgeRow(reg.sourceIds, vm.dataset)
    }
}
