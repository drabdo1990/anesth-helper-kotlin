package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.state.*
import com.example.ui.components.BiometricHeader
import com.example.ui.components.SegmentedPillBar
import com.example.ui.screens.*
import com.example.ui.theme.AnesthAssistTheme
import com.example.ui.theme.LocalClinicalPalette

private val ANESTHESIA_TYPE_OPTIONS = listOf(
    "ga" to "GA",
    "neuraxial" to "Neuraxial",
    "block" to "Nerve block",
    "sedation" to "Sedation/MAC",
    "tiva" to "TIVA",
)

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.PREOP -> Icons.AutoMirrored.Filled.FactCheck
    AppTab.PLANS -> Icons.AutoMirrored.Filled.Assignment
    AppTab.INTRAOP -> Icons.Default.MedicalServices
    AppTab.POSTOP -> Icons.Default.MonitorHeart
    AppTab.CONDITIONS -> Icons.Default.LocalHospital
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnesthAssistApp(vm)
        }
    }

    override fun onResume() {
        super.onResume()
        vm.expireRecordIfStale()
    }
}

@Composable
private fun AnesthAssistApp(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val record by vm.record.collectAsStateWithLifecycle()

    AnesthAssistTheme(themeMode = prefs.themeMode) {
        val p = LocalClinicalPalette.current

        // Back button returns to Intra-op home tab when on another tab
        BackHandler(enabled = session.activeTab != AppTab.INTRAOP && !session.emergencyOpen && !session.settingsOpen && !session.referencesOpen) {
            vm.setActiveTab(AppTab.INTRAOP)
        }

        Surface(modifier = Modifier.fillMaxSize(), color = p.bg) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                if (useRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        NavigationRail(
                            containerColor = p.card,
                            header = {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { vm.openEmergency() },
                                    colors = ButtonDefaults.buttonColors(containerColor = p.red),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rail_sos_btn"),
                                ) {
                                    Text("SOS", fontWeight = FontWeight.ExtraBold)
                                }
                            },
                        ) {
                            AppTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = session.activeTab == tab,
                                    onClick = { vm.setActiveTab(tab) },
                                    icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_tab_${tab.id}"),
                                )
                            }
                        }
                        VerticalDivider(color = p.border)
                        MainWorkspaceColumn(
                            vm = vm,
                            session = session,
                            prefs = prefs,
                            record = record,
                            showTopSos = false,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                } else {
                    Scaffold(
                        containerColor = p.bg,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            Column(modifier = Modifier.background(p.card)) {
                                PersistentDisclaimerStrip()
                                HorizontalDivider(color = p.border)
                                NavigationBar(
                                    containerColor = p.card,
                                    tonalElevation = 0.dp,
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = session.activeTab == tab,
                                            onClick = { vm.setActiveTab(tab) },
                                            icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                            label = {
                                                Text(
                                                    tab.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_tab_${tab.id}"),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        MainWorkspaceColumn(
                            vm = vm,
                            session = session,
                            prefs = prefs,
                            record = record,
                            showTopSos = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        )
                    }
                }
            }
        }

        // Overlays & First-launch compliance dialog
        if (session.emergencyOpen) {
            EmergencyOverlay(vm = vm, session = session, prefs = prefs)
        }
        if (session.referencesOpen) {
            ReferencesSheet(vm = vm, onDismiss = { vm.setReferencesOpen(false) })
        }
        if (session.settingsOpen) {
            SettingsSheet(vm = vm, prefs = prefs, onDismiss = { vm.setSettingsOpen(false) })
        }
        if (!prefs.disclaimerAccepted) {
            FirstLaunchDisclaimerDialog(
                onAccept = { vm.updatePrefs { it.copy(disclaimerAccepted = true) } },
            )
        }
    }
}

