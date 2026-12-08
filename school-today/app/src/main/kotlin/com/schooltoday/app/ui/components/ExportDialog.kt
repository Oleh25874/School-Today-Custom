package com.schooltoday.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.data.export.ExportFormat
import com.schooltoday.app.ui.theme.AppSize
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec

/**
 * Спільний діалог вибору формату експорту (PNG-картка або PDF-документ).
 */
@Composable
fun ExportFormatDialog(
    onSelect: (ExportFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalAppDesignSpec.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_format_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Button(
                    onClick = { onSelect(ExportFormat.PNG) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSize.primaryButtonHeight),
                    shape = RoundedCornerShape(spec.controlRadius),
                ) {
                    Text(stringResource(R.string.export_format_png))
                }
                OutlinedButton(
                    onClick = { onSelect(ExportFormat.PDF) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSize.primaryButtonHeight),
                    shape = RoundedCornerShape(spec.controlRadius),
                ) {
                    Text(stringResource(R.string.export_format_pdf))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
