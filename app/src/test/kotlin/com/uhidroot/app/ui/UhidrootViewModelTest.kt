package com.uhidroot.app.ui

import com.uhidroot.app.domain.model.KernelSnapshot
import com.uhidroot.app.domain.model.ManagerCandidate
import com.uhidroot.app.domain.model.ToolFields
import com.uhidroot.app.domain.model.ImportResult
import com.uhidroot.app.domain.model.ProfileEntry
import com.uhidroot.app.domain.model.ToolSettings
import com.uhidroot.app.domain.model.ParseImageResult
import com.uhidroot.app.domain.repository.UhidrootRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UhidrootViewModelTest {
    private lateinit var repository: FakeRepository
    private lateinit var viewModel: UhidrootViewModel

    @Before
    fun setUp() {
        repository = FakeRepository()
        viewModel = UhidrootViewModel(repository)
    }

    @Test
    fun `edits stay in the draft until save`() {
        viewModel.onOpenProfileEditor()
        viewModel.onExecutionFieldChanged(ToolFields.SPRAY, "8192")
        viewModel.onExecutionFieldChanged(ToolFields.SPREAD_WINDOW, "512")

        assertEquals(4096, repository.settings.spray)
        assertEquals(300, repository.settings.spreadWindowMs)
        assertEquals(0, repository.writeCalls)

        viewModel.onSaveGeneral()

        assertEquals(1, repository.writeCalls)
        assertEquals(8192, repository.settings.spray)
        assertEquals(512, repository.settings.spreadWindowMs)
        assertEquals("8192", viewModel.state.value.executionEditing[ToolFields.SPRAY])
        assertEquals("512", viewModel.state.value.executionEditing[ToolFields.SPREAD_WINDOW])
    }

    @Test
    fun `invalid draft writes nothing`() {
        viewModel.onOpenProfileEditor()
        viewModel.onExecutionFieldChanged(ToolFields.SPRAY, "")
        viewModel.onExecutionFieldChanged(ToolFields.SPREAD_WINDOW, "abc")
        viewModel.onSaveGeneral()

        assertEquals(0, repository.writeCalls)
        assertEquals(4096, repository.settings.spray)
        assertEquals(300, repository.settings.spreadWindowMs)
    }

    @Test
    fun `out-of-range draft is rejected instead of clamped`() {
        viewModel.onOpenProfileEditor()
        viewModel.onExecutionFieldChanged(ToolFields.SPRAY, "70000")
        viewModel.onSaveGeneral()

        assertEquals(0, repository.writeCalls)
        assertEquals(4096, repository.settings.spray)
    }

    @Test
    fun `reset only changes the draft and a later save keeps app switches`() {
        repository.setSoftRebootEnabled(true)
        repository.setSafeModeEnabled(true)
        viewModel.onOpenProfileEditor()
        viewModel.onExecutionFieldChanged(ToolFields.SPRAY, "1234")

        viewModel.onResetGeneral()
        assertEquals(4096, repository.settings.spray) // edit and reset only touched the draft
        assertEquals("4096", viewModel.state.value.executionEditing[ToolFields.SPRAY])
        assertEquals(0, repository.writeCalls)

        viewModel.onExecutionFieldChanged(ToolFields.SPREAD_WINDOW, "512")
        viewModel.onSaveGeneral()
        assertEquals(1, repository.writeCalls)
        assertEquals(4096, repository.settings.spray)
        assertEquals(512, repository.settings.spreadWindowMs)
        assertTrue(repository.settings.softReboot)
        assertTrue(repository.settings.safeMode)
    }

    @Test
    fun `closing the editor discards unsaved draft`() {
        viewModel.onOpenProfileEditor()
        viewModel.onExecutionFieldChanged(ToolFields.SPRAY, "8192")
        assertEquals("8192", viewModel.state.value.executionEditing[ToolFields.SPRAY])

        viewModel.onCloseProfileEditor()
        assertEquals("4096", viewModel.state.value.executionEditing[ToolFields.SPRAY])

        viewModel.onOpenProfileEditor()
        assertEquals("4096", viewModel.state.value.executionEditing[ToolFields.SPRAY])
        assertEquals(0, repository.writeCalls)
    }

    private class FakeRepository : UhidrootRepository {
        var settings = ToolSettings()
        var writeCalls = 0

        override fun settings(): ToolSettings = settings

        override fun updateSettings(values: Map<String, Long>): ToolSettings {
            writeCalls++
            settings = ToolFields.apply(values, settings)
            return settings
        }


        override fun setSafeModeEnabled(enabled: Boolean) {
            settings = settings.copy(safeMode = enabled)
        }

        override fun setAllowUnvalidatedEnabled(enabled: Boolean) { }

        override fun primeCore(): Int = 0

        override fun setSoftRebootEnabled(enabled: Boolean) {
            settings = settings.copy(softReboot = enabled)
        }

        override fun setSelectedManagerPackage(pkg: String?) {
            settings = settings.copy(managerPackage = pkg)
        }

        override fun selectedManagerPackage(): String? = settings.managerPackage

        override suspend fun snapshot(): KernelSnapshot = error("unused")
        override suspend fun installedManagers(): List<ManagerCandidate> = error("unused")
        override suspend fun profiles(): List<ProfileEntry> = error("unused")
        override suspend fun activeProfileName(): String = error("unused")
        override fun activeProfileMatchesKernel(): Boolean = true

        override fun builtinAvailable(): Boolean = true

        override fun builtinLabel(): String = "内置档 test"

        override suspend fun activeProfileText(): String = error("unused")
        override suspend fun selectProfile(name: String) = error("unused")
        override suspend fun importProfile(name: String, text: String): ImportResult = error("unused")
        override suspend fun deleteProfile(name: String): Boolean = error("unused")
        override suspend fun renameProfile(oldName: String, newName: String): String? = error("unused")
        override suspend fun exportProfile(name: String): String = error("unused")
        override suspend fun parseBootImage(uri: String, onLog: (String) -> Unit): ParseImageResult = error("unused")
        override suspend fun parseOtaUrl(url: String, onLog: (String) -> Unit): ParseImageResult = error("unused")
        override suspend fun runExploit(onLog: (String) -> Unit): Int = error("unused")
        override fun requestShizukuPermission() = Unit
        override fun setShizukuStatusListener(listener: (() -> Unit)?) = Unit
        override suspend fun readDocument(uri: String): String = error("unused")
        override fun close() = Unit
    }
}
