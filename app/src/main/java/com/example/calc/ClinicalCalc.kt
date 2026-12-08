package com.example.calc

import com.example.data.*
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class MaxDoseStatus { OK, AT_LIMIT, EXCEEDS }
/** INCOMPLETE: below the limit only because some entries have no sourced maximum. */
enum class ToxicityStatus { SAFE, INCOMPLETE, CAUTION, TOXIC }

const val LIMIT_EPSILON = 1e-9

fun compareToLimit(actual: Double, limit: Double): MaxDoseStatus = when {
    actual > limit + LIMIT_EPSILON -> MaxDoseStatus.EXCEEDS
    actual >= limit - LIMIT_EPSILON -> MaxDoseStatus.AT_LIMIT
    else -> MaxDoseStatus.OK
}

private fun capMessage(dose: MedicationDose, cap: AbsoluteMax): String {
    val who = when {
        dose.cappedAtAdultMax == true -> "adult "
        dose.population == "pediatric" -> "pediatric "
        dose.population == "both" -> ""
        else -> "adult "
    }
    return "Capped at ${who}max (${formatCompact(cap.value)} ${cap.unit}${cap.scope?.let { ", $it" } ?: ""})"
}
enum class Severity { OK, AMBER, RED }
enum class TimingMatch { YES, NO, UNKNOWN, ALWAYS }

data class DoseComputation(
    val isInfusion: Boolean,
    val doseValue: Double,
    val unit: String,
    val scalar: String?,
    val scalarKg: Double?,
    val mass: Double = 0.0,
    val massUnit: String = "mg",
    val massMg: Double = 0.0,
    val volumeMl: Double? = null,
    val mcgPerMin: Double = 0.0,
    val mlPerHr: Double = 0.0,
    val maxStatus: MaxDoseStatus = MaxDoseStatus.OK,
    val percentOfMax: Double? = null,
    val isCapped: Boolean = false,
    val cappedMessage: String? = null,
    val isFloorEnforced: Boolean = false,
    val floorMessage: String? = null,
    val ageBracketMatched: Boolean? = null,
    val companionName: String? = null,
    val companionMassMg: Double? = null,
    val companionVolumeMl: Double? = null,
)

private val PER_KG_UNITS = setOf("mg/kg", "mcg/kg", "mcg/kg/min")

fun isWeightBased(dose: MedicationDose): Boolean = dose.unit in PER_KG_UNITS

fun scalarWeightKg(b: Biometrics, scalar: String): Double = when (scalar) {
    "IBW" -> b.ibw
    "LBW" -> b.lbw
    "ABW40" -> b.abw40
    else -> b.tbw
}

fun doseAppliesToWeight(dose: MedicationDose, tbwKg: Double): Boolean {
    val band = dose.weightBandKg ?: return true
    if (band.min != null && tbwKg < band.min) return false
    if (band.max != null && tbwKg > band.max) return false
    if (band.maxExclusive != null && tbwKg >= band.maxExclusive) return false
    return true
}

