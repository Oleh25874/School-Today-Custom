package com.schooltoday.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.EmptyState

@Composable
fun ProfileScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Outlined.Person,
        title = stringResource(R.string.profile_empty_title),
        body = stringResource(R.string.profile_empty_body),
        modifier = modifier,
    )
}
