package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calc.*
import com.example.data.*
import com.example.state.AppViewModel
import com.example.state.SessionState
import com.example.state.TimerState
import com.example.ui.theme.LocalClinicalPalette
import com.example.ui.theme.MonoNumberStyle
import java.util.Locale

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

@Composable
fun ClinicalCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalClinicalPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor ?: p.card,
        border = BorderStroke(1.dp, borderColor ?: p.border),
        tonalElevation = if (p.isDark) 0.dp else 1.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

enum class BannerTone { INFO, AMBER, RED, EMERALD }

@Composable
fun WarningBanner(
    text: String,
    tone: BannerTone = BannerTone.AMBER,
    title: String? = null,
    modifier: Modifier = Modifier,
) {
    val p = LocalClinicalPalette.current
    val (bg, border, fg, icon) = when (tone) {
        BannerTone.RED -> listOf(p.redBg, p.redBorder, p.red, Icons.Default.ErrorOutline)
        BannerTone.AMBER -> listOf(p.amberBg, p.amberBorder, p.amber, Icons.Default.WarningAmber)
        BannerTone.EMERALD -> listOf(p.emeraldBg, p.emeraldBorder, p.emerald, Icons.Default.CheckCircleOutline)
        BannerTone.INFO -> listOf(p.cyanBg, p.cyanBorder, p.cyan, Icons.Default.Info)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg as Color)
            .border(1.dp, border as Color, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
            contentDescription = null,
            tint = fg as Color,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = fg)
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = p.textPrimary)
        }
    }
}

@Composable
fun SourceBadgeRow(
    sourceIds: List<String>,
    dataset: ClinicalDataset,
    modifier: Modifier = Modifier,
) {
    if (sourceIds.isEmpty()) return
    val p = LocalClinicalPalette.current
    val tags = sourceIds.map { dataset.sourceById[it]?.tag ?: it }.distinct()
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = p.cardElevated,
                border = BorderStroke(1.dp, p.borderLight),
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
fun NoSourceNotice(topic: String) {
    val p = LocalClinicalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.cardElevated)
            .border(1.dp, p.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Info, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp))
        Column {
            Text(topic, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
            Text(
                "No high-quality source value specified.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted,
            )
        }
    }
}

@Composable
fun SegmentedPillBar(
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    val p = LocalClinicalPalette.current
    val rowMod = if (scrollable) {
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    } else {
        modifier.fillMaxWidth()
    }
    Row(
        modifier = rowMod
            .clip(RoundedCornerShape(12.dp))
            .background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (id, label) ->
            val selected = id == selectedId
            Box(
                modifier = (if (scrollable) Modifier else Modifier.weight(1f))
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) p.cyanBg else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) p.cyanBorder else Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                    )
                    .clickable { onSelect(id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("seg_$id"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) p.cyan else p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StepFrameHeader(
    stepTitles: List<String>,
    currentIndex: Int,
    onSelectStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClinicalPalette.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            stepTitles.forEachIndexed { idx, title ->
                val active = idx == currentIndex
                val done = idx < currentIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> p.cyan
                                done -> p.cyanBorder
                                else -> p.border
                            }
                        )
                        .clickable { onSelectStep(idx) }
                        .testTag("step_bar_$idx"),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            stepTitles.forEachIndexed { idx, title ->
                val active = idx == currentIndex
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) p.cyanBg else p.card,
                    border = BorderStroke(1.dp, if (active) p.cyanBorder else p.border),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onSelectStep(idx) }
                        .testTag("step_chip_$idx"),
                ) {
                    Text(
                        text = "${idx + 1}. $title",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) p.cyan else p.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun StepFrameFooter(
    currentIndex: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            enabled = currentIndex > 0,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("step_back_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Back")
        }
        Button(
            onClick = onNext,
            enabled = currentIndex < totalSteps - 1,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("step_next_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (currentIndex < totalSteps - 1) {
                Text("Next")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            } else {
                Text("Last step")
            }
        }
    }
}

@Composable
fun NumericStepper(
    label: String,
    value: Double,
    unit: String,
    min: Double,
    max: Double,
    step: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClinicalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.cardElevated)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            Text(
                "${formatCompact(value)} $unit",
                style = MonoNumberStyle.copy(fontSize = 18.sp),
                color = p.textPrimary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalIconButton(
                onClick = { onChange((value - step).coerceIn(min, max)) },
                enabled = value > min + 1e-9,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
            }
            FilledTonalIconButton(
                onClick = { onChange((value + step).coerceIn(min, max)) },
                enabled = value < max - 1e-9,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label")
            }
        }
    }
}

