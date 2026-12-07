package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.state.AppViewModel
import com.example.state.SessionState
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle

@Composable
fun AirwayScreen(vm: AppViewModel, session: SessionState) {
    val p = LocalClinicalPalette.current
    val aw = vm.dataset.airwayVent
    val autoPop = defaultPopulation(session.patient.ageYears)
    var popOverride by remember { mutableStateOf<String?>(null) }
    val pop = popOverride ?: autoPop

    val age = session.patient.ageYears
    val weight = session.patient.tbwKg
    val height = session.patient.heightCm
    val sex = session.patient.sex
    val adultAllowed = age != null && age >= 18.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedPillBar(
            options = listOf("adult" to "Adult Airway", "pediatric" to "Pediatric Airway"),
            selectedId = pop,
            onSelect = { popOverride = it },
        )

        if (pop == "adult") {
            ClinicalCard(borderColor = p.cyanBorder) {
                Text("Adult Endotracheal Tube & Blade", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                if (!adultAllowed) {
                    WarningBanner(
                        text = if (age == null) "Enter patient age in the header before adult airway sizing."
                        else "Adult airway sizing is withheld for patients under 18 years.",
                        tone = BannerTone.AMBER,
                    )
                } else if (sex == null) {
                    Text("Select biological sex (M / F) in the header.", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                } else {
                    val rule = aw.adultAirwayRules[sex.key]
                    if (rule != null) {
                        AirwayRow("ETT Internal Diameter", "${rule.idRangeMm} mm ID (${rule.frenchRange} Fr)")
                        AirwayRow("Oral Depth (to teeth)", "${rule.oralDepthRangeCm} cm")
                        AirwayRow("Direct Laryngoscope", rule.blade)
                        SourceBadgeRow(rule.sourceIds, vm.dataset)
                    }
                }
            }

            // Double-lumen tube sizing
            ClinicalCard {
                Text("Double-Lumen Tube (DLT)", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                when (val dlt = dltSizeForHeight(height, age, aw.dltBands)) {
                    is DltResult.Ok -> {
                        AirwayRow("Suggested Size", dlt.band.sizeFr)
                        Text(dlt.band.category, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                        SourceBadgeRow(dlt.band.sourceIds, vm.dataset)
                    }
                    is DltResult.Unavailable -> {
                        WarningBanner(text = dlt.reason, tone = BannerTone.AMBER)
                    }
                }
            }
        } else {
            // Pediatric ETT formulas (1-8 yr) + blade
            ClinicalCard(borderColor = p.cyanBorder) {
                Text("Pediatric ETT Sizing (Ages 1–8 yr)", style = MaterialTheme.typography.titleMedium, color = p.cyan)
                if (age == null) {
                    Text("Enter patient age (years) in the header.", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                } else if (age < 1.0 || age > 8.0) {
                    WarningBanner(
                        text = "Standard formulas cover ages 1 to 8 years. See the Polish 2025 pediatric tables below for neonates/infants and children >8 yr.",
                        tone = BannerTone.AMBER,
                    )
                } else {
                    aw.pedsEttFormulas.forEach { f ->
                        val res = pedsEtt(age, f)
                        if (res != null) {
                            AirwayRow(
                                f.label,
                                "${formatCompact(res.idRoundedMm)} mm ID · Depth ${formatCompact(res.depthCm)} cm",
                            )
                        }
                    }
                    SourceBadgeRow(aw.pedsEttFormulas.map { it.sourceId }.distinct(), vm.dataset)
                }
            }

            ClinicalCard {
                Text("Pediatric Laryngoscope Blade", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                val blade = pedsBladeForAge(age?.times(12.0), aw.pedsBlades)
                if (blade != null) {
                    AirwayRow(blade.label, blade.blade)
                } else {
                    NoSourceNotice("Pediatric blade band for entered age")
                }
                SourceBadgeRow(listOf("wikem-peds-airway"), vm.dataset)
            }
        }

        // LMA sizing (both populations)
        ClinicalCard {
            Text("Supraglottic Airway (LMA Classic)", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            val lma = lmaSizeForWeight(weight, aw.lmaBands)
            if (lma == null) {
                Text("Enter actual weight in header for LMA size.", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
            } else {
                AirwayRow("LMA Size", "Size ${lma.band.size}")
                AirwayRow("Max Cuff Volume (ceiling)", "${lma.band.maxCuffVolumeMl} mL (max 60 cmH2O)")
                lma.borderlineNext?.let { next ->
                    WarningBanner(
                        text = "Weight sits on band boundary: consider next size up (Size ${next.size}, max ${next.maxCuffVolumeMl} mL).",
                        tone = BannerTone.AMBER,
                    )
                }
            }
            SourceBadgeRow(listOf("teleflex-lma", "esafe-lma-cuff"), vm.dataset)
        }

        // ASA Difficult Airway Principles
        ClinicalCard {
            Text("ASA 2022 Difficult Airway Principles", style = MaterialTheme.typography.titleMedium, color = p.amber)
            aw.airwayPrinciples.forEach { pr ->
                Text("• ${pr.text}", style = MaterialTheme.typography.bodySmall, color = p.textPrimary)
            }
            SourceBadgeRow(listOf("asa-airway-2022"), vm.dataset)
        }

        // OPA / NPA & Adjunct Equipment Reference
        Text("Airway Equipment & Video Laryngoscope Reference", style = MaterialTheme.typography.titleMedium, color = p.cyan)
        aw.airwayEquipment.forEach { item ->
            ClinicalCard {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                item.points.forEach { pt ->
                    Text("• $pt", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                }
                SourceBadgeRow(item.sourceIds, vm.dataset)
            }
        }
    }
}

@Composable
private fun AirwayRow(label: String, value: String) {
    val p = LocalClinicalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = p.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MonoNumberStyle.copy(fontSize = 15.sp), color = p.cyan)
    }
}
