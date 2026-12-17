package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings

@Composable
fun AddPlotPresetDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String
    ) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var tehsil by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var khewat by remember { mutableStateOf("") }
    var khasra by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }

    val canSave = label.isNotBlank() || village.isNotBlank() || khewat.isNotBlank() || khasra.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.addPresetButton,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(strings.presetLabelHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_label_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(strings.districtLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tehsil,
                        onValueChange = { tehsil = it },
                        label = { Text(strings.tehsilLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = village,
                    onValueChange = { village = it },
                    label = { Text(strings.villageLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_village_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = khewat,
                        onValueChange = { khewat = it },
                        label = { Text(strings.khewatLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preset_khewat_input")
                    )
                    OutlinedTextField(
                        value = khasra,
                        onValueChange = { khasra = it },
                        label = { Text(strings.khasraLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preset_khasra_input")
                    )
                }
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text(strings.ownerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(label, district, tehsil, village, khewat, khasra, owner)
                },
                enabled = canSave,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .testTag("save_preset_confirm")
            ) {
                Text(strings.addPresetButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}
