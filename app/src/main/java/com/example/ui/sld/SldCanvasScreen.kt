package com.example.ui.sld

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FeederConfig
import com.example.data.FeederSection
import com.example.data.FeederType
import com.example.data.RelayFlag
import com.example.ui.theme.LocalScadaColors
import com.example.ui.theme.TechMonoFamily

@Composable
fun SldCanvasScreen(
    feeders: List<FeederConfig>,
    selectedFeederId: String?,
    busCouplerClosed: Boolean,
    onToggleBusCoupler: () -> Unit,
    onSelectFeeder: (String?) -> Unit,
    onToggleVcb: (FeederConfig) -> Unit,
    onToggleAbSwitch: (FeederConfig, Int) -> Unit,
    onInjectOrClearFault: (FeederConfig, Int, RelayFlag) -> Unit,
    onEditTopology: (String, String, FeederType, String, Double, Long, List<FeederSection>) -> Unit,
    onLaunchFaultLocator: (FeederConfig) -> Unit
) {
    val scadaColors = LocalScadaColors.current
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var editingFeeder by remember { mutableStateOf<FeederConfig?>(null) }

    val selectedFeeder = remember(feeders, selectedFeederId) {
        feeders.firstOrNull { it.id == selectedFeederId } ?: feeders.firstOrNull()
    }

    val totalLoad = remember(feeders) { feeders.sumOf { if (it.vcbClosed) it.loadAmps else 0L } }
    val activeCount = remember(feeders) { feeders.count { it.vcbClosed } }
    val faultCount = remember(feeders) { feeders.count { it.hasActiveFault } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Substation Live Summary Banner
        item(key = "substation_summary") {
            SubstationTelemetryCard(
                totalLoadAmps = totalLoad,
                activeFeeders = activeCount,
                totalFeeders = feeders.size,
                faultedFeeders = faultCount,
                busCouplerClosed = busCouplerClosed,
                onToggleBusCoupler = onToggleBusCoupler
            )
        }

        // 2. Interactive 4-Feeder Single Line Diagram (Canvas)
        item(key = "sld_canvas_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = scadaColors.blueprintCanvas),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "सरतोडी ३३/११ kV सिंगल लाईन डायग्राम (SLD)",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "तपशील पाहण्यासाठी आकृतीतील कोणत्याही फिडरवर टॅप करा",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.85f) },
                                modifier = Modifier.testTag("sld_zoom_out")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ZoomOut,
                                    contentDescription = stringResource(R.string.cd_zoom_out),
                                    tint = Color(0xFFCBD5E1)
                                )
                            }
                            IconButton(
                                onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(1.45f) },
                                modifier = Modifier.testTag("sld_zoom_in")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ZoomIn,
                                    contentDescription = stringResource(R.string.cd_zoom_in),
                                    tint = Color(0xFFCBD5E1)
                                )
                            }
                            IconButton(
                                onClick = { zoomScale = 1f },
                                modifier = Modifier.testTag("sld_zoom_reset")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_reset_view),
                                    tint = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    SubstationSldBlueprintCanvas(
                        feeders = feeders,
                        selectedFeederId = selectedFeeder?.id,
                        busCouplerClosed = busCouplerClosed,
                        zoomScale = zoomScale,
                        onFeederTapped = { tapped -> onSelectFeeder(tapped.id) }
                    )

                    // Compact SLD Legend Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF070C15))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SldLegendDot(color = scadaColors.voltage33kV, label = "33 kV इनकमिंग")
                        SldLegendDot(color = scadaColors.energizedLine, label = "11 kV चालू (Live)")
                        SldLegendDot(color = scadaColors.deenergizedLine, label = "विलग / बंद (Open)")
                        SldLegendDot(color = scadaColors.faultRed, label = "फॉल्ट / ट्रिप")
                    }
                }
            }
        }

        // 3. Feeder Selector Chips (F1..F4)
        item(key = "feeder_selector") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                feeders.forEach { feeder ->
                    val selected = feeder.id == selectedFeeder?.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFeeder(feeder.id) },
                        label = {
                            Text(
                                text = "${feeder.code} • ${shortFeederBayLabel(feeder)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            feeder.hasActiveFault -> scadaColors.faultRed
                                            feeder.vcbClosed -> scadaColors.energizedLine
                                            else -> scadaColors.deenergizedLine
                                        }
                                    )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("feeder_chip_${feeder.code}")
                    )
                }
            }
        }

        // 4. Selected Feeder Control Panel & Section-by-Section SLD Controls
        if (selectedFeeder != null) {
            item(key = "selected_feeder_header_${selectedFeeder.id}") {
                SelectedFeederControlCard(
                    feeder = selectedFeeder,
                    onToggleVcb = { onToggleVcb(selectedFeeder) },
                    onEditClick = { editingFeeder = selectedFeeder },
                    onLaunchFaultLocator = { onLaunchFaultLocator(selectedFeeder) },
                    onClearFault = { onInjectOrClearFault(selectedFeeder, -1, RelayFlag.NORMAL) }
                )
            }

            itemsIndexed(
                items = selectedFeeder.sections,
                key = { idx, sec -> "${selectedFeeder.id}_sec_${idx}_${sec.switchName}" }
            ) { index, section ->
                val isEnergized = selectedFeeder.isSectionEnergized(index)
                val isFaulted = selectedFeeder.faultSectionIndex.toInt() == index
                FeederSectionControlCard(
                    index = index,
                    section = section,
                    isEnergized = isEnergized,
                    isFaulted = isFaulted,
                    relayFlag = selectedFeeder.parsedRelay,
                    onToggleSwitch = { onToggleAbSwitch(selectedFeeder, index) },
                    onSimulateFault = { flag ->
                        onInjectOrClearFault(selectedFeeder, index, flag)
                    },
                    onClearFault = {
                        onInjectOrClearFault(selectedFeeder, -1, RelayFlag.NORMAL)
                    }
                )
            }
        }
    }

    editingFeeder?.let { feederToEdit ->
        FeederEditSheet(
            feeder = feederToEdit,
            onDismiss = { editingFeeder = null },
            onSave = { name, type, conductor, km, amps, sections ->
                onEditTopology(feederToEdit.id, name, type, conductor, km, amps, sections)
                editingFeeder = null
            }
        )
    }
}