fun computeMedicationDose(
    dose: MedicationDose,
    doseValue: Double,
    concentrationMgPerMl: Double?,
    biometrics: Biometrics?,
    tbwOnly: Double?,
    scalarOverride: String?,
    patientAgeYears: Double?,
    companion: CompanionDrug?,
): DoseComputation {
    val isPed = dose.population == "pediatric"
    val weightBased = isWeightBased(dose)
    val scalar = when {
        !weightBased -> null
        isPed -> "TBW"
        else -> scalarOverride ?: dose.scalar ?: "TBW"
    }
    val weightKg = when {
        isPed -> tbwOnly ?: biometrics?.tbw ?: 0.0
        biometrics != null && scalar != null -> scalarWeightKg(biometrics, scalar)
        // IBW / LBW / ABW40 are unknown without height and sex: 0 withholds the result.
        scalar == null || scalar == "TBW" -> tbwOnly ?: 0.0
        else -> 0.0
    }
    val conc = concentrationMgPerMl ?: 1.0

    val ageMatched = if (patientAgeYears != null && dose.ageBracket != null) {
        val minOk = dose.ageBracket.minYears == null || patientAgeYears >= dose.ageBracket.minYears
        val maxOk = dose.ageBracket.maxYears == null || patientAgeYears < dose.ageBracket.maxYears
        minOk && maxOk
    } else null

    if (dose.unit == "mcg/kg/min" || dose.unit == "mcg/min") {
        val rawRate = if (dose.unit == "mcg/kg/min") doseValue * weightKg else doseValue
        val rateMax = dose.absoluteMax?.takeIf { it.unit == "mcg/min" }
        val capped = rateMax != null && rawRate > rateMax.value + LIMIT_EPSILON
        val mcgPerMin = if (capped) rateMax!!.value else rawRate
        val mgPerHr = (mcgPerMin * 60.0) / 1000.0
        val mlPerHr = if (conc > 0.0) mgPerHr / conc else 0.0
        return DoseComputation(
            isInfusion = true,
            doseValue = doseValue,
            unit = dose.unit,
            scalar = scalar,
            scalarKg = if (weightBased) weightKg else null,
            mcgPerMin = mcgPerMin,
            mlPerHr = mlPerHr,
            maxStatus = rateMax?.let { compareToLimit(rawRate, it.value) } ?: MaxDoseStatus.OK,
            percentOfMax = rateMax?.takeIf { it.value > 0 }?.let { (rawRate / it.value) * 100.0 },
            isCapped = capped,
            cappedMessage = if (capped) capMessage(dose, rateMax!!) else null,
            ageBracketMatched = ageMatched,
        )
    }

    val isMcg = dose.unit == "mcg/kg" || dose.unit == "mcg"
    val rawMass = if (weightBased) doseValue * weightKg else doseValue
    var finalMass = rawMass
    var isCapped = false
    var cappedMsg: String? = null
    var maxStatus = MaxDoseStatus.OK
    var percentOfMax: Double? = null

    val absMax = dose.absoluteMax
    if (absMax != null && absMax.unit != "mcg/min") {
        val rawMassMg = if (isMcg) rawMass / 1000.0 else rawMass
        val rawVol = if (conc > 0) rawMassMg / conc else 0.0
        val actual = when (absMax.unit) {
            "mL" -> rawVol
            "mcg" -> rawMassMg * 1000.0
            else -> rawMassMg
        }
        maxStatus = compareToLimit(actual, absMax.value)
        if (absMax.value > 0) percentOfMax = (actual / absMax.value) * 100.0

        val capMg = when (absMax.unit) {
            "mL" -> absMax.value * conc
            "mcg" -> absMax.value / 1000.0
            else -> absMax.value
        }
        val capInDoseUnit = if (isMcg) capMg * 1000.0 else capMg
        if (rawMass > capInDoseUnit + LIMIT_EPSILON) {
            finalMass = capInDoseUnit
            isCapped = true
            cappedMsg = capMessage(dose, absMax)
        }
    }

    var isFloor = false
    var floorMsg: String? = null
    val floor = dose.minimumFloor
    if (floor != null) {
        val floorInDoseUnit = when {
            floor.unit == "mg" && isMcg -> floor.value * 1000.0
            floor.unit == "mcg" && !isMcg -> floor.value / 1000.0
            else -> floor.value
        }
        if (finalMass < floorInDoseUnit - LIMIT_EPSILON) {
            finalMass = floorInDoseUnit
            isFloor = true
            floorMsg = "Minimum floor applied (${formatCompact(floor.value)} ${floor.unit})"
        }
    }

    val massMg = if (isMcg) finalMass / 1000.0 else finalMass
    val volMl = if (concentrationMgPerMl != null && concentrationMgPerMl > 0.0) massMg / concentrationMgPerMl else null
    val compMass = companion?.let { massMg * it.ratioMgPerMg }
    val compVol = if (companion != null && compMass != null && companion.concentrationMgPerMl > 0) {
        compMass / companion.concentrationMgPerMl
    } else null

    return DoseComputation(
        isInfusion = false,
        doseValue = doseValue,
        unit = dose.unit,
        scalar = scalar,
        scalarKg = if (weightBased) weightKg else null,
        mass = finalMass,
        massUnit = if (isMcg) "mcg" else "mg",
        massMg = massMg,
        volumeMl = volMl,
        maxStatus = maxStatus,
        percentOfMax = percentOfMax,
        isCapped = isCapped,
        cappedMessage = cappedMsg,
        isFloorEnforced = isFloor,
        floorMessage = floorMsg,
        ageBracketMatched = ageMatched,
        companionName = companion?.name,
        companionMassMg = compMass,
        companionVolumeMl = compVol,
    )
}

