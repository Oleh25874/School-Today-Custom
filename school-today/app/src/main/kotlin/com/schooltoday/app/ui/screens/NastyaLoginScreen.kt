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
import com.schooltoday.app.ui.viewmodel.NastyaLoginViewModel

/**
 * Екран входу для акаунта Насті — стилістично ідентичний основному LoginScreen,
 * але використовує NastyaLoginViewModel (ізольовані сховища).
 */
@Composable
fun NastyaLoginScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NastyaLoginViewModel = viewModel(factory = AppViewModelProvider.Factory),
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

    LaunchedEffect(Unit) {
        viewModel.loadSchools()
    }

    val regions = state.schools.map { it.region }.distinct().sorted()

    Column(modifier = modifier.fillMaxSize()) {
        DetailTopBar(
            title = stringResource(R.string.nastya_login_title),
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
                subtitle = stringResource(R.string.nastya_login_subtitle),
            )

            if (state.schoolsLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                SchoolSelector(
                    selected = state.selectedSchool,
                    schools = state.schools,
                    onSelect = { viewModel.setSchool(it); showSchools = false },
                    onOpen = { showSchools = true },
                    isOpen = showSchools,
                    onClose = { showSchools = false },
                )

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