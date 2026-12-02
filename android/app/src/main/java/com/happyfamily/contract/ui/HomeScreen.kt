package com.happyfamily.contract.ui

import androidx.activity.compose.BackHandler
import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.happyfamily.contract.R
import com.happyfamily.contract.data.AuthRepository
import com.happyfamily.contract.data.Folder
import com.happyfamily.contract.ui.theme.Brand
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenFolder: (String) -> Unit,
    onOpenContract: (String) -> Unit,
    onOpenStakeholders: () -> Unit,
    onOpenInbox: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    importVm: ImportViewModel = viewModel(),
) {
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.stakeholderFilter.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val sortDesc by viewModel.sortDesc.collectAsStateWithLifecycle()
    val upload by importVm.upload.collectAsStateWithLifecycle()
    val message by importVm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    /** null 이면 보통 화면, 아니면 합치기 위해 고른 폴더 id 들 */
    var selecting by remember { mutableStateOf<Set<String>?>(null) }
    var mergeTargets by remember { mutableStateOf<List<Folder>?>(null) }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            importVm.consumeMessage()
        }
    }

    // 뒤로가기: 폴더 고르는 중이면 고르기 취소, 아니면 "앱을 종료하겠습니까?"
    var confirmExit by remember { mutableStateOf(false) }
    BackHandler {
        if (selecting != null) selecting = null else confirmExit = true
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("앱을 종료하겠습니까?") },
            confirmButton = { TextButton(onClick = { confirmExit = false; activity.finish() }) { Text("예") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("아니요") } },
        )
    }

    val importer = rememberImporter(importVm, folderId = null, onCreated = onOpenContract)
    // 여러 개 올리면 끝나자마자 '새로 올린 계약서 정리' 화면으로
    importVm.onCreatedMany = onOpenInbox

    HomeContent(
        state = state,
        query = query,
        onQueryChange = { viewModel.query.value = it },
        stakeholderFilter = filter,
        onStakeholderFilter = { viewModel.stakeholderFilter.value = it },
        upload = upload,
        loadError = loadError,
        snackbar = snackbar,
        onPickFiles = importer.pickFiles,
        onScan = importer.scan,
        onStakeholders = onOpenStakeholders,
        onInbox = onOpenInbox,
        viewMode = viewMode,
        onViewMode = viewModel::setViewMode,
        sortMode = sortMode,
        sortDesc = sortDesc,
        onSort = viewModel::setSort,
        onToggleSortDirection = viewModel::toggleSortDirection,
        onOpenFolder = onOpenFolder,
        onOpenContract = onOpenContract,
        onRestartAnalysis = {
            viewModel.restartAnalysis()
            scope.launch { snackbar.showSnackbar("분석을 처음부터 다시 시작했어요.") }
        },
        selecting = selecting,
        onStartSelect = { first -> selecting = setOfNotNull(first) },
        onToggleSelect = { id -> selecting = selecting?.let { if (id in it) it - id else it + id } },
        onCancelSelect = { selecting = null },
        onMerge = {
            val all = state?.let { it.ongoing + it.done }.orEmpty()
            mergeTargets = all.filter { it.id in selecting.orEmpty() }
        },
    )

    mergeTargets?.let { folders ->
        MergeDialog(
            folders = folders,
            onDismiss = { mergeTargets = null },
            onConfirm = { target, name ->
                mergeTargets = null
                selecting = null
                viewModel.merge(target.id, folders.map { it.id }, name) { msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            },
        )
    }

}

