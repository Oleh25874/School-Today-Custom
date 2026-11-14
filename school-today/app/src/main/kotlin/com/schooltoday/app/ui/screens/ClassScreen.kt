package com.schooltoday.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.EmptyState

@Composable
fun ClassScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Outlined.Groups,
        title = stringResource(R.string.class_empty_title),
        body = stringResource(R.string.class_empty_body),
        modifier = modifier,
    )
}