// ---- Which dose, concentration and ceiling a medication card shows ----

fun dosesForPopulation(med: Medication, population: String): List<MedicationDose> =
    med.doses.filter { (it.population ?: "adult").let { p -> p == population || p == "both" } }

fun defaultDose(doses: List<MedicationDose>, selectedId: String?, ageYears: Double?, tbwKg: Double?): MedicationDose? =
    doses.firstOrNull { it.id == selectedId }
        ?: doses.firstOrNull { d ->
            ageYears != null && d.ageBracket != null &&
                (d.ageBracket.minYears == null || ageYears >= d.ageBracket.minYears) &&
                (d.ageBracket.maxYears == null || ageYears < d.ageBracket.maxYears)
        }
        ?: doses.firstOrNull { it.weightBandKg != null && tbwKg != null && doseAppliesToWeight(it, tbwKg) }
        ?: doses.firstOrNull()

fun selectConcentration(
    med: Medication,
    dose: MedicationDose,
    population: String,
    savedMgPerMl: Double?,
): MedicationConcentration? =
    med.concentrations.firstOrNull { it.mgPerMl == savedMgPerMl }
        // A dose's own concentration (e.g. IM) outranks the drug-wide pediatric dilution.
        ?: dose.preferredConcentrationMgPerMl?.let { pref -> med.concentrations.firstOrNull { it.mgPerMl == pref } }
        ?: (if (population == "pediatric") med.concentrations.firstOrNull { it.isPediatricDefault == true } else null)
        ?: med.concentrations.firstOrNull()

fun cumulativeMaxMg(med: Medication): Double? =
    med.doses.firstNotNullOfOrNull { d -> d.absoluteMax?.takeIf { it.scope == "cumulative" } }
        ?.let { if (it.unit == "mcg") it.value / 1000.0 else it.value }

// ---- Local Anesthetic Case-Wide Toxicity ----

/** Child ceilings start at 6 months; younger infants get the halved figures (clinician decision 2026-12-08). */
private const val INFANT_MAX_AGE_YEARS = 0.5
const val LA_CAUTION_FRACTION = 0.7

data class LaAdmin(
    val id: String,
    val anestheticId: String,
    val percent: Double,
    val volumeMl: Double,
    val withEpi: Boolean,
    val label: String? = null,
)

data class LaCaseStatus(
    val total: Double,
    val status: ToxicityStatus,
    val excludedCount: Int,
)

fun localAnestheticDoseMg(volumeMl: Double, percent: Double): Double = volumeMl * percent * 10.0

fun pedsPerKgLimit(agent: LocalAnesthetic, withEpi: Boolean, ageYears: Double?): Double? {
    val child = (if (withEpi) agent.pedsEpiMaxMgPerKg else agent.pedsPlainMaxMgPerKg) ?: return null
    val infant = if (withEpi) agent.infantEpiMaxMgPerKg else agent.infantPlainMaxMgPerKg
    return if (ageYears != null && ageYears < INFANT_MAX_AGE_YEARS && infant != null) infant else child
}

fun laMaxMg(
    agent: LocalAnesthetic?,
    withEpi: Boolean,
    weightKg: Double,
    population: String,
    ageYears: Double?,
): Double? {
    if (agent == null || weightKg <= 0.0) return null
    if (population == "pediatric") {
        val perKg = pedsPerKgLimit(agent, withEpi, ageYears) ?: return null
        val candidates = listOfNotNull(perKg * weightKg, agent.pedsAbsoluteMaxMg ?: agent.plain?.absoluteMaxMg)
        return candidates.minOrNull()
    }
    val rec = (if (withEpi) agent.withEpinephrine else agent.plain) ?: return null
    val candidates = listOfNotNull(rec.mgPerKg?.let { it * weightKg }, rec.absoluteMaxMg)
    return candidates.minOrNull()
}

