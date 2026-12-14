package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MutedSubtitleText
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold

private val PresetTriggers = listOf(
    "Dizzy / Lightheaded",
    "Stood Up",
    "Overheated / Hot",
    "Fatigue / Brain Fog",
    "Heart Racing",
    "Hydrated / Salt",
    "Compression On",
    "Medications Taken"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriggerModalSheet(
    onDismiss: () -> Unit,
    onSaveTrigger: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customNote by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "Mark Trigger / Symptom",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Drops a yellow triangle marker onto your graphs, local Room DB, and CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlateText
                )
            }

            // 2-Column Preset Grid (matching potspod.html + 2 bonus POTS presets)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetTriggers.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElevatedSurface)
                                    .border(1.dp, SurfaceStroke, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSaveTrigger(preset)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MutedSubtitleText
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = customNote,
                onValueChange = { customNote = it },
                placeholder = { Text("Or type custom trigger / symptom note…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_trigger_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (customNote.isNotBlank()) {
                            onSaveTrigger(customNote.trim())
                            onDismiss()
                        }
                    },
                    enabled = customNote.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TriggerGold,
                        contentColor = Color(0xFF0F172A)
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("save_custom_trigger_button")
                ) {
                    Text("Save Marker")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
