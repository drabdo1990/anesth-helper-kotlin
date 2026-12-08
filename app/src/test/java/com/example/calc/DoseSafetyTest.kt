package com.example.calc

import com.example.data.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Runs the dose rules against the medication data the app actually ships. */
class DoseSafetyTest {
    private val meds: MedicationsBundle = Json { ignoreUnknownKeys = true }.decodeFromString(
        File("src/main/assets/clinical/medications.json").let {
            if (it.exists()) it else File("app/src/main/assets/clinical/medications.json")
        }.readText()
    )

    private fun med(id: String) = meds.medications.first { it.id == id }
    private fun dose(medId: String, doseId: String) = med(medId).doses.first { it.id == doseId }

    @Test
    fun leanWeightDoseIsNotCalculatedFromActualWeight() {
        // Weight entered, height and sex missing: LBW is unknown.
        val d = dose("propofol", "propofol-induction-adult")
        val r = computeMedicationDose(d, 2.0, 10.0, null, 150.0, null, 40.0, null)
        assertEquals(0.0, r.scalarKg!!, 0.0)
        assertEquals(0.0, r.massMg, 0.0)
    }

    @Test
    fun actualWeightDoseStillWorksWithoutHeight() {
        val d = dose("rocuronium", "roc-standard")
        val r = computeMedicationDose(d, 0.6, 10.0, null, 70.0, null, 40.0, null)
        assertEquals(42.0, r.massMg, 0.001)
    }

    @Test
    fun noDoseIsBorrowedFromTheOtherAgeGroup() {
        assertTrue(dosesForPopulation(med("labetalol"), "pediatric").isEmpty())
        assertTrue(dosesForPopulation(med("epinephrine-resuscitation"), "adult").isEmpty())
        assertTrue(dosesForPopulation(med("propofol"), "pediatric").all { it.population == "pediatric" })
    }

    @Test
    fun intramuscularDosesUseTheIntramuscularConcentration() {
        val epi = med("epinephrine-resuscitation")
        val im = dose("epinephrine-resuscitation", "epi-ped-anaphylaxis-im")
        assertEquals(1.0, selectConcentration(epi, im, "pediatric", null)!!.mgPerMl, 0.0)

        val ket = med("ketamine")
        val ketIm = dose("ketamine", "ketamine-ped-im")
        assertEquals(50.0, selectConcentration(ket, ketIm, "pediatric", null)!!.mgPerMl, 0.0)
    }

    @Test
    fun pediatricRocuroniumUsesTheDilutedSyringe() {
        val roc = med("rocuronium")
        assertEquals(1.0, selectConcentration(roc, dose("rocuronium", "roc-ped-routine"), "pediatric", null)!!.mgPerMl, 0.0)
        // Removed in data version 2026.12.08.
        assertTrue(roc.doses.none { it.id == "roc-ped-rsi" })
    }

    @Test
    fun heavyPatientGetsTheHeavyPatientAntibioticDose() {
        val doses = dosesForPopulation(med("cefazolin"), "adult")
        assertEquals("cefazolin-ge120", defaultDose(doses, null, 40.0, 130.0)!!.id)
        assertEquals("cefazolin-lt120", defaultDose(doses, null, 40.0, 70.0)!!.id)
        assertEquals("cefazolin-lt120", defaultDose(doses, null, 40.0, null)!!.id)
    }

    @Test
    fun cefazolinStartsAtTwoGramsUnder120Kg() {
        assertEquals(2000.0, dose("cefazolin", "cefazolin-lt120").default!!, 0.0)
        assertEquals(3000.0, dose("cefazolin", "cefazolin-ge120").default!!, 0.0)
        val redose = dose("cefazolin", "cefazolin-redose")
        assertEquals(2000.0, redose.default!!, 0.0)
        assertEquals(2000.0, redose.max!!, 0.0)
        // The cited label says 500 mg-1 g, so the card must say the 2 g does not come from it.
        assertTrue(redose.notes.any { "label gives 500 mg to 1 g" in it })
        assertTrue("every 4 hours" in redose.indication)
        // 4 hours is only right with normal kidney function.
        assertTrue(redose.notes.any { "CrCl above 50" in it && "12 hours" in it })
    }

