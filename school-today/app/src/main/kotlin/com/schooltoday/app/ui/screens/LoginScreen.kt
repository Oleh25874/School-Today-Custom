package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.remote.TwoFactorMethod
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
    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val emailValid = state.email.contains("@") && state.email.contains(".")
    val passwordValid = state.password.length >= 6
    val codeValid = state.code.length == 6

    LaunchedEffect(state.step) {
        if (state.step == LoginStep.Done) onSignedIn()
    }

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.login_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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

            when (state.step) {
                LoginStep.Credentials -> CredentialsForm(
                    email = state.email,
                    onEmailChange = viewModel::setEmail,
                    password = state.password,
                    onPasswordChange = viewModel::setPassword,
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                    emailValid = emailValid,
                    passwordValid = passwordValid,
                    isLoading = state.isLoading,
                    errorText = state.error?.let { messageFor(it, state.errorMessage) },
                    onSubmit = viewModel::submit,
                )

                LoginStep.Code -> CodeForm(
                    code = state.code,
                    onCodeChange = viewModel::setCode,
                    codeValid = codeValid,
                    method = state.codeMethod,
                    isLoading = state.isLoading,
                    errorText = state.error?.let { messageFor(it, state.errorMessage) },
                    onConfirm = viewModel::submit,
                    onBackToCredentials = viewModel::backToCredentials,
                )

                LoginStep.Done -> Unit
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.login_hint_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.login_hint_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Button(
            onClick = onSubmit,
            enabled = emailValid && passwordValid && !isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(vertical = 2.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.login_next))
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
