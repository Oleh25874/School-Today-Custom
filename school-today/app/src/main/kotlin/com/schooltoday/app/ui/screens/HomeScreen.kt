package com.schooltoday.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.EmptyState

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Outlined.Home,
        title = stringResource(R.string.home_empty_title),
        body = stringResource(R.string.home_empty_body),
        modifier = modifier,
    )
}
