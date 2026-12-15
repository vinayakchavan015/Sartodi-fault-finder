package com.example.ui.fault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeederConfig
import com.example.domain.FaultCurrentAnalysisResult
import com.example.domain.FaultCurrentAnalyzer
import com.example.domain.SectionCurrentZone
import com.example.ui.theme.LocalScadaColors
import com.example.ui.theme.TechMonoFamily
import java.util.Locale

private data class RelayPreset(
    val label: String,
    val ir: String,
    val iy: String,
    val ib: String,
    val neutral: String,
    val rfOhms: Double
)

private val DefaultRelayPresets = listOf(
    RelayPreset("मध्यम E/F (820 A)", "820", "42", "38", "780", 2.0),
    RelayPreset("जवळचा 3-Ph (2150 A)", "2150", "2110", "2180", "20", 0.0),
    RelayPreset("दूरचा L-L (620 A)", "620", "610", "45", "15", 0.5),
    RelayPreset("झाड स्पर्श (240 A)", "260", "48", "44", "240", 6.0)
)

@Composable
fun FaultCurrentZonePanel(
    feeders: List<FeederConfig>,
    selectedFeederId: String?,
    busCouplerClosed: Boolean,
    onToggleBusCoupler: () -> Unit,
    onSelectFeeder: (String) -> Unit,
    onApplyToSldAndOpen: (FeederConfig, FaultCurrentAnalysisResult) -> Unit,
    onSaveAnalysisLog: (FeederConfig, FaultCurrentAnalysisResult) -> Unit
) {
    val scadaColors = LocalScadaColors.current
    val activeFeeder = remember(feeders, selectedFeederId) {
        feeders.firstOrNull { it.id == selectedFeederId } ?: feeders.firstOrNull()
    }

    var irText by remember { mutableStateOf("820") }
    var iyText by remember { mutableStateOf("42") }
    var ibText by remember { mutableStateOf("38") }
    var inText by remember { mutableStateOf("780") }
    var rfOhms by remember { mutableDoubleStateOf(2.0) }

    val analysis = remember(activeFeeder, irText, iyText, ibText, inText, rfOhms, busCouplerClosed) {
        activeFeeder?.let { feeder ->
            FaultCurrentAnalyzer.analyzeFaultCurrent(
                feeder = feeder,
                irAmps = irText.toDoubleOrNull() ?: 0.0,
                iyAmps = iyText.toDoubleOrNull() ?: 0.0,
                ibAmps = ibText.toDoubleOrNull() ?: 0.0,
                inAmps = inText.toDoubleOrNull() ?: 0.0,
                faultResistanceOhms = rfOhms,
                busCouplerClosed = busCouplerClosed
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Relay Fault Current Input Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "फॉल्ट करंटवरून एरिया व प्रकार शोधक",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "रिलेवरील Ir, Iy, Ib, In करंट (Amps) टाका — इम्पीडन्स तंत्राने नेमका एरिया व रिस्टोअर प्लॅन मिळवा.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Feeder Selection Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    feeders.forEach { feeder ->
                        FilterChip(
                            selected = feeder.id == activeFeeder?.id,
                            onClick = { onSelectFeeder(feeder.id) },
                            label = {
                                Text(
                                    text = "${feeder.code} (${feeder.conductor.removePrefix("ACSR ")})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("fc_feeder_chip_${feeder.code}")
                        )
                    }
                }

                // Quick Realistic Presets for instant testing
                Text(
                    text = "त्वरित नमुना चाचणी (Presets):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DefaultRelayPresets.forEachIndexed { idx, preset ->
                        AssistChip(
                            onClick = {
                                irText = preset.ir
                                iyText = preset.iy
                                ibText = preset.ib
                                inText = preset.neutral
                                rfOhms = preset.rfOhms
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("relay_preset_$idx")
                        )
                    }
                }

                // 4 Phase + Neutral Relay Current Inputs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RelayCurrentField(
                        label = "Ir (A)",
                        value = irText,
                        onValueChange = { irText = it.take(5) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_ir_amps")
                    )
                    RelayCurrentField(
                        label = "Iy (A)",
                        value = iyText,
                        onValueChange = { iyText = it.take(5) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_iy_amps")
                    )
                    RelayCurrentField(
                        label = "Ib (A)",
                        value = ibText,
                        onValueChange = { ibText = it.take(5) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_ib_amps")
                    )
                    RelayCurrentField(
                        label = "In (A)",
                        value = inText,
                        onValueChange = { inText = it.take(5) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_in_amps")
                    )
                }

                // Fault Resistance Selector (Accounts for Bolted vs Earth vs Tree arc resistance)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "फॉल्ट रोध (Rf):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        0.0 to "0Ω थेट",
                        2.0 to "2Ω सामान्य",
                        6.0 to "6Ω झाड/ओलावा"
                    ).forEach { (ohms, label) ->
                        FilterChip(
                            selected = rfOhms == ohms,
                            onClick = { rfOhms = ohms },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // 11 kV G.O. Bus Coupler State (Single 5 MVA PTR vs Parallel 2x5 MVA PTRs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "11kV Bus Coupler:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = !busCouplerClosed,
                        onClick = { if (busCouplerClosed) onToggleBusCoupler() },
                        label = { Text("OPEN (1×5 MVA)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("fc_bus_coupler_open")
                    )
                    FilterChip(
                        selected = busCouplerClosed,
                        onClick = { if (!busCouplerClosed) onToggleBusCoupler() },
                        label = { Text("CLOSED (2×5 MVA पॅरलल)", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("fc_bus_coupler_closed")
                    )
                }
            }
        }

        // 2. Live Impedance Decay Curve + Predicted Area & Fast Restoration Result
        if (activeFeeder != null && analysis != null) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, scadaColors.faultRed.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Predicted Area Header Banner
                    Surface(
                        color = scadaColors.faultBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = scadaColors.faultRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "संभाव्य फॉल्ट एरिया (${analysis.confidencePercent}% अचूकता)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scadaColors.faultRed
                                    )
                                }
                                Surface(
                                    color = scadaColors.faultRed,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${analysis.peakFaultAmps} A",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = TechMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = analysis.predictedSection?.name
                                    ?: "विभाग ${analysis.predictedSectionIndex + 1}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val kmText = String.format(Locale.US, "%.1f", analysis.estimatedDistanceKm)
                            val minKmText = String.format(Locale.US, "%.1f", analysis.minDistanceKm)
                            val maxKmText = String.format(Locale.US, "%.1f", analysis.maxDistanceKm)
                            val ctSecText = String.format(Locale.US, "%.1f", analysis.ctSecondaryAmps)
                            Text(
                                text = "अंदाजे अंतर: $kmText किमी ($minKmText–$maxKmText किमी) • खांब क्र. ${analysis.estimatedPoleFrom} ते ${analysis.estimatedPoleTo} • स्विच: ${analysis.isolatingSwitchName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = TechMonoFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "CT 200/5 (MF 40) सेकंडरी समतुल्य: $ctSecText A • ${if (analysis.busCouplerClosed) "Bus Coupler CLOSED (2×5 MVA)" else "Bus Coupler OPEN (1×5 MVA)"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = TechMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Fault Type ("कसा फॉल्ट झाला") Diagnostic Box
                    Surface(
                        color = scadaColors.voltage33kVBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = scadaColors.voltage33kV,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "कसा फॉल्ट झाला: ${analysis.detectedPattern.marathiTitle}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scadaColors.voltage33kV
                                )
                            }
                            Text(
                                text = analysis.detectedPattern.howItHappened,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "संभाव्य कारणे: ${analysis.detectedPattern.probableCauses}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Visual Impedance Decay Curve (Current vs km & Area Bands)
                    FaultCurrentCurveCanvas(
                        feeder = activeFeeder,
                        analysis = analysis
                    )

                    // Rapid Restoration Plan Box ("लवकरात लवकर रिस्टोअर")
                    Surface(
                        color = scadaColors.energizedBg,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = scadaColors.energizedLine,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (analysis.restorablePercent > 0) {
                                        "त्वरित रिस्टोअर प्लॅन: ${analysis.isolatingSwitchName} उघडा -> ${analysis.restorablePercent}% फिडर (${analysis.restorableDtcCount} DTC) त्वरित सुरू!"
                                    } else {
                                        "त्वरित तपासणी प्लॅन: उपकेंद्राजवळील विभाग १ मध्ये थेट गस्त घाला"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scadaColors.energizedLine
                                )
                            }
                            analysis.fastRestorationSteps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // One-Tap SLD Apply + Save Fault Log Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onApplyToSldAndOpen(activeFeeder, analysis) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(50.dp)
                                .testTag("apply_fault_area_to_sld_button")
                        ) {
                            Icon(Icons.Filled.AccountTree, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SLD वर एरिया दाखवा", style = MaterialTheme.typography.labelMedium)
                        }

                        FilledTonalButton(
                            onClick = { onSaveAnalysisLog(activeFeeder, analysis) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .height(50.dp)
                                .testTag("save_impedance_log_button")
                        ) {
                            Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("नोंद जतन", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 3. Pre-Calculated Fault Current -> Area Lookup Table for Operators
            SectionCurrentLookupTable(
                feeder = activeFeeder,
                zones = analysis.sectionZones,
                highlightedIndex = analysis.predictedSectionIndex,
                busCouplerClosed = analysis.busCouplerClosed
            )
        }
    }
}

@Composable
private fun RelayCurrentField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { it.isDigit() || it == '.' })
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleSmall.copy(fontFamily = TechMonoFamily),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun FaultCurrentCurveCanvas(
    feeder: FeederConfig,
    analysis: FaultCurrentAnalysisResult
) {
    val scadaColors = LocalScadaColors.current
    val textMeasurer = rememberTextMeasurer()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scadaColors.blueprintCanvas,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "फॉल्ट करंट vs अंतर वक्र (${analysis.conductorSpec.name})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scadaColors.faultRed)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${analysis.peakFaultAmps}A @ ${String.format(Locale.US, "%.1f", analysis.estimatedDistanceKm)}km",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = TechMonoFamily,
                        color = scadaColors.faultRed
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .testTag("fault_current_curve_canvas")
            ) {
                val padLeft = 42.dp.toPx()
                val padRight = 12.dp.toPx()
                val padTop = 14.dp.toPx()
                val padBottom = 26.dp.toPx()

                val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val totalKm = feeder.lengthKm.coerceAtLeast(0.5)

                val busMaxAmps = FaultCurrentAnalyzer.expectedFaultCurrentAmps(
                    spec = analysis.conductorSpec,
                    distanceKm = 0.0,
                    pattern = analysis.detectedPattern,
                    rfOhms = analysis.faultResistanceOhms,
                    busCouplerClosed = analysis.busCouplerClosed
                ).coerceAtLeast(analysis.peakFaultAmps.toDouble() * 1.1)
                val yMax = (busMaxAmps * 1.12).coerceAtLeast(500.0)

                fun xForKm(km: Double): Float = padLeft + ((km / totalKm).toFloat().coerceIn(0f, 1f) * chartW)
                fun yForAmps(amps: Double): Float = padTop + ((1.0 - (amps / yMax)).toFloat().coerceIn(0f, 1f) * chartH)

                // Draw Section Area Vertical Bands
                analysis.sectionZones.forEach { zone ->
                    val x1 = xForKm(zone.startKm)
                    val x2 = xForKm(zone.endKm)
                    val isFaultArea = zone.sectionIndex == analysis.predictedSectionIndex
                    val bandColor = when {
                        isFaultArea -> scadaColors.faultRed.copy(alpha = 0.22f)
                        zone.sectionIndex < analysis.predictedSectionIndex -> scadaColors.energizedLine.copy(alpha = 0.11f)
                        else -> Color(0xFF334155).copy(alpha = 0.15f)
                    }
                    drawRect(
                        color = bandColor,
                        topLeft = Offset(x1, padTop),
                        size = Size((x2 - x1).coerceAtLeast(1f), chartH)
                    )
                    // Vertical AB switch divider
                    drawLine(
                        color = Color(0xFF475569).copy(alpha = 0.6f),
                        start = Offset(x1, padTop),
                        end = Offset(x1, padTop + chartH),
                        strokeWidth = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    )
                    val secLabel = textMeasurer.measure(
                        text = zone.section.switchName,
                        style = TextStyle(
                            color = if (isFaultArea) scadaColors.faultRed else Color(0xFF94A3B8),
                            fontSize = 8.sp,
                            fontFamily = TechMonoFamily,
                            fontWeight = if (isFaultArea) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    drawText(
                        textLayoutResult = secLabel,
                        topLeft = Offset((x1 + x2) / 2f - secLabel.size.width / 2f, padTop + chartH + 5.dp.toPx())
                    )
                }

                // Horizontal Grid Lines & Y-Axis Labels
                val steps = 3
                for (i in 0..steps) {
                    val amps = yMax * i / steps
                    val y = yForAmps(amps)
                    drawLine(
                        color = scadaColors.blueprintGrid,
                        start = Offset(padLeft, y),
                        end = Offset(padLeft + chartW, y),
                        strokeWidth = 1f
                    )
                    val yLabel = textMeasurer.measure(
                        text = "${amps.toInt()}A",
                        style = TextStyle(
                            color = Color(0xFF94A3B8),
                            fontSize = 8.sp,
                            fontFamily = TechMonoFamily
                        )
                    )
                    drawText(
                        textLayoutResult = yLabel,
                        topLeft = Offset(2.dp.toPx(), y - yLabel.size.height / 2f)
                    )
                }

                // Draw Impedance Fault-Current Decay Curve
                val curvePath = Path()
                val samples = 40
                for (s in 0..samples) {
                    val d = totalKm * s / samples
                    val iAmps = FaultCurrentAnalyzer.expectedFaultCurrentAmps(
                        spec = analysis.conductorSpec,
                        distanceKm = d,
                        pattern = analysis.detectedPattern,
                        rfOhms = analysis.faultResistanceOhms,
                        busCouplerClosed = analysis.busCouplerClosed
                    )
                    val px = xForKm(d)
                    val py = yForAmps(iAmps)
                    if (s == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                }
                drawPath(
                    path = curvePath,
                    color = Color(0xFF38BDF8),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )

                // Draw Measured Fault Current Crosshair
                val fx = xForKm(analysis.estimatedDistanceKm)
                val fy = yForAmps(analysis.peakFaultAmps.toDouble())
                drawLine(
                    color = scadaColors.faultRed.copy(alpha = 0.7f),
                    start = Offset(padLeft, fy),
                    end = Offset(fx, fy),
                    strokeWidth = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                )
                drawLine(
                    color = scadaColors.faultRed.copy(alpha = 0.8f),
                    start = Offset(fx, fy),
                    end = Offset(fx, padTop + chartH),
                    strokeWidth = 1.8f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                )
                drawCircle(
                    color = scadaColors.faultRed.copy(alpha = 0.3f),
                    radius = 10.dp.toPx(),
                    center = Offset(fx, fy)
                )
                drawCircle(
                    color = scadaColors.faultRed,
                    radius = 4.5.dp.toPx(),
                    center = Offset(fx, fy)
                )
            }
        }
    }
}

@Composable
private fun SectionCurrentLookupTable(
    feeder: FeederConfig,
    zones: List<SectionCurrentZone>,
    highlightedIndex: Int,
    busCouplerClosed: Boolean
) {
    val scadaColors = LocalScadaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = scadaColors.voltage33kV,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${feeder.code} करंट-एरिया संदर्भ तक्ता (कंट्रोल रूम चार्ट)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "रिलेवरील फॉल्ट करंट पाहून थेट कोणता एरिया फॉल्टी आहे हे ओळखण्यासाठी तयार तक्ता:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            zones.forEach { zone ->
                val isMatch = zone.sectionIndex == highlightedIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isMatch) scadaColors.faultBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = if (isMatch) BorderStroke(1.dp, scadaColors.faultRed) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${zone.section.switchName} • ${zone.section.name}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isMatch) scadaColors.faultRed else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", zone.startKm)}–${String.format(Locale.US, "%.1f", zone.endKm)} km",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = TechMonoFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "E/F (L-G): ${zone.minEarthFaultAmps}–${zone.maxEarthFaultAmps} A",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = TechMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "3-Ph (O/C): ${zone.minThreePhaseAmps}–${zone.maxThreePhaseAmps} A",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = TechMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Text(
                text = "टीप: ही गणना सरतोडी ३३/११ kV (CODE: 284619 • ${if (busCouplerClosed) "2×5 MVA पॅरलल" else "1×5 MVA स्वतंत्र"} • CT 200/5 • Z≈7.15%) आणि ${feeder.conductor} इम्पीडन्सवर आधारित आहे.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
