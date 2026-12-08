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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.data.*
import com.example.state.AppViewModel
import com.example.state.EmergencyKind
import com.example.state.SessionState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.Locale

@Composable
fun DosingScreen(
    vm: AppViewModel,
    session: SessionState,
    prefs: PersistedPrefs,
) {
    val p = LocalClinicalPalette.current
    val dataset = vm.dataset
    val autoPop = defaultPopulation(session.patient.ageYears)
    val displayedPop = session.dosingPopulationOverride ?: autoPop

    var searchQuery by remember { mutableStateOf("") }
    var activeSituationId by remember { mutableStateOf<String?>(null) }

    val bioResult = remember(session.patient) { computePatientBiometrics(session.patient) }
    val biometrics = (bioResult as? BiometricResult.Ok)?.value

    val categoryOrder = dataset.medications.categoryOrder
    val stepTitles = remember(categoryOrder) {
        categoryOrder.map { dataset.medications.categoryLabels[it] ?: it } + "Other references"
    }
    val stepIndex = session.dosingStepIndex.coerceIn(0, (stepTitles.size - 1).coerceAtLeast(0))

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Adult / Pediatric switch
        SegmentedPillBar(
            options = listOf("adult" to "Adult Dosing", "pediatric" to "Pediatric Dosing"),
            selectedId = displayedPop,
            onSelect = vm::setDosingPopulation,
        )

        if (displayedPop == "pediatric") {
            WarningBanner(
                text = "Pediatric mode locks all weight-based calculations to Actual Body Weight (TBW), enforces hard caps at adult single-dose ceilings, and selects safe pediatric dilutions.",
                tone = BannerTone.INFO,
            )
        }

        if (displayedPop == "adult" && autoPop == "pediatric") {
            WarningBanner(text = "The entered age is under 18, but ADULT doses are shown.", tone = BannerTone.RED)
        }

        // Search + Situations
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                if (it.isNotBlank()) activeSituationId = null
            },
            placeholder = { Text("Search drugs or classes (e.g. propofol, rocuronium)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear drug search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("dosing_search_input"),
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            dataset.medications.situations.forEach { sit ->
                FilterChip(
                    selected = activeSituationId == sit.id,
                    onClick = {
                        activeSituationId = if (activeSituationId == sit.id) null else sit.id
                        if (activeSituationId != null) searchQuery = ""
                    },
                    label = { Text(sit.label) },
                )
            }
        }

        val isFiltering = searchQuery.isNotBlank() || activeSituationId != null
        if (isFiltering) {
            if (activeSituationId != null) {
                OutlinedButton(
                    onClick = { activeSituationId = null },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                ) { Text("Back to all steps") }
            }
            val matchingMeds = remember(searchQuery, activeSituationId, dataset) {
                val sit = dataset.medications.situations.firstOrNull { it.id == activeSituationId }
                when {
                    sit != null -> dataset.medications.medications.filter { it.id in sit.drugIds }
                    else -> {
                        val q = normalizeSearch(searchQuery)
                        dataset.medications.medications.filter {
                            normalizeSearch(it.name).contains(q) || normalizeSearch(it.`class`).contains(q)
                        }
                    }
                }
            }
            if (matchingMeds.isEmpty()) {
                ClinicalCard { Text("No calculated drugs match \"$searchQuery\".", color = p.textMuted) }
            } else {
                matchingMeds.forEach { med ->
                    MedicationCard(med, displayedPop, biometrics, session, prefs, vm)
                }
            }
            if (searchQuery.isNotBlank()) {
                val q = normalizeSearch(searchQuery)
                val matchingRefs = dataset.referenceDrugs.referenceDrugs.filter {
                    normalizeSearch(it.name).contains(q) || normalizeSearch(it.group).contains(q)
                }
                if (matchingRefs.isNotEmpty()) {
                    Text("Reference Drugs (non-calculated)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                    matchingRefs.forEach { ReferenceDrugCard(it, dataset) }
                }
            }
        } else {
            StepFrameHeader(
                stepTitles = stepTitles,
                currentIndex = stepIndex,
                onSelectStep = vm::setDosingStep,
            )

            if (stepIndex < categoryOrder.size) {
                val cat = categoryOrder[stepIndex]
                // The step list shows only drugs with a dose for this population; search still explains a missing one.
                val meds = remember(cat, dataset, displayedPop) {
                    dataset.medications.medications.filter { it.category == cat && dosesForPopulation(it, displayedPop).isNotEmpty() }
                }
                val placeholders = remember(cat, dataset, displayedPop) {
                    dataset.medications.placeholders.filter { it.category == cat && (it.population == null || it.population == displayedPop) }
                }

                if (cat == "local") {
                    LocalAnestheticSection(vm, session, displayedPop)
                }

                meds.forEach { med ->
                    MedicationCard(med, displayedPop, biometrics, session, prefs, vm)
                }

                placeholders.forEach { ph ->
                    NoSourceNotice(ph.topic)
                }
            } else {
                // Final step: Other Reference Drugs
                Text("Secondary-Sourced Drug Reference", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                Text(
                    "Displayed as printed for clinician reference. Never auto-calculated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                )
                dataset.referenceDrugs.referenceDrugs.forEach { ref ->
                    ReferenceDrugCard(ref, dataset)
                }
            }

            StepFrameFooter(
                currentIndex = stepIndex,
                totalSteps = stepTitles.size,
                onBack = { vm.setDosingStep(stepIndex - 1) },
                onNext = { vm.setDosingStep(stepIndex + 1) },
            )
        }
    }
}

@Composable
private fun MedicationCard(
    med: Medication,
    displayedPop: String,
    biometrics: Biometrics?,
    session: SessionState,
    prefs: PersistedPrefs,
    vm: AppViewModel,
) {
    val p = LocalClinicalPalette.current
    if (med.doses.isEmpty()) return
    val relevantDoses = remember(med, displayedPop) { dosesForPopulation(med, displayedPop) }
    val dose = defaultDose(relevantDoses, session.selectedDose[med.id], session.patient.ageYears, session.patient.tbwKg)
    if (dose == null) {
        ClinicalCard {
            Text(med.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            NoSourceNotice("${displayedPop.replaceFirstChar { it.uppercase() }} dose for ${med.name}")
        }
        return
    }

    val minVal = dose.min ?: dose.default ?: 0.0
    val maxVal = dose.max ?: dose.default ?: minVal
    val defaultVal = dose.default ?: minVal
    val currentVal = session.doseValues[dose.id] ?: defaultVal
    val step = when {
        maxVal - minVal <= 0.1 -> 0.01
        maxVal - minVal <= 1.0 -> 0.05
        maxVal - minVal <= 5.0 -> 0.25
        maxVal - minVal <= 20.0 -> 0.5
        maxVal - minVal >= 500.0 -> 500.0 // gram-range doses (cefazolin): 1 mg steps are unusable
        else -> 1.0
    }

    val defaultConc = selectConcentration(med, dose, displayedPop, prefs.concentrationChoice[dose.id])

    val tbwOnly = session.patient.tbwKg
    val scalarOverride = session.scalarOverrides[dose.id]
        ?: if (prefs.preferredScalar != "auto" && dose.population != "pediatric") prefs.preferredScalar else null

    val comp = remember(dose, currentVal, defaultConc, biometrics, tbwOnly, scalarOverride, session.patient.ageYears) {
        computeMedicationDose(
            dose = dose,
            doseValue = currentVal,
            concentrationMgPerMl = defaultConc?.mgPerMl,
            biometrics = biometrics,
            tbwOnly = tbwOnly,
            scalarOverride = scalarOverride,
            patientAgeYears = session.patient.ageYears,
            companion = med.companion,
        )
    }

    val canCalculate = !isWeightBased(dose) || (comp.scalarKg ?: 0.0) > 0.0
    val weightBandFits = tbwOnly == null || doseAppliesToWeight(dose, tbwOnly)
    val overMax = comp.maxStatus == MaxDoseStatus.EXCEEDS && !comp.isCapped
    val loggedDoses = session.doseAdminLogs[med.id].orEmpty()
    val loggedTotalMg = loggedDoses.sum()
    val cumulativeMax = cumulativeMaxMg(med)

    ClinicalCard(
        borderColor = when {
            overMax -> p.redBorder
            comp.isCapped || comp.isFloorEnforced -> p.amberBorder
            else -> p.border
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(med.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Text(med.`class`, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
            }
            if (comp.scalar != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = p.cyanBg,
                    border = BorderStroke(1.dp, p.cyanBorder),
                ) {
                    Text(
                        "${comp.scalar}${comp.scalarKg?.takeIf { it > 0 }?.let { " ${formatCompact(it)}kg" } ?: ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.cyan,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }

        // Indication selector chips if multiple
        if (relevantDoses.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                relevantDoses.forEach { d ->
                    FilterChip(
                        selected = d.id == dose.id,
                        onClick = { vm.setSelectedDose(med.id, d.id) },
                        label = {
                            Text(
                                d.ageBracket?.label ?: d.indication.take(34) + if (d.indication.length > 34) "…" else "",
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        Text(dose.indication, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)

        if (!weightBandFits) {
            WarningBanner(text = "Patient actual weight is outside this dose's cited weight band.", tone = BannerTone.AMBER)
        }

        if (comp.ageBracketMatched == false) {
            WarningBanner(
                text = "Patient age is outside this dose's cited age range (${dose.ageBracket?.label}).",
                tone = BannerTone.RED,
            )
        }

        // Dose value stepper if range exists
        if (maxVal > minVal) {
            NumericStepper(
                label = "Selected dose (${formatCompact(minVal)}–${formatCompact(maxVal)} ${dose.unit})",
                value = currentVal,
                unit = dose.unit,
                min = minVal,
                max = maxVal,
                step = step,
                onChange = { vm.setDoseValue(dose.id, it) },
            )
        }

        // Scalar override chips (only for adult weight-based doses)
        if (isWeightBased(dose) && dose.population != "pediatric" && tbwOnly != null) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Scalar:", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                listOf("TBW", "IBW", "LBW", "ABW40").forEach { sc ->
                    FilterChip(
                        selected = comp.scalar == sc,
                        onClick = { vm.setScalarOverride(dose.id, sc) },
                        label = { Text(sc) },
                    )
                }
            }
        }

        // Concentration selector
        if (med.concentrations.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Conc:", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                med.concentrations.forEach { c ->
                    FilterChip(
                        selected = defaultConc?.mgPerMl == c.mgPerMl,
                        onClick = { vm.setConcentrationChoice(dose.id, c.mgPerMl) },
                        label = { Text(c.label) },
                    )
                }
            }
        }

        defaultConc?.pediatricInstructions?.let { instr ->
            WarningBanner(text = "Dilution prep: $instr", tone = BannerTone.INFO)
        }
        if (defaultConc?.requiresDilution == true) {
            WarningBanner(text = "Requires dilution before IV administration (${defaultConc.label}).", tone = BannerTone.AMBER)
        }

        // Calculated output readout
        if (!canCalculate) {
            val needed = if (tbwOnly == null || tbwOnly <= 0.0) "actual weight"
            else "height and biological sex (this dose uses ${comp.scalar})"
            Text("Enter $needed in header to calculate dose and volume.", style = MaterialTheme.typography.bodySmall, color = p.amber)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (overMax) p.redBg else p.cyanBg)
                    .border(
                        1.dp,
                        if (overMax) p.redBorder else p.cyanBorder,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (comp.isInfusion) {
                    Column {
                        Text("Infusion Rate", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        Text(
                            "${formatInfusionRate(comp.mcgPerMin)} mcg/min",
                            style = MonoNumberStyle.copy(fontSize = 20.sp),
                            color = p.textPrimary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pump (${defaultConc?.label ?: ""})", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        Text(
                            "${formatInfusionRate(comp.mlPerHr)} mL/h",
                            style = MonoNumberStyle.copy(fontSize = 22.sp),
                            color = p.cyan,
                        )
                    }
                } else {
                    Column {
                        Text("Calculated Dose", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        Text(
                            "${formatCompact(comp.mass)} ${comp.massUnit}",
                            style = MonoNumberStyle.copy(fontSize = 22.sp),
                            color = if (overMax) p.red else p.textPrimary,
                        )
                    }
                    if (comp.volumeMl != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Volume (${defaultConc?.label ?: ""})", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            Text(
                                "${formatCompact(comp.volumeMl)} mL",
                                style = MonoNumberStyle.copy(fontSize = 22.sp),
                                color = p.cyan,
                            )
                        }
                    }
                }
            }

            // Companion drug readout (e.g. Glycopyrrolate with Neostigmine)
            if (comp.companionName != null && comp.companionMassMg != null && comp.companionVolumeMl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.cardElevated)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Companion: ${comp.companionName}", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    Text(
                        "${formatCompact(comp.companionMassMg)} mg (${formatCompact(comp.companionVolumeMl)} mL)",
                        style = MonoNumberStyle.copy(fontSize = 14.sp),
                        color = p.emerald,
                    )
                }
            }

            comp.cappedMessage?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
            comp.floorMessage?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
            if (overMax && dose.absoluteMax != null) {
                WarningBanner(
                    text = "Exceeds cited maximum (${formatCompact(dose.absoluteMax.value)} ${dose.absoluteMax.unit}${dose.absoluteMax.scope?.let { " $it" } ?: ""}).",
                    tone = BannerTone.RED,
                )
            }

            if (cumulativeMax != null && !comp.isInfusion && loggedTotalMg + comp.massMg > cumulativeMax) {
                val reached = loggedTotalMg >= cumulativeMax
                WarningBanner(
                    text = if (reached) "Cumulative maximum ${formatCompact(cumulativeMax)} mg reached (logged ${formatCompact(loggedTotalMg)} mg)."
                    else "This dose would take the total past the cumulative maximum of ${formatCompact(cumulativeMax)} mg.",
                    tone = BannerTone.RED,
                )
            }

            // Quick Log Dose for cumulative tracking
            if (!comp.isInfusion && comp.massMg > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (loggedDoses.isEmpty()) "Cumulative logged: 0 mg"
                        else "Logged: ${formatCompact(loggedTotalMg)} mg (${loggedDoses.size}x)",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (loggedDoses.isNotEmpty()) {
                            TextButton(onClick = { vm.undoMedicationDose(med.id) }) { Text("Undo") }
                        }
                        FilledTonalButton(
                            onClick = { vm.logMedicationDose(med.id, comp.massMg) },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Log")
                        }
                    }
                }
            }
        }

        dose.notes.forEach { n -> Text("• $n", style = MaterialTheme.typography.bodySmall, color = p.textMuted) }
        med.cautions.forEach { c -> WarningBanner(text = c, tone = BannerTone.AMBER) }
        SourceBadgeRow((dose.sourceIds + med.sourceIds).distinct(), vm.dataset)
    }
}

@Composable
private fun LocalAnestheticSection(vm: AppViewModel, session: SessionState, displayedPop: String) {
    val p = LocalClinicalPalette.current
    val agents = vm.dataset.medications.localAnesthetics
    var selectedAgentId by remember { mutableStateOf(agents.firstOrNull()?.id ?: "bupivacaine") }
    val agent = agents.firstOrNull { it.id == selectedAgentId } ?: agents.first()
    var selectedConc by remember(agent.id) { mutableDoubleStateOf(agent.concentrationsPercent.firstOrNull() ?: 0.5) }
    var withEpi by remember { mutableStateOf(false) }
    var volumeText by remember { mutableStateOf("10") }

    LaCaseSummaryBanner(
        session = session,
        dataset = vm.dataset,
        displayedPopulation = displayedPop,
        onRemove = vm::removeLaAdmin,
        onClear = vm::clearLaAdmins,
        onOpenLastSos = { vm.openEmergency(EmergencyKind.LAST) },
    )

    ClinicalCard {
        Text("Local Anesthetic Calculator & Logger", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            agents.forEach { a ->
                FilterChip(
                    selected = a.id == agent.id,
                    onClick = { selectedAgentId = a.id },
                    label = { Text(a.name) },
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            agent.concentrationsPercent.forEach { conc ->
                FilterChip(
                    selected = selectedConc == conc,
                    onClick = { selectedConc = conc },
                    label = { Text("${formatCompact(conc)}%") },
                )
            }
            FilterChip(
                selected = withEpi,
                onClick = { withEpi = !withEpi },
                label = { Text("+ Epinephrine") },
            )
        }

        val safetyPop = defaultPopulation(session.patient.ageYears)
        val w = session.patient.tbwKg
        val maxMg = if (w != null && w > 0) laMaxMg(agent, withEpi, w, safetyPop, session.patient.ageYears) else null
        val roomMg = if (w != null && w > 0) laRoomMg(agent, withEpi, session.laAdmins, vm.dataset.localAnestheticById, w, safetyPop, session.patient.ageYears) else null
        val ceilingMl = laVolumeCeilingMl(roomMg, selectedConc)

        if (maxMg != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Max (${safetyPop}): ${formatCompact(maxMg)} mg", style = MaterialTheme.typography.labelMedium, color = p.cyan)
                ceilingMl?.let {
                    Text("Remaining room: ${formatCompact(it)} mL", style = MaterialTheme.typography.labelMedium, color = p.emerald)
                }
            }
        } else if (w != null && w > 0) {
            NoSourceNotice("${agent.name} (${if (withEpi) "with epi" else "plain"}) $safetyPop limit")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = volumeText,
                onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) volumeText = it },
                label = { Text("Volume (mL)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val v = volumeText.toDoubleOrNull()
                    if (v != null && v > 0) {
                        vm.addLaEntry(agent.id, selectedConc, v, withEpi, "Dosing")
                    }
                },
                enabled = (volumeText.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Log LA")
            }
        }

        agent.cautions.forEach { c -> WarningBanner(text = c, tone = BannerTone.AMBER) }
        SourceBadgeRow(agent.sourceIds, vm.dataset)
    }
}

@Composable
fun ReferenceDrugCard(ref: ReferenceDrug, dataset: ClinicalDataset) {
    val p = LocalClinicalPalette.current
    ClinicalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(ref.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(6.dp), color = p.cardElevated) {
                Text(
                    ref.group,
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        ref.doses.forEach { d ->
            val range = if (d.max != null && d.max != d.min) "${formatCompact(d.min)}–${formatCompact(d.max)}" else formatCompact(d.min)
            Text(
                "• ${d.population.replaceFirstChar { it.uppercase() }}${d.route?.let { " ($it)" } ?: ""}: $range ${d.unit}${d.scalar?.let { " [$it]" } ?: ""}${d.note?.let { " — $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = p.textPrimary,
            )
        }
        ref.infusions.forEach { inf ->
            val range = if (inf.rateMax != null && inf.rateMax != inf.rateMin) "${formatCompact(inf.rateMin)}–${formatCompact(inf.rateMax)}" else formatCompact(inf.rateMin)
            Text(
                "• Infusion (${inf.indication}): $range ${inf.unit}${inf.standardDilution?.let { " · $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = p.cyan,
            )
            inf.discrepancy?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
        }
        ref.discrepancy?.let { WarningBanner(text = it, tone = BannerTone.AMBER) }
        ref.cautions.forEach { c -> Text("Caution: $c", style = MaterialTheme.typography.bodySmall, color = p.amber) }
        SourceBadgeRow(ref.sourceIds, dataset)
    }
}
