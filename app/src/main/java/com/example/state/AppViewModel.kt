package com.example.state

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calc.*
import com.example.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppTab(val id: String, val label: String) {
    PREOP("preop", "Pre-op"),
    PLANS("plans", "Plans"),
    INTRAOP("intraop", "Intra-op"),
    POSTOP("postop", "Post-op"),
    CONDITIONS("conditions", "Diseases"),
}

enum class IntraopView(val id: String, val label: String) {
    DOSING("dosing", "Dosing"),
    AIRWAY("airway", "Airway"),
    VENT("vent", "Vent"),
    NEURAXIAL("neuraxial", "Neuraxial"),
    BLOCK("block", "Block"),
    SEDATION("sedation", "Sedation"),
    TIVA("tiva", "TIVA"),
    LISTS("lists", "Lists"),
}

enum class EmergencyKind(val id: String, val label: String) {
    LAST("last", "LAST"),
    MH("mh", "MH"),
    CICO("cico", "CICO"),
}

data class TimerState(
    val running: Boolean = false,
    val startedAtMs: Long = 0L,
    val accumulatedMs: Long = 0L,
    val alertEverySeconds: Int = 0,
    val lastAlertBucket: Int = 0,
) {
    fun elapsedMs(nowMs: Long): Long =
        if (running) accumulatedMs + (nowMs - startedAtMs).coerceAtLeast(0L) else accumulatedMs
}

data class VentState(
    val scenarioId: String = "ards",
    val mlPerKgPbw: Double = 6.0,
    val respiratoryRate: Double? = null,
    val peepCmH2O: Double? = null,
    val plateauCmH2O: Double? = null,
    val fio2Percent: Double? = null,
    val ieRatioE: Double = 2.0,
)

data class SessionState(
    val patient: PatientInput = PatientInput(),
    val activeTab: AppTab = AppTab.INTRAOP,
    val intraopView: IntraopView = IntraopView.DOSING,
    val anesthesiaTypes: List<String> = listOf("ga"),
    val preopStepIndex: Int = 0,
    val dosingStepIndex: Int = 0,
    val dosingPopulationOverride: String? = null,
    val techniquePopulationOverride: Map<String, String> = emptyMap(),
    val techniqueStepIndex: Map<String, Int> = emptyMap(),
    val scoreAnswers: Map<String, Boolean> = emptyMap(),
    val medsTaken: Map<String, Boolean> = emptyMap(),
    /** Local MH hotline: never written to disk; survives "New case". */
    val mhContact: String = "",
    val selectedPeriopDrugs: Map<String, Set<String>> = emptyMap(),
    val choiceAnswers: Map<String, Int> = emptyMap(),
    val asaClass: String? = null,
    val asaEmergency: Boolean = false,
    val fastingStatus: String? = null,
    val emergencyOpen: Boolean = false,
    val emergencyKind: EmergencyKind = EmergencyKind.LAST,
    val settingsOpen: Boolean = false,
    val referencesOpen: Boolean = false,
    val requestedChecklistId: String? = null,
    val caseEpoch: Int = 0,
    val doseValues: Map<String, Double> = emptyMap(),
    val selectedDose: Map<String, String> = emptyMap(),
    val scalarOverrides: Map<String, String> = emptyMap(),
    val doseAdminLogs: Map<String, List<Double>> = emptyMap(),
    val laAdmins: List<LaAdmin> = emptyList(),
    val blockReadings: List<BlockReading> = emptyList(),
    val selectedBlockId: String? = null,
    val selectedBlockSide: String? = null,
    val stopBeforeBlockConfirmed: Boolean = false,
    val selectedSedationDepth: String = "moderate",
    val infusionRates: Map<String, Double> = emptyMap(),
    val infusionConcIndex: Map<String, Int> = emptyMap(),
    val lipidGivenMl: Double = 0.0,
    val dantroleneGivenMg: Double = 0.0,
    val emergencyChecks: Map<String, Boolean> = emptyMap(),
    val cicoPlan: String = "A",
    val cicoHelpCalled: Boolean = false,
    val timers: Map<String, TimerState> = emptyMap(),
    val vent: VentState = VentState(),
    val handoff: HandoffInput = HandoffInput(),
    val nowMs: Long = System.currentTimeMillis(),
)

