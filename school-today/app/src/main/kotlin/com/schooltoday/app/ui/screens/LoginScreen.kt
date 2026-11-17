package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff

import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.remote.TwoFactorMethod
import com.schooltoday.app.model.School
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.LoginStep
import com.schooltoday.app.ui.viewmodel.LoginViewModel

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsState()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showSchools by rememberSaveable { mutableStateOf(false) }
    var showRegions by rememberSaveable { mutableStateOf(false) }

    val emailValid = state.email.contains("@") && state.email.contains(".")
    val passwordValid = state.password.length >= 6
    val codeValid = state.code.length == 6

    LaunchedEffect(state.step) {
        if (state.step == LoginStep.Done) onSignedIn()
    }

    // Завантажити реальний список шкіл з API при відкритті екрану входу.
    LaunchedEffect(Unit) {
        viewModel.loadSchools()
    }

    // Регіони поєднуються із отриманих із API шкіл.
    val regions = state.schools.map { it.region }.distinct().sorted()

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.login_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    bottom = Spacing.screenBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            ScreenHeader(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.login_subtitle),
            )

            // Завантаження списку шкіл із API
            if (state.schoolsLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                // Вибір школи (як у старому додатку)
                SchoolSelector(
                    selected = state.selectedSchool,
                    schools = state.schools,
                    onSelect = { viewModel.setSchool(it); showSchools = false },
                    onOpen = { showSchools = true },
                    isOpen = showSchools,
                    onClose = { showSchools = false },
                )

                // Вибір регіону
                RegionSelector(
                    selected = state.selectedRegion,
                    regions = regions,
                    onSelect = { viewModel.setRegion(it); showRegions = false },
                    onOpen = { showRegions = true },
                    isOpen = showRegions,
                    onClose = { showRegions = false },
                )
            }

            val errorText = state.error?.let { messageFor(it, state.errorMessage) }

            when (state.step) {
                LoginStep.Credentials -> CredentialsForm(
                    email = state.email,
                    onEmailChange = { viewModel.setEmail(it) },
                    password = state.password,
                    onPasswordChange = { viewModel.setPassword(it) },
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                    emailValid = emailValid,
                    passwordValid = passwordValid,
                    isLoading = state.isLoading,
                    errorText = errorText,
                    rememberMe = state.rememberMe,
                    onRememberMeChange = viewModel::setRememberMe,
                    onSubmit = { viewModel.submit() },
                )

                LoginStep.Code -> CodeForm(
                    code = state.code,
                    onCodeChange = viewModel::setCode,
                    codeValid = codeValid,
                    method = state.codeMethod,
                    isLoading = state.isLoading,
                    errorText = errorText,
                    onConfirm = { viewModel.submit() },
                    onBackToCredentials = { viewModel.backToCredentials() },
                )

                LoginStep.Done -> Unit
            }

            RegisterFooter()

        }
    }
}

/** Рядок вибору школи — клікабельне поле-картка з повною шириною. */
@Composable
private fun SchoolSelector(
    selected: School?,
    schools: List<School>,
    onSelect: (School) -> Unit,
    onOpen: () -> Unit,
    isOpen: Boolean,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { onOpen() },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.login_school),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = selected?.name ?: stringResource(R.string.login_select_school),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isOpen) "▲" else "▼",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isOpen) {
            SchoolDropdown(schools = schools, onSelect = onSelect, onClose = onClose)
        }
    }
}

/** Розкривний список шкіл. */
@Composable
private fun SchoolDropdown(
    schools: List<School>,
    onSelect: (School) -> Unit,
    onClose: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(schools, key = { it.id }) { school ->
                TextButton(
                    onClick = { onSelect(school) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = school.name,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/** Рядок вибору регіону — клікабельне поле-картка з повною шириною. */
@Composable
private fun RegionSelector(
    selected: String?,
    regions: List<String>,
    onSelect: (String) -> Unit,
    onOpen: () -> Unit,
    isOpen: Boolean,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { onOpen() },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.login_region),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = selected ?: stringResource(R.string.login_select_region),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isOpen) "▲" else "▼",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isOpen) {
            RegionDropdown(regions = regions, onSelect = onSelect, onClose = onClose)
        }
    }
}

