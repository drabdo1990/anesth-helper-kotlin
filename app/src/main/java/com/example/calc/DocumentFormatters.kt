package com.example.calc

import com.example.data.ClinicalDataset
import com.example.data.RecordEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

val ASA_CLASSES = listOf("I", "II", "III", "IV", "V", "VI")
val FASTING_STATUSES = listOf(
    "Meets local fasting protocol",
    "Does not meet local fasting protocol",
)

data class RecordSectionDef(val id: String, val title: String)

val RECORD_SECTIONS = listOf(
    RecordSectionDef("preop", "PRE-OP"),
    RecordSectionDef("induction", "INDUCTION / AIRWAY"),
    RecordSectionDef("maintenance", "MAINTENANCE"),
    RecordSectionDef("events", "EVENTS"),
    RecordSectionDef("emergence", "EMERGENCE"),
    RecordSectionDef("postop", "POST-OP"),
)

private val ACTION_LABELS = mapOf(
    "continue" to "Continue",
    "hold" to "Hold",
    "modify" to "Modify",
    "individualise" to "Individualise",
)

private val TYPE_LABELS = mapOf(
    "ga" to "GA",
    "neuraxial" to "Neuraxial",
    "block" to "Nerve block",
    "sedation" to "Sedation/MAC",
    "tiva" to "TIVA",
)

fun formatHhMm(ms: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.US)
    return sdf.format(Date(ms))
}

