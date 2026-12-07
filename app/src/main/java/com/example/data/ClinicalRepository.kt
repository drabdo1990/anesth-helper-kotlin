package com.example.data

import android.content.Context
import kotlinx.serialization.json.Json

data class ClinicalDataset(
    val sources: SourcesBundle,
    val medications: MedicationsBundle,
    val referenceDrugs: ReferenceDrugsBundle,
    val conditions: ConditionsBundle,
    val techniques: TechniquesBundle,
    val checklists: ChecklistsBundle,
    val emergencies: EmergenciesBundle,
    val assessments: AssessmentsBundle,
    val airwayVent: AirwayVentBundle,
) {
    val sourceById: Map<String, ClinicalSource> = sources.sources.associateBy { it.id }
    val checklistItemById: Map<String, ChecklistItemRecord> =
        checklists.checklists.flatMap { it.items }.associateBy { it.id }
    val techniqueById: Map<String, TechniqueRecord> = techniques.techniques.associateBy { it.id }
    val localAnestheticById: Map<String, LocalAnesthetic> = medications.localAnesthetics.associateBy { it.id }

    fun sourceTags(ids: List<String>): String =
        ids.map { sourceById[it]?.tag ?: it }.distinct().joinToString(", ")

    fun listsForPhase(phase: String): List<ChecklistRecord> =
        checklists.checklists.filter { checklist ->
            val p = when (checklist.id) {
                "fasting-npo" -> "preop"
                "emergence" -> "postop"
                else -> "intraop"
            }
            p == phase
        }
}

class ClinicalRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private inline fun <reified T> load(fileName: String): T {
        val text = context.assets.open("clinical/$fileName.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadDataset(): ClinicalDataset = ClinicalDataset(
        sources = load("sources"),
        medications = load("medications"),
        referenceDrugs = load("reference_drugs"),
        conditions = load("conditions"),
        techniques = load("techniques"),
        checklists = load("checklists"),
        emergencies = load("emergencies"),
        assessments = load("assessments"),
        airwayVent = load("airway_vent"),
    )
}