@Composable
private fun SubstationTelemetryCard(
    totalLoadAmps: Long,
    activeFeeders: Int,
    totalFeeders: Int,
    faultedFeeders: Int,
    busCouplerClosed: Boolean,
    onToggleBusCoupler: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryStat(
                    label = "पॉवर ट्रान्सफॉर्मर",
                    value = "2×5 MVA",
                    sub = "T/F-1 • T/F-2 (ONAN)",
                    accent = scadaColors.voltage33kV
                )
                TelemetryStat(
                    label = "एकूण भार",
                    value = "$totalLoadAmps A",
                    sub = "$activeFeeders/$totalFeeders फिडर चालू",
                    accent = scadaColors.energizedLine
                )
                TelemetryStat(
                    label = "फॉल्ट स्थिती",
                    value = if (faultedFeeders == 0) "सामान्य" else "$faultedFeeders ट्रिप",
                    sub = if (faultedFeeders == 0) "सर्व सुरक्षित" else "तपास आवश्यक",
                    accent = if (faultedFeeders == 0) scadaColors.energizedLine else scadaColors.faultRed
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "11 kV G.O. Bus Coupler (Bus-1 ↔ Bus-2)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (busCouplerClosed) "पॅरलल 2×5 MVA • फॉल्ट करंट ~१.६× अधिक"
                        else "स्वतंत्र बस (T/F-1: 205/204 • T/F-2: 203/201)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (busCouplerClosed) MaterialTheme.colorScheme.primaryContainer else scadaColors.voltage33kVBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleBusCoupler() }
                        .testTag("bus_coupler_toggle")
                ) {
                    Text(
                        text = if (busCouplerClosed) "CLOSED" else "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = TechMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (busCouplerClosed) MaterialTheme.colorScheme.onPrimaryContainer else scadaColors.voltage33kV,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                    )
                }
            }

            Text(
                text = "CODE: 284619 • 33kV सफाळे मेन (CT 200/1) • 63kVA Aux DTC • Cap Bank L/R: OFF",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = TechMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TelemetryStat(
    label: String,
    value: String,
    sub: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = TechMonoFamily,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubstationSldBlueprintCanvas(
    feeders: List<FeederConfig>,
    selectedFeederId: String?,
    busCouplerClosed: Boolean,
    zoomScale: Float,
    onFeederTapped: (FeederConfig) -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val textMeasurer = rememberTextMeasurer()

    val pulseTransition = rememberInfiniteTransition(label = "fault_pulse")
    val faultPulse by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val canvasHeight = (450f * zoomScale).dp
    val canvasMinWidth = (390f * zoomScale).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Canvas(
            modifier = Modifier
                .width(canvasMinWidth.coerceAtLeast(390.dp))
                .height(canvasHeight)
                .testTag("sld_blueprint_canvas")
                .pointerInput(feeders) {
                    detectTapGestures { tapOffset ->
                        if (feeders.isEmpty()) return@detectTapGestures
                        val colWidth = size.width.toFloat() / feeders.size.toFloat()
                        val tappedIndex = (tapOffset.x / colWidth).toInt()
                            .coerceIn(0, feeders.lastIndex)
                        onFeederTapped(feeders[tappedIndex])
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // 1. Subtle Blueprint Grid
            val gridStep = 24.dp.toPx()
            var gx = 0f
            while (gx < w) {
                drawLine(
                    color = scadaColors.blueprintGrid,
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
                gx += gridStep
            }
            var gy = 0f
            while (gy < h) {
                drawLine(
                    color = scadaColors.blueprintGrid,
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
                gy += gridStep
            }

            val busLeft = w * 0.06f
            val busRight = w * 0.94f
            val centerX = w * 0.50f
            val ptr1X = w * 0.28f
            val ptr2X = w * 0.72f

            val y33Top = h * 0.03f
            val y33Bus = h * 0.115f
            val yPtrCenter = h * 0.225f
            val y11Bus = h * 0.345f
            val ptrRadius = (h * 0.033f).coerceIn(11f, 19f)

            // 2. 33 kV Spare Incomer (OPEN) + 33 kV Saphale Main Incomer (CT 200/1)
            val spareX = w * 0.22f
            val mainIncX = w * 0.70f
            drawLine(
                color = scadaColors.deenergizedLine,
                start = Offset(spareX, y33Top),
                end = Offset(spareX, y33Bus - 8.dp.toPx()),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
            )
            val spareLabel = textMeasurer.measure(
                text = "33kV SPARE (OPEN)",
                style = TextStyle(
                    color = Color(0xFF94A3B8),
                    fontSize = 8.sp,
                    fontFamily = TechMonoFamily
                )
            )
            drawText(spareLabel, topLeft = Offset(busLeft, y33Top))

            drawLine(
                color = scadaColors.voltage33kV,
                start = Offset(mainIncX, y33Top),
                end = Offset(mainIncX, y33Bus),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            val incomingLabel = textMeasurer.measure(
                text = "33kV सफाळे मेन (200/1)",
                style = TextStyle(
                    color = scadaColors.voltage33kV,
                    fontSize = 8.5.sp,
                    fontFamily = TechMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = incomingLabel,
                topLeft = Offset((mainIncX - incomingLabel.size.width * 0.55f).coerceAtLeast(w * 0.44f), y33Top)
            )

            // 3. 33 kV Main Common Busbar (T/F-1 & T/F-2 Common)
            drawLine(
                color = scadaColors.voltage33kV,
                start = Offset(w * 0.14f, y33Bus),
                end = Offset(w * 0.86f, y33Bus),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            val bus33Label = textMeasurer.measure(
                text = "33 kV MAIN BUSBAR (T/F-1 & T/F-2)",
                style = TextStyle(
                    color = scadaColors.voltage33kV,
                    fontSize = 8.sp,
                    fontFamily = TechMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = bus33Label,
                topLeft = Offset(centerX - bus33Label.size.width / 2f, y33Bus - 13.dp.toPx())
            )

            // 4. Dual 5 MVA Power Transformers (T/F-1 Left, T/F-2 Right)
            fun drawPtrUnit(px: Float, title: String, ctInfo: String, labelOnLeft: Boolean) {
                // HV drop from 33 kV bus to PTR
                drawLine(
                    color = scadaColors.voltage33kV,
                    start = Offset(px, y33Bus),
                    end = Offset(px, yPtrCenter - ptrRadius * 1.4f),
                    strokeWidth = 3.2f
                )
                // 33 kV VCB mini box
                val hvVcbY = (y33Bus + yPtrCenter - ptrRadius * 1.4f) / 2f
                drawRect(
                    color = scadaColors.energizedLine,
                    topLeft = Offset(px - 5.dp.toPx(), hvVcbY - 4.dp.toPx()),
                    size = Size(10.dp.toPx(), 8.dp.toPx())
                )
                // Overlapping IEC PTR circles
                drawCircle(
                    color = scadaColors.voltage33kV,
                    radius = ptrRadius,
                    center = Offset(px, yPtrCenter - ptrRadius * 0.42f),
                    style = Stroke(width = 3f)
                )
                drawCircle(
                    color = scadaColors.energizedLine,
                    radius = ptrRadius,
                    center = Offset(px, yPtrCenter + ptrRadius * 0.48f),
                    style = Stroke(width = 3f)
                )
                // LV drop to 11 kV Bus Section
                drawLine(
                    color = scadaColors.energizedLine,
                    start = Offset(px, yPtrCenter + ptrRadius * 1.48f),
                    end = Offset(px, y11Bus),
                    strokeWidth = 3.5f
                )
                // LV VCB mini box
                val lvVcbY = (yPtrCenter + ptrRadius * 1.48f + y11Bus) / 2f
                drawRect(
                    color = scadaColors.energizedLine,
                    topLeft = Offset(px - 5.dp.toPx(), lvVcbY - 4.dp.toPx()),
                    size = Size(10.dp.toPx(), 8.dp.toPx())
                )
                val ptrText = textMeasurer.measure(
                    text = "$title\n$ctInfo",
                    style = TextStyle(
                        color = Color(0xFFE2E8F0),
                        fontSize = 8.sp,
                        fontFamily = TechMonoFamily,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                val tx = if (labelOnLeft) {
                    (px - ptrRadius - ptrText.size.width - 6.dp.toPx()).coerceAtLeast(busLeft)
                } else {
                    (px + ptrRadius + 6.dp.toPx()).coerceAtMost(w - ptrText.size.width - 4.dp.toPx())
                }
                drawText(ptrText, topLeft = Offset(tx, yPtrCenter - ptrText.size.height / 2f))
            }

            drawPtrUnit(ptr1X, "5MVA T/F-1", "LV1 400/5", labelOnLeft = true)
            drawPtrUnit(ptr2X, "5MVA T/F-2", "LV2 300/5", labelOnLeft = false)

            // 5. Split 11 kV Bus Section-1 (LV-1) & Section-2 (LV-2) + 11 kV G.O. Bus Coupler
            val couplerGap = 18.dp.toPx()
            val bus1Right = centerX - couplerGap
            val bus2Left = centerX + couplerGap
            val busCyan = Color(0xFF38BDF8)

            drawLine(
                color = busCyan,
                start = Offset(busLeft, y11Bus),
                end = Offset(bus1Right, y11Bus),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = busCyan,
                start = Offset(bus2Left, y11Bus),
                end = Offset(busRight, y11Bus),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )

            // 11 kV G.O. Bus Coupler Switch in center
            drawCircle(color = busCyan, radius = 3.5f, center = Offset(bus1Right, y11Bus))
            drawCircle(color = busCyan, radius = 3.5f, center = Offset(bus2Left, y11Bus))
            if (busCouplerClosed) {
                drawLine(
                    color = busCyan,
                    start = Offset(bus1Right, y11Bus),
                    end = Offset(bus2Left, y11Bus),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            } else {
                // Open knife blade angled upward in amber
                drawLine(
                    color = scadaColors.voltage33kV,
                    start = Offset(bus1Right, y11Bus),
                    end = Offset(bus2Left - 3.dp.toPx(), y11Bus - 10.dp.toPx()),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            val bus1Lbl = textMeasurer.measure(
                text = "11kV BUS-1 (LV-1)",
                style = TextStyle(color = busCyan, fontSize = 8.sp, fontFamily = TechMonoFamily, fontWeight = FontWeight.Bold)
            )
            drawText(bus1Lbl, topLeft = Offset(busLeft, y11Bus - 14.dp.toPx()))

            val bus2Lbl = textMeasurer.measure(
                text = "11kV BUS-2 (LV-2)",
                style = TextStyle(color = busCyan, fontSize = 8.sp, fontFamily = TechMonoFamily, fontWeight = FontWeight.Bold)
            )
            drawText(bus2Lbl, topLeft = Offset(busRight - bus2Lbl.size.width, y11Bus - 14.dp.toPx()))

            val couplerLbl = textMeasurer.measure(
                text = if (busCouplerClosed) "COUPLER:ON" else "COUPLER:OPEN",
                style = TextStyle(
                    color = if (busCouplerClosed) busCyan else scadaColors.voltage33kV,
                    fontSize = 7.5.sp,
                    fontFamily = TechMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(couplerLbl, topLeft = Offset(centerX - couplerLbl.size.width / 2f, y11Bus - 24.dp.toPx()))

            // 6. Four Official Outgoing 11 kV Feeders (Bus-1: 205, 204 | Bus-2: 203, 201)
            if (feeders.isEmpty()) return@Canvas
            val count = feeders.size
            val colSpan = (busRight - busLeft) / count.toFloat()

            feeders.forEachIndexed { fIdx, feeder ->
                val fx = busLeft + colSpan * (fIdx + 0.5f)
                val isSelected = feeder.id == selectedFeederId
                val hasUgCable = feeder.baySpec?.hasUgCableCubicle == true

                // Selection highlight column halo
                if (isSelected) {
                    drawRoundRect(
                        color = busCyan.copy(alpha = 0.11f),
                        topLeft = Offset(fx - colSpan * 0.45f, y11Bus + 6.dp.toPx()),
                        size = Size(colSpan * 0.90f, h - y11Bus - 12.dp.toPx()),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                    drawRoundRect(
                        color = busCyan.copy(alpha = 0.45f),
                        topLeft = Offset(fx - colSpan * 0.45f, y11Bus + 6.dp.toPx()),
                        size = Size(colSpan * 0.90f, h - y11Bus - 12.dp.toPx()),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 1.5f)
                    )
                }

                // Busbar tap node
                drawCircle(
                    color = busCyan,
                    radius = 4.2f,
                    center = Offset(fx, y11Bus)
                )

                val vcbTop = y11Bus + h * 0.036f
                val vcbSize = (h * 0.04f).coerceIn(13f, 20f)
                val vcbColor = when {
                    feeder.hasActiveFault -> scadaColors.faultRed
                    feeder.vcbClosed -> scadaColors.energizedLine
                    else -> scadaColors.deenergizedLine
                }

                // Busbar to VCB line
                drawLine(
                    color = busCyan,
                    start = Offset(fx, y11Bus),
                    end = Offset(fx, vcbTop),
                    strokeWidth = 2.8f
                )

                // VCB Symbol Box
                drawRect(
                    color = if (feeder.vcbClosed) vcbColor.copy(alpha = 0.25f) else Color(0xFF0B1320),
                    topLeft = Offset(fx - vcbSize / 2f, vcbTop),
                    size = Size(vcbSize, vcbSize)
                )
                drawRect(
                    color = vcbColor,
                    topLeft = Offset(fx - vcbSize / 2f, vcbTop),
                    size = Size(vcbSize, vcbSize),
                    style = Stroke(width = 2.4f)
                )
                if (!feeder.vcbClosed) {
                    drawLine(
                        color = vcbColor,
                        start = Offset(fx - vcbSize * 0.3f, vcbTop + vcbSize * 0.3f),
                        end = Offset(fx + vcbSize * 0.3f, vcbTop + vcbSize * 0.7f),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = vcbColor,
                        start = Offset(fx + vcbSize * 0.3f, vcbTop + vcbSize * 0.3f),
                        end = Offset(fx - vcbSize * 0.3f, vcbTop + vcbSize * 0.7f),
                        strokeWidth = 2f
                    )
                }

                // Feeder Bay Code & Amps Header (205, 204, 203, 201)
                val codeText = textMeasurer.measure(
                    text = "${feeder.code} (${if (feeder.vcbClosed) "${feeder.loadAmps}A" else "OFF"})",
                    style = TextStyle(
                        color = if (feeder.hasActiveFault) scadaColors.faultRed else Color.White,
                        fontSize = 9.sp,
                        fontFamily = TechMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = codeText,
                    topLeft = Offset(fx - codeText.size.width / 2f, vcbTop + vcbSize + 3.dp.toPx())
                )

                // Bay 204 UG Cable + Metering Cubicle visual indicator
                var sectionsStartY = vcbTop + vcbSize + 20.dp.toPx()
                if (hasUgCable) {
                    val ugTop = sectionsStartY
                    val ugBadgeW = 54.dp.toPx()
                    val ugBadgeH = 14.dp.toPx()
                    drawRoundRect(
                        color = scadaColors.voltage33kV.copy(alpha = 0.22f),
                        topLeft = Offset(fx - ugBadgeW / 2f, ugTop),
                        size = Size(ugBadgeW, ugBadgeH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = scadaColors.voltage33kV,
                        topLeft = Offset(fx - ugBadgeW / 2f, ugTop),
                        size = Size(ugBadgeW, ugBadgeH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.2f)
                    )
                    val ugLbl = textMeasurer.measure(
                        text = "UG CABLE",
                        style = TextStyle(
                            color = scadaColors.voltage33kV,
                            fontSize = 7.sp,
                            fontFamily = TechMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    drawText(
                        textLayoutResult = ugLbl,
                        topLeft = Offset(fx - ugLbl.size.width / 2f, ugTop + 2.dp.toPx())
                    )
                    sectionsStartY = ugTop + ugBadgeH + 6.dp.toPx()
                }

                // Draw Sections + AB Switches + DTC dots vertically down the bay
                val sectionsEndY = h - 28.dp.toPx()
                val sectionList = feeder.sections
                val secCount = sectionList.size.coerceAtLeast(1)
                val segHeight = (sectionsEndY - sectionsStartY) / secCount.toFloat()

                sectionList.forEachIndexed { sIdx, sec ->
                    val segTop = sectionsStartY + sIdx * segHeight
                    val segBottom = segTop + segHeight
                    val energized = feeder.isSectionEnergized(sIdx)
                    val faulted = feeder.faultSectionIndex.toInt() == sIdx

                    val segColor = when {
                        faulted -> scadaColors.faultRed.copy(alpha = faultPulse)
                        energized -> scadaColors.energizedLine
                        else -> scadaColors.deenergizedLine
                    }

                    // AB Switch symbol at top of each section
                    val swGap = 9.dp.toPx()
                    drawCircle(color = segColor, radius = 3f, center = Offset(fx, segTop))
                    drawCircle(color = segColor, radius = 3f, center = Offset(fx, segTop + swGap))
                    if (sec.switchClosed) {
                        drawLine(
                            color = segColor,
                            start = Offset(fx, segTop),
                            end = Offset(fx, segTop + swGap),
                            strokeWidth = 3f
                        )
                    } else {
                        drawLine(
                            color = scadaColors.voltage33kV,
                            start = Offset(fx, segTop + swGap),
                            end = Offset(fx + 8.dp.toPx(), segTop + 1.dp.toPx()),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                    }

                    // AB Switch Label
                    val abLabel = textMeasurer.measure(
                        text = sec.switchName.take(9),
                        style = TextStyle(
                            color = if (sec.switchClosed) Color(0xFF94A3B8) else scadaColors.voltage33kV,
                            fontSize = 7.5.sp,
                            fontFamily = TechMonoFamily
                        )
                    )
                    drawText(
                        textLayoutResult = abLabel,
                        topLeft = Offset(fx + 8.dp.toPx(), segTop - 2.dp.toPx())
                    )

                    // Main Section Conductor Line
                    drawLine(
                        color = segColor,
                        start = Offset(fx, segTop + swGap),
                        end = Offset(fx, segBottom),
                        strokeWidth = if (faulted) 4.8f else 3f,
                        pathEffect = if (!energized && !faulted) {
                            PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        } else null
                    )

                    // Small Spur / DTC branch tick to the left
                    val midY = (segTop + swGap + segBottom) / 2f
                    drawLine(
                        color = segColor.copy(alpha = 0.85f),
                        start = Offset(fx, midY),
                        end = Offset(fx - 12.dp.toPx(), midY),
                        strokeWidth = 1.8f
                    )
                    drawCircle(
                        color = segColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(fx - 15.dp.toPx(), midY),
                        style = Stroke(width = 1.6f)
                    )

                    // FPI indicator dot if installed
                    if (sec.fpiInstalled) {
                        val fpiLit = faulted || (feeder.faultSectionIndex > sIdx && feeder.hasActiveFault)
                        drawCircle(
                            color = if (fpiLit) scadaColors.faultRed else busCyan,
                            radius = 3.2.dp.toPx(),
                            center = Offset(fx + 7.dp.toPx(), midY)
                        )
                    }

                    // Fault Lightning Symbol if faulted
                    if (faulted) {
                        val boltPath = Path().apply {
                            moveTo(fx + 15.dp.toPx(), midY - 8.dp.toPx())
                            lineTo(fx + 9.dp.toPx(), midY + 1.dp.toPx())
                            lineTo(fx + 14.dp.toPx(), midY + 1.dp.toPx())
                            lineTo(fx + 10.dp.toPx(), midY + 9.dp.toPx())
                            lineTo(fx + 20.dp.toPx(), midY - 2.dp.toPx())
                            lineTo(fx + 14.dp.toPx(), midY - 2.dp.toPx())
                            close()
                        }
                        drawPath(path = boltPath, color = scadaColors.faultRed)
                    }
                }

                // Bottom Official Feeder Name Label
                val shortLabel = textMeasurer.measure(
                    text = shortFeederBayLabel(feeder),
                    style = TextStyle(
                        color = if (isSelected) busCyan else Color(0xFFCBD5E1),
                        fontSize = 8.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                )
                drawText(
                    textLayoutResult = shortLabel,
                    topLeft = Offset(fx - shortLabel.size.width / 2f, h - 20.dp.toPx())
                )
            }
        }
    }
}

private fun shortFeederBayLabel(feeder: FeederConfig): String = when (feeder.code) {
    "205" -> "सफाळा"
    "204" -> "DFCCIL"
    "203" -> "नवघर"
    "201" -> "पारगाव"
    else -> feeder.parsedType.marathiLabel.take(8)
}

@Composable
private fun SldLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1)
        )
    }
}

@Composable
private fun SelectedFeederControlCard(
    feeder: FeederConfig,
    onToggleVcb: () -> Unit,
    onEditClick: () -> Unit,
    onLaunchFaultLocator: () -> Unit,
    onClearFault: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val statusColor by animateColorAsState(
        targetValue = when {
            feeder.hasActiveFault -> scadaColors.faultRed
            feeder.vcbClosed -> scadaColors.energizedLine
            else -> scadaColors.deenergizedLine
        },
        label = "feeder_status_color"
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.45f))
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = feeder.code,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = TechMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = feeder.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${feeder.conductor} • ${feeder.lengthKm} किमी • ${feeder.totalPoles} खांब • ${feeder.totalDtcCount} DTC",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_feeder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.cd_edit_feeder),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Official Sartodi SLD Bay Nameplate Metadata Strip
            feeder.baySpec?.let { spec ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${spec.ptrLabel} • CT ${spec.ctRatio} • MF: ${spec.mf} • Meter: ${spec.meterSerial}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = TechMonoFamily,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = spec.bypassInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // VCB Breaker Switch Row
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "11 kV VCB ब्रेकर",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (feeder.vcbClosed) "चालू (CLOSED) • ${feeder.loadAmps} A"
                                else "बंद (OPEN) • रिले: ${feeder.parsedRelay.marathiLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor
                            )
                        }
                    }

                    Switch(
                        checked = feeder.vcbClosed,
                        onCheckedChange = { onToggleVcb() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = scadaColors.energizedLine
                        ),
                        modifier = Modifier.testTag("vcb_toggle_switch")
                    )
                }
            }

            // Active Fault Alert Strip if Faulted
            if (feeder.hasActiveFault) {
                Surface(
                    color = scadaColors.faultBg,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = scadaColors.faultRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "रिले ट्रिप (${feeder.parsedRelay.code}): ${feeder.parsedRelay.diagnosticHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onClearFault,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("clear_feeder_fault_button")
                        ) {
                            Text("रिसेट", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Primary Action Row: Launch Split-Half Fault Locator + Edit SLD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onLaunchFaultLocator,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("launch_fault_locator_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Troubleshoot,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("फॉल्ट शोध सुरू करा", style = MaterialTheme.typography.labelLarge)
                }

                FilledTonalButton(
                    onClick = onEditClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("संपादन", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FeederSectionControlCard(
    index: Int,
    section: FeederSection,
    isEnergized: Boolean,
    isFaulted: Boolean,
    relayFlag: RelayFlag,
    onToggleSwitch: () -> Unit,
    onSimulateFault: (RelayFlag) -> Unit,
    onClearFault: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val accent = when {
        isFaulted -> scadaColors.faultRed
        isEnergized -> scadaColors.energizedLine
        else -> scadaColors.deenergizedLine
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFaulted) 1.5.dp else 1.dp,
            color = accent.copy(alpha = if (isFaulted) 0.8f else 0.25f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = section.switchName,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = TechMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = section.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${section.poles} खांब • ${section.dtcCount} DTC • स्पूर: ${section.spurName.ifBlank { "नाही" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // AB Switch Toggle Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (section.switchClosed) scadaColors.energizedBg else scadaColors.voltage33kVBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleSwitch() }
                        .testTag("ab_switch_toggle_$index")
                ) {
                    Text(
                        text = if (section.switchClosed) "CLOSED" else "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = TechMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (section.switchClosed) scadaColors.energizedLine else scadaColors.voltage33kV,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (section.fpiInstalled) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sensors,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "FPI बसवलेले",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (section.faultHint.isNotBlank()) {
                    Text(
                        text = "तपासणी: ${section.faultHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFaulted) {
                    Icon(
                        imageVector = Icons.Filled.ElectricBolt,
                        contentDescription = null,
                        tint = scadaColors.faultRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "सक्रिय ${relayFlag.code} फॉल्ट येथे आहे!",
                        style = MaterialTheme.typography.labelMedium,
                        color = scadaColors.faultRed,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onClearFault,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = scadaColors.energizedBg,
                            contentColor = scadaColors.energizedLine
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("दुरुस्त", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Text(
                        text = "फॉल्ट सिम्युलेशन:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { onSimulateFault(RelayFlag.EF) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("sim_ef_section_$index")
                    ) {
                        Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("E/F", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { onSimulateFault(RelayFlag.OC) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("sim_oc_section_$index")
                    ) {
                        Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("O/C", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
