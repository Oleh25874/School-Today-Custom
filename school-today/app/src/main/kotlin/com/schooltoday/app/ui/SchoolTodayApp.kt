package com.schooltoday.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.schooltoday.app.ui.theme.SchoolTodayTheme

/**
 * Тимчасова точка входу каркасу проєкту.
 * Реальна навігація (розклад, оцінки, ДЗ, профіль) з'явиться на етапі 3.
 */
@Composable
fun SchoolTodayApp() {
    SchoolTodayTheme {
        Scaffold { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "School Today",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Каркас зібрано. Далі — розклад, оцінки та домашні завдання.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
