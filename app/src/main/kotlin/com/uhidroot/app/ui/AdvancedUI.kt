package com.uhidroot.app.ui

import com.uhidroot.app.backend.TimeStamps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uhidroot.app.R
import com.uhidroot.app.domain.model.UserProfileFile
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.util.Locale

private fun Modifier.preferencePageItem(): Modifier =
    this.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)

@Composable
private fun ProfileHintBanner(
    text: String,
    modifier: Modifier = Modifier,
    warning: Boolean = false,
    title: String? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = if (warning) {
            CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.errorContainer,
                contentColor = MiuixTheme.colorScheme.onErrorContainer,
            )
        } else {
            CardDefaults.defaultColors()
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (warning) MiuixTheme.colorScheme.onErrorContainer
                    else MiuixTheme.colorScheme.onSurface,
                )
            }
            if (text.isNotBlank()) {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    color = if (warning) MiuixTheme.colorScheme.onErrorContainer
                    else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** 高级页：只保留参数入口与关于。 */
@Composable
internal fun AdvancedScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.advanced_settings),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = actions::onCloseAdvanced) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pageContentPadding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "parameters") {
                Card {
                    ArrowPreference(
                        title = stringResource(R.string.parameters),
                        summary = stringResource(R.string.parameters_summary),
                        onClick = actions::onOpenParameters,
                    )
                }
            }
            item(key = "about") {
                Card {
                    ArrowPreference(
                        title = stringResource(R.string.about),
                        summary = stringResource(R.string.about_summary),
                        onClick = actions::onShowAbout,
                    )
                }
            }
        }
    }
}

