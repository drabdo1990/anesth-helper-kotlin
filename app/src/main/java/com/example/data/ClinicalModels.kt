package com.example.data

import kotlinx.serialization.Serializable

@Serializable
data class SourcesBundle(
    val dataVersion: String = "",
    val dataStatus: String = "",
    val sources: List<ClinicalSource> = emptyList(),
)

@Serializable
data class ClinicalSource(
    val id: String,
    val tag: String,
    val name: String,
    val publisher: String,
    val year: String,
    val version: String? = null,
    val url: String? = null,
    val tier: Int = 3,
    val scope: List<String> = emptyList(),
    val verification: String = "secondary",
    val accessNote: String? = null,
)

@Serializable
data class MedicationsBundle(
    val categoryOrder: List<String> = emptyList(),
    val categoryLabels: Map<String, String> = emptyMap(),
    val medications: List<Medication> = emptyList(),
    val localAnesthetics: List<LocalAnesthetic> = emptyList(),
    val placeholders: List<CategoryPlaceholder> = emptyList(),
    val situations: List<Situation> = emptyList(),
)

@Serializable
data class Situation(
    val id: String,
    val label: String,
    val drugIds: List<String> = emptyList(),
)

@Serializable
data class CategoryPlaceholder(
    val category: String,
    val topic: String,
    val population: String? = null,
)

@Serializable
data class AbsoluteMax(
    val value: Double,
    val unit: String,
    val scope: String? = null,
)

@Serializable
data class AgeBracket(
    val minYears: Double? = null,
    val maxYears: Double? = null,
    val label: String,
)

@Serializable
data class WeightBandKg(
    val min: Double? = null,
    val max: Double? = null,
    val maxExclusive: Double? = null,
)

@Serializable
data class MinimumFloor(
    val value: Double,
    val unit: String,
)

@Serializable
data class MedicationDose(
    val id: String,
    val indication: String,
    val min: Double? = null,
    val max: Double? = null,
    val default: Double? = null,
    val unit: String,
    val preferredConcentrationMgPerMl: Double? = null,
    val scalar: String? = null,
    val scalarBasis: String? = null,
    val absoluteMax: AbsoluteMax? = null,
    val weightBandKg: WeightBandKg? = null,
    val notes: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
    val population: String? = null,
    val ageBracket: AgeBracket? = null,
    val minimumFloor: MinimumFloor? = null,
    val cappedAtAdultMax: Boolean? = null,
)

@Serializable
data class MedicationConcentration(
    val label: String,
    val mgPerMl: Double,
    val sourceId: String,
    val requiresDilution: Boolean? = null,
    val isPediatricDefault: Boolean? = null,
    val pediatricInstructions: String? = null,
)

@Serializable
data class CompanionDrug(
    val name: String,
    val ratioMgPerMg: Double,
    val concentrationMgPerMl: Double,
    val sourceId: String,
)

