package com.example.calc

import com.example.data.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ClinicalCalcTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun assetsDir(): File {
        val direct = File("src/main/assets/clinical")
        if (direct.exists()) return direct
        return File("app/src/main/assets/clinical")
    }

    @Test
    fun allClinicalJsonBundlesDeserializeCleanly() {
        val dir = assetsDir()
        assertTrue("clinical assets directory must exist at ${dir.absolutePath}", dir.exists())

        val sources = json.decodeFromString<SourcesBundle>(File(dir, "sources.json").readText())
        assertTrue("Expected >= 100 sources", sources.sources.size >= 100)

        val meds = json.decodeFromString<MedicationsBundle>(File(dir, "medications.json").readText())
        assertTrue("Expected >= 25 medications", meds.medications.size >= 25)
        assertTrue("Expected >= 4 local anesthetics", meds.localAnesthetics.size >= 4)

        val refDrugs = json.decodeFromString<ReferenceDrugsBundle>(File(dir, "reference_drugs.json").readText())
        assertTrue("Expected >= 40 reference drugs", refDrugs.referenceDrugs.size >= 40)

        val conditions = json.decodeFromString<ConditionsBundle>(File(dir, "conditions.json").readText())
        assertTrue("Expected >= 180 conditions", conditions.conditions.size >= 180)

        val techniques = json.decodeFromString<TechniquesBundle>(File(dir, "techniques.json").readText())
        assertEquals(4, techniques.techniques.size)
        assertTrue("Expected >= 12 nerve blocks", techniques.blocks.size >= 12)

        val checklists = json.decodeFromString<ChecklistsBundle>(File(dir, "checklists.json").readText())
        assertTrue("Expected >= 18 checklists", checklists.checklists.size >= 18)
        assertEquals(4, checklists.planCards.size)

        val emergencies = json.decodeFromString<EmergenciesBundle>(File(dir, "emergencies.json").readText())
        assertTrue(emergencies.lastSteps.isNotEmpty())
        assertTrue(emergencies.mhSteps.isNotEmpty())
        assertEquals(4, emergencies.cicoPlans.size)

        val assessments = json.decodeFromString<AssessmentsBundle>(File(dir, "assessments.json").readText())
        assertTrue(assessments.riskScores.isNotEmpty())
        assertTrue(assessments.choiceScores.isNotEmpty())
        assertTrue(assessments.periopRules.isNotEmpty())
        assertTrue(assessments.glp1Protocols.size >= 4)

        val airwayVent = json.decodeFromString<AirwayVentBundle>(File(dir, "airway_vent.json").readText())
        assertTrue(airwayVent.ventScenarios.size >= 6)
        assertTrue(airwayVent.dltBands.isNotEmpty())
    }

    @Test
    fun biometricsAndCrClAccuracy() {
        val bio = computePatientBiometrics(PatientInput(tbwKg = 80.0, heightCm = 175.0, sex = Sex.MALE, ageYears = 45.0))
        assertTrue(bio is BiometricResult.Ok)
        val v = (bio as BiometricResult.Ok).value
        assertEquals(70.5, v.ibw, 0.2)
        assertEquals(26.1, v.bmi, 0.2)
        assertEquals(74.3, v.abw40, 0.3)

        val crcl = calculateCrCl(
            PatientInput(tbwKg = 70.0, ageYears = 60.0, sex = Sex.MALE, creatinineUmolL = creatinineToUmol(1.0, "mgdl"))
        )
        assertTrue(crcl is CrclResult.Ok)
        assertEquals(77.8, (crcl as CrclResult.Ok).mlPerMin, 0.3)
    }

    @Test
    fun dltSafetyRulesRejectPediatricAndShortStature() {
        val bands = listOf(DltBand(minHeightCm = 150.0, maxHeightCm = 160.0, sizeFr = "35 Fr", category = "Female"))
        assertTrue(dltSizeForHeight(155.0, 16.0, bands) is DltResult.Unavailable)
        assertTrue(dltSizeForHeight(145.0, 30.0, bands) is DltResult.Unavailable)
        assertTrue(dltSizeForHeight(155.0, 30.0, bands) is DltResult.Ok)
    }

    @Test
    fun emergencyLipidAndDantroleneCalculations() {
        val heavy = calculateLipidPlan(80.0)
        assertFalse(heavy.under70)
        assertEquals(100.0, heavy.bolusMl, 0.01)
        assertEquals(960.0, heavy.maxCumulativeMl, 0.01)

        val light = calculateLipidPlan(50.0)
        assertTrue(light.under70)
        assertEquals(75.0, light.bolusMl, 0.01)
        assertEquals(12.5, light.infusionMlPerMin ?: 0.0, 0.01)

        val ryanodex = dantroleneVialsFor(200.0, DANTROLENE_FORMULATIONS[0])
        assertEquals(1, ryanodex.vials)
        assertEquals(5, ryanodex.diluentMl)

        val dantrium = dantroleneVialsFor(200.0, DANTROLENE_FORMULATIONS[1])
        assertEquals(10, dantrium.vials)
        assertEquals(600, dantrium.diluentMl)
    }

    @Test
    fun pediatricDoseLocksTbwAndEnforcesCapAndFloor() {
        val dose = MedicationDose(
            id = "test-atropine",
            indication = "Bradycardia",
            min = 0.02,
            max = 0.02,
            default = 0.02,
            unit = "mg/kg",
            population = "pediatric",
            scalar = "IBW",
            minimumFloor = MinimumFloor(0.1, "mg"),
            absoluteMax = AbsoluteMax(0.5, "mg"),
            cappedAtAdultMax = true,
        )
        val infant = computeMedicationDose(dose, 0.02, 0.4, null, 3.0, "LBW", 0.2, null)
        assertEquals("TBW", infant.scalar)
        assertTrue(infant.isFloorEnforced)
        assertEquals(0.1, infant.massMg, 0.001)

        val teen = computeMedicationDose(dose, 0.02, 0.4, null, 40.0, "LBW", 12.0, null)
        assertTrue(teen.isCapped)
        assertEquals(0.5, teen.massMg, 0.001)
    }

    @Test
    fun preopNoteFiltersSelectedPeriopDrugs() {
        val dir = assetsDir()
        val dataset = ClinicalDataset(
            sources = json.decodeFromString(File(dir, "sources.json").readText()),
            medications = json.decodeFromString(File(dir, "medications.json").readText()),
            referenceDrugs = json.decodeFromString(File(dir, "reference_drugs.json").readText()),
            conditions = json.decodeFromString(File(dir, "conditions.json").readText()),
            techniques = json.decodeFromString(File(dir, "techniques.json").readText()),
            checklists = json.decodeFromString(File(dir, "checklists.json").readText()),
            emergencies = json.decodeFromString(File(dir, "emergencies.json").readText()),
            assessments = json.decodeFromString(File(dir, "assessments.json").readText()),
            airwayVent = json.decodeFromString(File(dir, "airway_vent.json").readText()),
        )

        val note = buildPreopNote(
            dataset = dataset,
            patient = PatientInput(tbwKg = 75.0, heightCm = 175.0, ageYears = 62.0, sex = Sex.MALE),
            asaClass = "III",
            asaEmergency = false,
            fastingStatus = FASTING_STATUSES.first(),
            scoreAnswers = emptyMap(),
            medsTaken = mapOf("asra-antiplatelet" to true),
            selectedPeriopDrugs = mapOf("asra-antiplatelet" to setOf("aspirin-nsaids", "thienopyridines")),
        )

        assertTrue(note.contains("Aspirin and other NSAIDs"))
        assertTrue(note.contains("Clopidogrel and prasugrel"))
        assertFalse(note.contains("Ticagrelor"))
        assertFalse(note.contains("Cilostazol"))
        assertFalse(note.contains("Cangrelor"))
    }
}