/** Розкривний список регіонів. */
@Composable
private fun RegionDropdown(
    regions: List<String>,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(regions, key = { it }) { region ->
                TextButton(
                    onClick = { onSelect(region) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = region,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/** Мережеві й серверні помилки — людською мовою. */
@Composable
private fun messageFor(
    error: com.schooltoday.app.data.DataError,
    serverMessage: String?,
): String = when (error) {
    com.schooltoday.app.data.DataError.Network -> stringResource(R.string.error_network_body)
    com.schooltoday.app.data.DataError.Unauthorized ->
        serverMessage ?: stringResource(R.string.login_error_invalid)

    is com.schooltoday.app.data.DataError.Unknown ->
        serverMessage ?: error.detail ?: stringResource(R.string.error_unknown_body)
}

@Composable
private fun CredentialsForm(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePasswordVisibility: () -> Unit,
    emailValid: Boolean,
    passwordValid: Boolean,
    isLoading: Boolean,
    errorText: String?,
    rememberMe: Boolean,
    onRememberMeChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text(stringResource(R.string.login_email)) },
            singleLine = true,
            enabled = !isLoading,
            isError = email.isNotEmpty() && !emailValid,
            supportingText = if (email.isNotEmpty() && !emailValid) {
                { Text(stringResource(R.string.login_email_error)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text(stringResource(R.string.login_password)) },
            singleLine = true,
            enabled = !isLoading,
            isError = password.isNotEmpty() && !passwordValid,
            supportingText = if (password.isNotEmpty() && !passwordValid) {
                { Text(stringResource(R.string.login_password_error)) }
            } else {
                null
            },
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = onTogglePasswordVisibility) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Filled.VisibilityOff
                        } else {
                            Icons.Filled.Visibility
                        },
                        contentDescription = stringResource(R.string.login_show_password),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorText != null) {
            ErrorText(errorText)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            androidx.compose.material3.Checkbox(
                checked = rememberMe,
                onCheckedChange = onRememberMeChange,
            )
            Text(
                text = stringResource(R.string.login_remember_me),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = { /* TODO: forgot password */ },
                enabled = !isLoading,
            ) {
                Text(stringResource(R.string.login_forgot_password))
            }
        }

        Button(
            onClick = {
                if (emailValid && passwordValid && !isLoading) {
                    onSubmit()
                }
            },
            enabled = emailValid && passwordValid && !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(top = Spacing.xs),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(vertical = 2.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(
                    text = stringResource(R.string.login_sign_in),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun CodeForm(
    code: String,
    onCodeChange: (String) -> Unit,
    codeValid: Boolean,
    method: TwoFactorMethod,
    isLoading: Boolean,
    errorText: String?,
    onConfirm: () -> Unit,
    onBackToCredentials: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            text = stringResource(R.string.login_2fa_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = when (method) {
                TwoFactorMethod.Email -> stringResource(R.string.login_2fa_email)
                TwoFactorMethod.Authenticator -> stringResource(R.string.login_2fa_auth)
                TwoFactorMethod.Unknown -> stringResource(R.string.login_2fa_body)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            label = { Text(stringResource(R.string.login_code)) },
            singleLine = true,
            enabled = !isLoading,
            isError = code.isNotEmpty() && !codeValid,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorText != null) {
            ErrorText(errorText)
        }

        Button(
            onClick = onConfirm,
            enabled = codeValid && !isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(vertical = 2.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.login_confirm))
            }
        }

        TextButton(
            onClick = onBackToCredentials,
            enabled = !isLoading,
        ) {
            Text(stringResource(R.string.login_change_data))
        }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

/** Заглушка «Немає облікового запису?» + реєстрація. */
@Composable
private fun RegisterFooter(
    onRegister: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.login_no_account),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onRegister,
        ) {
            Text(stringResource(R.string.login_register))
        }
    }
}