private val TYPE_TO_VIEWS = listOf(
    "ga" to listOf(IntraopView.DOSING, IntraopView.AIRWAY, IntraopView.VENT),
    "neuraxial" to listOf(IntraopView.NEURAXIAL),
    "block" to listOf(IntraopView.BLOCK),
    "sedation" to listOf(IntraopView.SEDATION),
    "tiva" to listOf(IntraopView.TIVA),
)

fun viewsForAnesthesiaTypes(types: List<String>): List<IntraopView> =
    TYPE_TO_VIEWS.filter { it.first in types }.flatMap { it.second } + IntraopView.LISTS

fun needsBiometrics(tab: AppTab, view: IntraopView): Boolean =
    tab == AppTab.PREOP || tab == AppTab.POSTOP || (tab == AppTab.INTRAOP && view != IntraopView.LISTS)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClinicalRepository(application)
    private val prefsStore = PreferencesStore(application)

    val dataset: ClinicalDataset = repository.loadDataset()

    private val _session = MutableStateFlow(SessionState())
    val session: StateFlow<SessionState> = _session.asStateFlow()

    val prefs: StateFlow<PersistedPrefs> = prefsStore.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PersistedPrefs(),
    )

    val record: StateFlow<RecordSnapshot> = prefsStore.recordFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RecordSnapshot(),
    )

    init {
        expireRecordIfStale()
        viewModelScope.launch {
            prefsStore.removeSavedMhContact()
            val saved = prefsStore.prefsFlow.first().ventScenarioId
            _session.update { it.copy(vent = it.vent.copy(scenarioId = saved)) }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val current = _session.value
                val hasRunning = current.timers.values.any { it.running }
                if (hasRunning) {
                    var shouldBeep = false
                    val updated = current.timers.mapValues { (_, t) ->
                        if (t.running && t.alertEverySeconds > 0) {
                            val sec = (t.elapsedMs(now) / 1000L).toInt()
                            val bucket = sec / t.alertEverySeconds
                            if (bucket > t.lastAlertBucket && sec > 0) {
                                shouldBeep = true
                                t.copy(lastAlertBucket = bucket)
                            } else t
                        } else t
                    }
                    _session.update { it.copy(nowMs = now, timers = updated) }
                    if (shouldBeep && prefs.value.audioEnabled) {
                        playAlertTone()
                    }
                }
            }
        }
    }

    private fun playAlertTone() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 240)
            viewModelScope.launch {
                delay(350L)
                tg.release()
            }
        }
    }

    fun expireRecordIfStale() {
        viewModelScope.launch {
            val snap = prefsStore.recordFlow.first()
            val started = snap.startedAtMs
            if (started != null && System.currentTimeMillis() - started > RECORD_MAX_AGE_MS) {
                prefsStore.clearRecord()
            }
        }
    }

    // ---- Patient & Case ----

    fun updatePatient(transform: (PatientInput) -> PatientInput) {
        _session.update { it.copy(patient = transform(it.patient)) }
    }

    fun newCase() {
        val savedScenario = prefs.value.ventScenarioId
        _session.update { s ->
            SessionState(
                activeTab = s.activeTab,
                intraopView = IntraopView.DOSING,
                anesthesiaTypes = listOf("ga"),
                vent = VentState(scenarioId = savedScenario),
                caseEpoch = s.caseEpoch + 1,
                mhContact = s.mhContact,
            )
        }
        viewModelScope.launch {
            prefsStore.clearRecord()
            prefsStore.updatePrefs { it.copy(checks = emptyMap()) }
        }
    }

    // ---- Navigation & Overlays ----

    fun setActiveTab(tab: AppTab) = _session.update { it.copy(activeTab = tab) }
    fun setIntraopView(view: IntraopView) = _session.update { it.copy(intraopView = view) }
    fun setPreopStep(index: Int) = _session.update { it.copy(preopStepIndex = index.coerceIn(0, 3)) }
    fun setDosingStep(index: Int) = _session.update { it.copy(dosingStepIndex = index) }

    fun toggleAnesthesiaType(type: String) {
        val wasOn = type in _session.value.anesthesiaTypes
        _session.update { s ->
            val next = if (type in s.anesthesiaTypes) s.anesthesiaTypes - type else s.anesthesiaTypes + type
            val views = viewsForAnesthesiaTypes(next)
            val nextView = if (s.intraopView in views) s.intraopView else views.first()
            val updatedTimers = if (wasOn && type != "ga") {
                val toStop = dataset.techniqueById[type]?.timers?.map { it.id }?.toSet().orEmpty()
                s.timers - toStop
            } else s.timers
            s.copy(anesthesiaTypes = next, intraopView = nextView, timers = updatedTimers)
        }
    }

    fun openEmergency(kind: EmergencyKind? = null) =
        _session.update { it.copy(emergencyOpen = true, emergencyKind = kind ?: it.emergencyKind) }

    fun closeEmergency() = _session.update { it.copy(emergencyOpen = false) }
    fun setEmergencyKind(kind: EmergencyKind) = _session.update { it.copy(emergencyKind = kind) }
    fun setSettingsOpen(open: Boolean) = _session.update { it.copy(settingsOpen = open) }
    fun setReferencesOpen(open: Boolean) = _session.update { it.copy(referencesOpen = open) }

    fun openChecklist(checklistId: String) {
        _session.update {
            it.copy(
                activeTab = AppTab.INTRAOP,
                intraopView = IntraopView.LISTS,
                requestedChecklistId = checklistId,
            )
        }
    }

    fun clearRequestedChecklist() = _session.update { it.copy(requestedChecklistId = null) }

    fun openVentScenario(scenarioId: String) {
        setVent { it.copy(scenarioId = scenarioId) }
        _session.update { s ->
            val types = if ("ga" in s.anesthesiaTypes) s.anesthesiaTypes else listOf("ga") + s.anesthesiaTypes
            s.copy(anesthesiaTypes = types, activeTab = AppTab.INTRAOP, intraopView = IntraopView.VENT)
        }
    }

    // ---- Dosing & Population ----

    fun setDosingPopulation(pop: String) = _session.update { it.copy(dosingPopulationOverride = pop) }
    fun setTechniquePopulation(techId: String, pop: String) =
        _session.update { it.copy(techniquePopulationOverride = it.techniquePopulationOverride + (techId to pop)) }

    fun setTechniqueStep(techId: String, step: Int) =
        _session.update { it.copy(techniqueStepIndex = it.techniqueStepIndex + (techId to step.coerceIn(0, 3))) }

    fun setSelectedDose(medId: String, doseId: String) =
        _session.update { it.copy(selectedDose = it.selectedDose + (medId to doseId)) }

    fun setDoseValue(doseId: String, value: Double) =
        _session.update { it.copy(doseValues = it.doseValues + (doseId to value)) }

    fun setScalarOverride(doseId: String, scalar: String?) =
        _session.update { s ->
            val next = if (scalar == null) s.scalarOverrides - doseId else s.scalarOverrides + (doseId to scalar)
            s.copy(scalarOverrides = next)
        }

    fun logMedicationDose(medId: String, massMg: Double) =
        _session.update { s ->
            val list = (s.doseAdminLogs[medId] ?: emptyList()) + massMg
            s.copy(doseAdminLogs = s.doseAdminLogs + (medId to list))
        }

    fun undoMedicationDose(medId: String) =
        _session.update { s ->
            val list = (s.doseAdminLogs[medId] ?: emptyList()).dropLast(1)
            s.copy(doseAdminLogs = s.doseAdminLogs + (medId to list))
        }

    fun resetMedicationDoseLog(medId: String) =
        _session.update { it.copy(doseAdminLogs = it.doseAdminLogs - medId) }

    // ---- Local Anesthetic Case Tracker ----

    fun addLaEntry(anestheticId: String, percent: Double, volumeMl: Double, withEpi: Boolean, label: String?) {
        val entry = LaAdmin(
            id = "la-${UUID.randomUUID().toString().take(8)}",
            anestheticId = anestheticId,
            percent = percent,
            volumeMl = volumeMl,
            withEpi = withEpi,
            label = label,
        )
        _session.update { it.copy(laAdmins = it.laAdmins + entry) }
    }

    fun removeLaAdmin(id: String) =
        _session.update { it.copy(laAdmins = it.laAdmins.filterNot { a -> a.id == id }) }

    fun clearLaAdmins() = _session.update { it.copy(laAdmins = emptyList()) }

    // ---- Technique Controls ----

    fun addBlockReading(level: String) =
        _session.update { it.copy(blockReadings = it.blockReadings + BlockReading(level, System.currentTimeMillis())) }

    fun undoBlockReading() =
        _session.update { it.copy(blockReadings = it.blockReadings.dropLast(1)) }

    fun selectBlock(blockId: String) =
        _session.update { it.copy(selectedBlockId = blockId, stopBeforeBlockConfirmed = false) }

    fun selectBlockSide(side: String) =
        _session.update { it.copy(selectedBlockSide = side, stopBeforeBlockConfirmed = false) }

    fun setStopBeforeBlockConfirmed(confirmed: Boolean) =
        _session.update { it.copy(stopBeforeBlockConfirmed = confirmed) }

    fun setSedationDepth(depthId: String) = _session.update { it.copy(selectedSedationDepth = depthId) }

    fun setInfusionRate(regimenId: String, rate: Double) =
        _session.update { it.copy(infusionRates = it.infusionRates + (regimenId to rate)) }

    fun setInfusionConcIndex(regimenId: String, index: Int) =
        _session.update { it.copy(infusionConcIndex = it.infusionConcIndex + (regimenId to index)) }

    // ---- Pre-op & Post-op Scores / Meds / Handoff ----

    fun toggleScoreItem(id: String) =
        _session.update { s -> s.copy(scoreAnswers = s.scoreAnswers + (id to !(s.scoreAnswers[id] ?: false))) }

    fun toggleMedTaken(id: String) =
        _session.update { s ->
            val nextTaken = !(s.medsTaken[id] ?: false)
            val nextDrugs = if (nextTaken) s.selectedPeriopDrugs else s.selectedPeriopDrugs - id
            s.copy(
                medsTaken = s.medsTaken + (id to nextTaken),
                selectedPeriopDrugs = nextDrugs,
            )
        }

    fun togglePeriopDrug(ruleId: String, drugId: String) =
        _session.update { s ->
            val current = s.selectedPeriopDrugs[ruleId] ?: emptySet()
            val nextSet = if (drugId in current) current - drugId else current + drugId
            val nextMap = if (nextSet.isEmpty()) s.selectedPeriopDrugs - ruleId else s.selectedPeriopDrugs + (ruleId to nextSet)
            s.copy(
                medsTaken = if (nextSet.isNotEmpty()) s.medsTaken + (ruleId to true) else s.medsTaken,
                selectedPeriopDrugs = nextMap,
            )
        }

    fun selectAllPeriopDrugs(ruleId: String, drugIds: List<String>) =
        _session.update { s ->
            s.copy(
                medsTaken = s.medsTaken + (ruleId to true),
                selectedPeriopDrugs = s.selectedPeriopDrugs + (ruleId to drugIds.toSet()),
            )
        }

    fun clearPeriopDrugs(ruleId: String) =
        _session.update { s ->
            s.copy(selectedPeriopDrugs = s.selectedPeriopDrugs - ruleId)
        }

    fun setChoiceAnswer(itemId: String, optionIndex: Int) =
        _session.update { s -> s.copy(choiceAnswers = s.choiceAnswers + (itemId to optionIndex)) }

    fun setAsaClass(asa: String?) = _session.update { it.copy(asaClass = asa) }
    fun setAsaEmergency(e: Boolean) = _session.update { it.copy(asaEmergency = e) }
    fun setFastingStatus(status: String?) = _session.update { it.copy(fastingStatus = status) }
    fun updateHandoff(transform: (HandoffInput) -> HandoffInput) =
        _session.update { it.copy(handoff = transform(it.handoff)) }

    // ---- Ventilation ----

    fun setVent(transform: (VentState) -> VentState) {
        val next = transform(_session.value.vent)
        _session.update { it.copy(vent = next) }
        if (next.scenarioId != prefs.value.ventScenarioId) {
            updatePrefs { it.copy(ventScenarioId = next.scenarioId) }
        }
    }

    // ---- Emergency & Timers ----

    fun addLipid(ml: Double) = _session.update { it.copy(lipidGivenMl = (it.lipidGivenMl + ml).coerceAtLeast(0.0)) }
    fun resetLipid() = _session.update { it.copy(lipidGivenMl = 0.0) }
    fun addDantrolene(mg: Double) = _session.update { it.copy(dantroleneGivenMg = (it.dantroleneGivenMg + mg).coerceAtLeast(0.0)) }
    fun resetDantrolene() = _session.update { it.copy(dantroleneGivenMg = 0.0) }
    fun toggleEmergencyCheck(id: String) =
        _session.update { s -> s.copy(emergencyChecks = s.emergencyChecks + (id to !(s.emergencyChecks[id] ?: false))) }

    fun setCicoPlan(plan: String) = _session.update { it.copy(cicoPlan = plan) }
    fun setCicoHelpCalled(called: Boolean) = _session.update { it.copy(cicoHelpCalled = called) }

    fun timerStart(id: String) {
        val now = System.currentTimeMillis()
        _session.update { s ->
            val t = s.timers[id] ?: TimerState()
            if (t.running) s else s.copy(nowMs = now, timers = s.timers + (id to t.copy(running = true, startedAtMs = now)))
        }
    }

    fun timerPause(id: String) {
        val now = System.currentTimeMillis()
        _session.update { s ->
            val t = s.timers[id] ?: return@update s
            if (!t.running) s else s.copy(
                nowMs = now,
                timers = s.timers + (id to t.copy(running = false, startedAtMs = 0L, accumulatedMs = t.elapsedMs(now))),
            )
        }
    }

    fun timerReset(id: String) {
        _session.update { s ->
            val prevAlert = s.timers[id]?.alertEverySeconds ?: 0
            s.copy(timers = s.timers + (id to TimerState(alertEverySeconds = prevAlert)))
        }
    }

    fun setTimerAlertEvery(id: String, seconds: Int) {
        _session.update { s ->
            val t = s.timers[id] ?: TimerState()
            val passed = if (seconds > 0) (t.elapsedMs(System.currentTimeMillis()) / 1000L / seconds).toInt() else 0
            s.copy(timers = s.timers + (id to t.copy(alertEverySeconds = seconds, lastAlertBucket = passed)))
        }
    }

    // ---- Persisted Prefs & Checklists ----

    fun updatePrefs(transform: (PersistedPrefs) -> PersistedPrefs) {
        viewModelScope.launch {
            prefsStore.updatePrefs(transform)
        }
    }

    fun toggleCheck(id: String) {
        updatePrefs { it.copy(checks = it.checks + (id to !(it.checks[id] ?: false))) }
    }

    fun resetChecks(ids: List<String>? = null) {
        updatePrefs { p ->
            if (ids == null) p.copy(checks = emptyMap())
            else p.copy(checks = p.checks - ids.toSet())
        }
    }

    fun setConcentrationChoice(doseId: String, mgPerMl: Double) {
        updatePrefs { it.copy(concentrationChoice = it.concentrationChoice + (doseId to mgPerMl)) }
    }

    fun setMhContact(value: String) = _session.update { it.copy(mhContact = value) }

    fun eraseAllSettings() {
        setMhContact("")
        viewModelScope.launch {
            prefsStore.eraseAllSettings()
        }
    }

    // ---- 24-Hour Anesthesia Record ----

    fun addRecordEntry(section: String, text: String, atMs: Long = System.currentTimeMillis()) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val entry = RecordEntry(
                id = "rec-${UUID.randomUUID().toString().take(8)}",
                section = section,
                atMs = atMs,
                text = trimmed,
            )
            prefsStore.updateRecord { snap ->
                RecordSnapshot(snap.startedAtMs ?: System.currentTimeMillis(), snap.entries + entry)
            }
        }
    }

    fun deleteRecordEntry(id: String) {
        viewModelScope.launch {
            prefsStore.updateRecord { snap -> snap.copy(entries = snap.entries.filterNot { it.id == id }) }
        }
    }

    fun buildFullRecordText(): String {
        val s = _session.value
        return buildRecordText(
            dataset = dataset,
            entries = record.value.entries,
            patient = s.patient,
            asaClass = s.asaClass,
            asaEmergency = s.asaEmergency,
            fastingStatus = s.fastingStatus,
            scoreAnswers = s.scoreAnswers,
            medsTaken = s.medsTaken,
            selectedPeriopDrugs = s.selectedPeriopDrugs,
            anesthesiaTypes = s.anesthesiaTypes,
            laAdmins = s.laAdmins,
            blockReadings = s.blockReadings,
        )
    }

    fun buildCurrentPreopNote(): String {
        val s = _session.value
        return buildPreopNote(
            dataset = dataset,
            patient = s.patient,
            asaClass = s.asaClass,
            asaEmergency = s.asaEmergency,
            fastingStatus = s.fastingStatus,
            scoreAnswers = s.scoreAnswers,
            medsTaken = s.medsTaken,
            selectedPeriopDrugs = s.selectedPeriopDrugs,
        )
    }
}