@Composable
fun ClinicalTimerCard(
    timerId: String,
    label: String,
    alertOptions: List<Int>,
    timerState: TimerState,
    nowMs: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSelectAlert: (Int) -> Unit,
) {
    val p = LocalClinicalPalette.current
    val elapsedSec = (timerState.elapsedMs(nowMs) / 1000L).toInt()
    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val timeStr = String.format(Locale.US, "%02d:%02d", mins, secs)

    ClinicalCard(
        borderColor = if (timerState.running) p.cyanBorder else p.border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = p.textSecondary)
                Text(
                    timeStr,
                    style = MonoNumberStyle.copy(fontSize = 28.sp),
                    color = if (timerState.running) p.cyan else p.textPrimary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = if (timerState.running) onPause else onStart,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("timer_toggle_$timerId"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        if (timerState.running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (timerState.running) "Pause" else "Start")
                }
                OutlinedIconButton(
                    onClick = onReset,
                    modifier = Modifier.size(48.dp).testTag("timer_reset_$timerId"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset $label")
                }
            }
        }
        if (alertOptions.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Chime:", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                val choices = listOf(0) + alertOptions
                choices.forEach { sec ->
                    val lbl = if (sec == 0) "Off" else if (sec % 60 == 0) "${sec / 60}m" else "${sec}s"
                    FilterChip(
                        selected = timerState.alertEverySeconds == sec,
                        onClick = { onSelectAlert(sec) },
                        label = { Text(lbl) },
                    )
                }
            }
        }
    }
}

@Composable
fun LaCaseSummaryBanner(
    session: SessionState,
    dataset: ClinicalDataset,
    displayedPopulation: String,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onOpenLastSos: () -> Unit,
) {
    val p = LocalClinicalPalette.current
    val safetyPop = defaultPopulation(session.patient.ageYears)
    val bannerMsg = limitPopulationBanner(displayedPopulation, session.patient.ageYears)
    val weightKg = session.patient.tbwKg

    ClinicalCard(
        borderColor = if (weightKg != null && weightKg > 0 && session.laAdmins.isNotEmpty()) {
            val st = laCaseStatus(session.laAdmins, dataset.localAnestheticById, weightKg, safetyPop, session.patient.ageYears)
            when (st.status) {
                ToxicityStatus.TOXIC -> p.redBorder
                ToxicityStatus.CAUTION -> p.amberBorder
                ToxicityStatus.SAFE -> p.emeraldBorder
                ToxicityStatus.INCOMPLETE -> p.amberBorder
            }
        } else p.border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Case-wide Local Anesthetic Total", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
                Text(
                    "Safety limits: ${safetyPop.replaceFirstChar { it.uppercase() }} (age-derived)",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                )
            }
            if (session.laAdmins.isNotEmpty()) {
                TextButton(onClick = onClear) { Text("Clear all") }
            }
        }

        if (bannerMsg != null) {
            WarningBanner(text = bannerMsg, tone = BannerTone.AMBER)
        }

        if (weightKg == null || weightKg <= 0.0) {
            Text(
                "Enter patient actual weight in the header to track combined LA toxicity fraction.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted,
            )
        } else {
            val st = laCaseStatus(session.laAdmins, dataset.localAnestheticById, weightKg, safetyPop, session.patient.ageYears)
            val pctText = formatCasePercent(st.total)
            val (color, label) = when (st.status) {
                ToxicityStatus.TOXIC -> p.red to "AT OR OVER 100% — TOXICITY RISK"
                ToxicityStatus.CAUTION -> p.amber to "Caution (>= 70%)"
                ToxicityStatus.SAFE -> p.emerald to "Below limit"
                ToxicityStatus.INCOMPLETE -> p.amber to "Incomplete total"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(pctText, style = MonoNumberStyle.copy(fontSize = 26.sp), color = color)
                Text(label, style = MaterialTheme.typography.labelMedium, color = color)
            }
            LinearProgressIndicator(
                progress = { st.total.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = color,
                trackColor = p.border,
            )
            if (st.excludedCount > 0) {
                val many = st.excludedCount != 1
                WarningBanner(
                    text = "Total is underestimated: ${st.excludedCount} ${if (many) "entries have" else "entry has"} no sourced maximum for this population and epinephrine option and ${if (many) "are" else "is"} NOT included.",
                    tone = BannerTone.RED,
                )
            }
            if (st.status == ToxicityStatus.TOXIC) {
                Button(
                    onClick = onOpenLastSos,
                    colors = ButtonDefaults.buttonColors(containerColor = p.red),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Default.Emergency, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open SOS > LAST Protocol")
                }
            }
        }

        if (session.laAdmins.isNotEmpty()) {
            HorizontalDivider(color = p.border)
            session.laAdmins.forEach { a ->
                val agentName = dataset.localAnestheticById[a.anestheticId]?.name ?: a.anestheticId
                val mg = localAnestheticDoseMg(a.volumeMl, a.percent)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${a.label ?: "Injection"} · $agentName ${formatCompact(a.percent)}%${if (a.withEpi) " + Epi" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary,
                        )
                        Text(
                            "${formatCompact(a.volumeMl)} mL = ${formatCompact(mg)} mg",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.textMuted,
                        )
                    }
                    IconButton(onClick = { onRemove(a.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove LA entry", tint = p.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun ChecklistCard(
    checklist: ChecklistRecord,
    checks: Map<String, Boolean>,
    dataset: ClinicalDataset,
    onToggle: (String) -> Unit,
    onReset: (List<String>) -> Unit,
    initiallyExpanded: Boolean = true,
) {
    val p = LocalClinicalPalette.current
    var expanded by remember(checklist.id, initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val doneCount = checklist.items.count { checks[it.id] == true }

    ClinicalCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(checklist.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Text(
                    "$doneCount / ${checklist.items.size} checked · ${checklist.group}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (doneCount == checklist.items.size && checklist.items.isNotEmpty()) p.emerald else p.textMuted,
                )
            }
            if (doneCount > 0) {
                TextButton(onClick = { onReset(checklist.items.map { it.id }) }) { Text("Reset") }
            }
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse checklist" else "Expand checklist",
                tint = p.textMuted,
            )
        }

        if (expanded) {
            checklist.note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = p.textMuted)
            }
            checklist.items.forEach { item ->
                val checked = checks[item.id] == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (checked) p.emeraldBg.copy(alpha = 0.45f) else p.cardElevated)
                        .border(1.dp, if (checked) p.emeraldBorder else p.border, RoundedCornerShape(10.dp))
                        .clickable { onToggle(item.id) }
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggle(item.id) },
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.text, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                        SourceBadgeRow(item.sourceIds, dataset)
                    }
                }
            }
        }
    }
}

