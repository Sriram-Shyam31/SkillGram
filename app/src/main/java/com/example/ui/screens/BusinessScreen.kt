package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.core.MediaHelper
import com.example.data.AiResultState
import com.example.data.PricingResult
import com.example.data.PromoResult
import com.example.data.SkillGuideResult
import com.example.ui.components.AiErrorCard
import com.example.ui.components.AiLoadingCard
import com.example.ui.components.CopyShareRow
import com.example.ui.components.MediaPickerRow
import com.example.ui.components.ReadAloudButton
import com.example.viewmodel.BusinessTab
import com.example.viewmodel.BusinessViewModel
import kotlinx.coroutines.launch

@Composable
fun BusinessScreen(
    viewModel: BusinessViewModel,
    language: AppLanguage,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (key: String, text: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.businessHeader,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.businessSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Horizontal Tab Pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BusinessTabPill(
                        label = strings.tabPricing,
                        icon = Icons.Rounded.Calculate,
                        selected = selectedTab == BusinessTab.PRICING,
                        onClick = { viewModel.selectTab(BusinessTab.PRICING) },
                        testTag = "business_tab_pricing"
                    )
                    BusinessTabPill(
                        label = strings.tabPromo,
                        icon = Icons.Rounded.Campaign,
                        selected = selectedTab == BusinessTab.PROMO,
                        onClick = { viewModel.selectTab(BusinessTab.PROMO) },
                        testTag = "business_tab_promo"
                    )
                    BusinessTabPill(
                        label = strings.tabSkillGuide,
                        icon = Icons.Rounded.Build,
                        selected = selectedTab == BusinessTab.SKILL_GUIDE,
                        onClick = { viewModel.selectTab(BusinessTab.SKILL_GUIDE) },
                        testTag = "business_tab_skill_guide"
                    )
                }
            }

            item {
                AnimatedContent(
                    targetState = selectedTab,
                    label = "business_tab_content"
                ) { tab ->
                    when (tab) {
                        BusinessTab.PRICING -> PricingToolSection(
                            viewModel = viewModel,
                            language = language,
                            strings = strings,
                            activeTtsKey = activeTtsKey,
                            onToggleSpeak = onToggleSpeak,
                            onShowMessage = onShowMessage
                        )
                        BusinessTab.PROMO -> PromoToolSection(
                            viewModel = viewModel,
                            language = language,
                            strings = strings,
                            activeTtsKey = activeTtsKey,
                            onToggleSpeak = onToggleSpeak,
                            onShowMessage = onShowMessage
                        )
                        BusinessTab.SKILL_GUIDE -> SkillGuideToolSection(
                            viewModel = viewModel,
                            language = language,
                            strings = strings,
                            activeTtsKey = activeTtsKey,
                            onToggleSpeak = onToggleSpeak,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun BusinessTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PricingToolSection(
    viewModel: BusinessViewModel,
    language: AppLanguage,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val itemName by viewModel.itemName.collectAsStateWithLifecycle()
    val quantity by viewModel.quantityText.collectAsStateWithLifecycle()
    val totalCost by viewModel.totalCostText.collectAsStateWithLifecycle()
    val state by viewModel.pricingState.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = itemName,
                    onValueChange = viewModel::updateItemName,
                    label = { Text(strings.itemNameLabel) },
                    placeholder = { Text(strings.itemNamePlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pricing_item_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = viewModel::updateQuantity,
                        label = { Text(strings.quantityLabel) },
                        placeholder = { Text("10") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pricing_qty_input")
                    )
                    OutlinedTextField(
                        value = totalCost,
                        onValueChange = viewModel::updateTotalCost,
                        label = { Text(strings.totalCostLabel) },
                        placeholder = { Text("450") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pricing_cost_input")
                    )
                }
                Button(
                    onClick = { viewModel.calculatePricing(language, strings.pricingValidationError) },
                    enabled = state !is AiResultState.Loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pricing_submit_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.calculatePriceButton, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        when (val result = state) {
            AiResultState.Idle -> {}
            AiResultState.Loading -> AiLoadingCard(strings.loadingBusiness)
            is AiResultState.Error -> AiErrorCard(
                message = result.message,
                strings = strings,
                onRetry = { viewModel.calculatePricing(language, strings.pricingValidationError) }
            )
            is AiResultState.Success -> PricingResultCard(
                data = result.data,
                strings = strings,
                isSpeaking = activeTtsKey == "pricing_result",
                onToggleSpeak = { onToggleSpeak("pricing_result", result.data.toSpokenText()) },
                onCopied = { onShowMessage(strings.copied) }
            )
        }
    }
}

@Composable
private fun PricingResultCard(
    data: PricingResult,
    strings: AppStrings,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onCopied: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = data.itemName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                ReadAloudButton(isSpeaking = isSpeaking, strings = strings, onClick = onToggleSpeak)
            }
            Text(
                text = data.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(strings.unitCostLabel, data.unitCost, Modifier.weight(1f))
                MetricBox(strings.suggestedRangeLabel, data.suggestedPriceRange, Modifier.weight(1f), highlight = true)
            }
            MetricBox(strings.profitMarginLabel, data.profitMargin, Modifier.fillMaxWidth())
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TipsAndUpdates,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.smartTipsLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            data.tips.forEachIndexed { idx, tip ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            CopyShareRow(
                textToShare = data.toSpokenText(),
                strings = strings,
                onCopied = onCopied
            )
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PromoToolSection(
    viewModel: BusinessViewModel,
    language: AppLanguage,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val description by viewModel.promoDescription.collectAsStateWithLifecycle()
    val photoUri by viewModel.promoPhotoUri.collectAsStateWithLifecycle()
    val state by viewModel.promoState.collectAsStateWithLifecycle()

    val submit: () -> Unit = {
        scope.launch {
            val bitmap = photoUri?.let { MediaHelper.loadResizedBitmap(context, it) }
            viewModel.generatePromo(bitmap, language, strings.promoValidationError)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MediaPickerRow(
                    photoUri = photoUri,
                    strings = strings,
                    onPhotoSelected = viewModel::updatePromoPhoto,
                    onPermissionMessage = onShowMessage
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = viewModel::updatePromoDescription,
                    label = { Text(strings.promoDescLabel) },
                    placeholder = { Text(strings.promoDescPlaceholder) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("promo_desc_input")
                )
                Button(
                    onClick = submit,
                    enabled = state !is AiResultState.Loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("promo_submit_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.generatePromoButton, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        when (val result = state) {
            AiResultState.Idle -> {}
            AiResultState.Loading -> AiLoadingCard(strings.loadingBusiness)
            is AiResultState.Error -> AiErrorCard(result.message, strings, onRetry = submit)
            is AiResultState.Success -> PromoResultCards(
                data = result.data,
                strings = strings,
                activeTtsKey = activeTtsKey,
                onToggleSpeak = onToggleSpeak,
                onCopied = { onShowMessage(strings.copied) }
            )
        }
    }
}

@Composable
private fun PromoResultCards(
    data: PromoResult,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (String, String) -> Unit,
    onCopied: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PromoSnippetCard(
            title = strings.whatsappStatusTitle,
            content = data.whatsappStatus,
            ttsKey = "promo_whatsapp",
            activeTtsKey = activeTtsKey,
            strings = strings,
            onToggleSpeak = onToggleSpeak,
            onCopied = onCopied
        )
        PromoSnippetCard(
            title = strings.posterCaptionTitle,
            content = data.posterCaption,
            ttsKey = "promo_poster",
            activeTtsKey = activeTtsKey,
            strings = strings,
            onToggleSpeak = onToggleSpeak,
            onCopied = onCopied
        )
        PromoSnippetCard(
            title = strings.googleBizTitle,
            content = data.googleBusinessDescription,
            ttsKey = "promo_google",
            activeTtsKey = activeTtsKey,
            strings = strings,
            onToggleSpeak = onToggleSpeak,
            onCopied = onCopied
        )
    }
}

@Composable
private fun PromoSnippetCard(
    title: String,
    content: String,
    ttsKey: String,
    activeTtsKey: String?,
    strings: AppStrings,
    onToggleSpeak: (String, String) -> Unit,
    onCopied: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                ReadAloudButton(
                    isSpeaking = activeTtsKey == ttsKey,
                    strings = strings,
                    onClick = { onToggleSpeak(ttsKey, content) }
                )
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            CopyShareRow(textToShare = content, strings = strings, onCopied = onCopied)
        }
    }
}

@Composable
private fun SkillGuideToolSection(
    viewModel: BusinessViewModel,
    language: AppLanguage,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val question by viewModel.skillQuestion.collectAsStateWithLifecycle()
    val photoUri by viewModel.skillPhotoUri.collectAsStateWithLifecycle()
    val state by viewModel.skillGuideState.collectAsStateWithLifecycle()

    val submit: () -> Unit = {
        scope.launch {
            val bitmap = photoUri?.let { MediaHelper.loadResizedBitmap(context, it) }
            viewModel.generateSkillGuide(bitmap, language, strings.skillValidationError)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MediaPickerRow(
                    photoUri = photoUri,
                    strings = strings,
                    onPhotoSelected = viewModel::updateSkillPhoto,
                    onPermissionMessage = onShowMessage
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = viewModel::updateSkillQuestion,
                    label = { Text(strings.skillQuestionLabel) },
                    placeholder = { Text(strings.skillQuestionPlaceholder) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("skill_question_input")
                )
                Button(
                    onClick = submit,
                    enabled = state !is AiResultState.Loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("skill_submit_button")
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.generateGuideButton, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        when (val result = state) {
            AiResultState.Idle -> {}
            AiResultState.Loading -> AiLoadingCard(strings.loadingBusiness)
            is AiResultState.Error -> AiErrorCard(result.message, strings, onRetry = submit)
            is AiResultState.Success -> SkillGuideResultCard(
                data = result.data,
                strings = strings,
                isSpeaking = activeTtsKey == "skill_guide_result",
                onToggleSpeak = { onToggleSpeak("skill_guide_result", result.data.toSpokenText()) }
            )
        }
    }
}

@Composable
private fun SkillGuideResultCard(
    data: SkillGuideResult,
    strings: AppStrings,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = data.taskTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    ReadAloudButton(isSpeaking = isSpeaking, strings = strings, onClick = onToggleSpeak)
                }
                Text(
                    text = strings.beginnerStepsTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                data.steps.forEachIndexed { idx, step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (data.safetyReminders.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.safetyRemindersTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    data.safetyReminders.forEach { reminder ->
                        Text(
                            text = "• $reminder",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}
