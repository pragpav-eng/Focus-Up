package com.dailyflow.feature.reports

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dailyflow.R
import com.dailyflow.core.ui.MessageView
import com.dailyflow.core.ui.ScreenScaffold

/** Placeholder: analytics arrive with the usage-monitoring phase (needs a ViewModel + UsageStats). */
@Composable
fun ReportsScreen() {
    ScreenScaffold(stringResource(R.string.nav_reports), stringResource(R.string.reports_subtitle)) {
        MessageView(
            Icons.Outlined.BarChart,
            stringResource(R.string.reports_empty_title),
            stringResource(R.string.reports_empty_message),
        )
    }
}