/** 参数页：当前生效配置档、加载配置入口、全局参数入口。 */
@Composable
internal fun ParameterScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.parameters),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = actions::onCloseParameters) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pageContentPadding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "loaded") {
                ProfileHintBanner(
                    text = state.activeUserProfile?.let { stringResource(R.string.loaded_user_profile, it) }
                        ?: stringResource(R.string.builtin_profile_label, state.executionRelease),
                )
            }
            item(key = "load") {
                Card {
                    ArrowPreference(
                        title = stringResource(R.string.load_config_title),
                        summary = stringResource(R.string.load_config_summary),
                        onClick = actions::onOpenLoadConfig,
                    )
                }
            }
            item(key = "fields") {
                Card {
                    ArrowPreference(
                        title = stringResource(R.string.edit_loaded_profile),
                        summary = stringResource(R.string.override_summary),
                        onClick = actions::onOpenProfileEditor,
                    )
                }
            }
            item(key = "export") {
                TextButton(
                    text = stringResource(R.string.override_export),
                    onClick = actions::onExportProfile,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 配置档列表：导入、OTA、本地镜像、内置档与用户配置档。 */
@Composable
internal fun LoadConfigScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.load_config_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = actions::onCloseLoadConfig) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pageContentPadding(
                paddingValues, top = 0.dp, bottom = 0.dp, horizontalMin = 0.dp,
            ),
        ) {
            item(key = "top-space") { Spacer(Modifier.height(12.dp)) }
            item(key = "import-json") {
                Card(modifier = Modifier.preferencePageItem()) {
                    ArrowPreference(
                        title = stringResource(R.string.action_import_offsets_json),
                        onClick = actions::onImportProfile,
                    )
                }
            }
            item(key = "parse-ota") {
                Card(modifier = Modifier.preferencePageItem()) {
                    ArrowPreference(
                        title = stringResource(R.string.action_parse_ota),
                        onClick = actions::onParseOta,
                    )
                }
            }
            item(key = "parse-image") {
                Card(modifier = Modifier.preferencePageItem()) {
                    ArrowPreference(
                        title = stringResource(R.string.action_parse),
                        onClick = actions::onParseImage,
                    )
                }
            }
            item(key = "builtin") {
                Card(modifier = Modifier.preferencePageItem()) {
                    ArrowPreference(
                        title = stringResource(R.string.load_builtin_auto),
                        /* 「自动匹配」这一行判断的是"切回内置档是否安全"（索引里有本机内核），
                         * 与主界面卡片"当前档是否与本机内核一致"是两个不同的问题。 */
                        summary = if (state.builtinAvailable) {
                            stringResource(R.string.load_builtin_summary)
                        } else {
                            stringResource(R.string.builtin_unavailable_hint)
                        },
                        onClick = { actions.onUseBuiltinAuto() },
                        endActions = {
                            if (state.activeUserProfile == null) {
                                Text(
                                    text = stringResource(R.string.user_profile_loaded_badge),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OverrideHighlight,
                                )
                            }
                        },
                    )
                }
            }
            if (state.userProfiles.isEmpty()) {
                item(key = "user-empty") {
                    ProfileHintBanner(
                        text = stringResource(R.string.user_profiles_empty),
                        modifier = Modifier.preferencePageItem(),
                    )
                }
            }
            items(state.userProfiles, key = { it.name }) { profile ->
                UserProfileCard(
                    profile = profile,
                    loaded = profile.name == state.activeUserProfile,
                    onClick = { actions.onOpenUserProfileDetail(profile.name) },
                    modifier = Modifier.preferencePageItem(),
                )
            }
            item(key = "bottom-space") {
                Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun UserProfileCard(
    profile: UserProfileFile,
    loaded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        val status = if (profile.parseError) {
            stringResource(R.string.user_profile_parse_error)
        } else {
            releaseSummary(profile.releases)
        }
        val metadata = stringResource(
            R.string.user_profile_meta,
            formatFileSize(profile.sizeBytes),
            formatProfileTime(profile.importedAt),
        )
        ArrowPreference(
            title = profile.name,
            summary = status + "\n" + metadata,
            onClick = onClick,
            endActions = {
                if (loaded) {
                    Icon(
                        imageVector = MiuixIcons.Basic.Check,
                        contentDescription = stringResource(R.string.user_profile_loaded_badge),
                        tint = OverrideHighlight,
                    )
                }
            },
        )
    }
}

/** 单个用户配置档：加载/卸载、导出、重命名、删除。 */
@Composable
internal fun UserProfileDetailScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
    name: String,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val profile = state.userProfiles.firstOrNull { it.name == name }
    val loaded = name == state.activeUserProfile
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.user_profile_detail),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = actions::onCloseUserProfileDetail) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pageContentPadding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "info") {
                val details = if (profile == null) "" else buildList {
                    add(
                        if (profile.parseError) stringResource(R.string.user_profile_parse_error)
                        else releaseSummary(profile.releases),
                    )
                    add(
                        stringResource(
                            R.string.user_profile_meta,
                            formatFileSize(profile.sizeBytes),
                            formatProfileTime(profile.importedAt),
                        ),
                    )
                    if (loaded) add(stringResource(R.string.user_profile_loaded_badge))
                }.joinToString("\n")
                ProfileHintBanner(
                    title = profile?.name ?: name,
                    text = details,
                    warning = profile?.parseError == true,
                )
            }
            if (profile != null) {
                item(key = "load") {
                    TextButton(
                        text = stringResource(
                            if (loaded) R.string.user_profile_unload else R.string.user_profile_load,
                        ),
                        onClick = {
                            if (loaded) actions.onUnloadUserProfile()
                            else actions.onLoadUserProfile(profile.name)
                        },
                        colors = if (loaded) {
                            ButtonDefaults.textButtonColors()
                        } else {
                            ButtonDefaults.textButtonColorsPrimary()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(key = "export") {
                    TextButton(
                        text = stringResource(R.string.user_profile_export),
                        onClick = { actions.onUserProfileExport(profile.name) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(key = "rename") {
                    TextButton(
                        text = stringResource(R.string.user_profile_rename),
                        onClick = { actions.onUserProfileRename(profile.name) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(key = "delete") {
                    TextButton(
                        text = stringResource(R.string.user_profile_delete),
                        onClick = { actions.onUserProfileDelete(profile.name) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    val deleteTarget = state.userProfileDeleteTarget
    OverlayDialog(
        show = deleteTarget != null,
        title = stringResource(R.string.user_profile_delete_title),
        summary = deleteTarget?.let { stringResource(R.string.user_profile_delete_message, it) },
        onDismissRequest = actions::onUserProfileDeleteDismiss,
        content = {
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.cancel),
                    onClick = actions::onUserProfileDeleteDismiss,
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.user_profile_delete),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = actions::onUserProfileDeleteConfirm,
                )
            }
        },
    )
}

/** 全局参数编辑：4 个工具参数。改动先落在草稿，点「保存」并通过校验后才写入。 */
@Composable
internal fun ProfileEditorScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.override_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = actions::onCloseProfileEditor) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pageContentPadding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "banner") {
                ProfileHintBanner(
                    text = state.activeUserProfile?.let { stringResource(R.string.loaded_user_profile, it) }
                        ?: stringResource(R.string.builtin_profile_label, state.executionRelease),
                    modifier = Modifier.preferencePageItem(),
                )
            }
            item(key = "fields") {
                ExecutionEditor(
                    state = state,
                    actions = actions,
                    modifier = Modifier.preferencePageItem(),
                )
            }
            item(key = "hint") {
                ProfileHintBanner(
                    text = stringResource(R.string.parameter_save_hint),
                    modifier = Modifier.preferencePageItem(),
                )
            }
            item(key = "actions") {
                Column(
                    modifier = Modifier.preferencePageItem(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.action_save_parameters),
                        onClick = actions::onSaveGeneral,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.action_export_current),
                        onClick = actions::onExportProfile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.action_reset_defaults),
                        onClick = actions::onResetGeneral,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item(key = "bottom-space") {
                Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }
}

private fun releaseSummary(releases: List<String>): String {
    if (releases.isEmpty()) return ""
    val head = releases.take(3).joinToString(", ")
    return if (releases.size > 3) head + " +" + (releases.size - 3) else head
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> bytes.toString() + " B"
}

private fun formatProfileTime(millis: Long): String =
    TimeStamps.displayStamp(millis)