    @Test
    fun cumulativeMaximumsAreKnownForTheWholeDrug() {
        assertEquals(50.0, cumulativeMaxMg(med("ephedrine"))!!, 0.0)
        assertEquals(300.0, cumulativeMaxMg(med("labetalol"))!!, 0.0)
        assertNull(cumulativeMaxMg(med("propofol")))
    }

    private fun agent(id: String) = meds.localAnesthetics.first { it.id == id }

    @Test
    fun localAnestheticLimitsFollowAgeAndEpinephrine() {
        assertEquals(listOf("lidocaine", "bupivacaine", "ropivacaine"), meds.localAnesthetics.map { it.id })
        // 10 kg child: 5 and 7 mg/kg lidocaine; under 6 months the figures are halved.
        assertEquals(50.0, laMaxMg(agent("lidocaine"), false, 10.0, "pediatric", 2.0)!!, 1e-9)
        assertEquals(70.0, laMaxMg(agent("lidocaine"), true, 10.0, "pediatric", 2.0)!!, 1e-9)
        assertEquals(12.5, laMaxMg(agent("lidocaine"), false, 5.0, "pediatric", 0.4)!!, 1e-9)
        assertEquals(17.5, laMaxMg(agent("lidocaine"), true, 5.0, "pediatric", 0.4)!!, 1e-9)
        assertEquals(10.0, laMaxMg(agent("bupivacaine"), false, 5.0, "pediatric", 0.5)!!, 1e-9)
        // Ropivacaine: no pediatric figure with epinephrine; adult 3 mg/kg up to 225 mg.
        assertNull(laMaxMg(agent("ropivacaine"), true, 10.0, "pediatric", 2.0))
        assertEquals(150.0, laMaxMg(agent("ropivacaine"), false, 50.0, "adult", 40.0)!!, 1e-9)
        assertEquals(225.0, laMaxMg(agent("ropivacaine"), false, 90.0, "adult", 40.0)!!, 1e-9)
    }

    @Test
    fun anUncountedEntryNeverReadsAsBelowLimit() {
        val agents = meds.localAnesthetics.associateBy { it.id }
        val uncounted = LaAdmin("1", "ropivacaine", 0.2, 2.0, true)
        val st = laCaseStatus(listOf(uncounted), agents, 10.0, "pediatric", 2.0)
        assertEquals(ToxicityStatus.INCOMPLETE, st.status)
        assertEquals(1, st.excludedCount)
    }

    @Test
    fun adultDosesStopAtTheirMaximum() {
        // 0.07 mg/kg x 100 kg = 7 mg, above the 5 mg neostigmine maximum.
        val r = computeMedicationDose(dose("neostigmine", "neo-long"), 0.07, 1.0, null, 100.0, "TBW", 40.0, null)
        assertTrue(r.isCapped)
        assertEquals(5.0, r.massMg, 1e-9)
        assertEquals("Capped at adult max (5 mg)", r.cappedMessage)
    }

    @Test
    fun pediatricGlycopyrrolateCapIsOneMilligram() {
        val d = dose("glycopyrrolate-reversal", "glyco-ped-reversal")
        assertEquals(10.0, d.default!!, 0.0)
        assertEquals(1000.0, d.absoluteMax!!.value, 0.0)
    }

    @Test
    fun smallNumbersAreNotRoundedIntoADifferentDose() {
        assertEquals("0.015", formatCompact(0.015))
        assertEquals("0.025", formatCompact(0.025))
        assertEquals("0.004", formatCompact(0.004))
        assertEquals("1.25", formatCompact(1.25))
        assertEquals("70", formatCompact(70.0))
    }
}