fun laCaseStatus(
    admins: List<LaAdmin>,
    agentsById: Map<String, LocalAnesthetic>,
    weightKg: Double,
    population: String,
    ageYears: Double?,
): LaCaseStatus {
    var total = 0.0
    var excluded = 0
    for (a in admins) {
        val doseMg = localAnestheticDoseMg(a.volumeMl, a.percent)
        if (doseMg <= 0.0) continue
        val maxMg = laMaxMg(agentsById[a.anestheticId], a.withEpi, weightKg, population, ageYears)
        if (maxMg == null || maxMg <= 0.0) {
            excluded++
        } else {
            total += doseMg / maxMg
        }
    }
    val status = when {
        total >= 1.0 -> ToxicityStatus.TOXIC
        total >= LA_CAUTION_FRACTION -> ToxicityStatus.CAUTION
        excluded > 0 -> ToxicityStatus.INCOMPLETE
        else -> ToxicityStatus.SAFE
    }
    return LaCaseStatus(total = total, status = status, excludedCount = excluded)
}

fun laRoomMg(
    agent: LocalAnesthetic?,
    withEpi: Boolean,
    admins: List<LaAdmin>,
    agentsById: Map<String, LocalAnesthetic>,
    weightKg: Double,
    population: String,
    ageYears: Double?,
): Double? {
    val maxMg = laMaxMg(agent, withEpi, weightKg, population, ageYears) ?: return null
    val st = laCaseStatus(admins, agentsById, weightKg, population, ageYears)
    if (st.excludedCount > 0) return null
    return max(0.0, 1.0 - st.total) * maxMg
}

fun laVolumeCeilingMl(roomMg: Double?, percent: Double, volumeMultiplier: Double = 1.0): Double? {
    if (roomMg == null || !roomMg.isFinite() || roomMg < 0.0 || percent <= 0.0 || volumeMultiplier <= 0.0) return null
    return roomMg / (percent * 10.0) / volumeMultiplier
}

fun formatCasePercent(total: Double): String {
    if (total >= 0.95 && total < 1.0) {
        val capped = min(99.9, (round(total * 1000.0) / 10.0))
        return String.format(Locale.US, "%.1f%%", capped)
    }
    return "${round(total * 100.0).toInt()}%"
}

// ---- Infusions ----

fun mgPerHour(rate: Double, unit: String, weightKg: Double): Double? {
    if (!rate.isFinite() || rate < 0.0 || !weightKg.isFinite() || weightKg <= 0.0) return null
    return when (unit) {
        "mcg/kg/min" -> (rate * weightKg * 60.0) / 1000.0
        "mcg/kg/h" -> (rate * weightKg) / 1000.0
        else -> rate * weightKg
    }
}

fun mlPerHour(rate: Double, unit: String, weightKg: Double, concMgPerMl: Double): Double? {
    val mg = mgPerHour(rate, unit, weightKg) ?: return null
    if (!concMgPerMl.isFinite() || concMgPerMl <= 0.0) return null
    return mg / concMgPerMl
}

fun formatInfusionRate(n: Double): String {
    if (n == 0.0) return "0.00"
    if (abs(n) < 0.1) return String.format(Locale.US, "%.3g", n)
    return if (n < 1.0) String.format(Locale.US, "%.2f", n) else String.format(Locale.US, "%.1f", n)
}

// ---- Nerve Block Volume & Dermatomes ----

val DERMATOMES: List<String> = listOf(
    "S5", "S4", "S3", "S2", "S1", "L5", "L4", "L3", "L2", "L1",
    "T12", "T11", "T10", "T9", "T8", "T7", "T6", "T5", "T4", "T3", "T2", "T1",
    "C8", "C7", "C6", "C5", "C4",
)

data class BlockReading(val level: String, val atMs: Long)

fun dermatomeIndex(d: String): Int = DERMATOMES.indexOf(d)
fun aboveTargetDermatome(level: String, target: String): Boolean = dermatomeIndex(level) > dermatomeIndex(target)
fun isCervicalDermatome(level: String): Boolean = level.startsWith("C")

