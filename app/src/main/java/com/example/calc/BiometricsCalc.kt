package com.example.calc

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

const val MIN_HEIGHT_CM = 30.0
const val MAX_HEIGHT_CM = 250.0
const val MAX_WEIGHT_KG = 500.0
const val DEVINE_BASELINE_HEIGHT_CM = 152.4
const val UMOL_PER_MGDL = 88.4
const val MIN_CG_AGE = 18.0

enum class Sex(val key: String, val label: String) {
    MALE("male", "Male"),
    FEMALE("female", "Female"),
}

data class PatientInput(
    val tbwKg: Double? = null,
    val heightCm: Double? = null,
    val sex: Sex? = null,
    val ageYears: Double? = null,
    val creatinineUmolL: Double? = null,
)

data class Biometrics(
    val tbw: Double,
    val bmi: Double,
    val pbw: Double,
    val ibw: Double,
    val abw40: Double,
    val lbw: Double,
)

sealed interface BiometricResult {
    data class Ok(val value: Biometrics) : BiometricResult
    data class Error(val message: String) : BiometricResult
}

sealed interface CrclResult {
    data class Ok(val mlPerMin: Double) : CrclResult
    data class Incomplete(val missing: List<String>) : CrclResult
}

fun calculateBmi(weightKg: Double, heightCm: Double): Double =
    weightKg / (heightCm / 100.0).pow(2)

fun calculateDevineIbw(sex: Sex, heightCm: Double): Double {
    val base = if (sex == Sex.MALE) 50.0 else 45.5
    return base + 0.905 * max(0.0, heightCm - DEVINE_BASELINE_HEIGHT_CM)
}

fun calculateAbw40(tbwKg: Double, ibwKg: Double): Double =
    if (tbwKg > ibwKg) ibwKg + 0.4 * (tbwKg - ibwKg) else tbwKg

fun calculateJanmahasatianLbw(sex: Sex, tbwKg: Double, bmi: Double): Double {
    val raw = if (sex == Sex.MALE) {
        (9270.0 * tbwKg) / (6680.0 + 216.0 * bmi)
    } else {
        (9270.0 * tbwKg) / (8780.0 + 244.0 * bmi)
    }
    return min(raw, tbwKg)
}

fun validateBiometricInput(tbwKg: Double, heightCm: Double): String? {
    if (!tbwKg.isFinite() || tbwKg <= 0.0) return "Weight must be greater than 0 kg."
    if (tbwKg > MAX_WEIGHT_KG) return "Weight must be ${MAX_WEIGHT_KG.roundToInt()} kg or less."
    if (!heightCm.isFinite() || heightCm <= 0.0) return "Height must be greater than 0 cm."
    if (heightCm < MIN_HEIGHT_CM || heightCm > MAX_HEIGHT_CM) {
        return "Height must be between ${MIN_HEIGHT_CM.roundToInt()} and ${MAX_HEIGHT_CM.roundToInt()} cm."
    }
    return null
}

private fun joinList(items: List<String>): String =
    if (items.size <= 1) items.joinToString("")
    else "${items.dropLast(1).joinToString(", ")} and ${items.last()}"

fun computePatientBiometrics(patient: PatientInput): BiometricResult {
    val w = patient.tbwKg
    val h = patient.heightCm
    val s = patient.sex
    if (w == null || h == null || s == null) {
        val missing = buildList {
            if (w == null) add("actual weight")
            if (h == null) add("height")
            if (s == null) add("biological sex")
        }
        return BiometricResult.Error("Enter ${joinList(missing)}.")
    }
    val err = validateBiometricInput(w, h)
    if (err != null) return BiometricResult.Error(err)

    val bmi = calculateBmi(w, h)
    val pbw = calculateDevineIbw(s, h)
    val ibw = min(w, pbw)
    return BiometricResult.Ok(
        Biometrics(
            tbw = w,
            bmi = bmi,
            pbw = pbw,
            ibw = ibw,
            abw40 = calculateAbw40(w, ibw),
            lbw = calculateJanmahasatianLbw(s, w, bmi),
        )
    )
}

fun creatinineFromUmol(umolL: Double, unit: String): Double =
    if (unit == "mgdl") umolL / UMOL_PER_MGDL else umolL

fun creatinineToUmol(value: Double, unit: String): Double =
    if (unit == "mgdl") value * UMOL_PER_MGDL else value

/** One decimal everywhere, so a threshold (49.6 vs 50) never contradicts the displayed value. */
fun formatCrcl(mlPerMin: Double): String = String.format(java.util.Locale.US, "%.1f", mlPerMin)

fun calculateCrCl(patient: PatientInput): CrclResult {
    val missing = buildList {
        val age = patient.ageYears
        if (age == null) add("age")
        else if (age < MIN_CG_AGE) add("age ${MIN_CG_AGE.roundToInt()} or over")
        if (patient.tbwKg == null || patient.tbwKg <= 0.0) add("actual weight")
        if (patient.sex == null) add("biological sex")
        if (patient.creatinineUmolL == null || patient.creatinineUmolL <= 0.0) add("serum creatinine")
    }
    if (missing.isNotEmpty()) return CrclResult.Incomplete(missing)

    val mgDl = creatinineFromUmol(patient.creatinineUmolL!!, "mgdl")
    val sexFactor = if (patient.sex == Sex.FEMALE) 0.85 else 1.0
    val mlPerMin = (((140.0 - patient.ageYears!!) * patient.tbwKg!!) / (72.0 * mgDl)) * sexFactor
    return CrclResult.Ok(mlPerMin)
}

fun defaultPopulation(ageYears: Double?): String =
    if (ageYears != null && ageYears < 18.0) "pediatric" else "adult"

fun limitPopulationBanner(displayed: String, ageYears: Double?): String? {
    if (ageYears == null) {
        return "Age not entered: local anesthetic limits use adult values. Enter age."
    }
    val safety = defaultPopulation(ageYears)
    if (displayed != safety) {
        val dispLabel = if (displayed == "adult") "Adult" else "Pediatric"
        return "Showing the $dispLabel view; local anesthetic limits use $safety values from the entered age."
    }
    return null
}

fun infusionPopulationBanner(displayed: String, ageYears: Double?): String? {
    if (ageYears == null) {
        return if (displayed == "pediatric") {
            "Age not entered: showing pediatric infusion ranges. Check the cited range before use."
        } else null
    }
    val expected = defaultPopulation(ageYears)
    if (displayed == expected) return null
    val ageStr = if (ageYears % 1.0 == 0.0) ageYears.roundToInt().toString() else String.format("%.1f", ageYears)
    return "Showing $displayed infusion ranges for a patient aged $ageStr ($expected). Check the cited range before use."
}
