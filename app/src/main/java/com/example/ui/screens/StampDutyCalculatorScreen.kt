package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.utilities.BighaBasis
import com.example.data.utilities.BuyerCategory
import com.example.data.utilities.LandUnit
import com.example.data.utilities.LandUtilities
import com.example.data.utilities.LinearUnit
import com.example.data.utilities.LocalityType
import com.example.data.utilities.PlotShapeInput
import com.example.data.utilities.RateVerificationStatus
import com.example.i18n.AppStrings
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampDutyCalculatorScreen(
    strings: AppStrings,
    onClose: () -> Unit,
    onLookupCollectorRates: () -> Unit
) {
    var activeSection by remember { mutableIntStateOf(0) } // 0 = Stamp Duty, 1 = Land Converter, 2 = Rough Area

    // Stamp Duty state
    var propertyValueText by remember { mutableStateOf("") }
    var areaText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var customRateText by remember { mutableStateOf("") }
    var extraFeesText by remember { mutableStateOf("") }
    var locality by remember { mutableStateOf(LocalityType.URBAN) }
    var buyerCategory by remember { mutableStateOf(BuyerCategory.MALE) }

    // Land converter state
    var convertInput by remember { mutableStateOf("") }
    var fromUnit by remember { mutableStateOf(LandUnit.KANAL) }
    var bighaBasis by remember { mutableStateOf(BighaBasis.PUCCA) }
    var customBighaSqYdText by remember { mutableStateOf("3025") }

    // Rough area measurement state
    var shapes by remember {
        mutableStateOf(
            listOf(
                PlotShapeInput("s1", "Plot A", false, "", "", LinearUnit.FT)
            )
        )
    }

    BackHandler { onClose() }

    val estimate = remember(propertyValueText, areaText, rateText, locality, buyerCategory, customRateText, extraFeesText) {
        LandUtilities.estimateStampDuty(
            propertyValueInput = propertyValueText,
            areaInput = areaText,
            collectorRateInput = rateText,
            locality = locality,
            category = buyerCategory,
            customDutyRateInput = customRateText,
            extraFeesInput = extraFeesText
        )
    }

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("stamp_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancelLabel)
                    }
                },
                title = { Text(text = strings.stampTitle, style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = activeSection == 0, onClick = { activeSection = 0 }, label = { Text("Stamp Duty") })
                        FilterChip(selected = activeSection == 1, onClick = { activeSection = 1 }, label = { Text("Land Converter") })
                        FilterChip(selected = activeSection == 2, onClick = { activeSection = 2 }, label = { Text("Rough Area") })
                    }
                }

                if (activeSection == 0) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (estimate.verificationStatus == RateVerificationStatus.USER_OVERRIDE) {
                                        "Using custom user-entered stamp duty rate override. Offline estimate only — not an official demand."
                                    } else {
                                        "Unverified reference slabs: verify current Haryana stamp duty & collector rates on jamabandi.nic.in before payment."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = onLookupCollectorRates,
                            modifier = Modifier.fillMaxWidth().testTag("stamp_lookup_collector_btn")
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.stampFetchCollectorBtn)
                        }
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = propertyValueText,
                                    onValueChange = { propertyValueText = it },
                                    label = { Text(strings.stampPropertyValueLabel) },
                                    isError = estimate.fieldErrors.containsKey("propertyValue"),
                                    supportingText = estimate.fieldErrors["propertyValue"]?.let { err -> { Text(err) } },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("stamp_value_input")
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = areaText,
                                        onValueChange = { areaText = it },
                                        label = { Text(strings.stampAreaSqYdLabel) },
                                        isError = estimate.fieldErrors.containsKey("area"),
                                        supportingText = estimate.fieldErrors["area"]?.let { err -> { Text(err) } },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = rateText,
                                        onValueChange = { rateText = it },
                                        label = { Text(strings.stampRatePerSqYdLabel) },
                                        isError = estimate.fieldErrors.containsKey("collectorRate"),
                                        supportingText = estimate.fieldErrors["collectorRate"]?.let { err -> { Text(err) } },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customRateText,
                                        onValueChange = { customRateText = it },
                                        label = { Text("Custom rate % (optional)") },
                                        isError = estimate.fieldErrors.containsKey("customDutyRate"),
                                        supportingText = estimate.fieldErrors["customDutyRate"]?.let { err -> { Text(err) } },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = extraFeesText,
                                        onValueChange = { extraFeesText = it },
                                        label = { Text("Other fees ₹ (user-entered)") },
                                        isError = estimate.fieldErrors.containsKey("extraFees"),
                                        supportingText = estimate.fieldErrors["extraFees"]?.let { err -> { Text(err) } },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = locality == LocalityType.URBAN, onClick = { locality = LocalityType.URBAN }, label = { Text(strings.stampUrbanLabel) })
                                    FilterChip(selected = locality == LocalityType.RURAL, onClick = { locality = LocalityType.RURAL }, label = { Text(strings.stampRuralLabel) })
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = buyerCategory == BuyerCategory.MALE, onClick = { buyerCategory = BuyerCategory.MALE }, label = { Text(strings.stampMaleLabel) })
                                    FilterChip(selected = buyerCategory == BuyerCategory.JOINT, onClick = { buyerCategory = BuyerCategory.JOINT }, label = { Text(strings.stampJointLabel) })
                                    FilterChip(selected = buyerCategory == BuyerCategory.FEMALE, onClick = { buyerCategory = BuyerCategory.FEMALE }, label = { Text(strings.stampFemaleLabel) })
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(text = strings.stampSummaryTitle, style = MaterialTheme.typography.titleMedium)
                                }
                                SummaryAmountRow("Assessed Basis Value", currencyFormatter.format(estimate.assessedBasisValue))
                                SummaryAmountRow("${strings.stampDutyPayableLabel} (${estimate.dutyRatePercent}%)", currencyFormatter.format(estimate.stampDuty))
                                SummaryAmountRow(strings.stampRegFeeLabel, currencyFormatter.format(estimate.registrationFee))
                                if (estimate.extraFees > 0L) {
                                    SummaryAmountRow("User-Entered Extra Fees", currencyFormatter.format(estimate.extraFees))
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                SummaryAmountRow(strings.stampTotalPayableLabel, currencyFormatter.format(estimate.totalEstimatedCost))
                                Text(text = estimate.formulaExplanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = "Source: ${estimate.rateSource}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = estimate.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                } else if (activeSection == 1) {
                    item {
                        val customSqYd = LandUtilities.parseLocalePositiveDecimal(customBighaSqYdText, "Custom bigha sq yd", required = true, max = 1_000_000.0)
                        val areaParsed = LandUtilities.parseLocalePositiveDecimal(convertInput, "Area", required = true, allowZero = true, max = LandUtilities.MAX_AREA)
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = convertInput,
                                    onValueChange = { convertInput = it },
                                    label = { Text("Enter area (${fromUnit.label})") },
                                    isError = convertInput.isNotBlank() && !areaParsed.ok,
                                    supportingText = if (convertInput.isNotBlank() && !areaParsed.ok) areaParsed.error?.let { e -> { Text(e) } } else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LandUnit.entries.forEach { unit ->
                                        FilterChip(selected = fromUnit == unit, onClick = { fromUnit = unit }, label = { Text(unit.label) })
                                    }
                                }
                                Text("Bigha Basis (never universal — select explicitly):", style = MaterialTheme.typography.labelMedium)
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BighaBasis.entries.forEach { basis ->
                                        FilterChip(selected = bighaBasis == basis, onClick = { bighaBasis = basis }, label = { Text(basis.label) })
                                    }
                                }
                                if (bighaBasis == BighaBasis.CUSTOM) {
                                    OutlinedTextField(
                                        value = customBighaSqYdText,
                                        onValueChange = { customBighaSqYdText = it },
                                        label = { Text("Sq yd per Bigha") },
                                        isError = !customSqYd.ok,
                                        supportingText = customSqYd.error?.let { e -> { Text(e) } },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (areaParsed.ok && areaParsed.value != null && (bighaBasis != BighaBasis.CUSTOM || customSqYd.ok)) {
                                    val results = LandUtilities.convertAreaAllUnits(
                                        value = areaParsed.value,
                                        fromUnit = fromUnit,
                                        bighaBasis = bighaBasis,
                                        customBighaSqYd = customSqYd.value ?: 3025.0
                                    )
                                    HorizontalDivider()
                                    LandUnit.entries.forEach { u ->
                                        SummaryAmountRow(u.label, String.format(Locale.US, "%.4f", results[u] ?: 0.0))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        val (totalSqM, errors) = LandUtilities.computePlotShapesSqMeters(shapes)
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Rough non-survey measurement only — not valid for legal boundaries or official surveys.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                shapes.forEachIndexed { idx, shape ->
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${shape.label} (${if (shape.isSubtract) "Subtract" else "Add"})", fontWeight = FontWeight.SemiBold)
                                            Row {
                                                TextButton(onClick = {
                                                    shapes = shapes.mapIndexed { i, s -> if (i == idx) s.copy(isSubtract = !s.isSubtract) else s }
                                                }) { Text(if (shape.isSubtract) "Set Add" else "Set Sub") }
                                                if (shapes.size > 1) {
                                                    IconButton(onClick = { shapes = shapes.filterIndexed { i, _ -> i != idx } }) {
                                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove shape")
                                                    }
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = shape.lengthInput,
                                                onValueChange = { valNext -> shapes = shapes.mapIndexed { i, s -> if (i == idx) s.copy(lengthInput = valNext) else s } },
                                                label = { Text("Length (${shape.unit.label})") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = shape.widthInput,
                                                onValueChange = { valNext -> shapes = shapes.mapIndexed { i, s -> if (i == idx) s.copy(widthInput = valNext) else s } },
                                                label = { Text("Width (${shape.unit.label})") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            LinearUnit.entries.forEach { lu ->
                                                FilterChip(selected = shape.unit == lu, onClick = {
                                                    shapes = shapes.mapIndexed { i, s -> if (i == idx) s.copy(unit = lu) else s }
                                                }, label = { Text(lu.label) })
                                            }
                                        }
                                        errors[shape.id]?.let { err ->
                                            Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    HorizontalDivider()
                                }
                                TextButton(onClick = {
                                    shapes = shapes + PlotShapeInput("s_${System.currentTimeMillis()}", "Plot ${shapes.size + 1}", false, "", "", LinearUnit.FT)
                                }) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Plot / Shape")
                                }
                                if (totalSqM < 0) {
                                    Text("Net area is negative — adjust subtracted shapes.", color = MaterialTheme.colorScheme.error)
                                } else if (errors.isEmpty()) {
                                    val conv = LandUtilities.convertAreaAllUnits(totalSqM, LandUnit.SQ_M)
                                    SummaryAmountRow("Sq Metre", String.format(Locale.US, "%.2f", totalSqM))
                                    SummaryAmountRow("Sq Yard / Gaj", String.format(Locale.US, "%.2f", conv[LandUnit.SQ_YD] ?: 0.0))
                                    SummaryAmountRow("Sq Foot", String.format(Locale.US, "%.2f", conv[LandUnit.SQ_FT] ?: 0.0))
                                    SummaryAmountRow("Marla", String.format(Locale.US, "%.3f", conv[LandUnit.MARLA] ?: 0.0))
                                    SummaryAmountRow("Kanal", String.format(Locale.US, "%.4f", conv[LandUnit.KANAL] ?: 0.0))
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SummaryAmountRow(label: String, amount: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = amount, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** Backwards-compatible delegate preserved for existing unit tests & callers. */
fun calculateHaryanaRegFee(propertyValue: Long): Long = LandUtilities.calculateRegFee(propertyValue)