fun blockTrend(readings: List<BlockReading>): String {
    if (readings.size < 2) return "none"
    val d = dermatomeIndex(readings.last().level) - dermatomeIndex(readings[readings.size - 2].level)
    return when {
        d > 0 -> "rising"
        d < 0 -> "falling"
        else -> "stable"
    }
}

fun pedsBandedVolumeMl(block: BlockRecord, weightKg: Double): Double? {
    val bands = block.pedsVolumeBands
    val perKg = block.pedsMlPerKg
    if (bands.isEmpty() || perKg == null || perKg.isEmpty()) return null
    if (weightKg <= 10.0) return perKg[0] * weightKg
    val first = bands.first()
    if (weightKg < first.weightKg) return min(perKg[0] * weightKg, first.ml)
    var matched = first
    for (row in bands) {
        if (row.weightKg <= weightKg) matched = row else break
    }
    return matched.ml
}

fun blockVolumeMl(block: BlockRecord, population: String, weightKg: Double?): Pair<Double, Double>? {
    if (population == "adult") {
        val v = block.adultVolumeMl ?: return null
        return if (v.size >= 2) v[0] to v[1] else null
    }
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return null
    if (block.pedsVolumeBands.isNotEmpty()) {
        val banded = pedsBandedVolumeMl(block, weightKg) ?: return null
        return banded to banded
    }
    val perKg = block.pedsMlPerKg ?: return null
    if (perKg.size < 2) return null
    fun cap(v: Double) = block.pedsMaxMl?.let { min(v, it) } ?: v
    return cap(perKg[0] * weightKg) to cap(perKg[1] * weightKg)
}

// ---- Airway Sizing ----

data class PedsEttResult(val idMm: Double, val idRoundedMm: Double, val depthCm: Double)
data class LmaResult(val band: LmaSizeBand, val borderlineNext: LmaSizeBand? = null)

fun roundToHalf(n: Double): Double = round(n * 2.0) / 2.0

fun pedsEtt(ageYears: Double?, formula: PedsEttFormula): PedsEttResult? {
    if (ageYears == null || !ageYears.isFinite() || ageYears < 1.0 || ageYears > 8.0) return null
    val idMm = ageYears / 4.0 + formula.constant
    val rounded = roundToHalf(idMm)
    return PedsEttResult(idMm = idMm, idRoundedMm = rounded, depthCm = 3.0 * rounded)
}

fun lmaSizeForWeight(weightKg: Double?, bands: List<LmaSizeBand>): LmaResult? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return null
    val idx = bands.indexOfFirst { b ->
        (b.fromKg == null || weightKg > b.fromKg) && (b.toKg == null || weightKg <= b.toKg)
    }
    if (idx < 0) return null
    val band = bands[idx]
    val next = bands.getOrNull(idx + 1)
    val onBoundary = band.toKg != null && weightKg == band.toKg && next != null
    return LmaResult(band, if (onBoundary) next else null)
}

fun pedsBladeForAge(ageMonths: Double?, blades: List<BladeBand>): BladeBand? {
    if (ageMonths == null || !ageMonths.isFinite() || ageMonths < 0.0) return null
    return blades.firstOrNull { ageMonths >= it.fromMonths && ageMonths < it.toMonths }
}

sealed interface DltResult {
    data class Ok(val band: DltBand) : DltResult
    data class Unavailable(val reason: String) : DltResult
}

fun dltSizeForHeight(heightCm: Double?, ageYears: Double?, bands: List<DltBand>): DltResult {
    if (heightCm == null || !heightCm.isFinite() || heightCm <= 0.0) {
        return DltResult.Unavailable("Enter patient height to determine double-lumen tube size.")
    }
    if (ageYears == null || !ageYears.isFinite()) {
        return DltResult.Unavailable("Enter patient age before selecting an adult double-lumen tube size.")
    }
    if (ageYears < 18.0) {
        return DltResult.Unavailable("App safety rule: no adult double-lumen tube size is shown for age < 18 years. Consider a bronchial blocker.")
    }
    if (heightCm < 150.0) {
        return DltResult.Unavailable("App safety rule: no double-lumen tube size is shown for height < 150 cm. Consider a bronchial blocker.")
    }
    val band = bands.firstOrNull { b ->
        when {
            b.minHeightCm == null && b.maxHeightCm != null -> heightCm < b.maxHeightCm
            b.minHeightCm != null && b.maxHeightCm != null -> heightCm >= b.minHeightCm && heightCm <= b.maxHeightCm
            b.minHeightCm != null && b.maxHeightCm == null -> heightCm > b.minHeightCm
            else -> false
        }
    } ?: return DltResult.Unavailable("No DLT size found for this height.")
    return DltResult.Ok(band)
}

