package com.example.ui.fault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FaultLog
import com.example.data.FaultStatus
import com.example.data.FeederConfig
import com.example.data.RelayFlag
import com.example.domain.FaultCurrentAnalysisResult
import com.example.ui.theme.LocalScadaColors
import com.example.ui.theme.TechMonoFamily
import com.example.viewmodel.FaultIsolationSession
import java.text.SimpleDateFormat
import java.util.Locale

private enum class FaultLocatorMode {
    FAULT_CURRENT_ZONE,
    SPLIT_HALF_SWITCHING
}

@Composable
fun FaultLocatorScreen(
    feeders: List<FeederConfig>,
    faultLogs: List<FaultLog>,
    activeSession: FaultIsolationSession?,
    initialFeederId: String?,
    busCouplerClosed: Boolean,
    onToggleBusCoupler: () -> Unit,
    onStartSession: (FeederConfig, RelayFlag, Boolean) -> Unit,
    onRecordTrial: (FeederConfig, Boolean) -> Unit,
    onClearSession: () -> Unit,
    onSaveFaultLog: (FaultIsolationSession, String, String, String) -> Unit,
    onApplyFaultAreaToSld: (FeederConfig, FaultCurrentAnalysisResult) -> Unit,
    onSaveImpedanceLog: (FeederConfig, FaultCurrentAnalysisResult) -> Unit,
    onRestoreLog: (FaultLog) -> Unit,
    onDeleteLog: (String) -> Unit
) {
    val scadaColors = LocalScadaColors.current
    var mode by remember(activeSession != null) {
        mutableStateOf(
            if (activeSession != null) FaultLocatorMode.SPLIT_HALF_SWITCHING
            else FaultLocatorMode.FAULT_CURRENT_ZONE
        )
    }

    var chosenFeederId by remember(initialFeederId, feeders) {
        mutableStateOf(
            activeSession?.feederId
                ?: initialFeederId
                ?: feeders.firstOrNull { it.hasActiveFault }?.id
                ?: feeders.firstOrNull()?.id
        )
    }
    var chosenRelay by remember { mutableStateOf(RelayFlag.EF) }
    var patrolCauseText by remember(activeSession?.localizedSectionIndex) {
        mutableStateOf(activeSession?.suggestedCause ?: "")
    }
    var patrolNotesText by remember(activeSession?.localizedSectionIndex) {
        mutableStateOf("")
    }

    val chosenFeeder = remember(feeders, chosenFeederId) {
        feeders.firstOrNull { it.id == chosenFeederId } ?: feeders.firstOrNull()
    }
    val sessionFeeder = remember(feeders, activeSession) {
        activeSession?.let { sess -> feeders.firstOrNull { it.id == sess.feederId } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Switcher: Fault Current -> Area vs Split-Half AB Switching
        item(key = "fault_mode_switcher") {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                SegmentedButton(
                    selected = mode == FaultLocatorMode.FAULT_CURRENT_ZONE,
                    onClick = { mode = FaultLocatorMode.FAULT_CURRENT_ZONE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.Speed, null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("mode_fault_current_zone")
                ) {
                    Text("करंटवरून एरिया शोध", style = MaterialTheme.typography.labelMedium)
                }
                SegmentedButton(
                    selected = mode == FaultLocatorMode.SPLIT_HALF_SWITCHING,
                    onClick = { mode = FaultLocatorMode.SPLIT_HALF_SWITCHING },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.Troubleshoot, null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("mode_split_half")
                ) {
                    Text("अर्ध-विभाजन स्विचिंग", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (mode == FaultLocatorMode.FAULT_CURRENT_ZONE) {
            item(key = "fault_current_zone_panel") {
                FaultCurrentZonePanel(
                    feeders = feeders,
                    selectedFeederId = chosenFeederId,
                    busCouplerClosed = busCouplerClosed,
                    onToggleBusCoupler = onToggleBusCoupler,
                    onSelectFeeder = { chosenFeederId = it },
                    onApplyToSldAndOpen = onApplyFaultAreaToSld,
                    onSaveAnalysisLog = onSaveImpedanceLog
                )
            }
        } else {
            // Setup Card or Active Split-Half Isolation Wizard
            if (activeSession == null || sessionFeeder == null) {
                item(key = "fault_locator_setup") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Troubleshoot,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "अर्ध-विभाजन (Split-Half) फॉल्ट शोधक",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "फिडर व रिले फ्लॅग निवडा आणि २–३ स्विचिंग पायऱ्यांत नेमका फॉल्ट विभाग शोधा.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "१. ट्रिप झालेला फिडर निवडा",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                feeders.forEach { feeder ->
                                    FilterChip(
                                        selected = feeder.id == chosenFeeder?.id,
                                        onClick = { chosenFeederId = feeder.id },
                                        label = { Text("${feeder.code}: ${feeder.name.take(18)}") },
                                        modifier = Modifier.testTag("locator_feeder_${feeder.code}")
                                    )
                                }
                            }

                            Text(
                                text = "२. उपकेंद्रातील रिले फ्लॅग (Relay Indication) निवडा",
                                style = MaterialTheme.typography.labelLarge
                            )
                            val tripFlags = listOf(RelayFlag.EF, RelayFlag.OC, RelayFlag.OC_EF, RelayFlag.INST)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                tripFlags.forEach { flag ->
                                    FilterChip(
                                        selected = chosenRelay == flag,
                                        onClick = { chosenRelay = flag },
                                        label = {
                                            Text(
                                                text = flag.code,
                                                fontFamily = TechMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier.testTag("relay_chip_${flag.name}")
                                    )
                                }
                            }

                            Surface(
                                color = scadaColors.voltage33kVBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "प्राथमिक रिले विश्लेषण — ${chosenRelay.marathiLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scadaColors.voltage33kV
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = chosenRelay.diagnosticHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        chosenFeeder?.let { onStartSession(it, chosenRelay, false) }
                                    },
                                    enabled = chosenFeeder != null,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("start_live_isolation_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("प्रत्यक्ष शोध सुरू", style = MaterialTheme.typography.labelLarge)
                                }

                                FilledTonalButton(
                                    onClick = {
                                        chosenFeeder?.let { onStartSession(it, chosenRelay, true) }
                                    },
                                    enabled = chosenFeeder != null,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("start_simulation_button")
                                ) {
                                    Icon(Icons.Filled.Science, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("सराव सिम्युलेटर", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "active_isolation_wizard") {
                    ActiveIsolationCard(
                        feeder = sessionFeeder,
                        session = activeSession,
                        causeText = patrolCauseText,
                        notesText = patrolNotesText,
                        onCauseChange = { patrolCauseText = it.take(120) },
                        onNotesChange = { patrolNotesText = it.take(500) },
                        onRecordTrial = { healthy -> onRecordTrial(sessionFeeder, healthy) },
                        onSaveLog = {
                            val localizedIdx = activeSession.localizedSectionIndex ?: 0
                            val sectionName = sessionFeeder.sections.getOrNull(localizedIdx)?.name
                                ?: "विभाग ${localizedIdx + 1}"
                            onSaveFaultLog(
                                activeSession,
                                sectionName,
                                patrolCauseText.ifBlank { activeSession.suggestedCause },
                                patrolNotesText
                            )
                        },
                        onReset = onClearSession
                    )
                }
            }
        }

        // Fault Isolation History Header
        item(key = "fault_logs_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "फॉल्ट शोध व दुरुस्ती इतिहास (${faultLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (faultLogs.isEmpty()) {
            item(key = "empty_fault_logs") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ElectricBolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "अद्याप कोणतीही फॉल्ट नोंद नाही",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "वरील फॉल्ट करंट एरिया शोधक किंवा अर्ध-विभाजन प्रणालीद्वारे पहिली फॉल्ट नोंद जतन करा.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(faultLogs, key = { it.id }) { log ->
                FaultLogCard(
                    log = log,
                    onMarkRestored = { onRestoreLog(log) },
                    onDelete = { onDeleteLog(log.id) }
                )
            }
        }
    }
}

@Composable
private fun ActiveIsolationCard(
    feeder: FeederConfig,
    session: FaultIsolationSession,
    causeText: String,
    notesText: String,
    onCauseChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onRecordTrial: (Boolean) -> Unit,
    onSaveLog: () -> Unit,
    onReset: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val nextSwitchIndex = (session.activeSplitIndex + 1).coerceAtMost(feeder.sections.lastIndex)
    val nextSwitch = feeder.sections.getOrNull(nextSwitchIndex)?.switchName ?: "AB-${nextSwitchIndex + 1}"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (session.completed) scadaColors.faultRed else MaterialTheme.colorScheme.primary
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${session.feederCode}: ${session.feederName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "रिले: ${session.relayFlag.code} • ${if (session.simulationMode) "सराव सिम्युलेटर मोड" else "प्रत्यक्ष फील्ड निदान"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onReset, modifier = Modifier.testTag("reset_isolation_button")) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "पुन्हा सुरू करा"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                feeder.sections.forEachIndexed { idx, sec ->
                    val bgColor: Color
                    val fgColor: Color
                    val statusTag: String
                    when {
                        session.localizedSectionIndex == idx -> {
                            bgColor = scadaColors.faultBg
                            fgColor = scadaColors.faultRed
                            statusTag = "फॉल्ट!"
                        }
                        idx in session.lowIndex..session.highIndex -> {
                            bgColor = scadaColors.voltage33kVBg
                            fgColor = scadaColors.voltage33kV
                            statusTag = "संशयित"
                        }
                        else -> {
                            bgColor = scadaColors.energizedBg
                            fgColor = scadaColors.energizedLine
                            statusTag = "निरोगी"
                        }
                    }
                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = sec.switchName,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = TechMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = fgColor
                            )
                            Text(
                                text = "वि.${idx + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = statusTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = fgColor
                            )
                        }
                    }
                }
            }

            if (!session.completed) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "पुढील कृती — पायरी ${session.steps.size + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "१) लाइनमनला $nextSwitch हा मध्यवर्ती AB स्विच उघडण्यास (OPEN) सांगा.\n२) सुरक्षिततेची खात्री करून उपकेंद्रातून ${session.feederCode} VCB वर एक ट्रायल चार्ज घ्या.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                if (session.simulationMode) {
                    Button(
                        onClick = { onRecordTrial(true) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sim_run_trial_button")
                    ) {
                        Icon(Icons.Filled.ElectricBolt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("$nextSwitch उघडून ट्रायल चार्ज घ्या (सिम्युलेट)")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRecordTrial(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scadaColors.energizedLine,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("trial_held_button")
                        ) {
                            Text(
                                text = "ट्रायल टिकला\n(फॉल्ट पुढे)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Button(
                            onClick = { onRecordTrial(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scadaColors.faultRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("trial_tripped_button")
                        ) {
                            Text(
                                text = "पुन्हा ट्रिप झाला\n(फॉल्ट मागे)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            } else {
                val locIdx = session.localizedSectionIndex ?: 0
                val locSection = feeder.sections.getOrNull(locIdx)
                Surface(
                    color = scadaColors.faultBg,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = scadaColors.faultRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "फॉल्ट विभाग निश्चित झाला! (${session.steps.size} पायऱ्यांत)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = scadaColors.faultRed
                            )
                        }
                        Text(
                            text = locSection?.name ?: "विभाग ${locIdx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (locSection != null) {
                            Text(
                                text = "AB स्विच: ${locSection.switchName} • ${locSection.poles} खांब • ${locSection.dtcCount} DTC • स्पूर: ${locSection.spurName.ifBlank { "मुख्य लाइन" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "मागील निरोगी विभागांचा पुरवठा सुरू ठेवून फक्त या भागात लाइन पेट्रोलिंग व स्पूर तपासणी करा.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = causeText,
                    onValueChange = onCauseChange,
                    label = { Text("संभाव्य / प्रत्यक्ष फॉल्ट कारण") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fault_cause_input")
                )

                OutlinedTextField(
                    value = notesText,
                    onValueChange = onNotesChange,
                    label = { Text("पेट्रोलिंग / दुरुस्ती टीप (ऐच्छिक)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = onSaveLog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_fault_log_button")
                ) {
                    Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("फॉल्ट नोंद जतन करा", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (session.steps.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "केलेल्या स्विचिंग पायऱ्या",
                    style = MaterialTheme.typography.labelLarge
                )
                session.steps.forEach { step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (step.trialResultHealthy) scadaColors.energizedLine
                                    else scadaColors.faultRed
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "पायरी ${step.stepNumber}: ${step.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FaultLogCard(
    log: FaultLog,
    onMarkRestored: () -> Unit,
    onDelete: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val isRestored = log.parsedStatus == FaultStatus.RESTORED
    val dateLabel = remember(log.createdAt) {
        val date = log.createdAt?.toDate()
        if (date != null) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(date)
        } else {
            "आत्ताच"
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isRestored) scadaColors.energizedBg else scadaColors.faultBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${log.feederCode} • ${log.parsedRelay.code}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = TechMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (isRestored) scadaColors.energizedLine else scadaColors.faultRed,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = log.parsedStatus.marathiLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRestored) scadaColors.energizedLine else scadaColors.voltage33kV
                    )
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "${log.feederName} — ${log.isolatedSection}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "कारण: ${log.faultCause} (${log.stepsTaken} पायऱ्या)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!log.notes.isNullOrBlank()) {
                Text(
                    text = "टीप: ${log.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isRestored) {
                    OutlinedButton(
                        onClick = onMarkRestored,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("restore_log_${log.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("पुरवठा पूर्ववत करा")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
