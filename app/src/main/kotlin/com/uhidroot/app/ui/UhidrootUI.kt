package com.uhidroot.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uhidroot.app.R
import com.uhidroot.app.domain.model.ExecutionFieldValue
import com.uhidroot.app.domain.model.LogTone
import com.uhidroot.app.domain.model.ManagerCandidate
import com.uhidroot.app.domain.model.ToolFields
import com.uhidroot.app.domain.model.UserProfileFile
import com.uhidroot.app.domain.model.ShizukuStatus
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

data class UhidrootUiState(
    val deviceName: String = "",
    val kernelRelease: String = "",
    val socName: String = "",
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val running: Boolean = false,
    val safeModeEnabled: Boolean = false,
    /** App 级开关：加载后自动用户态重启。 */
    val softRebootEnabled: Boolean = false,
    val allowUnvalidatedEnabled: Boolean = false,
    val executionSheetVisible: Boolean = false,
    val executionSheetDismissible: Boolean = false,
    /** 对话框的完整状态。旧实现用 7 个字段 + DialogType 描述同一个对话框。 */
    val dialog: DialogState = DialogState.None,
    val logLines: List<UhidrootLogLine> = emptyList(),
    val executionRelease: String = "",
    val executionHasProfile: Boolean = false,
    val executionFields: List<ExecutionFieldValue> = emptyList(),
    /** 执行核选择（首页下拉）：当前核 + 全部可选项描述。 */
    val cpuCore: Int = 0,
    val cpuOptions: List<Pair<Int, String>> = emptyList(),
    val cpuPickerVisible: Boolean = false,
    val executionEditing: Map<String, String> = emptyMap(),
    /** 当前页面。旧实现用 5 个布尔表达同一件事，且与 backStack 三处冗余。 */
    val screen: AppScreen = AppScreen.Main,
    /** Verbatim documents in the user profile folder, newest first. */
    val userProfiles: List<UserProfileFile> = emptyList(),
    /** Loaded user document; null means the built-in profile is active. */
    val activeUserProfile: String? = null,
    /** 当前内核是否命中内置档（false 时执行会被闸门拒绝，需要先解析一次） */
    val builtinMatched: Boolean = true,
    /** 本机内核在内置索引里是否存在（「自动匹配」行据此提示切回是否安全）。 */
    val builtinAvailable: Boolean = true,
    /** 内置档来源标签，如「内置档 g9bc34d5b0c79」 */
    val builtinLabel: String = "",
    /** File name of the open user-profile detail screen, null when closed. */
    val userProfileDetail: String? = null,
    val userProfileRenameTarget: String? = null,
    val userProfileDeleteTarget: String? = null,
    val managerCandidates: List<ManagerCandidate> = emptyList(),
    val selectedManagerPackage: String? = null,
    val managerPickerVisible: Boolean = false,
)

sealed interface DialogState {
    data object None : DialogState

    /** 单输入框 + 取消/确认。 */
    data class Input(
        val titleRes: Int,
        val hintRes: Int,
        val value: String,
        val confirmLabelRes: Int,
    ) : DialogState

    /** 纯提示，可选一个"打开指南"按钮。 */
    data class Notice(
        val titleRes: Int,
        val messageRes: Int,
        val docUrl: String? = null,
    ) : DialogState
}

/* 直接携带语义化的 LogTone：旧实现在 ViewModel 里 tone -> Int、UI 再 Int -> Color，
 * 等于同一个枚举被编码成魔数再解码回来。 */
data class UhidrootLogLine(val text: String, val tone: LogTone)

interface UhidrootActions {
    fun onRun()
    fun onProfileInvalid()
    fun onStatusClick()
    fun onCloseExecutionSheet()
    fun onCopyLogs()
    fun onImportProfile()
    fun onParseOta()
    fun onParseImage()
    fun onSafeModeChanged(enabled: Boolean)

    /** App 级开关：加载后自动用户态重启。 */
    fun onSoftRebootChanged(enabled: Boolean)

    /** 实验：跳过 setcon（6.1 现场用）。 */

