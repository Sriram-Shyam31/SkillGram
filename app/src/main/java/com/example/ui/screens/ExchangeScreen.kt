package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.data.ListingType
import com.example.data.SkillCategory
import com.example.data.SkillListing
import com.example.ui.components.AiErrorCard
import com.example.ui.components.AiLoadingCard
import com.example.ui.components.categoryLabel
import com.example.viewmodel.ExchangeViewModel
import com.example.viewmodel.ListingFilter
import com.example.viewmodel.ListingsUiState

@Composable
fun ExchangeScreen(
    viewModel: ExchangeViewModel,
    currentUserId: String,
    language: AppLanguage,
    strings: AppStrings,
    activeTtsKey: String?,
    onToggleSpeak: (key: String, text: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val plannerListing by viewModel.plannerListing.collectAsStateWithLifecycle()
    val sessionPlanState by viewModel.sessionPlanState.collectAsStateWithLifecycle()

    var showPostSheet by remember { mutableStateOf(false) }
    var listingToDelete by remember { mutableStateOf<SkillListing?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showPostSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("exchange_post_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.postSkillButton,
                    modifier = Modifier.size(28.dp)
                )
            }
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
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.exchangeHeader,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = strings.exchangeSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Filter pills
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPill(
                            label = strings.filterAll,
                            selected = filter == ListingFilter.ALL,
                            onClick = { viewModel.setFilter(ListingFilter.ALL) },
                            testTag = "filter_all"
                        )
                        FilterPill(
                            label = strings.filterOffering,
                            selected = filter == ListingFilter.OFFERING,
                            onClick = { viewModel.setFilter(ListingFilter.OFFERING) },
                            testTag = "filter_offering"
                        )
                        FilterPill(
                            label = strings.filterRequesting,
                            selected = filter == ListingFilter.REQUESTING,
                            onClick = { viewModel.setFilter(ListingFilter.REQUESTING) },
                            testTag = "filter_requesting"
                        )
                    }
                }

                when (val state = listingsState) {
                    ListingsUiState.Loading -> item {
                        AiLoadingCard(strings.loadingCommunity)
                    }
                    is ListingsUiState.Error -> item {
                        AiErrorCard(state.message, strings)
                    }
                    is ListingsUiState.Success -> {
                        val filtered = state.items.filter { item ->
                            when (filter) {
                                ListingFilter.ALL -> true
                                ListingFilter.OFFERING -> item.listingType == ListingType.OFFER
                                ListingFilter.REQUESTING -> item.listingType == ListingType.REQUEST
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyExchangeCard(strings)
                            }
                        } else {
                            items(filtered, key = { it.id }) { listing ->
                                SkillListingCard(
                                    listing = listing,
                                    isOwner = listing.creatorUid == currentUserId,
                                    strings = strings,
                                    onOpenPlanner = { viewModel.openSessionPlanner(listing, language) },
                                    onDeleteClick = { listingToDelete = listing }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPostSheet) {
        PostSkillSheet(
            strings = strings,
            isSubmitting = isSubmitting,
            onDismiss = { showPostSheet = false },
            onSubmit = { type, title, desc, cat, mins, area ->
                viewModel.addListing(
                    type = type,
                    title = title,
                    description = desc,
                    category = cat,
                    durationMinutes = mins,
                    area = area,
                    onSuccess = {
                        showPostSheet = false
                        onShowMessage(strings.listingPostedMessage)
                    },
                    onError = { msg -> onShowMessage(msg) }
                )
            }
        )
    }

    plannerListing?.let { activeListing ->
        SessionPlannerSheet(
            listing = activeListing,
            state = sessionPlanState,
            strings = strings,
            isSpeaking = activeTtsKey == "session_planner",
            onToggleSpeak = { text -> onToggleSpeak("session_planner", text) },
            onRetry = { viewModel.retrySessionPlanner(language) },
            onDismiss = { viewModel.dismissSessionPlanner() }
        )
    }

    listingToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { listingToDelete = null },
            title = { Text(strings.deleteListingTitle) },
            text = { Text(strings.deleteListingConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        listingToDelete = null
                        viewModel.deleteListing(
                            listingId = target.id,
                            onSuccess = { onShowMessage(strings.listingDeletedMessage) },
                            onError = { msg -> onShowMessage(msg) }
                        )
                    }
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { listingToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SkillListingCard(
    listing: SkillListing,
    isOwner: Boolean,
    strings: AppStrings,
    onOpenPlanner: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isOffer = listing.listingType == ListingType.OFFER
    val badgeBg = if (isOffer) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val badgeFg = if (isOffer) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_listing_card_${listing.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(shape = CircleShape, color = badgeBg) {
                        Text(
                            text = if (isOffer) strings.badgeOffer else strings.badgeRequest,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(listing.skillCategory),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = categoryLabel(listing.skillCategory, strings),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (isOwner) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_listing_${listing.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.delete,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = listing.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = listing.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = listing.creatorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = String.format(strings.minutesShort, listing.durationMinutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = listing.area,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (listing.sample) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "· ${strings.badgeSample}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            FilledTonalButton(
                onClick = onOpenPlanner,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("session_planner_btn_${listing.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.aiSessionPlannerButton, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun EmptyExchangeCard(strings: AppStrings) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = strings.exchangeEmptyTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.exchangeEmptySubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun categoryIcon(category: SkillCategory): ImageVector = when (category) {
    SkillCategory.DIGITAL -> Icons.Rounded.PhoneAndroid
    SkillCategory.FINANCE -> Icons.Rounded.AccountBalanceWallet
    SkillCategory.CRAFT -> Icons.Rounded.DesignServices
    SkillCategory.LANGUAGE -> Icons.Rounded.Translate
    SkillCategory.REPAIR -> Icons.Rounded.Build
    SkillCategory.OTHER -> Icons.Rounded.Workspaces
}