@Composable
private fun MainWorkspaceColumn(
    vm: AppViewModel,
    session: SessionState,
    prefs: com.example.data.PersistedPrefs,
    record: com.example.data.RecordSnapshot,
    showTopSos: Boolean,
    modifier: Modifier = Modifier,
) {
    val p = LocalClinicalPalette.current
    val scrollState = rememberScrollState()

    LaunchedEffect(session.activeTab, session.intraopView, session.preopStepIndex) {
        scrollState.scrollTo(0)
    }

    Column(modifier = modifier) {
        // Clinical Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.card)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "OR cognitive aid · 100% offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    maxLines = 1,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { vm.setReferencesOpen(true) },
                    modifier = Modifier.size(48.dp).testTag("top_refs_btn"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Clinical references",
                        tint = p.textSecondary,
                    )
                }
                IconButton(
                    onClick = { vm.setSettingsOpen(true) },
                    modifier = Modifier.size(48.dp).testTag("top_settings_btn"),
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = p.textSecondary,
                    )
                }
                if (showTopSos) {
                    Button(
                        onClick = { vm.openEmergency() },
                        colors = ButtonDefaults.buttonColors(containerColor = p.red),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("top_sos_btn"),
                    ) {
                        Text("SOS", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        HorizontalDivider(color = p.border)

        // Biometric Header when clinically relevant
        if (needsBiometrics(session.activeTab, session.intraopView)) {
            BiometricHeader(
                patient = session.patient,
                onUpdatePatient = vm::updatePatient,
                onNewCase = vm::newCase,
            )
        }

        // Scrollable Screen Content (max 840.dp centered for tablets/foldables)
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (session.activeTab) {
                    AppTab.PREOP -> PreopScreen(vm, session, prefs, record)
                    AppTab.PLANS -> PlansScreen(vm)
                    AppTab.INTRAOP -> IntraopContainer(vm, session, prefs, record)
                    AppTab.POSTOP -> PostopScreen(vm, session, prefs, record)
                    AppTab.CONDITIONS -> ConditionsScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun IntraopContainer(
    vm: AppViewModel,
    session: SessionState,
    prefs: com.example.data.PersistedPrefs,
    record: com.example.data.RecordSnapshot,
) {
    val p = LocalClinicalPalette.current
    val availableViews = remember(session.anesthesiaTypes) { viewsForAnesthesiaTypes(session.anesthesiaTypes) }
    val currentView = if (session.intraopView in availableViews) session.intraopView else availableViews.first()

    // Anesthesia Type Multi-Select Chips
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Type:", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
            ANESTHESIA_TYPE_OPTIONS.forEach { (id, label) ->
                val active = id in session.anesthesiaTypes
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) p.cyanBg else p.card,
                    border = BorderStroke(1.dp, if (active) p.cyanBorder else p.border),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.toggleAnesthesiaType(id) }
                        .testTag("anes_type_$id"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (active) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = p.cyan,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) p.cyan else p.textSecondary,
                        )
                    }
                }
            }
        }

        // Dynamic Intra-op Sub-view Switcher
        SegmentedPillBar(
            options = availableViews.map { it.id to it.label },
            selectedId = currentView.id,
            onSelect = { id ->
                availableViews.firstOrNull { it.id == id }?.let(vm::setIntraopView)
            },
            scrollable = availableViews.size > 4,
        )
    }

    when (currentView) {
        IntraopView.DOSING -> DosingScreen(vm, session, prefs)
        IntraopView.AIRWAY -> AirwayScreen(vm, session)
        IntraopView.VENT -> VentilationScreen(vm, session)
        IntraopView.NEURAXIAL -> TechniqueScreen("neuraxial", vm, session, prefs)
        IntraopView.BLOCK -> TechniqueScreen("block", vm, session, prefs)
        IntraopView.SEDATION -> TechniqueScreen("sedation", vm, session, prefs)
        IntraopView.TIVA -> TechniqueScreen("tiva", vm, session, prefs)
        IntraopView.LISTS -> ListsScreen(vm, session, prefs, record)
    }
}

@Composable
private fun PersistentDisclaimerStrip() {
    val p = LocalClinicalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.cardElevated)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.disclaimer_banner),
            style = MaterialTheme.typography.labelSmall,
            color = p.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