fun buildPreopNote(
    dataset: ClinicalDataset,
    patient: PatientInput,
    asaClass: String?,
    asaEmergency: Boolean,
    fastingStatus: String?,
    scoreAnswers: Map<String, Boolean>,
    medsTaken: Map<String, Boolean>,
    selectedPeriopDrugs: Map<String, Set<String>> = emptyMap(),
): String {
    val age = patient.ageYears?.takeIf { it.isFinite() }
    val weight = patient.tbwKg?.takeIf { it.isFinite() && it > 0 }
    val height = patient.heightCm?.takeIf { it.isFinite() && it > 0 }
    val creatinine = patient.creatinineUmolL?.takeIf { it.isFinite() && it > 0 }
    val bmi = if (weight != null && height != null) calculateBmi(weight, height) else null

    val crcl = calculateCrCl(patient)
    val crclMl = (crcl as? CrclResult.Ok)?.mlPerMin
    val ctx = ScoreContext(age, patient.sex, bmi, creatinine)

    val lines = mutableListOf("--- PRE-OP ASSESSMENT NOTE (anonymous) ---")
    lines += listOf(
        "Age: ${age?.let { "${formatCompact(it)} y" } ?: "not entered"}",
        "Sex: ${patient.sex?.key ?: "not entered"}",
        "Weight: ${weight?.let { String.format(Locale.US, "%.1f kg", it) } ?: "not entered"}",
        "Height: ${height?.let { "${it.roundToInt()} cm" } ?: "not entered"}",
        "BMI: ${bmi?.let { String.format(Locale.US, "%.1f kg/m²", it) } ?: "not entered"}",
    ).joinToString("; ")

    lines += if (creatinine == null) {
        "Creatinine: not entered"
    } else {
        "Creatinine: ${String.format(Locale.US, "%.1f", creatinineFromUmol(creatinine, "mgdl"))} mg/dL (${creatinine.roundToInt()} µmol/L)"
    }

    lines += when (crcl) {
        is CrclResult.Ok -> "Creatinine clearance: ${formatCrcl(crcl.mlPerMin)} mL/min (Cockcroft-Gault, actual body weight) [${dataset.sourceTags(listOf("cockcroft-gault-1976", "app-generic"))}]"
        is CrclResult.Incomplete -> "Creatinine clearance: incomplete (needs ${crcl.missing.joinToString(", ")})"
    }

    lines += if (asaClass == null) "ASA: not recorded" else "ASA: $asaClass${if (asaEmergency) "-E" else ""}"
    lines += "Fasting: ${fastingStatus ?: "not recorded"}"

    for (score in dataset.assessments.riskScores) {
        when (val r = evaluateRiskScore(score, scoreAnswers, ctx)) {
            is ScoreResult.Ok -> lines += "${score.name}: ${r.points} / ${r.max} (${r.band.label}) [${dataset.sourceTags(score.sourceIds)}]"
            is ScoreResult.Incomplete -> lines += "${score.name}: incomplete (needs ${r.missing.joinToString(", ")})"
            is ScoreResult.NotApplicable -> lines += "${score.name}: not applicable"
        }
    }

    val taken = dataset.assessments.periopRules.filter { medsTaken[it.id] == true }
    if (taken.isEmpty()) {
        lines += "Medications ticked in the app: none (this is not a medication history; the app covers only the classes in its Medications section)"
    } else {
        lines += "Medications ticked in the app:"
        for (rule in taken) {
            val chosenIds = selectedPeriopDrugs[rule.id]
            val drugsToShow = if (!chosenIds.isNullOrEmpty()) {
                rule.drugs.filter { it.id in chosenIds }
            } else {
                rule.drugs
            }
            val selectedNames = if (!chosenIds.isNullOrEmpty() && drugsToShow.isNotEmpty()) {
                " (${drugsToShow.joinToString(", ") { it.name }})"
            } else ""
            lines += "- ${rule.drugClass}$selectedNames: ${ACTION_LABELS[rule.action] ?: rule.action}. ${rule.summary} [${dataset.sourceTags(rule.sourceIds)}]"
            rule.cautions.forEach { c -> lines += "  Caution: $c" }
            for (d in drugsToShow) {
                val timingText = matchPeriopTimings(d, crclMl)
                    .filter { it.match != TimingMatch.NO }
                    .joinToString(" ") { m ->
                        val note = when {
                            m.match == TimingMatch.UNKNOWN -> " (CrCl not available)"
                            m.match == TimingMatch.YES && crclMl != null -> " (this patient: CrCl ${formatCrcl(crclMl)} mL/min)"
                            else -> ""
                        }
                        val cond = m.timing.conditionLabel?.let { "$it: " } ?: ""
                        "$cond${m.timing.text}$note"
                    }
                val restart = d.restart?.let { " Restart: $it" } ?: ""
                lines += "  ${d.name}: $timingText$restart [${dataset.sourceTags(listOf(d.sourceId))}]"
                d.catheter.forEach { c -> lines += "    Catheter / post-block: $c" }
            }
        }
    }

    lines += "App data version: ${dataset.sources.dataVersion}"
    lines += "No patient identifiers included."
    return lines.joinToString("\n")
}