    fun onAllowUnvalidatedChanged(enabled: Boolean)
    fun onOpenCpuPicker()

    fun onCloseCpuPicker()

    fun onCpuSelected(core: Int)

    fun onOpenManagerPicker()
    fun onCloseManagerPicker()
    fun onManagerSelected(pkg: String?)
     fun onDialogInputChange(value: String)
    fun onDialogConfirm(value: String)
    fun onDialogDismiss()
    fun onDialogDismissFinished()
    fun onExecutionFieldChanged(path: String, value: String)
    fun onSaveGeneral()
    fun onResetGeneral()
    fun onExportProfile()
    fun onOpenAdvanced()
    fun onCloseAdvanced()
    fun onShowAbout()
    fun onCloseAbout()
    fun onOpenParameters()
    fun onCloseParameters()
    fun onOpenProfileEditor()
    fun onCloseProfileEditor()
    fun onOpenLoadConfig()
    fun onCloseLoadConfig()
    fun onOpenUserProfileDetail(name: String)
    fun onCloseUserProfileDetail()
    fun onLoadUserProfile(name: String)
    /** 「自动匹配（当前设备）」：切回内置档，语义是"已切换"，不是"取消加载"。 */
    fun onUseBuiltinAuto()

    fun onUnloadUserProfile()
    fun onUserProfileRename(name: String)
    fun onUserProfileExport(name: String)
    fun onUserProfileDelete(name: String)
    fun onUserProfileDeleteConfirm()
    fun onUserProfileDeleteDismiss()
}

internal sealed interface UhidrootScreen : NavKey {
    data object Main : UhidrootScreen
    data object Advanced : UhidrootScreen
    data object About : UhidrootScreen
    data object Parameters : UhidrootScreen
    data object LoadConfig : UhidrootScreen
    data class UserProfileDetail(val name: String) : UhidrootScreen
    data object ProfileEditor : UhidrootScreen
}

/** 页面层级固定：Main → Advanced → {About, Parameters}，Parameters → {LoadConfig, ProfileEditor}。 */
enum class AppScreen { Main, Advanced, About, Parameters, LoadConfig, ProfileEditor }

internal fun navigationPath(state: UhidrootUiState): List<UhidrootScreen> {
    val main = UhidrootScreen.Main
    val advanced = UhidrootScreen.Advanced
    val parameters = UhidrootScreen.Parameters
    return when (state.screen) {
        AppScreen.Main -> listOf(main)
        AppScreen.Advanced -> listOf(main, advanced)
        AppScreen.About -> listOf(main, advanced, UhidrootScreen.About)
        AppScreen.Parameters -> listOf(main, advanced, parameters)
        AppScreen.LoadConfig -> buildList {
            add(main)
            add(advanced)
            add(parameters)
            add(UhidrootScreen.LoadConfig)
            state.userProfileDetail?.let { add(UhidrootScreen.UserProfileDetail(it)) }
        }
        AppScreen.ProfileEditor -> listOf(main, advanced, parameters, UhidrootScreen.ProfileEditor)
    }
}

internal fun syncNavigationPath(backStack: NavBackStack, desired: List<UhidrootScreen>) {
    var common = 0
    while (common < backStack.size && common < desired.size &&
        backStack[common] == desired[common]
    ) {
        common++
    }
    while (backStack.size > common) backStack.removeAt(backStack.lastIndex)
    backStack.addAll(desired.drop(common))
}

private fun closeScreen(screen: UhidrootScreen, actions: UhidrootActions) {
    when (screen) {
        UhidrootScreen.Main -> Unit
        UhidrootScreen.Advanced -> actions.onCloseAdvanced()
        UhidrootScreen.About -> actions.onCloseAbout()
        UhidrootScreen.Parameters -> actions.onCloseParameters()
        UhidrootScreen.LoadConfig -> actions.onCloseLoadConfig()
        is UhidrootScreen.UserProfileDetail -> actions.onCloseUserProfileDetail()
        UhidrootScreen.ProfileEditor -> actions.onCloseProfileEditor()
    }
}

