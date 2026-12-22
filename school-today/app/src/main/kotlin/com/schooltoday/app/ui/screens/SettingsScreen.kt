package com.schooltoday.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.SectionHeader
import com.schooltoday.app.ui.components.SettingsRow
import com.schooltoday.app.ui.theme.AccentPresetColors
import com.schooltoday.app.ui.theme.AppDesignStyle
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.AppThemeMode
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalIsDarkTheme
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.theme.designSpecOf
import com.schooltoday.app.ui.viewmodel.GradeNotificationsUiState
import com.schooltoday.app.ui.viewmodel.GradeNotificationsViewModel
import com.schooltoday.app.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    designStyle: AppDesignStyle,
    onDesignStyleChange: (AppDesignStyle) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    accentColorArgb: Long?,
    onAccentColorChange: (Long?) -> Unit,
    useDynamicColor: Boolean,
    onUseDynamicColorChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    gradeNotificationsViewModel: GradeNotificationsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gradeNotifications by gradeNotificationsViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingScheduleTitle by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    val permissionDeniedMessage = stringResource(R.string.grade_notifications_permission_denied)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            gradeNotificationsViewModel.setEnabled(true)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(permissionDeniedMessage)
            }
        }
    }

    if (editingScheduleTitle) {
        var titleInput by remember(state.secondScheduleTitle) { mutableStateOf(state.secondScheduleTitle) }
        AlertDialog(
            onDismissRequest = { editingScheduleTitle = false },
            title = { Text(stringResource(R.string.profile_second_schedule_rename_title)) },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text(stringResource(R.string.profile_second_schedule_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setSecondScheduleTitle(titleInput)
                        editingScheduleTitle = false
                    },
                ) {
                    Text(stringResource(R.string.account_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingScheduleTitle = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showColorPicker) {
        CustomColorPickerDialog(
            initialArgb = accentColorArgb ?: AccentPresetColors.first(),
            onApply = { argb ->
                onAccentColorChange(argb)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = Spacing.sm,
                    bottom = Spacing.screenBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SectionHeader(title = stringResource(R.string.profile_section_appearance))
                        AppCard(
                            contentPadding = PaddingValues(AppSpacing.lg),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                                val isDark = LocalIsDarkTheme.current
                                val currentSpec = LocalAppDesignSpec.current
                                val previewAccent = when {
                                    useDynamicColor -> MaterialTheme.colorScheme.primary
                                    accentColorArgb != null -> Color(accentColorArgb)
                                    else -> null
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                ) {
                                    AppDesignStyle.entries.forEach { style ->
                                        StylePreviewCard(
                                            style = style,
                                            isDark = isDark,
                                            accentOverride = previewAccent,
                                            selected = style == designStyle,
                                            onClick = { onDesignStyleChange(style) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val modes = AppThemeMode.entries
                                    modes.forEachIndexed { index, mode ->
                                        val labelRes = when (mode) {
                                            AppThemeMode.SYSTEM -> R.string.theme_system
                                            AppThemeMode.LIGHT -> R.string.theme_light
                                            AppThemeMode.DARK -> R.string.theme_dark
                                        }
                                        SegmentedButton(
                                            selected = mode == themeMode,
                                            onClick = { onThemeModeChange(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = modes.size,
                                            ),
                                            label = {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )

                                // Автоматичний вибір кольорів (Material You)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.settings_color_dynamic_title),
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_color_dynamic_sub),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = useDynamicColor,
                                            onCheckedChange = onUseDynamicColorChange,
                                        )
                                    }
                                }

                                // Мануальний вибір кольору акценту
                                Text(
                                    text = stringResource(R.string.settings_color_accent_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val isDefaultSelected = !useDynamicColor && accentColorArgb == null
                                    ColorSwatchButton(
                                        color = designSpecOf(designStyle, isDark).accentColor,
                                        selected = isDefaultSelected,
                                        isDefaultReset = true,
                                        onClick = { onAccentColorChange(null) },
                                    )

                                    AccentPresetColors.forEach { presetArgb ->
                                        val selected = !useDynamicColor && accentColorArgb == presetArgb
                                        ColorSwatchButton(
                                            color = Color(presetArgb),
                                            selected = selected,
                                            onClick = { onAccentColorChange(presetArgb) },
                                        )
                                    }

                                    val isCustomSelected = !useDynamicColor &&
                                        accentColorArgb != null &&
                                        accentColorArgb !in AccentPresetColors
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCustomSelected && accentColorArgb != null) {
                                                    Color(accentColorArgb)
                                                } else {
                                                    currentSpec.surfaceNestedColor
                                                },
                                            )
                                            .border(
                                                width = if (isCustomSelected) 2.5.dp else 1.dp,
                                                color = if (isCustomSelected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                                shape = CircleShape,
                                            )
                                            .clickable { showColorPicker = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isCustomSelected) Icons.Filled.Check else Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.settings_color_custom),
                                            tint = if (isCustomSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.profile_style_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SectionHeader(title = stringResource(R.string.profile_section_second_schedule))
                        AppCard(
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.EventNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.profile_second_schedule_toggle),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = stringResource(R.string.profile_second_schedule_toggle_sub),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = state.secondScheduleEnabled,
                                        onCheckedChange = viewModel::setSecondScheduleEnabled,
                                    )
                                }
                                if (state.secondScheduleEnabled) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    )
                                    SettingsRow(
                                        icon = Icons.Outlined.Edit,
                                        title = stringResource(R.string.profile_second_schedule_rename_title),
                                        subtitle = state.secondScheduleTitle,
                                        onClick = { editingScheduleTitle = true },
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SectionHeader(title = stringResource(R.string.profile_section_classroom))
                        AppCard(
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Assignment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.profile_classroom_toggle),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_classroom_toggle_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.classroomEnabled,
                                    onCheckedChange = viewModel::setClassroomEnabled,
                                )
                            }
                            if (state.classroomEnabled) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                    Text(
                                        text = stringResource(R.string.classroom_account_index_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.classroom_account_index_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                        (0..2).forEach { idx ->
                                            androidx.compose.material3.FilterChip(
                                                selected = state.classroomAccountIndex == idx,
                                                onClick = { viewModel.setClassroomAccountIndex(idx) },
                                                label = { Text("/u/$idx") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    GradeNotificationsSection(
                        state = gradeNotifications,
                        onToggle = { enabled ->
                            val needsPermission = enabled &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                gradeNotificationsViewModel.setEnabled(enabled)
                            }
                        },
                        onIntervalChange = gradeNotificationsViewModel::setInterval,
                        onCheckNow = gradeNotificationsViewModel::checkNow,
                        onTestNotification = gradeNotificationsViewModel::sendTestNotification,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun ColorSwatchButton(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    isDefaultReset: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            isDefaultReset -> Icon(
                imageVector = Icons.Outlined.RestartAlt,
                contentDescription = stringResource(R.string.settings_color_default),
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CustomColorPickerDialog(
    initialArgb: Long,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialHsl = remember(initialArgb) {
        FloatArray(3).also { ColorUtils.colorToHSL(initialArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsl[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsl[1].coerceIn(0.20f, 0.95f)) }

    val selectedColorInt = remember(hue, saturation) {
        ColorUtils.HSLToColor(floatArrayOf(hue, saturation, 0.45f))
    }
    val selectedColor = Color(selectedColorInt)
    var hexInput by remember(selectedColorInt) {
        mutableStateOf(String.format("#%06X", 0xFFFFFF and selectedColorInt))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = selectedColor,
                )
                Text(stringResource(R.string.settings_color_picker_title))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                // Живе прев'ю обраного кольору
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    )
                    Button(
                        onClick = {},
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = selectedColor,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("12")
                    }
                }

                Column {
                    Text(
                        text = stringResource(R.string.settings_color_hue),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red,
                                        Color.Yellow,
                                        Color.Green,
                                        Color.Cyan,
                                        Color.Blue,
                                        Color.Magenta,
                                        Color.Red,
                                    ),
                                ),
                            ),
                    )
                    Slider(
                        value = hue,
                        onValueChange = { hue = it },
                        valueRange = 0f..360f,
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.settings_color_saturation),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = saturation,
                        onValueChange = { saturation = it },
                        valueRange = 0.20f..0.95f,
                    )
                }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.take(7)
                        val clean = raw.trim().removePrefix("#")
                        if (clean.length == 6) {
                            clean.toLongOrNull(16)?.let { rgb ->
                                val parsed = (0xFF000000L or rgb).toInt()
                                val hsl = FloatArray(3)
                                ColorUtils.colorToHSL(parsed, hsl)
                                hue = hsl[0]
                                saturation = hsl[1].coerceIn(0.20f, 0.95f)
                            }
                        }
                    },
                    label = { Text(stringResource(R.string.settings_color_hex)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(selectedColor.toArgb().toLong() and 0xFFFFFFFFL) }) {
                Text(stringResource(R.string.settings_color_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun StylePreviewCard(
    style: AppDesignStyle,
    isDark: Boolean,
    accentOverride: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewSpec = remember(style, isDark, accentOverride) {
        designSpecOf(style, isDark, accentOverride)
    }
    val labelRes = when (style) {
        AppDesignStyle.CLASSIC -> R.string.style_classic
        AppDesignStyle.EDITORIAL -> R.string.style_editorial
        AppDesignStyle.LIQUID_GLASS -> R.string.style_liquid_glass
    }
    val outerShape = RoundedCornerShape(12.dp)
    val outerBorder = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }

    Column(
        modifier = modifier
            .clip(outerShape)
            .border(outerBorder, outerShape)
            .clickable(onClick = onClick)
            .padding(AppSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(previewSpec.backgroundColor)
                .drawBehind {
                    if (previewSpec.ambientGlowColors.isNotEmpty()) {
                        val c1 = previewSpec.ambientGlowColors.first()
                        val c2 = previewSpec.ambientGlowColors.getOrElse(1) { c1 }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(c1, Color.Transparent),
                                center = Offset(size.width * 0.25f, size.height * 0.25f),
                                radius = size.maxDimension * 0.8f,
                            ),
                            radius = size.maxDimension * 0.8f,
                            center = Offset(size.width * 0.25f, size.height * 0.25f),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(c2, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.85f),
                                radius = size.maxDimension * 0.7f,
                            ),
                            radius = size.maxDimension * 0.7f,
                            center = Offset(size.width * 0.85f, size.height * 0.85f),
                        )
                    }
                }
                .padding(AppSpacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            val miniCardShape = RoundedCornerShape(previewSpec.cardRadius.coerceAtMost(14.dp))
            val miniBorderModifier = when {
                previewSpec.borderBrush != null -> Modifier.border(
                    width = previewSpec.borderWidth,
                    brush = previewSpec.borderBrush,
                    shape = miniCardShape,
                )
                previewSpec.borderColor != Color.Unspecified && previewSpec.borderWidth > 0.dp -> Modifier.border(
                    width = previewSpec.borderWidth,
                    color = previewSpec.borderColor,
                    shape = miniCardShape,
                )
                else -> Modifier
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(miniCardShape)
                    .background(previewSpec.surfaceColor)
                    .then(miniBorderModifier)
                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(previewSpec.textPrimary.copy(alpha = 0.8f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 18.dp, height = 3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(previewSpec.textSecondary.copy(alpha = 0.5f)),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(previewSpec.badgeRadius.coerceAtMost(8.dp)))
                        .background(previewSpec.accentColor)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "12",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = if (previewSpec.useTabularNums) "tnum" else null,
                        ),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeNotificationsSection(
    state: GradeNotificationsUiState,
    onToggle: (Boolean) -> Unit,
    onIntervalChange: (Long) -> Unit,
    onCheckNow: () -> Unit,
    onTestNotification: () -> Unit,
) {
    val intervals = listOf(
        15L to R.string.grade_notifications_interval_15,
        30L to R.string.grade_notifications_interval_30,
        60L to R.string.grade_notifications_interval_60,
        120L to R.string.grade_notifications_interval_120,
    )

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(title = stringResource(R.string.profile_section_grade_notifications))
        AppCard(
            contentPadding = PaddingValues(AppSpacing.lg),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.grade_notifications_toggle),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.grade_notifications_toggle_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.enabled,
                        onCheckedChange = onToggle,
                    )
                }

                Text(
                    text = stringResource(R.string.grade_notifications_interval),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (state.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    intervals.forEach { (minutes, labelRes) ->
                        FilterChip(
                            selected = state.intervalMinutes == minutes,
                            onClick = { onIntervalChange(minutes) },
                            enabled = state.enabled,
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    FilledTonalButton(
                        onClick = onCheckNow,
                        enabled = state.isSignedIn,
                        contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.grade_notifications_check_now),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    OutlinedButton(
                        onClick = onTestNotification,
                        contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.grade_notifications_test),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }

                BatteryOptimizationHint(enabled = state.enabled)
            }
        }
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun BatteryOptimizationHint(enabled: Boolean) {
    if (!enabled) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    var ignoringBattery by remember(powerManager, context) {
        mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true)
    }

    DisposableEffect(lifecycleOwner, powerManager, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (ignoringBattery) return

    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.grade_notifications_battery_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.grade_notifications_battery_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = {
                val requestIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                runCatching { context.startActivity(requestIntent) }
                    .onFailure { runCatching { context.startActivity(fallbackIntent) } }
            },
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(stringResource(R.string.grade_notifications_battery_action))
        }
    }
}
