package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ProfileViewModel

@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val session = state.session
    var confirmSignOut by remember { mutableStateOf(false) }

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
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
                SectionHeader(title = stringResource(R.string.settings_title))
                AppCard(
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SettingsRow(
                        icon = Icons.Outlined.Settings,
                        title = stringResource(R.string.settings_title),
                        subtitle = stringResource(R.string.settings_row_subtitle),
                        onClick = onOpenSettings,
                    )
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
                shape = CircleShape,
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
