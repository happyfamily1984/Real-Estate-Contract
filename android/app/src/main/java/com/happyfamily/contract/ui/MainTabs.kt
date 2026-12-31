package com.happyfamily.contract.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.happyfamily.contract.data.AuthRepository
import com.happyfamily.contract.ui.theme.Brand
import kotlinx.coroutines.launch

/** 아래 탭 4개 */
enum class MainTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    CONTRACTS("계약서", Icons.Outlined.Folder, Icons.Filled.Folder),
    SCHEDULE("일정", Icons.Outlined.Event, Icons.Filled.Event),
    LOANS("대출·지출", Icons.Outlined.AccountBalance, Icons.Filled.AccountBalance),
    MORE("더보기", Icons.Outlined.Menu, Icons.Filled.Menu),
}

/**
 * 첫 화면: 아래 탭으로 계약서·일정·대출·더보기를 오간다.
 * 뒤로가기: 다른 탭에 있으면 계약서 탭으로, 계약서 탭에서는 "앱을 종료하겠습니까?" (계약서 탭이 직접 처리)
 */
@Composable
fun MainTabs(
    userEmail: String,
    onOpenFolder: (String) -> Unit,
    onOpenContract: (String) -> Unit,
    onOpenStakeholders: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenLoan: (String) -> Unit,
    onAddLoan: () -> Unit,
    onOpenExpense: (String) -> Unit = {},
    onAddExpense: () -> Unit = {},
    onOpenPhones: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.CONTRACTS) }
    BackHandler(enabled = tab != MainTab.CONTRACTS) { tab = MainTab.CONTRACTS }

    Scaffold(
        containerColor = Brand.Background,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                MainTab.entries.forEach { t ->
                    val selected = t == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = t },
                        icon = { Icon(if (selected) t.selectedIcon else t.icon, contentDescription = null) },
                        label = { Text(t.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand.Blue,
                            selectedTextColor = Brand.Blue,
                            indicatorColor = Brand.CardTint,
                            unselectedIconColor = Brand.TextSub,
                            unselectedTextColor = Brand.TextSub,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                MainTab.CONTRACTS -> HomeScreen(
                    onOpenFolder = onOpenFolder,
                    onOpenContract = onOpenContract,
                    onOpenStakeholders = onOpenStakeholders,
                    onOpenInbox = onOpenInbox,
                )
                MainTab.SCHEDULE -> ScheduleScreen(onBack = null, onOpenFolder = onOpenFolder)
                MainTab.LOANS -> LoansScreen(onOpenLoan = onOpenLoan, onAddLoan = onAddLoan, onOpenExpense = onOpenExpense, onAddExpense = onAddExpense)
                MainTab.MORE -> MoreScreen(
                    userEmail = userEmail,
                    onOpenStakeholders = onOpenStakeholders,
                    onOpenInbox = onOpenInbox,
                    onOpenAiSettings = onOpenAiSettings,
                    onOpenPhones = onOpenPhones,
                )
            }
        }
    }
}

/** 더보기: 자주 안 쓰는 기능과 설정 */
@Composable
fun MoreScreen(
    userEmail: String,
    onOpenStakeholders: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenPhones: () -> Unit = {},
) {
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    var confirmSignOut by remember { mutableStateOf(false) }
    Scaffold(containerColor = Brand.Background, topBar = { AppHeader("더보기") }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
        ) {
            item {
                Text("정리", color = Brand.TextSub, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                Panel(padding = 0.dp) {
                    MenuRow(Icons.Outlined.Groups, "이해관계자", onOpenStakeholders, "본인·가족 이름 등록, 사람별 계약 정리 문서")
                    HorizontalDivider(color = Brand.Border)
                    MenuRow(Icons.Outlined.Inbox, "새로 올린 계약서 정리", onOpenInbox, "폴더가 정해지지 않은 계약서를 옮기기")
                    HorizontalDivider(color = Brand.Border)
                    MenuRow(Icons.Outlined.PhoneAndroid, "휴대폰 가입내역", onOpenPhones, "번호·가입일·통신사·요금제·의무유지기간", tint = Brand.Green)
                }
                Spacer(Modifier.height(18.dp))
                Text("설정", color = Brand.TextSub, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                Panel(padding = 0.dp) {
                    MenuRow(Icons.Outlined.AutoAwesome, "AI 설정", onOpenAiSettings, "분석 모델, 내 Gemini API 키", tint = Brand.Violet)
                }
                Spacer(Modifier.height(18.dp))
                Text("계정", color = Brand.TextSub, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                Panel(padding = 0.dp) {
                    MenuRow(
                        Icons.AutoMirrored.Outlined.Logout,
                        "로그아웃",
                        { confirmSignOut = true },
                        userEmail.ifBlank { null },
                        tint = Brand.TextSub,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        "계약서·폴더·대출·휴대폰 가입내역은 Google 계정 클라우드에 저장돼서, 휴대폰을 바꿔도 같은 계정으로 로그인하면 그대로 보입니다. " +
                            "Gemini API 키와 알림 설정은 이 휴대폰에만 저장됩니다.",
                        color = Brand.TextSub,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("로그아웃") },
            text = { Text("$userEmail 계정에서 로그아웃할까요?\n저장된 계약서는 클라우드에 그대로 남아 있습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    scope.launch { AuthRepository.signOut(activity) }
                }) { Text("로그아웃") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("취소") } },
        )
    }
}