// ---- Ventilation ----

fun calculateTidalVolumeMl(pbwKg: Double, mlPerKgPbw: Double): Double = pbwKg * mlPerKgPbw
fun calculateMinuteVentilationLMin(tvMl: Double, rr: Double): Double = (tvMl * rr) / 1000.0
fun inspiratoryTimeSeconds(rr: Double, i: Double, e: Double): Double = ((60.0 / rr) * i) / (i + e)
fun expiratoryTimeSeconds(rr: Double, i: Double, e: Double): Double = ((60.0 / rr) * e) / (i + e)
fun plateauSeverity(plateau: Double, limit: Double = 30.0): Severity = when {
    plateau > limit -> Severity.RED
    plateau >= limit - 2.0 -> Severity.AMBER
    else -> Severity.OK
}

// ---- Emergencies: LAST Lipid & MH Dantrolene ----

data class LipidPlan(
    val under70: Boolean,
    val bolusMl: Double,
    val infusionMlPerMin: Double? = null,
    val infusionMlPerHr: Double? = null,
    val doubledInfusionMlPerMin: Double? = null,
    val infusionTotalMl: Double? = null,
    val maxCumulativeMl: Double,
)

fun calculateLipidPlan(weightKg: Double): LipidPlan {
    val maxCum = 12.0 * weightKg
    return if (weightKg < 70.0) {
        val rate = 0.25 * weightKg
        LipidPlan(
            under70 = true,
            bolusMl = 1.5 * weightKg,
            infusionMlPerMin = rate,
            infusionMlPerHr = rate * 60.0,
            doubledInfusionMlPerMin = rate * 2.0,
            maxCumulativeMl = maxCum,
        )
    } else {
        LipidPlan(
            under70 = false,
            bolusMl = 100.0,
            infusionTotalMl = 250.0,
            maxCumulativeMl = maxCum,
        )
    }
}

data class DantroleneFormulation(val id: String, val name: String, val mgPerVial: Int, val diluentMlPerVial: Int)

val DANTROLENE_FORMULATIONS = listOf(
    DantroleneFormulation("ryanodex", "Ryanodex (250 mg / 5 mL)", 250, 5),
    DantroleneFormulation("dantrium-revonto", "Dantrium / Revonto (20 mg / 60 mL)", 20, 60),
)

data class VialPlan(val vials: Int, val diluentMl: Int)

fun dantroleneVialsFor(doseMg: Double, f: DantroleneFormulation): VialPlan {
    val vials = ceil(doseMg / f.mgPerVial).toInt()
    return VialPlan(vials = vials, diluentMl = vials * f.diluentMlPerVial)
}

// ---- Risk Scores, Choice Scores & Periop Meds ----

data class ScoreContext(
    val ageYears: Double?,
    val sex: Sex?,
    val bmi: Double?,
    val creatinineUmolL: Double?,
)

sealed interface ScoreResult {
    data class Ok(val points: Int, val max: Int, val band: RiskBand) : ScoreResult
    data class Incomplete(val missing: List<String>) : ScoreResult
    data class NotApplicable(val reason: String) : ScoreResult
}

fun derivedValue(key: String, ctx: ScoreContext): Boolean? = when (key) {
    "age>50" -> ctx.ageYears?.let { it > 50.0 }
    "male" -> ctx.sex?.let { it == Sex.MALE }
    "female" -> ctx.sex?.let { it == Sex.FEMALE }
    "bmi>35" -> ctx.bmi?.let { it > 35.0 }
    "creatinine>2.0mgdl" -> ctx.creatinineUmolL?.let { it > 2.0 * UMOL_PER_MGDL }
    else -> null
}