@Composable
internal fun UhidrootApp(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    MiuixTheme(
        colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
    ) {
        val desiredPath = navigationPath(state)
        val backStack = remember {
            navBackStackOf(UhidrootScreen.Main).apply { addAll(desiredPath.drop(1)) }
        }
        LaunchedEffect(desiredPath) { syncNavigationPath(backStack, desiredPath) }
        val swipeBack = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
            NavSwipeDirection.RightToLeft
        } else {
            NavSwipeDirection.LeftToRight
        }
        Scaffold(modifier = Modifier.fillMaxSize()) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.fillMaxSize(),
                    effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                    onBack = {
                        when {
                            state.executionSheetVisible -> {
                                if (state.executionSheetDismissible) actions.onCloseExecutionSheet()
                            }

                            state.dialog !is DialogState.None -> actions.onDialogDismiss()
                            state.userProfileDeleteTarget != null -> actions.onUserProfileDeleteDismiss()
                            else -> {
                                val screen = backStack.lastOrNull() as? UhidrootScreen
                                if (screen != null && screen != UhidrootScreen.Main) {
                                    closeScreen(screen, actions)
                                    backStack.removeAt(backStack.lastIndex)
                                }
                            }
                        }
                    },
                ) {
                    entry<UhidrootScreen.Main>(swipeDismiss = NavSwipeDirection.None) {
                        MainScreen(state = state, actions = actions)
                    }
                    entry<UhidrootScreen.Advanced>(swipeDismiss = swipeBack) {
                        AdvancedScreen(state = state, actions = actions)
                    }
                    entry<UhidrootScreen.About>(swipeDismiss = swipeBack) {
                        AboutScreen(onBack = actions::onCloseAbout)
                    }
                    entry<UhidrootScreen.Parameters>(swipeDismiss = swipeBack) {
                        ParameterScreen(state = state, actions = actions)
                    }
                    entry<UhidrootScreen.LoadConfig>(swipeDismiss = swipeBack) {
                        LoadConfigScreen(state = state, actions = actions)
                    }
                                             entry<UhidrootScreen.UserProfileDetail>(swipeDismiss = swipeBack) { screen ->
                        UserProfileDetailScreen(state = state, actions = actions, name = screen.name)
                    }
                    entry<UhidrootScreen.ProfileEditor>(swipeDismiss = swipeBack) {
                        ProfileEditorScreen(state = state, actions = actions)
                    }
                }
                UhidrootDialog(state = state, actions = actions)
                UhidrootExecutionSheet(state = state, actions = actions)
                UhidrootManagerPickerSheet(state = state, actions = actions)
                UhidrootCpuPickerSheet(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun MainScreen(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        MainContent(
            state = state,
            actions = actions,
            scrollBehavior = scrollBehavior,
            scaffoldPadding = paddingValues,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun pageContentPadding(
    scaffoldPadding: PaddingValues,
    top: Dp = 8.dp,
    bottom: Dp = 12.dp,
    horizontalMin: Dp = 12.dp,
): PaddingValues {
    val windowWidth = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    }
    val horizontal = ((windowWidth - 800.dp) / 2).coerceAtLeast(horizontalMin)
    return PaddingValues(
        start = horizontal,
        end = horizontal,
        top = scaffoldPadding.calculateTopPadding() + top,
        bottom = scaffoldPadding.calculateBottomPadding() + bottom,
    )
}

@Composable
private fun UhidrootExecutionSheet(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    OverlayBottomSheet(
        show = state.executionSheetVisible,
        title = stringResource(R.string.log_title),
        allowDismiss = state.executionSheetDismissible,
        onDismissRequest = actions::onCloseExecutionSheet,
        startAction = {
            IconButton(onClick = actions::onCopyLogs) {
                Icon(
                    imageVector = MiuixIcons.Copy,
                    contentDescription = stringResource(R.string.action_copy),
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        endAction = {
            IconButton(
                enabled = state.executionSheetDismissible,
                onClick = actions::onCloseExecutionSheet,
            ) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        },
        content = {
            LogPanel(
                lines = state.logLines,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 520.dp)
                    .navigationBarsPadding(),
            )
        },
    )
}

@Composable
private fun UhidrootCpuPickerSheet(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    OverlayBottomSheet(
        show = state.cpuPickerVisible,
        title = stringResource(R.string.cpu_picker_title),
        onDismissRequest = actions::onCloseCpuPicker,
        content = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .navigationBarsPadding()
                    .selectableGroup(),
            ) {
                items(state.cpuOptions) { option ->
                    ManagerPickerRow(
                        title = option.second,
                        subtitle = null,
                        icon = null,
                        selected = option.first == state.cpuCore,
                    ) { actions.onCpuSelected(option.first) }
                }
            }
        },
    )
}

@Composable
private fun UhidrootManagerPickerSheet(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    OverlayBottomSheet(
        show = state.managerPickerVisible,
        title = stringResource(R.string.manager_picker_title),
        onDismissRequest = actions::onCloseManagerPicker,
        content = {
            var showAll by remember { mutableStateOf(false) }
            // Auto stays first so a saved selection can always be cleared,
            // even when no manager app was found at all.
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .navigationBarsPadding()
                    .selectableGroup(),
            ) {
                item {
                    ManagerPickerRow(
                        title = stringResource(R.string.manager_summary_auto),
                        subtitle = null,
                        icon = null,
                        selected = state.selectedManagerPackage == null,
                    ) { actions.onManagerSelected(null) }
                }
                if (state.managerCandidates.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.manager_picker_empty),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                        )
                    }
                } else {
                    val compatible = state.managerCandidates.filter { it.hasKsud }
                    val incompatible = state.managerCandidates.filterNot { it.hasKsud }
                    val visibleIncompatible = if (showAll) incompatible else emptyList()
                    items(compatible, key = { it.packageName }) { candidate ->
                        ManagerPickerRow(
                            title = candidate.label,
                            subtitle = candidate.packageName,
                            icon = candidate,
                            selected = state.selectedManagerPackage == candidate.packageName,
                        ) { actions.onManagerSelected(candidate.packageName) }
                    }
                    items(visibleIncompatible, key = { it.packageName }) { candidate ->
                        ManagerPickerRow(
                            title = candidate.label,
                            subtitle = stringResource(R.string.manager_no_ksud),
                            icon = candidate,
                            selected = state.selectedManagerPackage == candidate.packageName,
                            muted = true,
                        ) { actions.onManagerSelected(candidate.packageName) }
                    }
                    if (incompatible.isNotEmpty()) {
                        item {
                            TextButton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 4.dp),
                                text = stringResource(
                                    if (showAll) R.string.manager_hide_all else R.string.manager_show_all,
                                ),
                                onClick = { showAll = !showAll },
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun ManagerPickerRow(
    title: String,
    subtitle: String?,
    icon: ManagerCandidate?,
    selected: Boolean,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val imageBitmap = remember(icon) {
        icon?.let { candidate ->
            runCatching {
                val drawable = pm.getApplicationIcon(candidate.packageName)
                val width = maxOf(drawable.intrinsicWidth, 1)
                val height = maxOf(drawable.intrinsicHeight, 1)
                android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
                    drawable.setBounds(0, 0, width, height)
                    drawable.draw(android.graphics.Canvas(bitmap))
                }
            }.getOrNull()
        }?.asImageBitmap()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .padding(end = 0.dp),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (muted) MiuixTheme.colorScheme.onBackgroundVariant else MiuixTheme.colorScheme.onBackground,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.CheckCircleOutline,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun UhidrootDialog(
    state: UhidrootUiState,
    actions: UhidrootActions,
) {
    val dialog = state.dialog
    OverlayDialog(
        show = dialog !is DialogState.None,
        title = if (dialog is DialogState.None) null else stringResource(
            when (dialog) {
                is DialogState.Input -> dialog.titleRes
                is DialogState.Notice -> dialog.titleRes
                DialogState.None -> 0
            },
        ),
        onDismissRequest = actions::onDialogDismiss,
        onDismissFinished = actions::onDialogDismissFinished,
        content = {
            when (dialog) {
                is DialogState.Input -> {
                    TextField(
                        value = dialog.value,
                        onValueChange = actions::onDialogInputChange,
                        label = if (dialog.hintRes != 0) stringResource(dialog.hintRes) else "",
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        TextButton(
                            modifier = Modifier.weight(1f),
                            text = stringResource(R.string.cancel),
                            onClick = actions::onDialogDismiss,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        TextButton(
                            modifier = Modifier.weight(1f),
                            text = stringResource(dialog.confirmLabelRes),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = { actions.onDialogConfirm(dialog.value) },
                        )
                    }
                }

                is DialogState.Notice -> {
                    Text(
                        text = stringResource(dialog.messageRes),
                        modifier = Modifier.fillMaxWidth(),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    ) {
                        dialog.docUrl?.let { docUrl ->
                            val uriHandler = LocalUriHandler.current
                            TextButton(
                                modifier = Modifier.weight(1f),
                                text = stringResource(R.string.dialog_open_guide),
                                onClick = { uriHandler.openUri(docUrl) },
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        TextButton(
                            modifier = Modifier.weight(1f),
                            text = stringResource(R.string.dialog_dismiss),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = actions::onDialogDismiss,
                        )
                    }
                }

                DialogState.None -> Unit
            }
        },
    )
}

@Composable
private fun MainContent(
    state: UhidrootUiState,
    actions: UhidrootActions,
    scrollBehavior: ScrollBehavior,
    scaffoldPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .scrollEndHaptic()
            .overScrollVertical()
            .fillMaxHeight()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .imePadding(),
        contentPadding = pageContentPadding(scaffoldPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "controls") {
            ControlPanel(
                state = state,
                actions = actions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "builtin-state") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = if (state.builtinMatched) {
                            stringResource(R.string.builtin_source_label, state.builtinLabel)
                        } else {
                            stringResource(R.string.builtin_miss_hint)
                        },
                        color = if (state.builtinMatched) {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            Color(0xFFFFC94D)
                        },
                        fontSize = 13.sp,
                    )
                }
            }
        }
        item(key = "run") {
            RunButton(
                running = state.running,
                supported = state.executionHasProfile && state.shizukuStatus == ShizukuStatus.READY,
                labelRes = R.string.action_run,
                onClick = actions::onRun,
                onBlockedClick = actions::onProfileInvalid,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ControlPanel(
    state: UhidrootUiState,
    actions: UhidrootActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ActivationStatusCard(
            profileAvailable = state.executionHasProfile,
            shizukuStatus = state.shizukuStatus,
            onParametersClick = actions::onOpenParameters,
            onShizukuClick = actions::onStatusClick,
            modifier = Modifier.fillMaxWidth(),
        )
        DeviceInfoCard(
            deviceName = state.deviceName,
            socName = state.socName,
            kernelRelease = state.kernelRelease,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        )
        Card(modifier = modifier.padding(top = 12.dp)) {
            val chosenLabel = state.managerCandidates
                .firstOrNull { it.packageName == state.selectedManagerPackage }
                ?.label
                ?: state.selectedManagerPackage
            ArrowPreference(
                title = stringResource(R.string.manager_label),
                summary = chosenLabel ?: stringResource(R.string.manager_summary_auto),
                onClick = actions::onOpenManagerPicker,
            )
            SwitchPreference(
                checked = state.safeModeEnabled,
                onCheckedChange = actions::onSafeModeChanged,
                title = stringResource(R.string.safe_mode_label),
                summary = stringResource(R.string.safe_mode_summary),
            )
            SwitchPreference(
                checked = state.softRebootEnabled,
                onCheckedChange = actions::onSoftRebootChanged,
                title = stringResource(R.string.soft_reboot_label),
                summary = stringResource(R.string.soft_reboot_summary),
            )
            /* 执行核：与界面参考实现一致，默认落在最高频簇的大核，可手动切换。 */
            ArrowPreference(
                title = stringResource(R.string.cpu_label),
                summary = state.cpuOptions.firstOrNull { it.first == state.cpuCore }?.second
                    ?: stringResource(R.string.cpu_summary_auto),
                onClick = actions::onOpenCpuPicker,
            )
            SwitchPreference(
                checked = state.allowUnvalidatedEnabled,
                onCheckedChange = actions::onAllowUnvalidatedChanged,
                title = stringResource(R.string.allow_unvalidated_label),
                summary = stringResource(R.string.allow_unvalidated_summary),
            )
            /* Shizuku 是唯一执行路径，不能「关闭」；这里只显示状态，点按去授权/启动。 */
            ArrowPreference(
                title = stringResource(R.string.shizuku_label),
                summary = stringResource(
                    when (state.shizukuStatus) {
                        ShizukuStatus.READY -> R.string.shizuku_status_ready
                        ShizukuStatus.PERMISSION_REQUIRED -> R.string.shizuku_status_permission_required
                        ShizukuStatus.NOT_RUNNING -> R.string.shizuku_status_not_running
                        else -> R.string.shizuku_status_checking
                    },
                ),
                onClick = actions::onStatusClick,
            )
        }
        Card(modifier = modifier.padding(top = 12.dp)) {
            ArrowPreference(
                title = stringResource(R.string.advanced_settings),
                summary = stringResource(R.string.advanced_settings_summary),
                onClick = actions::onOpenAdvanced,
            )
        }
    }
}

@Composable
private fun ActivationStatusCard(
    profileAvailable: Boolean,
    shizukuStatus: ShizukuStatus,
    onParametersClick: () -> Unit,
    onShizukuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = profileAvailable && shizukuStatus == ShizukuStatus.READY
    val missing = !profileAvailable
    val (backgroundColor, title, icon) = when {
        ready -> Triple(
            when {
                MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.secondaryContainer
                isSystemInDarkTheme() -> Color(0xFF1A3825)
                else -> Color(0xFFDFFAE4)
            },
            R.string.kernel_supported,
            Icons.Rounded.CheckCircleOutline,
        )

        missing -> Triple(
            MiuixTheme.colorScheme.errorContainer,
            R.string.kernel_profile_required,
            Icons.Rounded.RemoveCircleOutline,
        )

        else -> Triple(
            when {
                MiuixTheme.isDynamicColor -> MiuixTheme.colorScheme.tertiaryContainer
                isSystemInDarkTheme() -> Color(0xFF3E2F1B)
                else -> Color(0xFFFFF0DB)
            },
            R.string.shizuku_label,
            Icons.Rounded.ErrorOutline,
        )
    }
    val summary = when {
        ready -> R.string.kernel_profile_ready_shizuku
        !profileAvailable -> R.string.kernel_profile_required_summary
        shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED -> R.string.shizuku_status_permission_required
        else -> R.string.shizuku_status_not_running
    }
    val action = if (ready) onParametersClick else onShizukuClick
    Card(
        modifier = modifier,
        colors = CardDefaults.defaultColors(color = backgroundColor),
        onClick = action,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (MiuixTheme.isDynamicColor) {
                    when (icon) {
                        Icons.Rounded.CheckCircleOutline -> MiuixTheme.colorScheme.primary.copy(alpha = 0.8f)
                        Icons.Rounded.RemoveCircleOutline ->
                            MiuixTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)

                        else -> MiuixTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                    }
                } else {
                    when (icon) {
                        Icons.Rounded.CheckCircleOutline -> Color(0xFF36D167)
                        Icons.Rounded.RemoveCircleOutline -> Color(0xFFF5A623)
                        else -> Color(0xFFF72727)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 27.dp, y = 31.dp)
                    .size(110.dp),
            )
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 14.dp, end = 120.dp, bottom = 14.dp),
            ) {
                Text(
                    text = stringResource(title),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stringResource(summary),
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun DeviceInfoCard(
    deviceName: String,
    socName: String,
    kernelRelease: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(16.dp),
    ) {
        SelectionContainer {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                DeviceInfoItem(
                    title = stringResource(R.string.device_label),
                    value = deviceName,
                )
                DeviceInfoItem(
                    title = stringResource(R.string.soc_label),
                    value = socName,
                )
                DeviceInfoItem(
                    title = stringResource(R.string.kernel_label),
                    value = kernelRelease,
                )
            }
        }
    }
}

@Composable
private fun DeviceInfoItem(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            modifier = Modifier.padding(top = 2.dp),
            fontSize = 14.sp,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.68f),
        )
    }
}

/* 执行参数编辑视图：展示当前生效值，编辑走显式草稿 + 校验后提交。 */
@Composable
internal fun ExecutionEditor(
    state: UhidrootUiState,
    actions: UhidrootActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (field in state.executionFields) {
            if (field.path == com.uhidroot.app.domain.model.ToolFields.CPU) continue
            val text = state.executionEditing[field.path] ?: field.value.toString()
            val title = fieldLabel(field.path, field.path.substringAfterLast('.'))
            if (field.path == ToolFields.MODE) {
                /* 模式是枚举：下拉选择，避免输入 99 被后端钳成 2 但界面仍显示 99。 */
                val selected = text.trim().toIntOrNull()
                    ?.coerceIn(0, ToolFields.Modes.lastIndex) ?: 0
                OverlaySpinnerPreference(
                    items = ToolFields.Modes.map { DropdownItem(text = it) },
                    selectedIndex = selected,
                    title = title,
                    summary = ToolFields.Modes.getOrNull(selected),
                    onSelectedIndexChange = { index ->
                        actions.onExecutionFieldChanged(field.path, index.toString())
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val number = text.trim().toLongOrNull()
                val invalid = number == null ||
                    (field.minValue != null && number < field.minValue) ||
                    (field.maxValue != null && number > field.maxValue)
                TextField(
                    value = text,
                    onValueChange = { value -> actions.onExecutionFieldChanged(field.path, value) },
                    label = title,
                    colors = if (invalid) {
                        TextFieldDefaults.textFieldColors(labelColor = FieldErrorHighlight)
                    } else {
                        TextFieldDefaults.textFieldColors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }
    }
}

internal val OverrideHighlight = Color(0xFFF5A623)

/** Red marks an unfilled or non-numeric field in the parameter editors. */
internal val FieldErrorHighlight = Color(0xFFE53935)


@Composable
private fun RunButton(
    running: Boolean,
    supported: Boolean,
    labelRes: Int,
    onClick: () -> Unit,
    onBlockedClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        TextButton(
            text = stringResource(if (running) R.string.action_running else labelRes),
            enabled = supported && !running,
            colors = ButtonDefaults.textButtonColorsPrimary(),
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        )
        /* A disabled TextButton consumes no pointer input, so this overlay
         * explains why the run is blocked. */
        if (!running && !supported) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable { onBlockedClick() },
            )
        }
    }
}

@Composable
private fun LogPanel(
    lines: List<UhidrootLogLine>,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    /* 自动跟随的两个条件：① 用"最后一行"作为触发标识（行数到上限后新旧行交替、size 不变，
     * 用 size 会永远不再触发）；② 只有用户原本就在底部时才跟随，否则正在翻阅的人会被拉回底部。 */
    val lastLine = lines.lastOrNull()
    LaunchedEffect(lines.size, lastLine) {
        if (lastLine == null) return@LaunchedEffect
        val info = listState.layoutInfo
        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
        val atBottom = info.totalItemsCount == 0 || lastVisible >= info.totalItemsCount - 2
        if (atBottom) listState.animateScrollToItem(lines.lastIndex)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0B1220))
            .padding(12.dp),
    ) {
        SelectionContainer {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 8.dp),
            ) {
                items(lines) { line ->
                    Text(
                        text = line.text.trimEnd('\r', '\n'),
                        color = lineToneColor(line.tone),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

private fun lineToneColor(tone: com.uhidroot.app.domain.model.LogTone): Color = when (tone) {
    LogTone.Error -> Color(0xFFFF6B6B)
    LogTone.Success -> Color(0xFF5FD68A)
    LogTone.Warning -> Color(0xFFFFC94D)
    LogTone.Progress -> Color(0xFF60A5FA)
    LogTone.Kotlin -> Color(0xFF5EEAD4)
    LogTone.Shizuku -> Color(0xFFC084FC)
    else -> Color(0xFFD1D5DB)
}
