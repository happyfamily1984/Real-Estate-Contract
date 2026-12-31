package com.happyfamily.contract.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.happyfamily.contract.ui.theme.ContractTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 디자인 확인용 화면 스크린샷 (build/outputs/roborazzi). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(file: String, content: @Composable () -> Unit) {
        compose.setContent { ContractTheme { content() } }
        compose.onRoot().captureRoboImage(file)
    }

    @Test
    fun login() = shot("login.png") { LoginScreen() }

    @Test
    fun homeEmpty() = shot("home_empty.png") { Home(SampleData.homeState().copy(isEmpty = true)) }

    @Test
    fun homeFolders() = shot("home_folders.png") { Home(SampleData.homeState()) }

    @Test
    fun homeCompact() = shot("home_compact.png") { Home(SampleData.homeState(), viewMode = ViewMode.LIST) }

    @Test
    fun folderContracts() = shot("folder_contracts.png") {
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
            items(SampleData.gwacheon.size) { i ->
                ContractCard(SampleData.gwacheon[i], onClick = {}, ongoing = i != 1)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.padding(6.dp))
            }
        }
    }

    @Test
    fun homeGrid() = shot("home_grid.png") { Home(SampleData.homeState(), viewMode = ViewMode.GRID) }

    @Test
    fun inbox() = shot("inbox.png") {
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            items(SampleData.gwacheon.size) { i ->
                InboxCard(
                    contract = SampleData.gwacheon[i],
                    suggested = if (i == 2) null else "과천 미소가",
                    selected = i == 1,
                    onToggle = {}, onPreview = {}, onOpen = {}, onConfirm = {}, onMove = {},
                )
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.padding(5.dp))
            }
        }
    }

    @Test
    fun homeMerge() = shot("home_merge.png") { Home(SampleData.homeState(), selecting = setOf("f1", "f2")) }

    @Test
    fun folder() = shot("folder.png") {
        FolderContent(
            folder = SampleData.folders[0],
            contracts = SampleData.gwacheon,
            stakeholders = SampleData.stakeholders,
            newestFirst = false,
            upload = null,
            snackbar = remember { SnackbarHostState() },
            onBack = {}, onScan = {}, onPickFiles = {}, onToggleSort = {}, onRename = {}, onSetStatus = {},
            onSetStakeholders = {}, onSaveSummary = {}, onApply = {}, onCopy = {}, onExport = {}, onDelete = {},
            onOpenContract = {},
        )
    }

    @Test
    fun loans() = shot("loans.png") {
        LoansContent(SampleData.loans, SampleData.folders, remember { SnackbarHostState() }, {}, {}, expenses = SampleData.expenses)
    }

    @Test
    fun loansTable() = shot("loans_table.png") {
        LoansContent(SampleData.loans, SampleData.folders, remember { SnackbarHostState() }, {}, {}, table = true)
    }

    @Test
    fun loansEmpty() = shot("loans_empty.png") {
        LoansContent(emptyList(), emptyList(), remember { SnackbarHostState() }, {}, {})
    }

    @Test
    fun more() = shot("more.png") { MoreScreen("me@example.com", {}, {}, {}) }

    @Test
    fun phones() = shot("phones.png") {
        PhonesContent(SampleData.phones, remember { SnackbarHostState() }, {}, {}, {}, today = java.time.LocalDate.of(2026, 12, 31))
    }

    @Composable
    private fun Home(state: HomeState, selecting: Set<String>? = null, viewMode: ViewMode = ViewMode.CARD) {
        HomeContent(
            state = state,
            query = "",
            onQueryChange = {},
            stakeholderFilter = null,
            onStakeholderFilter = {},
            upload = null,
            loadError = null,
            snackbar = remember { SnackbarHostState() },
            onPickFiles = {}, onScan = {}, onStakeholders = {}, onOpenFolder = {}, onOpenContract = {},
            selecting = selecting,
            viewMode = viewMode,
        )
    }
}
