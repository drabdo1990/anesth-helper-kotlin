package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.state.AppViewModel
import com.example.ui.components.*
import com.example.ui.theme.LocalClinicalPalette

@Composable
fun ReferencesSheet(
    vm: AppViewModel,
    onDismiss: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    val context = LocalContext.current
    var tab by remember { mutableStateOf("sources") }
    var search by remember { mutableStateOf("") }

    val filteredSources = remember(search, vm.dataset.sources.sources) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) vm.dataset.sources.sources
        else vm.dataset.sources.sources.filter { s ->
            s.name.lowercase().contains(q) ||
                s.tag.lowercase().contains(q) ||
                s.publisher.lowercase().contains(q) ||
                s.scope.any { it.lowercase().contains(q) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(modifier = Modifier.fillMaxSize(), color = p.bg) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.card)
                        .border(1.dp, p.border)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clinical References", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text(
                            "Data ${vm.dataset.sources.dataVersion} · ${vm.dataset.sources.sources.size} cited sources",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("refs_close_btn"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close references", tint = p.textPrimary)
                    }
                }

                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    SegmentedPillBar(
                        options = listOf(
                            "sources" to "Sources (${vm.dataset.sources.sources.size})",
                            "glp1" to "GLP-1 Protocols (${vm.dataset.assessments.glp1Protocols.size})",
                        ),
                        selectedId = tab,
                        onSelect = { tab = it },
                    )
                }

                if (tab == "glp1") {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WarningBanner(
                            title = "Divergent International Guidance",
                            text = "Major anaesthesia societies disagree on holding vs continuing GLP-1 receptor agonists. Compare protocols side-by-side and follow your institutional policy.",
                            tone = BannerTone.AMBER,
                        )
                        vm.dataset.assessments.glp1Protocols.forEach { proto ->
                            ClinicalCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(proto.label, style = MaterialTheme.typography.titleMedium, color = p.cyan, modifier = Modifier.weight(1f))
                                    Text(proto.year, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                                }
                                Text("Drug rule: ${proto.drugRule}", style = MaterialTheme.typography.bodySmall, color = p.textPrimary)
                                Text("Fasting / Gastric: ${proto.fastingRule}", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                                Text("Key distinction: ${proto.distinction}", style = MaterialTheme.typography.bodySmall, color = p.textMuted)
                                SourceBadgeRow(listOf(proto.sourceId), vm.dataset)
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (vm.dataset.sources.dataStatus.isNotBlank()) {
                            WarningBanner(
                                text = "Data status: ${vm.dataset.sources.dataStatus} (${vm.dataset.sources.dataVersion}). Verify drug doses, dilutions, and protocols against current institutional policy.",
                                tone = BannerTone.INFO,
                            )
                        }
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search sources, publishers, guidelines...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("refs_search_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            items(filteredSources, key = { it.id }) { src ->
                                ClinicalCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            src.tag,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = p.cyan,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (src.verification == "primary") p.emeraldBg else p.amberBg,
                                            border = BorderStroke(1.dp, if (src.verification == "primary") p.emeraldBorder else p.amberBorder),
                                        ) {
                                            Text(
                                                "Tier ${src.tier} · ${src.verification}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (src.verification == "primary") p.emerald else p.amber,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(src.name, style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                                    Text(
                                        "${src.publisher} (${src.year})${src.version?.let { " · $it" } ?: ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = p.textMuted,
                                    )
                                    src.accessNote?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                                    }
                                    src.url?.takeIf { it.startsWith("http") }?.let { url ->
                                        TextButton(
                                            onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open reference link")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSheet(
    vm: AppViewModel,
    prefs: PersistedPrefs,
    onDismiss: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    var mhDraft by remember { mutableStateOf(vm.session.value.mhContact) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showEraseConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BackHandler(onBack = onDismiss)
        Surface(modifier = Modifier.fillMaxSize(), color = p.bg) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.card)
                        .border(1.dp, p.border)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Settings & Compliance", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("settings_close_btn"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close settings", tint = p.textPrimary)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Appearance
                    ClinicalCard {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            "Emergency SOS mode always forces dark theme for OR readability.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted,
                        )
                        SegmentedPillBar(
                            options = ThemeMode.entries.map { it.key to it.label },
                            selectedId = prefs.themeMode.key,
                            onSelect = { k -> vm.updatePrefs { it.copy(themeMode = ThemeMode.fromKey(k)) } },
                        )
                    }

                    // Clinical Preferences
                    ClinicalCard {
                        Text("Dosing & Lab Preferences", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("Preferred Adult Weight Scalar", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("auto" to "Auto (Drug default)", "TBW" to "TBW", "IBW" to "IBW", "LBW" to "LBW", "ABW40" to "ABW40").forEach { (id, lbl) ->
                                FilterChip(
                                    selected = prefs.preferredScalar == id,
                                    onClick = { vm.updatePrefs { it.copy(preferredScalar = id) } },
                                    label = { Text(lbl) },
                                )
                            }
                        }

                        HorizontalDivider(color = p.border)
                        Text("Serum Creatinine Display Unit", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        SegmentedPillBar(
                            options = listOf("mgdl" to "mg/dL", "umol" to "µmol/L"),
                            selectedId = prefs.creatinineUnit,
                            onSelect = { u -> vm.updatePrefs { it.copy(creatinineUnit = u) } },
                        )

                        HorizontalDivider(color = p.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Timer Audio Chimes", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                                Text(
                                    "Play local alert tone on repeating SOS and technique timer intervals.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted,
                                )
                            }
                            Switch(
                                checked = prefs.audioEnabled,
                                onCheckedChange = { enabled -> vm.updatePrefs { it.copy(audioEnabled = enabled) } },
                                modifier = Modifier.testTag("settings_audio_switch"),
                            )
                        }
                    }

                    // MH Hotline
                    ClinicalCard {
                        Text("Local Malignant Hyperthermia Hotline", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            "For one-tap dialling inside SOS > MH (e.g. MHAUS 1-800-644-9737 or your hospital hotline). It is not saved: enter it again after the app is closed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted,
                        )
                        OutlinedTextField(
                            value = mhDraft,
                            onValueChange = {
                                mhDraft = it
                                vm.setMhContact(it.trim())
                            },
                            placeholder = { Text("Enter hospital / national MH number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_mh_input"),
                        )
                    }

                    // Privacy, Licensing & Clinical Status (Play Store compliance)
                    ClinicalCard {
                        Text("Privacy, Data Status & Licenses", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            "100% offline cognitive aid · Zero network permissions · Zero telemetry or ads · Clinical data ${vm.dataset.sources.dataVersion}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted,
                        )
                        OutlinedButton(
                            onClick = { showPrivacy = true },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_privacy_btn"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View Privacy Policy")
                        }
                        OutlinedButton(
                            onClick = { showLicenses = true },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_licenses_btn"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Licenses, Attributions & Disclaimer")
                        }
                    }

                    // Erase local data
                    ClinicalCard(borderColor = p.redBorder) {
                        Text("Reset Device Data", style = MaterialTheme.typography.titleMedium, color = p.red)
                        Text(
                            "Clears all saved app preferences, checklist ticks, the entered MH hotline, and any active 24-hour anesthesia record entries.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textMuted,
                        )
                        Button(
                            onClick = { showEraseConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = p.red),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_erase_btn"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Erase Saved Settings & Record")
                        }
                    }
                }
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("Privacy Policy — AnesthAssist") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "1. Zero Network Access & Zero Data Collection\nAnesthAssist operates 100% offline. The Android app declares zero internet, location, camera, microphone, or storage permissions. It never transmits data to any server, uses no analytics, and displays no advertisements.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "2. Ephemeral Patient Biometrics\nPatient weight, height, age, biological sex, creatinine, scores, and calculated drug doses stay strictly in volatile RAM and are wiped immediately when you tap New Case or close the app.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "3. Local 24-Hour Anesthesia Record\nIf you record timed case entries, they are saved only in private on-device app storage with Android cloud backup explicitly disabled (allowBackup=false), cleared by New Case, and automatically purged after 24 hours. Never enter patient names, dates of birth, or hospital record numbers.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "4. Non-Identifiable Settings\nTheme choice, preferred weight scalar, creatinine unit, audio toggle, and checklist ticks are stored only on your device and can be erased anytime in Settings. The optional local MH hotline number is never saved.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Close") } },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Licenses & Clinical Attribution") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Clinical Reference Disclaimer\nAnesthAssist is a cognitive aid and educational reference intended exclusively for qualified anaesthesia and perioperative clinicians. It is NOT a medical device, does not provide patient-specific clinical diagnoses, and does not replace independent clinical judgement or local hospital protocols. Always verify every dose, concentration, and protocol independently before administering any medication.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Association of Anaesthetists QRH Attribution\nCrisis checklists in this application incorporate adapted clinical checklists from the Association of Anaesthetists Quick Reference Handbook (QRH), licensed under Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0). This application is distributed free and non-commercially.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Open-Source License\nAnesthAssist application source code is licensed under the MIT License. Bundled clinical references cite ASA, ASRA, ESAIC, DAS, MHAUS, Stoelting's Anesthesia and Co-Existing Disease (8e), Miller's Anesthesia, and ASER guidelines.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("Close") } },
        )
    }

    if (showEraseConfirm) {
        AlertDialog(
            onDismissRequest = { showEraseConfirm = false },
            title = { Text("Erase all saved data?") },
            text = { Text("This will permanently clear all saved preferences, checklist states, MH hotline, and the local 24-hour anesthesia record.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.eraseAllSettings()
                        mhDraft = ""
                        showEraseConfirm = false
                    },
                ) { Text("Erase", color = p.red) }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun FirstLaunchDisclaimerDialog(
    onAccept: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = { Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = p.cyan, modifier = Modifier.size(32.dp)) },
        title = { Text("Clinical Cognitive Aid Notice") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "AnesthAssist is an offline perioperative cognitive aid and reference calculator for qualified clinicians.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "• Not a substitute for clinical judgement, institutional protocols, or official drug labelling.\n" +
                        "• Verify every calculated dose, dilution, local anaesthetic limit, and airway size independently before clinical use.\n" +
                        "• Do NOT enter patient names, hospital numbers, or dates of birth anywhere in this app.\n" +
                        "• Works 100% offline with zero data collection or telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("disclaimer_accept_btn"),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("I Understand — Continue")
            }
        },
    )
}
