package com.schooltoday.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.EmptyState

@Composable
fun StudyScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = Icons.Outlined.MenuBook,
        title = stringResource(R.string.study_empty_title),
        body = stringResource(R.string.study_empty_body),
        modifier = modifier,
    )
}