/** 화면 모양만 그리는 부분 (스크린샷 테스트에서도 사용). */
@Composable
internal fun HomeContent(
    state: HomeState?,
    query: String,
    onQueryChange: (String) -> Unit,
    stakeholderFilter: String?,
    onStakeholderFilter: (String?) -> Unit,
    upload: UploadState?,
    loadError: String?,
    snackbar: SnackbarHostState,
    onPickFiles: () -> Unit,
    onScan: () -> Unit,
    onStakeholders: () -> Unit,
    onInbox: () -> Unit = {},
    viewMode: ViewMode = ViewMode.CARD,
    onViewMode: (ViewMode) -> Unit = {},
    sortMode: SortMode = SortMode.NAME,
    sortDesc: Boolean = false,
    onSort: (SortMode) -> Unit = {},
    onToggleSortDirection: () -> Unit = {},
    onOpenFolder: (String) -> Unit,
    onOpenContract: (String) -> Unit,
    onRestartAnalysis: () -> Unit = {},
    selecting: Set<String>? = null,
    onStartSelect: (String?) -> Unit = {},
    onToggleSelect: (String) -> Unit = {},
    onCancelSelect: () -> Unit = {},
    onMerge: () -> Unit = {},
) {
    var adding by remember { mutableStateOf(false) }
    if (adding) {
        ActionSheet(
            title = "계약서 추가",
            actions = listOf(
                SheetAction(Icons.Outlined.CameraAlt, "촬영해서 올리기", "문서 스캐너로 찍기 (갤러리에서 가져오기 가능)", onClick = onScan),
                SheetAction(Icons.Outlined.UploadFile, "휴대폰 파일 올리기", "PDF·JPG 최대 100개, 100MB", onClick = onPickFiles),
            ),
            onDismiss = { adding = false },
        )
    }
    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader(
                "계약서함",
                subtitle = state?.let { "부동산 ${it.ongoing.size + it.done.size}곳 · 진행중 ${it.ongoing.size}" },
            )
        },
        bottomBar = {
            if (selecting != null) {
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WhitePillButton(text = "취소", icon = Icons.Outlined.Close, onClick = onCancelSelect)
                    GradientPillButton(
                        text = "합치기 (${selecting.size})",
                        onClick = onMerge,
                        enabled = selecting.size >= 2,
                        modifier = Modifier.weight(1f).alpha(if (selecting.size >= 2) 1f else 0.5f),
                        leading = { Icon(Icons.Outlined.CallMerge, contentDescription = null, tint = Color.White) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (selecting == null && upload == null) {
                ExtendedFloatingActionButton(
                    onClick = { adding = true },
                    containerColor = Brand.Blue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text("계약서 추가", fontWeight = FontWeight.Bold) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "폴더, 주소, 이름, 메모로 검색",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            upload?.let { UploadProgress(it, Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }

            when {
                loadError != null -> CenterText("목록을 불러오지 못했습니다.\n$loadError")
                state == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.isEmpty -> EmptyState()
                else -> {
                    if (selecting != null) {
                        Text(
                            "같은 부동산 폴더를 2개 이상 고르세요.",
                            color = Brand.Blue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                        )
                    } else {
                        if (state.inboxCount > 0) {
                            // 새로 올린 계약서를 폴더로 정리하라는 안내
                            Row(
                                Modifier
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brand.Orange)
                                    .clickable(onClick = onInbox)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "새로 올린 계약서 ${state.inboxCount}건 · 폴더로 정리하기",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                            }
                        }
                        StakeholderChips(state, stakeholderFilter, onStakeholderFilter, onStakeholders)
                    }
                    val nothing = state.unfiled.isEmpty() && state.ongoing.isEmpty() && state.done.isEmpty()
                    if (nothing) {
                        CenterText("검색 결과가 없습니다.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(if (viewMode == ViewMode.CARD) 10.dp else 4.dp),
                        ) {
                            item(key = "view-toggle") {
                                SortAndViewBar(sortMode, sortDesc, onSort, onToggleSortDirection, viewMode, onViewMode)
                            }
                            if (state.unfiled.isNotEmpty()) {
                                sectionHeader("분석 중·실패한 계약서", state.unfiled.size, actionLabel = "분석 다시 시작", onAction = onRestartAnalysis)
                                items(state.unfiled, key = { "c-" + it.id }) { c ->
                                    ContractCard(c, onClick = { onOpenContract(c.id) })
                                }
                            }
                            val folderClick: (Folder) -> Unit = { f ->
                                if (selecting != null) onToggleSelect(f.id) else onOpenFolder(f.id)
                            }
                            val canMerge = selecting == null && state.ongoing.size + state.done.size >= 2
                            folderSection(
                                "진행중", state.ongoing, state.contractCounts, selecting, folderClick, onStartSelect, viewMode,
                                actionLabel = if (canMerge) "폴더 합치기" else null,
                            )
                            folderSection(
                                "완료", state.done, state.contractCounts, selecting, folderClick, onStartSelect, viewMode,
                                actionLabel = if (canMerge && state.ongoing.isEmpty()) "폴더 합치기" else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description, tint = Brand.Navy, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun StakeholderChips(
    state: HomeState,
    selected: String?,
    onSelect: (String?) -> Unit,
    onStakeholders: () -> Unit,
) {
    if (state.stakeholders.isEmpty()) {
        // 이해관계자가 없으면 입력을 권한다.
        Row(
            Modifier
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brand.CardTint)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "이해관계자(본인) 이름을 입력하면 그 사람 기준으로 진행중·완료를 정리해요.",
                color = Brand.Navy,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onStakeholders) { Text("입력") }
        }
        return
    }
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            selectedContainerColor = Brand.Blue,
            selectedLabelColor = Color.White,
        )
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("전체") }, colors = colors)
        state.stakeholders.forEach { s ->
            FilterChip(
                selected = selected == s.name,
                onClick = { onSelect(s.name) },
                label = { Text(s.name) },
                colors = colors,
            )
        }
    }
}

private fun LazyListScope.sectionHeader(
    title: String,
    count: Int,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    item(key = "h-$title") {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Brand.Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Text("$count", color = Brand.Blue, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

private fun LazyListScope.folderSection(
    title: String,
    folders: List<Folder>,
    counts: Map<String, Int>,
    selecting: Set<String>?,
    onClick: (Folder) -> Unit,
    onStartSelect: (String?) -> Unit,
    viewMode: ViewMode,
    actionLabel: String? = null,
) {
    if (folders.isEmpty()) return
    sectionHeader(title, folders.size, actionLabel = actionLabel, onAction = { onStartSelect(null) })
    val longClick: (Folder) -> Unit = { f -> if (selecting == null) onStartSelect(f.id) else onClick(f) }
    when (viewMode) {
        ViewMode.LIST -> items(folders, key = { "f-" + it.id }) { f ->
            FolderRow(f, counts[f.id] ?: 0, { onClick(f) }, { longClick(f) }, selecting?.contains(f.id))
        }
        // 바둑판: 이름만 한 줄에 세 개씩
        ViewMode.GRID -> items(folders.chunked(3), key = { "g-" + it.first().id }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 1.dp)) {
                row.forEach { f ->
                    Box(Modifier.weight(1f)) {
                        FolderTile(f, counts[f.id] ?: 0, { onClick(f) }, { longClick(f) }, selecting?.contains(f.id))
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        ViewMode.CARD -> items(folders, key = { "f-" + it.id }) { f ->
            // 길게 누르면 합치기 선택을 시작한다.
            FolderCard(f, counts[f.id] ?: 0, { onClick(f) }, { longClick(f) }, selecting?.contains(f.id))
        }
    }
}

/** 정렬 기준(이름순·취득날짜순·최근계약순)과 방향(↑↓), 보기 방식(사진·목록·바둑판) */
@Composable
private fun SortAndViewBar(
    sortMode: SortMode,
    sortDesc: Boolean,
    onSort: (SortMode) -> Unit,
    onToggleDirection: () -> Unit,
    viewMode: ViewMode,
    onViewMode: (ViewMode) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("정렬", color = Brand.TextSub, fontSize = 12.sp)
        SortMode.entries.forEach { m ->
            val selected = m == sortMode
            Text(
                m.label,
                color = if (selected) Brand.Blue else Brand.TextSub,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Brand.CardTint else Color.Transparent)
                    .clickable { onSort(m) }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            )
        }
        IconButton(onClick = onToggleDirection, modifier = Modifier.size(34.dp)) {
            Icon(
                if (sortDesc) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                contentDescription = if (sortDesc) "내림차순 (눌러서 거꾸로)" else "오름차순 (눌러서 거꾸로)",
                tint = Brand.Blue,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        listOf(
            ViewMode.CARD to (Icons.Outlined.ViewAgenda to "자세히"),
            ViewMode.LIST to (Icons.AutoMirrored.Outlined.ViewList to "목록"),
            ViewMode.GRID to (Icons.Outlined.GridView to "바둑판"),
        ).forEach { (mode, iconLabel) ->
            val selected = mode == viewMode
            IconButton(
                onClick = { onViewMode(mode) },
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Brand.CardTint else Color.Transparent),
            ) {
                Icon(
                    iconLabel.first,
                    contentDescription = iconLabel.second + " 보기",
                    tint = if (selected) Brand.Blue else Brand.TextSub,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** 합칠 폴더들 중 남길 폴더(이름)를 고른다. */
@Composable
private fun MergeDialog(folders: List<Folder>, onDismiss: () -> Unit, onConfirm: (Folder, String) -> Unit) {
    var target by remember { mutableStateOf(folders.first()) }
    var name by remember { mutableStateOf(folders.first().name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("폴더 ${folders.size}개 합치기") },
        text = {
            Column {
                Text(
                    "고른 폴더의 계약서를 모두 한 폴더로 모읍니다. 남길 폴더를 고르세요 (이해관계자·상태는 이 폴더 것을 씁니다).",
                    color = Brand.TextSub,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(8.dp))
                folders.forEach { f ->
                    Row(
                        Modifier.fillMaxWidth().clickable { target = f; name = f.name }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = target.id == f.id, onClick = { target = f; name = f.name })
                        Column {
                            Text(f.name)
                            if (f.address.isNotBlank()) Text(f.address, color = Brand.TextSub, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    singleLine = true,
                    label = { Text("합친 폴더 이름") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(target, name.trim()) }, enabled = name.isNotBlank()) { Text("합치기") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
