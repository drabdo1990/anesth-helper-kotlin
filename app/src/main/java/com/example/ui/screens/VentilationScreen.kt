package com.example.ui.screens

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.state.AppViewModel
import com.example.state.SessionState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VentilationScreen(vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val aw = vm.dataset.airwayVent
    val vent = session.vent
    val scenario = aw.ventScenarios.firstOrNull { it.id == vent.scenarioId } ?: aw.ventScenarios.first()

    val bio = (computePatientBiometrics(session.patient) as? BiometricResult.Ok)?.value
    val age = session.patient.ageYears
    val adultPbwValid = bio != null && age != null && age >= 18.0

    var rrText by remember(vent.respiratoryRate) { mutableStateOf(vent.respiratoryRate?.let { formatCompact(it) } ?: "") }
    var peepText by remember(vent.peepCmH2O) { mutableStateOf(vent.peepCmH2O?.let { formatCompact(it) } ?: "") }
    var pplatText by remember(vent.plateauCmH2O) { mutableStateOf(vent.plateauCmH2O?.let { formatCompact(it) } ?: "") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ventilation Scenario", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            aw.ventScenarios.forEach { sc ->
                FilterChip(
                    selected = sc.id == scenario.id,
                    onClick = {
                        val target = sc.tidalVolumeMlPerKgPbw?.target ?: vent.mlPerKgPbw
                        vm.setVent { it.copy(scenarioId = sc.id, mlPerKgPbw = target) }
                    },
                    label = { Text(sc.name) },
                )
            }
        }

        // Tidal Volume from PBW Card
        ClinicalCard(borderColor = p.cyanBorder) {
            Text("Tidal Volume (Predicted Body Weight ONLY)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
            if (scenario.id == "pediatric" || (age != null && age < 18.0)) {
                WarningBanner(
                    text = "The adult Devine PBW formula is not valid for children (<18 yr). Tidal volume calculation is withheld.",
                    tone = BannerTone.AMBER,
                )
            } else if (!adultPbwValid || bio == null) {
                WarningBanner(
                    text = "Enter adult age (>= 18 y), height, weight, and biological sex in the header to calculate PBW tidal volume.",
                    tone = BannerTone.INFO,
                )
            } else {
                val tvSpec = scenario.tidalVolumeMlPerKgPbw
                NumericStepper(
                    label = "Target mL/kg PBW${tvSpec?.let { " (cited ${formatCompact(it.min)}–${formatCompact(it.max)})" } ?: ""}",
                    value = vent.mlPerKgPbw,
                    unit = "mL/kg",
                    min = 3.0,
                    max = 10.0,
                    step = 0.5,
                    onChange = { vm.setVent { v -> v.copy(mlPerKgPbw = it) } },
                )

                val tvMl = calculateTidalVolumeMl(bio.pbw, vent.mlPerKgPbw)
                val tvSeverity = tvSpec?.let {
                    when {
                        vent.mlPerKgPbw < it.min || vent.mlPerKgPbw > it.max -> Severity.RED
                        vent.mlPerKgPbw == it.min || vent.mlPerKgPbw == it.max -> Severity.AMBER
                        else -> Severity.OK
                    }
                } ?: Severity.OK

                val tvColor = when (tvSeverity) {
                    Severity.RED -> p.red
                    Severity.AMBER -> p.amber
                    Severity.OK -> p.cyan
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.cardElevated)
                        .border(1.dp, tvColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("PBW: ${String.format(Locale.US, "%.1f", bio.pbw)} kg", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        Text("Never use actual weight", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                    }
                    Text(
                        "${tvMl.roundToInt()} mL",
                        style = MonoNumberStyle.copy(fontSize = 26.sp),
                        color = tvColor,
                    )
                }

                // Minute Ventilation, I:E, Driving Pressure
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rrText,
                        onValueChange = { s ->
                            if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) {
                                rrText = s
                                vm.setVent { it.copy(respiratoryRate = s.toDoubleOrNull()) }
                            }
                        },
                        label = { Text("RR (/min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = peepText,
                        onValueChange = { s ->
                            if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) {
                                peepText = s
                                vm.setVent { it.copy(peepCmH2O = s.toDoubleOrNull()) }
                            }
                        },
                        label = { Text("PEEP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = pplatText,
                        onValueChange = { s ->
                            if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) {
                                pplatText = s
                                vm.setVent { it.copy(plateauCmH2O = s.toDoubleOrNull()) }
                            }
                        },
                        label = { Text("Pplat") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }

                vent.respiratoryRate?.takeIf { it > 0 }?.let { rr ->
                    val mv = calculateMinuteVentilationLMin(tvMl, rr)
                    val ti = inspiratoryTimeSeconds(rr, 1.0, vent.ieRatioE)
                    val te = expiratoryTimeSeconds(rr, 1.0, vent.ieRatioE)
                    Text(
                        "Minute Vent: ${String.format(Locale.US, "%.2f", mv)} L/min  ·  I:E 1:${formatCompact(vent.ieRatioE)} (Ti ${String.format(Locale.US, "%.2f", ti)}s / Te ${String.format(Locale.US, "%.2f", te)}s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.emerald,
                    )
                }

                vent.plateauCmH2O?.let { pplat ->
                    val limit = scenario.plateauPressureLimit ?: 30.0
                    val sev = plateauSeverity(pplat, limit)
                    val dp = vent.peepCmH2O?.let { pplat - it }
                    val dpText = dp?.let { " · Driving pressure: ${formatCompact(it)} cmH2O" } ?: ""
                    if (sev == Severity.RED) {
                        WarningBanner(
                            text = "Plateau pressure ${formatCompact(pplat)} cmH2O exceeds ${formatCompact(limit)} cmH2O limit$dpText." +
                                if (vent.mlPerKgPbw <= 6.0 && vent.mlPerKgPbw > 4.0) " Consider reducing tidal volume toward 4 mL/kg PBW." else "",
                            tone = BannerTone.RED,
                        )
                    } else if (sev == Severity.AMBER || (dp != null && dp >= 15.0)) {
                        WarningBanner(
                            text = "Plateau ${formatCompact(pplat)} cmH2O$dpText — approaching lung-protective ceiling (target Pplat < ${formatCompact(limit)}, ΔP < 14–15 cmH2O).",
                            tone = BannerTone.AMBER,
                        )
                    } else if (dp != null) {
                        Text("Driving pressure (ΔP): ${formatCompact(dp)} cmH2O", style = MaterialTheme.typography.labelMedium, color = p.emerald)
                    }
                }
            }

            scenario.cautions.forEach { c -> WarningBanner(text = c, tone = BannerTone.INFO) }
            if (scenario.unsourced.isNotEmpty()) {
                NoSourceNotice("Unsourced defaults: ${scenario.unsourced.joinToString(", ")}")
            }
            SourceBadgeRow(scenario.sourceIds, vm.dataset)
        }

        // Modes, Alarms, Troubleshooting & Advanced Reference
        Text("Modes, Alarms & Troubleshooting", style = MaterialTheme.typography.titleMedium, color = p.cyan)
        (aw.ventModes + aw.ventAlarms + aw.ventTroubleshooting).forEach { item ->
            ClinicalCard {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                item.points.forEach { pt -> Text("• $pt", style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
                SourceBadgeRow(item.sourceIds, vm.dataset)
            }
        }

        Text("Guidelines & Protocol Reference", style = MaterialTheme.typography.titleMedium, color = p.cyan)
        aw.ventAdvanced.forEach { item ->
            ClinicalCard {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                item.points.forEach { pt -> Text("• $pt", style = MaterialTheme.typography.bodySmall, color = p.textSecondary) }
                SourceBadgeRow(item.sourceIds, vm.dataset)
            }
        }
    }
}
