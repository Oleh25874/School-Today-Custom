package com.schooltoday.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.data.repository.OutageRepository
import com.schooltoday.app.model.DayOutageSchedule
import com.schooltoday.app.model.LocationOutageState
import com.schooltoday.app.model.OutageLocationType
import com.schooltoday.app.model.OutageProvider
import com.schooltoday.app.model.OutageQueue
import com.schooltoday.app.model.OutageSlotState
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.theme.AppRadius
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalIsDarkTheme
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.OutagesViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt
import java.time.format.DateTimeFormatter
import java.util.Locale

private val OutageDateFormatter =
    DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("uk"))

private val CacheTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("uk"))

@Composable
fun OutagesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OutagesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = stringResource(R.string.outages_title),
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { viewModel.refresh() },
                enabled = !state.isRefreshing && !state.isLoading,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.outages_refresh),
                )
            }
        }

        if (state.isRefreshing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (state.isLoading) {
            LoadingState(modifier = Modifier.weight(1f))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (state.isOfflineCache && state.savedAtMs != null) {
                    val timeStr = Instant.ofEpochMilli(state.savedAtMs!!)
                        .atZone(OutageRepository.KYIV_ZONE)
                        .format(CacheTimeFormatter)
                    val spec = LocalAppDesignSpec.current
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(spec.controlRadius),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.outages_cached_banner, timeStr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        )
                    }
                }

                if (state.errorMessage != null) {
                    LoadErrorCard(
                        error = DataError.Network,
                        onRetry = { viewModel.refresh() },
                    )
                }

                // Дві картки поруч: Дім і Школа
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    LocationSummaryCard(
                        locationState = state.homeState,
                        selected = state.selectedLocation == OutageLocationType.HOME,
                        onSelect = { viewModel.selectLocation(OutageLocationType.HOME) },
                        onConfigure = { viewModel.openLocationPicker(OutageLocationType.HOME) },
                        modifier = Modifier.weight(1f),
                    )
                    LocationSummaryCard(
                        locationState = state.schoolState,
                        selected = state.selectedLocation == OutageLocationType.SCHOOL,
                        onSelect = { viewModel.selectLocation(OutageLocationType.SCHOOL) },
                        onConfigure = { viewModel.openLocationPicker(OutageLocationType.SCHOOL) },
                        modifier = Modifier.weight(1f),
                    )
                }

                val activeState = if (state.selectedLocation == OutageLocationType.HOME) {
                    state.homeState
                } else {
                    state.schoolState
                }

                LocationDetailSection(
                    locationState = activeState,
                    onConfigure = { viewModel.openLocationPicker(activeState.config.type) },
                )

                Spacer(modifier = Modifier.height(AppSpacing.xl))
            }
        }
    }

    state.editingLocation?.let { editingType ->
        LocationPickerDialog(
            locationType = editingType,
            currentConfig = if (editingType == OutageLocationType.HOME) {
                state.homeState.config
            } else {
                state.schoolState.config
            },
            providers = state.providers,
            queues = state.queues,
            isLoading = state.isLoadingCatalog,
            errorMessage = state.catalogError,
            onRetry = { viewModel.retryLoadCatalog() },
            onDismiss = { viewModel.closeLocationPicker() },
            onConfirm = { provider, queue ->
                viewModel.saveLocation(editingType, provider, queue)
            },
        )
    }
}

