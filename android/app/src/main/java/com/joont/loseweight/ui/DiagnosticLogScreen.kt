package com.joont.loseweight.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joont.loseweight.R
import com.joont.loseweight.data.diagnostics.DiagnosticLogPolicy
import com.joont.loseweight.ui.theme.Ink
import com.joont.loseweight.ui.theme.InkSoft
import com.joont.loseweight.ui.theme.Muted

@Composable
fun DiagnosticLogSettings(
    retentionDays: Int,
    busy: Boolean,
    suggestedFileName: String,
    onRetentionChange: (Int) -> Unit,
    onExport: (Uri) -> Unit,
) {
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExport(uri)
    }
    DiagnosticLogSettingsContent(
        retentionDays = retentionDays,
        busy = busy,
        onRetentionChange = onRetentionChange,
        onExportClick = { exportLauncher.launch(suggestedFileName) },
    )
}

@Composable
internal fun DiagnosticLogSettingsContent(
    retentionDays: Int,
    busy: Boolean,
    onRetentionChange: (Int) -> Unit,
    onExportClick: () -> Unit,
) {
    SoftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.diagnostic_log_private_title), color = Ink, fontWeight = FontWeight.Bold, style = AppText.Subtitle)
        Spacer(Modifier.height(5.dp))
        Text(
            stringResource(R.string.diagnostic_log_private_body),
            color = InkSoft,
            style = AppText.Body,
        )
    }
    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.diagnostic_log_retention_title), color = Ink, fontWeight = FontWeight.Bold, style = AppText.Subtitle)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DiagnosticLogPolicy.retentionDayOptions.forEach { days ->
                SelectPill(
                    label = stringResource(R.string.diagnostic_log_days, days),
                    selected = retentionDays == days,
                    onClick = { onRetentionChange(days) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.diagnostic_log_retention_limit, DiagnosticLogPolicy.maxEntries),
            color = Muted,
            style = AppText.Caption,
        )
    }
    Spacer(Modifier.height(12.dp))
    SoftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.diagnostic_log_export_title), color = Ink, fontWeight = FontWeight.Bold, style = AppText.Subtitle)
        Spacer(Modifier.height(5.dp))
        Text(
            stringResource(R.string.diagnostic_log_export_body),
            color = InkSoft,
            style = AppText.Body,
        )
        Spacer(Modifier.height(10.dp))
        CompactButton(
            text = stringResource(
                if (busy) R.string.diagnostic_log_export_busy else R.string.diagnostic_log_export_idle,
            ),
            onClick = onExportClick,
            modifier = Modifier.fillMaxWidth(),
            leadingGlyph = AppGlyph.EXPORT,
            filled = true,
            enabled = !busy,
            fillWidth = true,
        )
    }
}
