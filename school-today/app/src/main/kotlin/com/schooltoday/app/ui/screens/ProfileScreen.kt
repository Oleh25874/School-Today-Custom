package com.schooltoday.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.BuildConfig
import com.schooltoday.app.R
import com.schooltoday.app.model.formatBirthday
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.SectionHeader
import com.schooltoday.app.ui.components.SettingsRow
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    designStyle: AppDesignStyle,
    onDesignStyleChange: (AppDesignStyle) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
    gradeNotificationsViewModel: GradeNotificationsViewModel =
        viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gradeNotifications by gradeNotificationsViewModel.state.collectAsStateWithLifecycle()
    val accountTitle = stringResource(R.string.account_title)
    val connectChildTitle = stringResource(R.string.connect_child_title)
    val session = state.session
    var confirmSignOut by remember { mutableStateOf(false) }
    var editingScheduleTitle by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val permissionDenied = stringResource(R.string.grade_notifications_permission_denied)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            gradeNotificationsViewModel.setEnabled(true)
        } else {
            scope.launch { snackbarHostState.showSnackbar(permissionDenied) }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        viewModel.signOut()
                    },
                ) {
                    Text(stringResource(R.string.profile_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (editingScheduleTitle) {
        var draftTitle by remember(state.secondScheduleTitle) {
            mutableStateOf(state.secondScheduleTitle)
        }
        AlertDialog(
            onDismissRequest = { editingScheduleTitle = false },
            title = { Text(stringResource(R.string.profile_second_schedule_rename_title)) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text(stringResource(R.string.profile_second_schedule_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setSecondScheduleTitle(draftTitle)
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

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            ScreenHeader(title = stringResource(R.string.tab_profile))
        }

        item {
            ProfileCard(
                name = session?.name?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.profile_guest_name),
                subtitle = when {
                    session == null -> stringResource(R.string.profile_account_none)
                    !session.selectedPupil?.className.isNullOrBlank() ->
                        session.selectedPupil?.className.orEmpty()
                    else -> session.email
                },
            )
        }

        if (session != null && session.pupils.size > 1) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SectionHeader(title = stringResource(R.string.profile_children))
                    AppCard(
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            session.pupils.forEach { pupil ->
                                val selected = pupil.id == session.selectedPupilId
                                SettingsRow(
                                    icon = Icons.Outlined.SwitchAccount,
                                    title = pupil.name,
                                    subtitle = formatBirthday(pupil.birthday) ?: pupil.className,
                                    isSelected = selected,
                                    onClick = { viewModel.selectPupil(pupil.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader(title = stringResource(R.string.profile_section_appearance))
                AppCard(
                    contentPadding = PaddingValues(AppSpacing.lg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                        // Горизонтальний ряд із 3 візуальних міні-прев'ю стилів
                        val isDark = LocalIsDarkTheme.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            AppDesignStyle.entries.forEach { style ->
                                StylePreviewCard(
                                    style = style,
                                    isDark = isDark,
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
                                imageVector = Icons.Outlined.EventNote,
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
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader(title = stringResource(R.string.profile_section_account))
                AppCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        if (session == null) {
                            SettingsRow(
                                icon = Icons.AutoMirrored.Outlined.Login,
                                title = stringResource(R.string.profile_sign_in),
                                subtitle = stringResource(R.string.profile_sign_in_sub),
                                onClick = onSignIn,
                            )
                        } else {
                            SettingsRow(
                                icon = Icons.AutoMirrored.Outlined.ExitToApp,
                                title = stringResource(R.string.profile_sign_out),
                                subtitle = session.email,
                                onClick = { confirmSignOut = true },
                            )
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

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader(title = stringResource(R.string.profile_section_about))
                AppCard(
                    contentPadding = PaddingValues(AppSpacing.lg),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.profile_about_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.profile_about_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.profile_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.sm),
                        )
                    }
                }
            }
        }
    }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.grade_notifications_check_now),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onTestNotification,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.grade_notifications_test),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(name: String, subtitle: String) {
    AppCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(AppSpacing.lg)
                        .size(24.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StylePreviewCard(
    style: AppDesignStyle,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewSpec = remember(style, isDark) { designSpecOf(style, isDark) }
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
