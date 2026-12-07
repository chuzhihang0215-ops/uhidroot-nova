package com.uhidroot.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uhidroot.app.UhidrootApplication
import com.uhidroot.app.R

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<UhidrootViewModel> {
        viewModelFactory {
            initializer { UhidrootViewModel((application as UhidrootApplication).createRepository()) }
        }
    }

    private var pendingDocumentRequest: DocumentRequest? = null
    private val documentPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val request = pendingDocumentRequest
        pendingDocumentRequest = null
        if (uri != null && request != null) viewModel.onDocumentResult(request, uri.toString())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.initialize()
        setContent {
            UhidrootRoute(viewModel, ::handleEffect)
        }
        setupSystemBars()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessStatus()
    }

    private fun handleEffect(effect: UhidrootEffect) {
        when (effect) {
            is UhidrootEffect.PickDocument -> {
                pendingDocumentRequest = effect.request
                val mimeTypes = when (effect.request) {
                    DocumentRequest.ImportProfile ->
                        arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")

                    DocumentRequest.BootImage -> arrayOf("*/*")
                }
                documentPicker.launch(mimeTypes)
            }

            is UhidrootEffect.Share -> shareProfile(effect.uri.toUri())
            is UhidrootEffect.Toast -> Toast.makeText(this, effect.resourceId, Toast.LENGTH_SHORT).show()
            is UhidrootEffect.ToastText ->
                Toast.makeText(this, effect.text, Toast.LENGTH_LONG).show()

            is UhidrootEffect.Clipboard -> {
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("uhidroot-log", effect.text))
            }

            is UhidrootEffect.KeepScreenAwake -> if (effect.enabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            UhidrootEffect.OpenShizuku -> packageManager
                .getLaunchIntentForPackage(SHIZUKU_PACKAGE)
                ?.let(::startActivity)
        }
    }

    private fun shareProfile(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.export_share)))
    }

    private fun setupSystemBars() {
        val controller = window.decorView.windowInsetsController ?: return
        val lightStatus = if (resources.getBoolean(R.bool.window_light_status_bar)) {
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        } else {
            0
        }
        val lightNavigation = if (resources.getBoolean(R.bool.window_light_navigation_bar)) {
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        } else {
            0
        }
        controller.setSystemBarsAppearance(
            lightStatus or lightNavigation,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
        )
    }

    private companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}

@Composable
private fun UhidrootRoute(
    viewModel: UhidrootViewModel,
    onEffect: (UhidrootEffect) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect(onEffect)
    }
    val actions = remember(viewModel) {
        object : UhidrootActions {
            override fun onRun() = viewModel.onRun()
            override fun onProfileInvalid() = viewModel.onProfileInvalid()
            override fun onStatusClick() = viewModel.onStatusClick()
            override fun onCloseExecutionSheet() = viewModel.onCloseExecutionSheet()
            override fun onCopyLogs() = viewModel.copyLogs()
            override fun onImportProfile() = viewModel.onImportProfile()
            override fun onParseOta() = viewModel.onParseOta()
            override fun onParseImage() = viewModel.onParseImage()
            override fun onSafeModeChanged(enabled: Boolean) = viewModel.toggleSafeMode(enabled)
            override fun onSoftRebootChanged(enabled: Boolean) = viewModel.toggleSoftReboot(enabled)
            override fun onAllowUnvalidatedChanged(enabled: Boolean) = viewModel.onAllowUnvalidatedChanged(enabled)
            override fun onOpenCpuPicker() = viewModel.onOpenCpuPicker()
            override fun onCloseCpuPicker() = viewModel.onCloseCpuPicker()
            override fun onCpuSelected(core: Int) = viewModel.onCpuSelected(core)
            override fun onOpenManagerPicker() = viewModel.onOpenManagerPicker()
            override fun onCloseManagerPicker() = viewModel.onCloseManagerPicker()
            override fun onManagerSelected(pkg: String?) = viewModel.onManagerSelected(pkg)
            override fun onDialogInputChange(value: String) = viewModel.onDialogInputChange(value)
            override fun onDialogConfirm(value: String) = viewModel.onDialogConfirm(value)
            override fun onDialogDismiss() = viewModel.onDialogDismiss()
            override fun onDialogDismissFinished() = viewModel.onDialogDismissFinished()
            override fun onExecutionFieldChanged(path: String, value: String) =
                viewModel.onExecutionFieldChanged(path, value)

            override fun onSaveGeneral() = viewModel.onSaveGeneral()
            override fun onResetGeneral() = viewModel.onResetGeneral()
            override fun onExportProfile() = viewModel.onExportProfile()
            override fun onOpenAdvanced() = viewModel.onOpenAdvanced()
            override fun onCloseAdvanced() = viewModel.onCloseAdvanced()
            override fun onShowAbout() = viewModel.onShowAbout()
            override fun onCloseAbout() = viewModel.onCloseAbout()
            override fun onOpenParameters() = viewModel.onOpenParameters()
            override fun onCloseParameters() = viewModel.onCloseParameters()
            override fun onOpenProfileEditor() = viewModel.onOpenProfileEditor()
            override fun onCloseProfileEditor() = viewModel.onCloseProfileEditor()
            override fun onOpenLoadConfig() = viewModel.onOpenLoadConfig()
            override fun onCloseLoadConfig() = viewModel.onCloseLoadConfig()
            override fun onOpenUserProfileDetail(name: String) =
                viewModel.onOpenUserProfileDetail(name)

            override fun onCloseUserProfileDetail() = viewModel.onCloseUserProfileDetail()
            override fun onLoadUserProfile(name: String) = viewModel.onLoadUserProfile(name)
            override fun onUseBuiltinAuto() = viewModel.onUseBuiltinAuto()
            override fun onUnloadUserProfile() = viewModel.onUnloadUserProfile()
            override fun onUserProfileRename(name: String) = viewModel.onUserProfileRename(name)
            override fun onUserProfileExport(name: String) = viewModel.onUserProfileExport(name)
            override fun onUserProfileDelete(name: String) = viewModel.onUserProfileDelete(name)
            override fun onUserProfileDeleteConfirm() = viewModel.onUserProfileDeleteConfirm()
            override fun onUserProfileDeleteDismiss() = viewModel.onUserProfileDeleteDismiss()
        }
    }
    UhidrootApp(state = state, actions = actions)
}