@Composable
private fun LocationSummaryCard(
    locationState: LocationOutageState,
    selected: Boolean,
    onSelect: () -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHome = locationState.config.type == OutageLocationType.HOME
    val title = stringResource(if (isHome) R.string.outages_home else R.string.outages_school)
    val icon = if (isHome) Icons.Outlined.Home else Icons.Outlined.School

    val statusColor = slotStateColor(locationState.currentState)
    val statusText = when {
        !locationState.config.isConfigured -> stringResource(R.string.outages_not_configured)
        locationState.currentState == OutageSlotState.OFF ->
            stringResource(R.string.outages_status_off_until, locationState.currentIntervalEnd ?: "—")
        locationState.currentState == OutageSlotState.MAYBE ->
            stringResource(R.string.outages_status_maybe_until, locationState.currentIntervalEnd ?: "—")
        locationState.currentState == OutageSlotState.ON ->
            stringResource(R.string.outages_status_on)
        else -> stringResource(R.string.outages_status_unknown)
    }

    AppCard(
        onClick = onSelect,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            null
        },
        borderOverride = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        contentPadding = PaddingValues(AppSpacing.md),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(
                    onClick = onConfigure,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.outages_configure),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (locationState.config.isConfigured) {
                Text(
                    text = stringResource(
                        R.string.outages_provider_queue,
                        locationState.config.providerName.orEmpty(),
                        locationState.config.queueNumber.orEmpty(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LocationDetailSection(
    locationState: LocationOutageState,
    onConfigure: () -> Unit,
) {
    val isHome = locationState.config.type == OutageLocationType.HOME
    val locationLabel = stringResource(if (isHome) R.string.outages_home else R.string.outages_school)

    if (!locationState.config.isConfigured) {
        AppCard(
            contentPadding = PaddingValues(AppSpacing.xl),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = stringResource(R.string.outages_setup_prompt_title, locationLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.outages_setup_prompt_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onConfigure) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.outages_pick_queue_btn))
                }
            }
        }
        return
    }

    // Картка поточного статусу обраної локації
    StatusBannerCard(locationState = locationState, locationLabel = locationLabel)

    locationState.today?.let { today ->
        DayScheduleCard(
            title = stringResource(R.string.outages_today),
            schedule = today,
            highlightCurrentHour = true,
        )
    }

    locationState.tomorrow?.let { tomorrow ->
        DayScheduleCard(
            title = stringResource(R.string.outages_tomorrow),
            schedule = tomorrow,
            highlightCurrentHour = false,
        )
    }
}

@Composable
private fun StatusBannerCard(
    locationState: LocationOutageState,
    locationLabel: String,
) {
    val isDark = LocalIsDarkTheme.current
    val baseColor = slotStateColor(locationState.currentState)
    val bgAlpha = if (isDark) 0.18f else 0.10f

    val headline = when (locationState.currentState) {
        OutageSlotState.ON -> stringResource(R.string.outages_status_on)
        OutageSlotState.OFF -> stringResource(
            R.string.outages_status_off_until,
            locationState.currentIntervalEnd ?: "—",
        )
        OutageSlotState.MAYBE -> stringResource(
            R.string.outages_status_maybe_until,
            locationState.currentIntervalEnd ?: "—",
        )
        OutageSlotState.UNKNOWN -> stringResource(R.string.outages_status_unknown)
    }

    val subline = when {
        locationState.currentState == OutageSlotState.ON && locationState.nextChangeTime != null ->
            stringResource(R.string.outages_next_off, locationState.nextChangeTime)
        (locationState.currentState == OutageSlotState.OFF ||
            locationState.currentState == OutageSlotState.MAYBE) &&
            locationState.nextChangeTime != null ->
            stringResource(R.string.outages_next_on, locationState.nextChangeTime)
        locationState.today?.isPublished == true ->
            stringResource(R.string.outages_no_more_today)
        else -> null
    }

    AppCard(
        containerColor = baseColor.copy(alpha = bgAlpha),
        borderOverride = BorderStroke(AppSize.borderWidth, baseColor.copy(alpha = 0.35f)),
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Icon(
                imageVector = if (locationState.currentState == OutageSlotState.ON) {
                    Icons.Outlined.CheckCircle
                } else {
                    Icons.Outlined.Bolt
                },
                contentDescription = null,
                tint = baseColor,
                modifier = Modifier.size(28.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$locationLabel: $headline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = baseColor,
                )
                if (subline != null) {
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayScheduleCard(
    title: String,
    schedule: DayOutageSchedule,
    highlightCurrentHour: Boolean,
) {
    val formattedDate = remember(schedule.date) {
        runCatching {
            LocalDate.parse(schedule.date).format(OutageDateFormatter)
        }.getOrDefault(schedule.date)
    }

    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!schedule.isPublished && schedule.intervals.isEmpty()) {
                Text(
                    text = stringResource(R.string.outages_not_published),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }

            // 24-годинна шкала (по 30 хвилин = 48 слотів)
            HourlyTimelineBar(
                schedule = schedule,
                highlightCurrentHour = highlightCurrentHour,
            )

            val offIntervals = schedule.intervals.filter {
                it.state == OutageSlotState.OFF || it.state == OutageSlotState.MAYBE
            }

            if (offIntervals.isEmpty()) {
                Text(
                    text = stringResource(R.string.outages_all_day_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalSuccessColor.current,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    offIntervals.forEach { ev ->
                        val color = slotStateColor(ev.state)
                        val label = if (ev.state == OutageSlotState.MAYBE) {
                            stringResource(R.string.outages_interval_maybe)
                        } else {
                            stringResource(R.string.outages_interval_off)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${ev.startTime} – ${ev.endTime}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = color,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyTimelineBar(
    schedule: DayOutageSchedule,
    highlightCurrentHour: Boolean,
) {
    val currentMinuteFraction = if (highlightCurrentHour) {
        val now = LocalTime.now(OutageRepository.KYIV_ZONE)
        ((now.hour * 60 + now.minute) / 1440f).coerceIn(0f, 1f)
    } else {
        null
    }
    val currentSlot = if (highlightCurrentHour) {
        val now = LocalTime.now(OutageRepository.KYIV_ZONE)
        now.hour * 2 + (now.minute / 30)
    } else {
        -1
    }

    val slots = remember(schedule) {
        List(48) { idx ->
            val slotMidMin = idx * 30 + 15
            val match = schedule.intervals.firstOrNull { ev ->
                val s = OutagesViewModel.parseMinutes(ev.startTime) ?: return@firstOrNull false
                val e = OutagesViewModel.parseMinutes(ev.endTime, isEnd = true) ?: return@firstOrNull false
                slotMidMin in s until e
            }
            match?.state ?: if (schedule.isPublished) OutageSlotState.ON else OutageSlotState.UNKNOWN
        }
    }

    val spec = LocalAppDesignSpec.current
    val markerColor = MaterialTheme.colorScheme.onSurface
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (currentMinuteFraction != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
            ) {
                val x = size.width * currentMinuteFraction
                val halfWidth = 4.5.dp.toPx()
                val heightPx = size.height
                val arrow = Path().apply {
                    moveTo(x - halfWidth, 0f)
                    lineTo(x + halfWidth, 0f)
                    lineTo(x, heightPx)
                    close()
                }
                drawPath(path = arrow, color = markerColor)
            }
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(spec.badgeRadius)),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                slots.forEachIndexed { idx, slotState ->
                    val color = slotStateColor(slotState)
                    val alpha = if (idx == currentSlot) 1f else 0.78f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                            .background(color.copy(alpha = alpha)),
                    )
                }
            }
            if (currentMinuteFraction != null) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                ) {
                    val x = (size.width * currentMinuteFraction).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                    drawLine(
                        color = markerColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }
        }
        TimelineAxisLabels(
            schedule = schedule,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
        )
    }
}

private data class TimelineTick(
    val minute: Int,
    val label: String,
    val isOutage: Boolean,
)

private fun formatTimelineTick(minute: Int): String {
    val clamped = minute.coerceIn(0, 1440)
    val h = clamped / 60
    val m = clamped % 60
    return if (m == 0) "%02d".format(h) else "%02d:%02d".format(h, m)
}

@Composable
private fun TimelineAxisLabels(
    schedule: DayOutageSchedule,
    modifier: Modifier = Modifier,
) {
    val ticks = remember(schedule) {
        val outageMinutes = schedule.intervals
            .filter { it.state == OutageSlotState.OFF || it.state == OutageSlotState.MAYBE }
            .flatMap { ev ->
                val s = OutagesViewModel.parseMinutes(ev.startTime)
                val e = OutagesViewModel.parseMinutes(ev.endTime, isEnd = true)
                listOfNotNull(s, e)
            }
            .distinct()
            .sorted()

        val outageTicks = outageMinutes.map { m ->
            TimelineTick(minute = m, label = formatTimelineTick(m), isOutage = true)
        }
        val baseTicks = listOf(0, 360, 720, 1080, 1440)
            .filter { base -> outageMinutes.none { abs(it - base) < 90 } }
            .map { base ->
                TimelineTick(minute = base, label = formatTimelineTick(base), isOutage = false)
            }
        (outageTicks + baseTicks).sortedBy { it.minute }
    }

    Layout(
        modifier = modifier,
        content = {
            ticks.forEach { tick ->
                Text(
                    text = tick.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (tick.isOutage) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (tick.isOutage) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }
        val maxHeight = placeables.maxOfOrNull { it.height } ?: 0
        val width = constraints.maxWidth
        val gapPx = AppSpacing.xs.roundToPx()

        val placedPositions = IntArray(placeables.size) { -1 }
        // Спочатку розставляємо межі відключень, щоб вони мали пріоритет,
        // але не дозволяємо накладання навіть між двома межами відключень.
        val occupied = mutableListOf<IntRange>()
        ticks.indices.sortedByDescending { if (ticks[it].isOutage) 1 else 0 }.forEach { idx ->
            val p = placeables[idx]
            val fraction = ticks[idx].minute / 1440f
            val idealX = (width * fraction - p.width / 2f).roundToInt()
                .coerceIn(0, (width - p.width).coerceAtLeast(0))
            val range = (idealX - gapPx)..(idealX + p.width + gapPx)
            val overlaps = occupied.any { existing ->
                range.first <= existing.last && existing.first <= range.last
            }
            if (!overlaps) {
                placedPositions[idx] = idealX
                occupied.add(idealX..(idealX + p.width))
            }
        }

        layout(width, maxHeight) {
            placeables.forEachIndexed { idx, placeable ->
                val x = placedPositions[idx]
                if (x >= 0) {
                    placeable.placeRelative(x = x, y = 0)
                }
            }
        }
    }
}

@Composable
private fun slotStateColor(state: OutageSlotState): Color = when (state) {
    OutageSlotState.ON -> LocalSuccessColor.current
    OutageSlotState.OFF -> MaterialTheme.colorScheme.error
    OutageSlotState.MAYBE -> LocalWarningColor.current
    OutageSlotState.UNKNOWN -> MaterialTheme.colorScheme.outline
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationPickerDialog(
    locationType: OutageLocationType,
    currentConfig: com.schooltoday.app.model.OutageLocationConfig,
    providers: List<OutageProvider>,
    queues: List<OutageQueue>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (OutageProvider, OutageQueue) -> Unit,
) {
    val label = stringResource(
        if (locationType == OutageLocationType.HOME) R.string.outages_home else R.string.outages_school,
    )
    var selectedProvider by remember(providers, currentConfig) {
        mutableStateOf(providers.firstOrNull { it.guid == currentConfig.providerGuid })
    }
    var searchQuery by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (selectedProvider == null) {
                    stringResource(R.string.outages_pick_provider_title, label)
                } else {
                    stringResource(R.string.outages_pick_queue_title, selectedProvider!!.shortName)
                },
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 380.dp),
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    errorMessage != null -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            OutlinedButton(onClick = onRetry) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                    selectedProvider == null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.outages_search_provider)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Search, contentDescription = null)
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val filtered = remember(providers, searchQuery) {
                                val q = searchQuery.trim().lowercase()
                                if (q.isEmpty()) {
                                    providers
                                } else {
                                    providers.filter {
                                        it.name.lowercase().contains(q) ||
                                            it.shortName.lowercase().contains(q) ||
                                            it.cityName.lowercase().contains(q)
                                    }
                                }
                            }
                            LazyColumn {
                                items(filtered, key = { it.guid }) { provider ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedProvider = provider }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                    ) {
                                        Text(
                                            text = provider.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        if (provider.cityName.isNotBlank()) {
                                            Text(
                                                text = provider.cityName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val provider = selectedProvider!!
                        val providerQueues = remember(queues, provider) {
                            queues.filter { it.providerGuid == provider.guid }
                        }
                        LazyColumn {
                            items(providerQueues, key = { it.guid }) { queue ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onConfirm(provider, queue) }
                                        .padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.outages_queue_item, queue.number),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    if (queue.guid == currentConfig.queueGuid) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedProvider != null) {
                TextButton(onClick = { selectedProvider = null }) {
                    Text(stringResource(R.string.outages_change_provider))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
