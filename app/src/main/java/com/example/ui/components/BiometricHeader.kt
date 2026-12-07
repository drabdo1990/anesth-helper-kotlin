package com.example.ui.components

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
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calc.*
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.Locale

@Composable
fun BiometricHeader(
    patient: PatientInput,
    onUpdatePatient: ((PatientInput) -> PatientInput) -> Unit,
    onNewCase: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    var showNewCaseConfirm by remember { mutableStateOf(false) }

    var weightText by remember(patient.tbwKg) { mutableStateOf(patient.tbwKg?.let { formatCompact(it) } ?: "") }
    var heightText by remember(patient.heightCm) { mutableStateOf(patient.heightCm?.let { formatCompact(it) } ?: "") }
    var ageText by remember(patient.ageYears) { mutableStateOf(patient.ageYears?.let { formatCompact(it) } ?: "") }

    val bioResult = remember(patient) { computePatientBiometrics(patient) }

    Surface(
        color = p.card,
        border = BorderStroke(1.dp, p.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactBioField(
                    label = "Wt (kg)",
                    value = weightText,
                    onValueChange = { txt ->
                        weightText = txt
                        onUpdatePatient { it.copy(tbwKg = txt.trim().toDoubleOrNull()) }
                    },
                    modifier = Modifier.weight(1f).testTag("bio_weight_input"),
                )
                CompactBioField(
                    label = "Ht (cm)",
                    value = heightText,
                    onValueChange = { txt ->
                        heightText = txt
                        onUpdatePatient { it.copy(heightCm = txt.trim().toDoubleOrNull()) }
                    },
                    modifier = Modifier.weight(1f).testTag("bio_height_input"),
                )
                CompactBioField(
                    label = "Age (y)",
                    value = ageText,
                    onValueChange = { txt ->
                        ageText = txt
                        onUpdatePatient { it.copy(ageYears = txt.trim().toDoubleOrNull()) }
                    },
                    modifier = Modifier.weight(0.9f).testTag("bio_age_input"),
                )

                // Sex M / F toggle
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(p.cardElevated)
                        .border(1.dp, p.border, RoundedCornerShape(10.dp))
                        .padding(2.dp),
                ) {
                    listOf(Sex.MALE to "M", Sex.FEMALE to "F").forEach { (sex, lbl) ->
                        val active = patient.sex == sex
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) p.cyanBg else p.cardElevated)
                                .border(
                                    if (active) 1.dp else 0.dp,
                                    if (active) p.cyanBorder else p.cardElevated,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { onUpdatePatient { it.copy(sex = if (it.sex == sex) null else sex) } }
                                .testTag("bio_sex_${sex.key}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                lbl,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) p.cyan else p.textMuted,
                            )
                        }
                    }
                }

                // New case button
                FilledTonalIconButton(
                    onClick = { showNewCaseConfirm = true },
                    modifier = Modifier.size(48.dp).testTag("new_case_button"),
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = stringResource(R.string.cd_new_case),
                        tint = p.amber,
                    )
                }
            }

            // Derived biometric readout or validation error
            when (bioResult) {
                is BiometricResult.Ok -> {
                    val b = bioResult.value
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BioMetricChip("BMI", String.format(Locale.US, "%.1f", b.bmi))
                        BioMetricChip("PBW", "${String.format(Locale.US, "%.1f", b.pbw)} kg")
                        BioMetricChip("IBW", "${String.format(Locale.US, "%.1f", b.ibw)} kg")
                        BioMetricChip("LBW", "${String.format(Locale.US, "%.1f", b.lbw)} kg")
                        BioMetricChip("ABW40", "${String.format(Locale.US, "%.1f", b.abw40)} kg")
                        if (patient.ageYears != null && patient.ageYears < 18.0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = p.violetBg,
                                border = BorderStroke(1.dp, p.violet.copy(alpha = 0.5f)),
                            ) {
                                Text(
                                    "PEDIATRIC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.violet,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                is BiometricResult.Error -> {
                    val hasInvalidNumber = (patient.tbwKg != null && (patient.tbwKg <= 0 || patient.tbwKg > MAX_WEIGHT_KG)) ||
                        (patient.heightCm != null && (patient.heightCm < MIN_HEIGHT_CM || patient.heightCm > MAX_HEIGHT_CM))
                    Text(
                        bioResult.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasInvalidNumber) p.red else p.textMuted,
                    )
                }
            }
        }
    }

    if (showNewCaseConfirm) {
        AlertDialog(
            onDismissRequest = { showNewCaseConfirm = false },
            title = { Text("Start new case?") },
            text = {
                Text("Clears all patient biometrics, risk scores, local anesthetic logs, checklists, timers, and the local anesthesia record.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewCaseConfirm = false
                        onNewCase()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.red),
                ) { Text("Clear & Start New Case") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCaseConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CompactBioField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClinicalPalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
        OutlinedTextField(
            value = value,
            onValueChange = { s ->
                if (s.isEmpty() || s.matches(Regex("^\\d*\\.?\\d*$"))) onValueChange(s)
            },
            singleLine = true,
            textStyle = MonoNumberStyle.copy(fontSize = 14.sp, color = p.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = p.cardElevated,
                unfocusedContainerColor = p.cardElevated,
                focusedBorderColor = p.cyan,
                unfocusedBorderColor = p.border,
            ),
        )
    }
}

@Composable
private fun BioMetricChip(label: String, value: String) {
    val p = LocalClinicalPalette.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = p.cardElevated,
        border = BorderStroke(1.dp, p.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = p.cyan)
        }
    }
}
