package com.example.ui.discussion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DiscussionCategory
import com.example.data.DiscussionNote
import com.example.data.FaultFindingMethod
import com.example.data.SartodiSeedData
import com.example.ui.theme.LocalScadaColors
import com.example.ui.theme.TechMonoFamily

@Composable
fun DiscussionScreen(
    discussions: List<DiscussionNote>,
    showAddDialog: Boolean,
    onDismissAddDialog: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onAddDiscussion: (String, DiscussionCategory, String, String, String) -> Unit,
    onToggleResolved: (DiscussionNote) -> Unit,
    onUpvote: (DiscussionNote) -> Unit,
    onDelete: (String) -> Unit
) {
    var selectedFeederFilter by remember { mutableStateOf("ALL") }
    var expandedMethodId by remember { mutableStateOf<String?>(SartodiSeedData.faultFindingMethods.first().id) }

    val filteredDiscussions = remember(discussions, selectedFeederFilter) {
        if (selectedFeederFilter == "ALL") discussions
        else discussions.filter { it.feederCode == selectedFeederFilter || it.feederCode == "ALL" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: Proven Fault-Finding Methods Matrix (Engineering Brainstorm Reference)
        item(key = "methods_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "फिडरवरील फॉल्ट कसा शोधावा? — प्रमुख ५ पद्धती",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "सरतोडी उपकेंद्रातील ४ फिडरसाठी सर्वात व्यावहारिक, वेगवान व सुरक्षित फॉल्ट शोध धोरणांचा तुलनात्मक अभ्यास:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(SartodiSeedData.faultFindingMethods, key = { "method_${it.id}" }) { method ->
            MethodComparisonCard(
                method = method,
                expanded = expandedMethodId == method.id,
                onToggleExpand = {
                    expandedMethodId = if (expandedMethodId == method.id) null else method.id
                }
            )
        }

        // Section 2: Interactive Team Discussion & Field Observations Board
        item(key = "discussion_board_header") {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "तांत्रिक विचार विनिमय व निरीक्षण मंच",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "फिडरनिहाय सूचना, संवेदनशील ठिकाणे व FPI/SLD सुधारणा नोंदवा",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onOpenAddDialog,
                    modifier = Modifier.testTag("inline_add_discussion_button")
                ) {
                    Icon(Icons.Filled.AddComment, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("नवीन मुद्दा")
                }
            }
        }

        item(key = "feeder_filter_strip") {
            val filters = listOf(
                "ALL" to "सर्व",
                "205" to "205 सफाळा",
                "204" to "204 DFCCIL",
                "203" to "203 नवघर",
                "201" to "201 पारगाव"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (code, label) ->
                    FilterChip(
                        selected = selectedFeederFilter == code,
                        onClick = { selectedFeederFilter = code },
                        label = { Text(label) },
                        modifier = Modifier.testTag("disc_filter_$code")
                    )
                }
            }
        }

        if (filteredDiscussions.isEmpty()) {
            item(key = "empty_discussions") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "या फिडरसाठी अद्याप विचार विनिमय नोंद नाही.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(filteredDiscussions, key = { it.id }) { note ->
                DiscussionNoteCard(
                    note = note,
                    onToggleResolved = { onToggleResolved(note) },
                    onUpvote = { onUpvote(note) },
                    onDelete = { onDelete(note.id) }
                )
            }
        }
    }

    if (showAddDialog) {
        AddDiscussionDialog(
            onDismiss = onDismissAddDialog,
            onSubmit = { feederCode, category, title, body, author ->
                onAddDiscussion(feederCode, category, title, body, author)
                onDismissAddDialog()
            }
        )
    }
}

@Composable
private fun MethodComparisonCard(
    method: FaultFindingMethod,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
            .testTag("method_card_${method.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = method.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = method.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = scadaColors.energizedBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "वेग: ${method.speedRating}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scadaColors.energizedLine,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "खर्च: ${method.costLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    HorizontalDivider()
                    Text(
                        text = "योग्य वापर: ${method.bestFor}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    method.steps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        color = scadaColors.voltage33kVBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = null,
                                tint = scadaColors.voltage33kV,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = method.practicalTip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscussionNoteCard(
    note: DiscussionNote,
    onToggleResolved: () -> Unit,
    onUpvote: () -> Unit,
    onDelete: () -> Unit
) {
    val scadaColors = LocalScadaColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (note.resolved) scadaColors.energizedLine.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        )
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (note.feederCode == "ALL") "सर्व फिडर" else note.feederCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = TechMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = note.parsedCategory.marathiLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (note.resolved) {
                    Text(
                        text = "मान्य / पूर्ण",
                        style = MaterialTheme.typography.labelSmall,
                        color = scadaColors.energizedLine
                    )
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = note.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "— ${note.authorLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onUpvote,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("upvote_note_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ThumbUp,
                            contentDescription = stringResource(R.string.cd_upvote),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${note.upvotes}", fontFamily = TechMonoFamily)
                    }
                    IconButton(
                        onClick = onToggleResolved,
                        modifier = Modifier.testTag("resolve_note_${note.id}")
                    ) {
                        Icon(
                            imageVector = if (note.resolved) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = stringResource(R.string.cd_resolve),
                            tint = if (note.resolved) scadaColors.energizedLine else MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
}

@Composable
private fun AddDiscussionDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, DiscussionCategory, String, String, String) -> Unit
) {
    var feederCode by remember { mutableStateOf("ALL") }
    var category by remember { mutableStateOf(DiscussionCategory.FAULT_METHOD) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("उपकेंद्र अभियंता") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "नवीन विचार विनिमय मुद्दा जोडा",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("फिडर निवडा", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "सर्व",
                        "205" to "205 सफाळा",
                        "204" to "204 DFCCIL",
                        "203" to "203 नवघर",
                        "201" to "201 पारगाव"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = feederCode == code,
                            onClick = { feederCode = code },
                            label = { Text(label) }
                        )
                    }
                }

                Text("विषय प्रकार", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiscussionCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.marathiLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("मुद्द्याचे शीर्षक") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discussion_title_input")
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(1000) },
                    label = { Text("सविस्तर विचार / सूचना / उपाय") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discussion_body_input")
                )

                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it.take(60) },
                    label = { Text("पदनाम / नाव") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 2 && body.trim().length >= 2) {
                        onSubmit(feederCode, category, title, body, author)
                    }
                },
                enabled = title.trim().length >= 2 && body.trim().length >= 2,
                modifier = Modifier.testTag("submit_discussion_button")
            ) {
                Text("जतन करा")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करा")
            }
        }
    )
}