fun buildRecordText(
    dataset: ClinicalDataset,
    entries: List<RecordEntry>,
    patient: PatientInput,
    asaClass: String?,
    asaEmergency: Boolean,
    fastingStatus: String?,
    scoreAnswers: Map<String, Boolean>,
    medsTaken: Map<String, Boolean>,
    anesthesiaTypes: List<String>,
    laAdmins: List<LaAdmin>,
    blockReadings: List<BlockReading>,
    selectedPeriopDrugs: Map<String, Set<String>> = emptyMap(),
): String {
    val rawPreop = buildPreopNote(dataset, patient, asaClass, asaEmergency, fastingStatus, scoreAnswers, medsTaken, selectedPeriopDrugs)
    val noIdSuffix = "\nNo patient identifiers included."
    val preopNote = if (rawPreop.endsWith(noIdSuffix)) rawPreop.removeSuffix(noIdSuffix) else rawPreop

    val laLines = laAdmins.map { a ->
        val agentName = dataset.localAnestheticById[a.anestheticId]?.name ?: a.anestheticId
        val mg = localAnestheticDoseMg(a.volumeMl, a.percent)
        "${a.label ?: "Injection"}: $agentName ${formatCompact(a.percent)}% ${formatCompact(a.volumeMl)} mL = ${formatCompact(mg)} mg${if (a.withEpi) " with epinephrine" else ""}"
    }

    val w = patient.tbwKg
    val laCaseLine = if (laAdmins.isNotEmpty() && w != null && w > 0.0) {
        val st = laCaseStatus(laAdmins, dataset.localAnestheticById, w, defaultPopulation(patient.ageYears), patient.ageYears)
        val statusWord = when (st.status) {
            ToxicityStatus.SAFE -> "Below limit"
            ToxicityStatus.INCOMPLETE -> "Incomplete total"
            ToxicityStatus.CAUTION -> "Caution"
            ToxicityStatus.TOXIC -> "At or over 1.0"
        }
        val base = "Case local anesthetic: ${formatCasePercent(st.total)} of combined maximum ($statusWord)"
        if (st.excludedCount > 0) {
            "$base; ${st.excludedCount} ${if (st.excludedCount == 1) "entry" else "entries"} without a sourced maximum not counted"
        } else base
    } else null

    val out = mutableListOf("--- ANESTHESIA RECORD (identifiers must not be entered) ---")
    for (sec in RECORD_SECTIONS) {
        out += "[${sec.title}]"
        val mine = entries.filter { it.section == sec.id }
            .sortedBy { it.atMs }
            .map { "${formatHhMm(it.atMs)}  ${it.text.replace("\n", "\n       ")}" }
        if (sec.id == "preop") {
            if (preopNote.isNotEmpty()) out += preopNote
            out += mine
            out += "[INTRA-OP SUMMARY]"
            val typeLabels = anesthesiaTypes.map { TYPE_LABELS[it] ?: it }
            out += "Anesthesia types: ${if (typeLabels.isNotEmpty()) typeLabels.joinToString(", ") else "—"}"
            out += laLines
            if (laCaseLine != null) out += laCaseLine
            out += blockReadings.map { "Block height ${formatHhMm(it.atMs)}: ${it.level}" }
        } else {
            out += if (mine.isNotEmpty()) mine else listOf("—")
        }
    }
    out += "No patient identifiers should be included. Clinical data ${dataset.sources.dataVersion}."
    return out.joinToString("\n")
}

data class HandoffInput(
    val procedureCategory: String = "",
    val asaStatus: String = "",
    val airway: String = "",
    val maintenance: String = "",
    val fluidsMl: String = "",
    val bloodLossMl: String = "",
    val ventMode: String = "",
    val ventTidalVolumeMl: String = "",
    val ventRespiratoryRate: String = "",
    val ventPeepCmH2O: String = "",
    val ventFio2Percent: String = "",
)

fun buildHandoffSummary(input: HandoffInput): String {
    fun num(label: String, v: String, unit: String): String? {
        val d = v.trim().toDoubleOrNull() ?: return null
        return "$label: ${formatCompact(d)} $unit"
    }

    val vent = listOfNotNull(
        input.ventMode.trim().takeIf { it.isNotEmpty() },
        num("VT", input.ventTidalVolumeMl, "mL"),
        num("RR", input.ventRespiratoryRate, "breaths/min"),
        num("PEEP", input.ventPeepCmH2O, "cmH2O"),
        num("FiO2", input.ventFio2Percent, "%"),
    ).joinToString("; ")

    return listOfNotNull(
        "--- ANESTHESIA HANDOFF (anonymous) ---",
        input.procedureCategory.trim().takeIf { it.isNotEmpty() }?.let { "Procedure: $it" },
        input.asaStatus.trim().takeIf { it.isNotEmpty() }?.let { "ASA status: $it" },
        input.airway.trim().takeIf { it.isNotEmpty() }?.let { "Airway: $it" },
        input.maintenance.trim().takeIf { it.isNotEmpty() }?.let { "Maintenance: $it" },
        num("Fluids", input.fluidsMl, "mL"),
        num("Blood loss", input.bloodLossMl, "mL"),
        vent.takeIf { it.isNotEmpty() }?.let { "Ventilation: $it" },
        "No patient identifiers included.",
    ).joinToString("\n")
}
