package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlotPresetEntity
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.DiscoveredMenuLink
import com.example.data.portal.PortalSection
import com.example.data.portal.ServiceCategory
import com.example.i18n.AppStrings
import com.example.ui.components.AddPlotPresetDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    strings: AppStrings,
    webPortalEnabled: Boolean,
    captchaTokenState: CaptchaTokenState,
    presets: List<PlotPresetEntity>,
    recentRecords: List<SavedRecordEntity>,
    discoveredMenu: List<DiscoveredMenuLink>,
    isMenuLoading: Boolean,
    menuError: String?,
    onToggleLanguage: () -> Unit,
    onOpenModule: (PortalSection) -> Unit,
    onOpenPortalUrl: (String, PortalSection) -> Unit,
    onOpenStampCalculator: () -> Unit,
    onRefreshLiveMenu: () -> Unit,
    onResetSessionToken: () -> Unit,
    onAddPreset: (String, String, String, String, String, String, String) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onOpenRecord: (SavedRecordEntity) -> Unit,
    onViewAllVault: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddPresetDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    if (showAddPresetDialog) {
        AddPlotPresetDialog(
            strings = strings,
            onDismiss = { showAddPresetDialog = false },
            onSave = { label, district, tehsil, village, khewat, khasra, owner ->
                onAddPreset(label, district, tehsil, village, khewat, khasra, owner)
                showAddPresetDialog = false
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Top Brand Bar with Bilingual Toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.appSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("language_toggle_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.languageToggleLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Editorial Hero Banner Card with dual CTA: Live Backend Fetch + Web Portal
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_land_records_1797514267101),
                            contentDescription = stringResource(id = R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x330A2E1A),
                                            Color(0xD90A2E1A),
                                            Color(0xF5082615)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = strings.heroBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.heroTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.heroSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onOpenModule(PortalSection.NAKAL) },
                                        modifier = Modifier.testTag("open_native_lookup_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.openNativeLookupCta,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    if (webPortalEnabled) {
                                        OutlinedButton(
                                            onClick = { onOpenPortalUrl(PortalSection.PORTAL_HOME_URL, PortalSection.HOME) },
                                            modifier = Modifier.testTag("open_live_portal_button"),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Public,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.openLivePortalCta,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Captcha & Session Token Status Strip
            item {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = (if (captchaTokenState.hasActiveSessionCookie) strings.sessionCookieActiveLabel else strings.sessionCookieNoneLabel) +
                                    " · ${captchaTokenState.captchaState.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onResetSessionToken,
                            modifier = Modifier.testTag("home_reset_token_button")
                        ) {
                            Text(
                                text = strings.resetSessionTokenAction,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // Full Haryana Portal Services Directory (Categorized)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = strings.servicesSectionTitle,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = strings.servicesSectionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Category 1: Land & Crop Records
                    CategoryServicesBlock(
                        categoryTitle = strings.categoryLandRecords,
                        modules = PortalSection.catalogModules.filter { it.category == ServiceCategory.LAND_RECORDS },
                        strings = strings,
                        onClickModule = { mod -> onOpenModule(mod) }
                    )

                    // Category 2: Mutations & Court Cases
                    CategoryServicesBlock(
                        categoryTitle = strings.categoryMutationCourts,
                        modules = PortalSection.catalogModules.filter { it.category == ServiceCategory.MUTATION_COURTS },
                        strings = strings,
                        onClickModule = { mod -> onOpenModule(mod) }
                    )

                    // Category 3: Property Registration & Valuation
                    CategoryServicesBlock(
                        categoryTitle = strings.categoryRegistrationValuation,
                        modules = PortalSection.catalogModules.filter { it.category == ServiceCategory.REGISTRATION_VALUATION },
                        strings = strings,
                        onClickModule = { mod ->
                            if (mod == PortalSection.STAMP_DUTY) {
                                onOpenStampCalculator()
                            } else {
                                onOpenModule(mod)
                            }
                        }
                    )

                    // Category 4: Maps & Templates
                    CategoryServicesBlock(
                        categoryTitle = strings.categoryMapsTemplates,
                        modules = PortalSection.catalogModules.filter { it.category == ServiceCategory.MAPS_TEMPLATES },
                        strings = strings,
                        onClickModule = { mod -> onOpenModule(mod) }
                    )
                }
            }

            // Dynamically Discovered Live Website Menu from jamabandi.nic.in
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.liveMenuSectionTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = strings.liveMenuSectionSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefreshLiveMenu,
                                enabled = !isMenuLoading,
                                modifier = Modifier.testTag("refresh_live_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = strings.refreshLiveMenuButton,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (isMenuLoading) {
                            Text(
                                text = strings.liveMenuLoading,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (discoveredMenu.isEmpty()) {
                            Text(
                                text = menuError ?: strings.liveMenuError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                discoveredMenu.take(24).forEach { link ->
                                    AssistChip(
                                        onClick = { onOpenPortalUrl(link.url, PortalSection.HOME) },
                                        label = {
                                            Text(
                                                text = link.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Saved Plot Presets Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.plotPresetsTitle,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = strings.plotPresetsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { showAddPresetDialog = true },
                            modifier = Modifier.testTag("add_preset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addPresetButton)
                        }
                    }

                    if (presets.isEmpty()) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.noPresetsTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = strings.noPresetsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(presets, key = { it.id }) { preset ->
                                PlotPresetCard(
                                    preset = preset,
                                    onCopy = {
                                        val token = preset.primaryCopyToken()
                                        clipboard.setText(AnnotatedString(token))
                                        onShowMessage("${strings.copiedToastPrefix} $token")
                                    },
                                    onDelete = { onDeletePreset(preset.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Recent Saved PDFs Preview
            if (recentRecords.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.recentVaultTitle,
                                style = MaterialTheme.typography.titleLarge
                            )
                            TextButton(
                                onClick = onViewAllVault,
                                modifier = Modifier.testTag("view_all_vault_button")
                            ) {
                                Text(strings.viewAllButton)
                            }
                        }

                        recentRecords.take(3).forEach { record ->
                            RecentRecordRow(
                                record = record,
                                strings = strings,
                                onClick = { onOpenRecord(record) }
                            )
                        }
                    }
                }
            }

            // Transparency Notice Footer
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.transparencyTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.transparencyBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CategoryServicesBlock(
    categoryTitle: String,
    modules: List<PortalSection>,
    strings: AppStrings,
    onClickModule: (PortalSection) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = categoryTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        modules.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { mod ->
                    val (title, desc, icon) = modulePresentation(mod, strings)
                    ServiceActionCard(
                        title = title,
                        description = desc,
                        icon = icon,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerTint = MaterialTheme.colorScheme.primaryContainer,
                        priorityBadge = if (mod.isHighestPriority) strings.priorityFastestBadge else null,
                        tag = "service_card_${mod.id}",
                        onClick = { onClickModule(mod) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun modulePresentation(
    section: PortalSection,
    strings: AppStrings
): Triple<String, String, ImageVector> = when (section) {
    PortalSection.NAKAL -> Triple(strings.serviceNakalTitle, strings.serviceNakalDesc, Icons.Filled.Description)
    PortalSection.NAKAL_VERIFY -> Triple(strings.serviceNakalVerifyTitle, strings.serviceNakalVerifyDesc, Icons.Filled.FactCheck)
    PortalSection.GIRDAWARI -> Triple(strings.serviceGirdawariTitle, strings.serviceGirdawariDesc, Icons.Filled.Agriculture)
    PortalSection.MUTATION -> Triple(strings.serviceMutationTitle, strings.serviceMutationDesc, Icons.Filled.SwapHoriz)
    PortalSection.COURT_CASES -> Triple(strings.serviceCourtCasesTitle, strings.serviceCourtCasesDesc, Icons.Filled.Balance)
    PortalSection.DEED -> Triple(strings.serviceDeedTitle, strings.serviceDeedDesc, Icons.Filled.Gavel)
    PortalSection.APPOINTMENT_SLOTS -> Triple(strings.serviceSlotsTitle, strings.serviceSlotsDesc, Icons.Filled.CalendarMonth)
    PortalSection.COLLECTOR_RATES -> Triple(strings.serviceCollectorRatesTitle, strings.serviceCollectorRatesDesc, Icons.Filled.CurrencyRupee)
    PortalSection.STAMP_DUTY -> Triple(strings.serviceStampDutyTitle, strings.serviceStampDutyDesc, Icons.Filled.Calculate)
    PortalSection.MAP -> Triple(strings.serviceMapTitle, strings.serviceMapDesc, Icons.Filled.Map)
    PortalSection.DEED_TEMPLATES -> Triple(strings.serviceTemplatesTitle, strings.serviceTemplatesDesc, Icons.Filled.FileCopy)
    PortalSection.HOME -> Triple(strings.portalHomeShortcut, strings.heroSubtitle, Icons.Filled.Public)
}

@Composable
private fun ServiceActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    containerTint: Color,
    priorityBadge: String?,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.testTag(tag),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (priorityBadge != null) 1.5.dp else 1.dp,
            color = if (priorityBadge != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(containerTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (priorityBadge != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = priorityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 3,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlotPresetCard(
    preset: PlotPresetEntity,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    OutlinedCard(
        onClick = onCopy,
        modifier = Modifier.width(232.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete preset ${preset.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val locationLine = listOf(preset.village, preset.tehsil, preset.district)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            if (locationLine.isNotBlank()) {
                Text(
                    text = locationLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = buildString {
                        if (preset.khewatNumber.isNotBlank()) append("Khewat ${preset.khewatNumber}")
                        if (preset.khasraNumber.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("Khasra ${preset.khasraNumber}")
                        }
                        if (isEmpty()) append(preset.primaryCopyToken())
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentRecordRow(
    record: SavedRecordEntity,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val dateLabel = remember(record.savedAtMillis) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(record.savedAtMillis))
    }
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    record.village.takeIf { it.isNotBlank() },
                    record.khewatNumber.takeIf { it.isNotBlank() }?.let { "Khewat $it" },
                    "${strings.savedDatePrefix} $dateLabel"
                ).joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