private fun derivedNeeds(key: String): String = when (key) {
    "age>50" -> "age"
    "male", "female" -> "biological sex"
    "bmi>35" -> "weight and height (BMI)"
    "creatinine>2.0mgdl" -> "serum creatinine"
    else -> key
}

fun riskScoreItemChecked(item: RiskScoreItem, answers: Map<String, Boolean>, ctx: ScoreContext): Boolean =
    if (item.derive != null) derivedValue(item.derive, ctx) == true else answers[item.id] == true

fun evaluateRiskScore(score: RiskScore, answers: Map<String, Boolean>, ctx: ScoreContext): ScoreResult {
    if (score.adultOnly == true) {
        if (ctx.ageYears == null) return ScoreResult.Incomplete(listOf("age"))
        if (ctx.ageYears < 18.0) return ScoreResult.NotApplicable("This score is for adults (age 18 or over).")
    }
    val missing = score.items.mapNotNull { i ->
        if (i.derive != null && derivedValue(i.derive, ctx) == null) derivedNeeds(i.derive) else null
    }.distinct()
    if (missing.isNotEmpty()) return ScoreResult.Incomplete(missing)

    val points = score.items.count { riskScoreItemChecked(it, answers, ctx) }
    val band = score.bands.lastOrNull { points >= it.min } ?: score.bands.first()
    return ScoreResult.Ok(points = points, max = score.items.size, band = band)
}

fun evaluateChoiceScore(score: ChoiceScore, answers: Map<String, Int>): ScoreResult {
    val unanswered = score.items.filter { item ->
        val a = answers[item.id]
        a == null || a !in item.options.indices
    }
    if (unanswered.isNotEmpty()) return ScoreResult.Incomplete(unanswered.map { it.label })
    val points = score.items.sumOf { it.options[answers[it.id]!!].points }
    val maxPts = score.items.sumOf { item -> item.options.maxOfOrNull { it.points } ?: 0 }
    val band = score.bands.lastOrNull { points >= it.min } ?: score.bands.first()
    return ScoreResult.Ok(points = points, max = maxPts, band = band)
}

data class MatchedTiming(val timing: PeriopTiming, val match: TimingMatch)

fun matchPeriopTimings(drug: PeriopDrug, crclMlPerMin: Double?): List<MatchedTiming> =
    drug.timings.map { t ->
        if (t.crclMin == null && t.crclBelow == null) {
            MatchedTiming(t, TimingMatch.ALWAYS)
        } else if (crclMlPerMin == null) {
            MatchedTiming(t, TimingMatch.UNKNOWN)
        } else {
            val fits = (t.crclMin == null || crclMlPerMin >= t.crclMin) &&
                (t.crclBelow == null || crclMlPerMin < t.crclBelow)
            MatchedTiming(t, if (fits) TimingMatch.YES else TimingMatch.NO)
        }
    }

// ---- Condition Search ----

private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
private val NON_ALNUM = Regex("[^a-z0-9]+")

fun normalizeSearch(s: String): String {
    val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
    return DIACRITICS.replace(nfd, "")
        .lowercase(Locale.US)
        .let { NON_ALNUM.replace(it, " ") }
        .trim()
}

fun searchConditions(query: String, list: List<ConditionRecord>): List<ConditionRecord> {
    val q = normalizeSearch(query)
    if (q.isEmpty()) {
        return list.sortedWith(compareBy<ConditionRecord> { it.plan == null }.thenBy { it.name.lowercase(Locale.US) })
    }
    return list.filter { c ->
        (listOf(c.name) + c.aliases).any { normalizeSearch(it).contains(q) }
    }.sortedWith(
        compareBy<ConditionRecord> { if (normalizeSearch(it.name).startsWith(q)) 0 else 1 }
            .thenBy { it.name.lowercase(Locale.US) }
    )
}

fun formatCompact(v: Double): String {
    if (!v.isFinite()) return "—"
    // Below 1, two decimals would turn 0.015 into 0.02.
    val decimals = if (abs(v) < 1.0) 3 else 2
    return String.format(Locale.US, "%.${decimals}f", v).trimEnd('0').trimEnd('.')
}