@Serializable
data class Medication(
    val id: String,
    val name: String,
    val `class`: String,
    val category: String,
    val doses: List<MedicationDose> = emptyList(),
    val concentrations: List<MedicationConcentration> = emptyList(),
    val preparation: List<String> = emptyList(),
    val cautions: List<String> = emptyList(),
    val companion: CompanionDrug? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class LocalAnestheticLimitRecord(
    val mgPerKg: Double? = null,
    val absoluteMaxMg: Double? = null,
    val sourceIds: List<String> = emptyList(),
    val note: String? = null,
)

@Serializable
data class LocalAnestheticAlternate(
    val label: String,
    val absoluteMaxMg: Double? = null,
    val mgPerKg: Double? = null,
    val sourceId: String,
)

@Serializable
data class LocalAnesthetic(
    val id: String,
    val name: String,
    val plain: LocalAnestheticLimitRecord? = null,
    val withEpinephrine: LocalAnestheticLimitRecord? = null,
    val alternates: List<LocalAnestheticAlternate> = emptyList(),
    val concentrationsPercent: List<Double> = emptyList(),
    val cautions: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
    val pedsPlainMaxMgPerKg: Double? = null,
    val pedsAbsoluteMaxMg: Double? = null,
    val pedsEpiMaxMgPerKg: Double? = null,
    val infantPlainMaxMgPerKg: Double? = null,
    val infantEpiMaxMgPerKg: Double? = null,
)

@Serializable
data class ReferenceDrugsBundle(
    val referenceDrugs: List<ReferenceDrug> = emptyList(),
)

@Serializable
data class ReferenceMaxAbsolute(
    val value: Double,
    val unit: String,
)

@Serializable
data class ReferenceDoseLine(
    val population: String,
    val route: String? = null,
    val min: Double,
    val max: Double? = null,
    val unit: String,
    val scalar: String? = null,
    val maxAbsolute: ReferenceMaxAbsolute? = null,
    val note: String? = null,
)

@Serializable
data class ReferenceInfusionLine(
    val indication: String,
    val rateMin: Double,
    val rateMax: Double? = null,
    val unit: String,
    val loadingDose: String? = null,
    val standardDilution: String? = null,
    val suggested60kgRate: String? = null,
    val notes: String? = null,
    val discrepancy: String? = null,
)

@Serializable
data class ReferenceDrug(
    val id: String,
    val name: String,
    val group: String,
    val supplementTo: String? = null,
    val scalar: String? = null,
    val concentrationsMgPerMl: List<Double> = emptyList(),
    val doses: List<ReferenceDoseLine> = emptyList(),
    val infusions: List<ReferenceInfusionLine> = emptyList(),
    val tivaTargets: Map<String, String> = emptyMap(),
    val onsetSeconds: List<Double>? = null,
    val durationMinutes: List<Double>? = null,
    val cautions: List<String> = emptyList(),
    val sideEffects: List<String> = emptyList(),
    val discrepancy: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class ConditionsBundle(
    val stoeltingChapters: Map<String, String> = emptyMap(),
    val conditions: List<ConditionRecord> = emptyList(),
)

@Serializable
data class ConditionPlan(
    val preop: List<String> = emptyList(),
    val intraop: List<String> = emptyList(),
    val avoid: List<String> = emptyList(),
    val postop: List<String> = emptyList(),
)

@Serializable
data class ConditionRecord(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val chapter: Int? = null,
    val category: String? = null,
    val plan: ConditionPlan? = null,
    val crisis: String? = null,
    val checklistId: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class TechniquesBundle(
    val techniques: List<TechniqueRecord> = emptyList(),
    val blocks: List<BlockRecord> = emptyList(),
    val neuraxialAdult: List<NeuraxialRegimen> = emptyList(),
    val neuraxialPeds: List<NeuraxialPedsRegimen> = emptyList(),
    val neuraxialTargets: List<NeuraxialTargetLevel> = emptyList(),
    val infusionRegimens: List<InfusionRegimen> = emptyList(),
    val sedationDepths: List<SedationDepth> = emptyList(),
    val tivaInductionDoses: List<TivaInductionDose> = emptyList(),
)

@Serializable
data class TechniqueStep(
    val id: String,
    val text: String,
    val note: String? = null,
    val critical: Boolean? = null,
    val population: String = "both",
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class TechniquePhase(
    val id: String,
    val title: String,
    val steps: List<TechniqueStep> = emptyList(),
)

@Serializable
data class TechniqueTimer(
    val id: String,
    val label: String,
    val alertOptions: List<Int> = emptyList(),
)

@Serializable
data class TechniqueRecord(
    val id: String,
    val title: String,
    val phases: List<TechniquePhase> = emptyList(),
    val timers: List<TechniqueTimer> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class BlockVolumeBand(
    val weightKg: Double,
    val ml: Double,
)

@Serializable
data class BlockRecord(
    val id: String,
    val name: String,
    val region: String,
    val indications: List<String> = emptyList(),
    val adultVolumeMl: List<Double>? = null,
    val adultPerSide: Boolean? = null,
    val pedsMlPerKg: List<Double>? = null,
    val pedsPerSide: Boolean? = null,
    val pedsMaxMl: Double? = null,
    val pedsVolumeBands: List<BlockVolumeBand> = emptyList(),
    val noEpinephrine: Boolean? = null,
    val typicalAgents: List<String> = emptyList(),
    val cautions: List<String> = emptyList(),
    val population: String = "both",
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class NeuraxialRegimen(
    val id: String,
    val agent: String,
    val route: String,
    val concLabel: String,
    val concPercent: List<Double> = emptyList(),
    val volumeMl: List<Double> = emptyList(),
    val totalDoseMg: List<Double> = emptyList(),
    val baricity: String? = null,
    val glucosePercent: Double? = null,
    val onsetMin: List<Double>? = null,
    val durationMin: List<Double>? = null,
    val discrepancy: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class NeuraxialPedsRegimen(
    val id: String,
    val agent: String,
    val anestheticId: String,
    val route: String,
    val concPercent: Double,
    val mgPerKg: List<Double>? = null,
    val mlPerKg: List<Double>? = null,
    val minKg: Double? = null,
    val maxKg: Double? = null,
    val maxMl: Double? = null,
    val concentrationVaries: Boolean? = null,
    val ageNote: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class NeuraxialTargetLevel(
    val id: String,
    val surgery: String,
    val level: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class InfusionConcentration(
    val label: String,
    val mgPerMl: Double,
)

@Serializable
data class PedsCaution(
    val title: String,
    val body: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class InfusionRegimen(
    val id: String,
    val drug: String,
    val use: String,
    val population: String,
    val unit: String,
    val range: List<Double> = emptyList(),
    val defaultRate: Double,
    val concentrations: List<InfusionConcentration> = emptyList(),
    val note: String? = null,
    val discrepancy: String? = null,
    val minAgeYears: Double? = null,
    val minAgeNote: String? = null,
    val minAgeMissingNote: String? = null,
    val minAgeSourceIds: List<String> = emptyList(),
    val pedsCaution: PedsCaution? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class SedationDepth(
    val id: String,
    val label: String,
    val description: String,
    val monitoring: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class TivaInductionDose(
    val id: String,
    val drug: String,
    val population: String,
    val doseText: String,
    val note: String? = null,
    val discrepancy: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class ChecklistsBundle(
    val groups: List<String> = emptyList(),
    val checklists: List<ChecklistRecord> = emptyList(),
    val handoffOptions: HandoffOptions = HandoffOptions(),
    val planCards: List<PlanCard> = emptyList(),
)

@Serializable
data class ChecklistItemRecord(
    val id: String,
    val text: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class ChecklistRecord(
    val id: String,
    val title: String,
    val group: String,
    val note: String? = null,
    val items: List<ChecklistItemRecord> = emptyList(),
)

@Serializable
data class HandoffOptions(
    val asaStatus: List<String> = emptyList(),
    val airway: List<String> = emptyList(),
    val maintenance: List<String> = emptyList(),
    val procedureCategories: List<String> = emptyList(),
)

@Serializable
data class PlanCardLinks(
    val ventScenarioId: String? = null,
    val airway: Boolean? = null,
    val dosing: Boolean? = null,
    val lists: Boolean? = null,
    val references: Boolean? = null,
)

@Serializable
data class PlanCard(
    val id: String,
    val title: String,
    val population: String,
    val why: String,
    val phases: Map<String, List<String>> = emptyMap(),
    val links: PlanCardLinks = PlanCardLinks(),
)

@Serializable
data class EmergenciesBundle(
    val lastSteps: List<EmergencyStep> = emptyList(),
    val mhSteps: List<EmergencyStep> = emptyList(),
    val cicoPlans: List<CicoPlan> = emptyList(),
)

@Serializable
data class EmergencyStep(
    val id: String,
    val text: String,
    val critical: Boolean? = null,
    val note: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class CicoPlan(
    val id: String,
    val title: String,
    val steps: List<EmergencyStep> = emptyList(),
    val failureCriteria: List<String> = emptyList(),
)

@Serializable
data class AssessmentsBundle(
    val riskScores: List<RiskScore> = emptyList(),
    val postopScores: List<RiskScore> = emptyList(),
    val choiceScores: List<ChoiceScore> = emptyList(),
    val periopRules: List<PeriopMedRule> = emptyList(),
    val glp1Protocols: List<Glp1ProtocolReference> = emptyList(),
    val ponvPlan: PonvPlan = PonvPlan(),
)

@Serializable
data class RiskScoreItem(
    val id: String,
    val label: String,
    val derive: String? = null,
)

@Serializable
data class RiskBand(
    val min: Int,
    val label: String,
    val detail: String? = null,
)

@Serializable
data class RiskScore(
    val id: String,
    val name: String,
    val items: List<RiskScoreItem> = emptyList(),
    val bands: List<RiskBand> = emptyList(),
    val note: String? = null,
    val adultOnly: Boolean? = null,
    val why: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class ChoiceOption(
    val label: String,
    val points: Int,
)

@Serializable
data class ChoiceItem(
    val id: String,
    val label: String,
    val prompt: String? = null,
    val options: List<ChoiceOption> = emptyList(),
)

@Serializable
data class ChoiceScore(
    val id: String,
    val name: String,
    val items: List<ChoiceItem> = emptyList(),
    val bands: List<RiskBand> = emptyList(),
    val note: String? = null,
    val why: String? = null,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class PeriopTiming(
    val whenText: String? = null,
    val `when`: String? = null,
    val text: String,
    val crclMin: Double? = null,
    val crclBelow: Double? = null,
) {
    val conditionLabel: String? get() = `when` ?: whenText
}

@Serializable
data class PeriopDrug(
    val id: String,
    val name: String,
    val timings: List<PeriopTiming> = emptyList(),
    val catheter: List<String> = emptyList(),
    val restart: String? = null,
    val sourceId: String,
)

@Serializable
data class PeriopMedRule(
    val id: String,
    val drugClass: String,
    val section: String,
    val action: String,
    val summary: String,
    val why: String? = null,
    val cautions: List<String> = emptyList(),
    val drugs: List<PeriopDrug> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class Glp1ProtocolReference(
    val id: String,
    val label: String,
    val year: String,
    val sourceId: String,
    val drugRule: String,
    val fastingRule: String,
    val distinction: String,
)

@Serializable
data class PonvAdults(
    val headline: String = "",
    val riskReduction: List<String> = emptyList(),
    val doseNote: String = "",
)

@Serializable
data class PonvPlan(
    val sourceIds: List<String> = emptyList(),
    val adults: PonvAdults = PonvAdults(),
    val children: String = "",
)

@Serializable
data class AirwayVentBundle(
    val pedsEttFormulas: List<PedsEttFormula> = emptyList(),
    val lmaBands: List<LmaSizeBand> = emptyList(),
    val pedsBlades: List<BladeBand> = emptyList(),
    val airwayRules: List<AirwayDeviceRule> = emptyList(),
    val adultAirwayRules: Map<String, AdultAirwayRule> = emptyMap(),
    val dltBands: List<DltBand> = emptyList(),
    val airwayEquipment: List<ReferenceItem> = emptyList(),
    val airwayUnsourced: List<String> = emptyList(),
    val airwayPrinciples: List<AirwayPrinciple> = emptyList(),
    val ventScenarios: List<VentilationScenario> = emptyList(),
    val ventModes: List<ReferenceItem> = emptyList(),
    val ventAdvanced: List<ReferenceItem> = emptyList(),
    val ventAlarms: List<ReferenceItem> = emptyList(),
    val ventTroubleshooting: List<ReferenceItem> = emptyList(),
)

@Serializable
data class PedsEttFormula(
    val id: String,
    val label: String,
    val constant: Double,
    val cuffed: Boolean,
    val sourceId: String,
)

@Serializable
data class LmaSizeBand(
    val size: String,
    val fromKg: Double? = null,
    val toKg: Double? = null,
    val maxCuffVolumeMl: Int,
)

@Serializable
data class BladeBand(
    val label: String,
    val fromMonths: Int,
    val toMonths: Int,
    val blade: String,
)

@Serializable
data class AirwayDeviceRule(
    val id: String,
    val device: String,
    val population: String,
    val basis: String,
    val recommendedSize: String? = null,
    val sizeRange: String? = null,
    val depth: String? = null,
    val cautions: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class AdultAirwayRule(
    val sex: String,
    val idRangeMm: String,
    val frenchRange: String,
    val oralDepthRangeCm: String,
    val blade: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class DltBand(
    val minHeightCm: Double? = null,
    val maxHeightCm: Double? = null,
    val sizeFr: String,
    val category: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class AirwayPrinciple(
    val text: String,
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class TidalVolumeSpec(
    val target: Double,
    val min: Double,
    val max: Double,
    val targetIsAssumed: Boolean? = null,
)

@Serializable
data class VentilationScenario(
    val id: String,
    val name: String,
    val tidalVolumeMlPerKgPbw: TidalVolumeSpec? = null,
    val plateauPressureLimit: Double? = null,
    val cautions: List<String> = emptyList(),
    val unsourced: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

@Serializable
data class ReferenceItem(
    val title: String,
    val points: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)
