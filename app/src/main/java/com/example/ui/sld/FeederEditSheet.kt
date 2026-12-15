package com.example.ui.sld

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FeederConfig
import com.example.data.FeederSection
import com.example.data.FeederType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeederEditSheet(
    feeder: FeederConfig,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        feederType: FeederType,
        conductor: String,
        lengthKm: Double,
        loadAmps: Long,
        sections: List<FeederSection>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(feeder.id) { mutableStateOf(feeder.name) }
    var selectedType by remember(feeder.id) { mutableStateOf(feeder.parsedType) }
    var conductor by remember(feeder.id) { mutableStateOf(feeder.conductor) }
    var lengthText by remember(feeder.id) { mutableStateOf(feeder.lengthKm.toString()) }
    var loadText by remember(feeder.id) { mutableStateOf(feeder.loadAmps.toString()) }

    val editableSections = remember(feeder.id) {
        mutableStateListOf<FeederSection>().apply {
            addAll(feeder.sections)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${feeder.code} फिडर SLD संपादन (तुमच्या आकृतीनुसार)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "सरतोडी उपकेंद्रातील प्रत्यक्ष फिडरचे नाव, लांबी, AB स्विच व DTC संख्या येथे बदला.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("फिडरचे नाव") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_feeder_name_input")
            )

            // Feeder Type Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FeederType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.marathiLabel, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = conductor,
                    onValueChange = { conductor = it.take(40) },
                    label = { Text("कंडक्टर") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = lengthText,
                    onValueChange = { lengthText = it },
                    label = { Text("लांबी (km)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.85f)
                )
                OutlinedTextField(
                    value = loadText,
                    onValueChange = { loadText = it },
                    label = { Text("लोड (A)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.85f)
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "विभाग व AB स्विच (${editableSections.size}/6)",
                    style = MaterialTheme.typography.titleMedium
                )
                if (editableSections.size < 6) {
                    OutlinedButton(
                        onClick = {
                            val nextIdx = editableSections.size + 1
                            editableSections.add(
                                FeederSection(
                                    name = "विभाग $nextIdx: नवीन विभाग",
                                    switchName = "AB-${feeder.code.lastOrNull() ?: '1'}$nextIdx",
                                    switchClosed = true,
                                    poles = 18L,
                                    dtcCount = 2L,
                                    spurName = "",
                                    fpiInstalled = false,
                                    faultHint = "जंपर व इन्सुलेटर तपासणी"
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("विभाग जोडा")
                    }
                }
            }

            editableSections.forEachIndexed { idx, sec ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "विभाग ${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (editableSections.size > 1) {
                                IconButton(
                                    onClick = { editableSections.removeAt(idx) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "विभाग काढा",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sec.switchName,
                                onValueChange = { v ->
                                    editableSections[idx] = sec.copy(switchName = v.take(16))
                                },
                                label = { Text("AB स्विच") },
                                singleLine = true,
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = sec.name,
                                onValueChange = { v ->
                                    editableSections[idx] = sec.copy(name = v.take(60))
                                },
                                label = { Text("विभागाचे नाव / गाव") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sec.poles.toString(),
                                onValueChange = { v ->
                                    val p = v.toLongOrNull()?.coerceIn(1L, 300L) ?: sec.poles
                                    editableSections[idx] = sec.copy(poles = p)
                                },
                                label = { Text("खांब") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.3f)
                            )
                            OutlinedTextField(
                                value = sec.dtcCount.toString(),
                                onValueChange = { v ->
                                    val d = v.toLongOrNull()?.coerceIn(0L, 50L) ?: sec.dtcCount
                                    editableSections[idx] = sec.copy(dtcCount = d)
                                },
                                label = { Text("DTC") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.3f)
                            )
                            OutlinedTextField(
                                value = sec.spurName,
                                onValueChange = { v ->
                                    editableSections[idx] = sec.copy(spurName = v.take(50))
                                },
                                label = { Text("स्पूर / टॅपिंग") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = sec.fpiInstalled,
                                onCheckedChange = { checked ->
                                    editableSections[idx] = sec.copy(fpiInstalled = checked)
                                }
                            )
                            Text(
                                text = "या विभागात FPI (Fault Passage Indicator) बसवलेले आहे",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("रद्द करा")
                }
                Button(
                    onClick = {
                        val parsedKm = lengthText.toDoubleOrNull()?.coerceIn(0.1, 50.0) ?: feeder.lengthKm
                        val parsedLoad = loadText.toLongOrNull()?.coerceIn(0L, 400L) ?: feeder.loadAmps
                        if (name.isNotBlank() && conductor.isNotBlank() && editableSections.isNotEmpty()) {
                            onSave(
                                name.trim(),
                                selectedType,
                                conductor.trim(),
                                parsedKm,
                                parsedLoad,
                                editableSections.toList()
                            )
                        }
                    },
                    enabled = name.isNotBlank() && conductor.isNotBlank() && editableSections.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_feeder_topology_button")
                ) {
                    Text("SLD जतन करा")
                }
            }
        }
    }
}