@Composable
fun AnesthesiaRecordPanel(
    sections: List<String>,
    vm: AppViewModel,
    record: RecordSnapshot,
) {
    val p = LocalClinicalPalette.current
    val context = LocalContext.current
    var selectedSection by remember(sections) { mutableStateOf(sections.first()) }
    var draftText by remember { mutableStateOf("") }

    ClinicalCard(borderColor = p.cyanBorder.copy(alpha = 0.7f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Anesthesia Record (24h local)", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Text(
                    "Cleared by New Case or automatically after 24 hours. Never synced.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted,
                )
            }
        }

        WarningBanner(
            text = "Do NOT enter patient names, hospital numbers, or dates of birth. Free text is stored locally unencrypted until wiped.",
            tone = BannerTone.AMBER,
        )

        if (sections.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sections.forEach { secId ->
                    val title = RECORD_SECTIONS.firstOrNull { it.id == secId }?.title ?: secId.uppercase()
                    FilterChip(
                        selected = selectedSection == secId,
                        onClick = { selectedSection = secId },
                        label = { Text(title) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = { Text("Timed entry (e.g. Propofol 150 mg, Grade 1 view)") },
                modifier = Modifier.weight(1f).testTag("record_entry_input"),
                singleLine = false,
                maxLines = 3,
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        vm.addRecordEntry(selectedSection, draftText)
                        draftText = ""
                    }
                },
                enabled = draftText.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("record_add_btn"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Add")
            }
        }

        val visibleEntries = record.entries.filter { it.section in sections }.sortedBy { it.atMs }
        if (visibleEntries.isEmpty()) {
            Text(
                "No entries recorded in ${sections.joinToString(" / ")} yet.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted,
            )
        } else {
            visibleEntries.forEach { entry ->
                val secTitle = RECORD_SECTIONS.firstOrNull { it.id == entry.section }?.title ?: entry.section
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${formatHhMm(entry.atMs)} · $secTitle",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.cyan,
                        )
                        Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                    }
                    IconButton(onClick = { vm.deleteRecordEntry(entry.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete entry", tint = p.textMuted)
                    }
                }
            }
        }

        Button(
            onClick = { copyToClipboard(context, "Full Anesthesia Record", vm.buildFullRecordText()) },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("copy_full_record_btn"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy full anesthesia record")
        }
    }
}
