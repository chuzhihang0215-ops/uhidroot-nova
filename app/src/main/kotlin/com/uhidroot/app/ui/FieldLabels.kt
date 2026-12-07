package com.uhidroot.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.uhidroot.app.R
import com.uhidroot.app.domain.model.ToolFields

/** 本项目参数的显示名；未知路径回退到调用方给的短名。 */
@Composable
internal fun fieldLabel(path: String, fallback: String): String =
    toolFieldLabel(path) ?: fallback

@Composable
private fun toolFieldLabel(path: String): String? = when (path) {
    ToolFields.SPRAY -> stringResource(R.string.field_spray)
    ToolFields.SPREAD_COUNT -> stringResource(R.string.field_spread_count)
    ToolFields.SPREAD_WINDOW -> stringResource(R.string.field_spread_window)
    ToolFields.MODE -> stringResource(R.string.field_mode)
    else -> null
}
