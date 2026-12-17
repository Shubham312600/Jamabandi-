package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

enum class LocalityType { URBAN, RURAL }
enum class BuyerCategory { MALE, JOINT, FEMALE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampDutyCalculatorScreen(
    strings: AppStrings,
    onClose: () -> Unit,
    onLookupCollectorRates: () -> Unit
) {
    var propertyValueText by remember { mutableStateOf("") }
    var areaText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var locality by remember { mutableStateOf(LocalityType.URBAN) }
    var buyerCategory by remember { mutableStateOf(BuyerCategory.MALE) }

    BackHandler {
        onClose()
    }

    val areaVal = areaText.toDoubleOrNull() ?: 0.0
    val rateVal = rateText.toDoubleOrNull() ?: 0.0
    val computedFromRate = if (areaVal > 0 && rateVal > 0) (areaVal * rateVal).roundToLong() else 0L
    val directValue = propertyValueText.toDoubleOrNull()?.roundToLong() ?: 0L
    val assessedValue = maxOf(directValue, computedFromRate)

    val dutyPercent = when (locality) {
        LocalityType.URBAN -> when (buyerCategory) {
            BuyerCategory.MALE -> 7.0
            BuyerCategory.JOINT -> 6.0
            BuyerCategory.FEMALE -> 5.0
        }
        LocalityType.RURAL -> when (buyerCategory) {
            BuyerCategory.MALE -> 5.0
            BuyerCategory.JOINT -> 4.0
            BuyerCategory.FEMALE -> 3.0
        }
    }

    val stampDuty = ((assessedValue * dutyPercent) / 100.0).roundToLong()
    val registrationFee = calculateHaryanaRegFee(assessedValue)
    val totalPayable = stampDuty + registrationFee

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("stamp_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancelLabel
                        )
                    }
                },
                title = {
                    Text(
                        text = strings.stampTitle,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = strings.stampSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Button(
                        onClick = onLookupCollectorRates,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stamp_lookup_collector_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.stampFetchCollectorBtn)
                    }
                }

                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = propertyValueText,
                                onValueChange = { propertyValueText = sanitizeDecimalInput(it) },
                                label = { Text(strings.stampPropertyValueLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stamp_value_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = areaText,
                                    onValueChange = { areaText = sanitizeDecimalInput(it) },
                                    label = { Text(strings.stampAreaSqYdLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = sanitizeDecimalInput(it) },
                                    label = { Text(strings.stampRatePerSqYdLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.stampLocalityLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = locality == LocalityType.URBAN,
                                        onClick = { locality = LocalityType.URBAN },
                                        label = { Text(strings.stampUrbanLabel) }
                                    )
                                    FilterChip(
                                        selected = locality == LocalityType.RURAL,
                                        onClick = { locality = LocalityType.RURAL },
                                        label = { Text(strings.stampRuralLabel) }
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.stampOwnerCategoryLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = buyerCategory == BuyerCategory.MALE,
                                        onClick = { buyerCategory = BuyerCategory.MALE },
                                        label = { Text(strings.stampMaleLabel) }
                                    )
                                    FilterChip(
                                        selected = buyerCategory == BuyerCategory.JOINT,
                                        onClick = { buyerCategory = BuyerCategory.JOINT },
                                        label = { Text(strings.stampJointLabel) }
                                    )
                                    FilterChip(
                                        selected = buyerCategory == BuyerCategory.FEMALE,
                                        onClick = { buyerCategory = BuyerCategory.FEMALE },
                                        label = { Text(strings.stampFemaleLabel) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.stampSummaryTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            SummaryAmountRow(
                                label = strings.stampEffectiveValueLabel,
                                amount = currencyFormatter.format(assessedValue)
                            )
                            SummaryAmountRow(
                                label = "${strings.stampDutyPayableLabel} (${dutyPercent.toInt()}%)",
                                amount = currencyFormatter.format(stampDuty)
                            )
                            SummaryAmountRow(
                                label = strings.stampRegFeeLabel,
                                amount = currencyFormatter.format(registrationFee)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.stampTotalPayableLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currencyFormatter.format(totalPayable),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = strings.stampFormulaNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

fun calculateHaryanaRegFee(propertyValue: Long): Long = when {
    propertyValue <= 0L -> 0L
    propertyValue <= 50_000L -> 100L
    propertyValue <= 500_000L -> 1_000L
    propertyValue <= 1_000_000L -> 5_000L
    propertyValue <= 2_000_000L -> 10_000L
    propertyValue <= 2_500_000L -> 12_500L
    propertyValue <= 3_000_000L -> 15_000L
    propertyValue <= 4_000_000L -> 20_000L
    propertyValue <= 5_000_000L -> 25_000L
    propertyValue <= 6_000_000L -> 30_000L
    propertyValue <= 7_000_000L -> 35_000L
    propertyValue <= 8_000_000L -> 40_000L
    propertyValue <= 9_000_000L -> 45_000L
    else -> 50_000L
}

private fun sanitizeDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var seenDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}
