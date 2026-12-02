package com.happyfamily.contract.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.happyfamily.contract.data.Folder
import com.happyfamily.contract.data.FolderRepository
import com.happyfamily.contract.data.Loan
import com.happyfamily.contract.data.LoanRepository
import com.happyfamily.contract.data.Loans
import com.happyfamily.contract.data.ReminderSettings
import com.happyfamily.contract.data.formatShortDate
import com.happyfamily.contract.ui.theme.Brand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class LoanViewModel(application: Application) : AndroidViewModel(application) {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** null 이면 불러오는 중 */
    val loans: StateFlow<List<Loan>?> = LoanRepository.loansFlow()
        .catch { _message.value = friendlyError(it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val folders: StateFlow<List<Folder>> = FolderRepository.foldersFlow()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(loan: Loan, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { LoanRepository.save(loan) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "저장하지 못했습니다: ${friendlyError(it)}" }
    }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { LoanRepository.delete(id) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "삭제하지 못했습니다: ${friendlyError(it)}" }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

/** 표 보기 / 카드 보기 */
private enum class LoanView { CARD, TABLE }

/** 대출현황: 합계 요약 + 대출 목록(카드 또는 표) */
@Composable
fun LoansScreen(
    onOpenLoan: (String) -> Unit,
    onAddLoan: () -> Unit,
    vm: LoanViewModel = viewModel(),
) {
    val loans by vm.loans.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LoansContent(loans, folders, snackbar, onOpenLoan, onAddLoan)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LoansContent(
    loans: List<Loan>?,
    folders: List<Folder>,
    snackbar: SnackbarHostState,
    onOpenLoan: (String) -> Unit,
    onAddLoan: () -> Unit,
    table: Boolean = false,
) {
    val context = LocalContext.current
    var view by rememberSaveable { mutableStateOf(if (table) LoanView.TABLE else LoanView.CARD) }
    var interestAlarm by remember { mutableStateOf(runCatching { ReminderSettings.loanInterestEnabled(context) }.getOrDefault(true)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val folderNames = folders.associate { it.id to it.name }
    val today = LocalDate.now()

    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader("대출현황", subtitle = "빌린 돈과 이자를 한눈에") {
                val (icon, label) = if (view == LoanView.CARD) Icons.Outlined.TableRows to "표로 보기" else Icons.Outlined.ViewAgenda to "카드로 보기"
                IconButton(onClick = { view = if (view == LoanView.CARD) LoanView.TABLE else LoanView.CARD }) {
                    Icon(icon, contentDescription = label, tint = Brand.Navy)
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddLoan,
                containerColor = Brand.Blue,
                contentColor = Color.White,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("대출 추가", fontWeight = FontWeight.Bold) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (loans == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val sorted = Loans.sorted(loans, today)
        val active = sorted.filter { !it.repaid }
        val repaid = sorted.filter { it.repaid }
        val totals = Loans.totals(loans)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                LoanSummary(totals.principal, totals.monthlyInterest, totals.averageRate, totals.count, active.firstOrNull()?.let { l ->
                    l.nextInterestDate(today)?.let { "${l.lender.ifBlank { "대출" }} ${formatShortDate(it.toString())}" }
                })
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("이자 납부일 하루 전 알림", color = Brand.Navy, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(
                        checked = interestAlarm,
                        onCheckedChange = { on ->
                            interestAlarm = on
                            ReminderSettings.setLoanInterest(context, on)
                            if (on && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                    )
                }
            }
            if (loans.isEmpty()) {
                item {
                    Panel {
                        Text("등록된 대출이 없어요", color = Brand.Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "'대출 추가'를 눌러 대출기관(채권자), 대출금액, 금리, 이자 납부일, 상환 예정일을 넣으면 " +
                                "월 이자를 계산하고 납부일·만기를 알려 드려요.",
                            color = Brand.TextSub,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
            } else if (view == LoanView.TABLE) {
                item { LoanTable(sorted, folderNames, today, onOpenLoan) }
            } else {
                item { SectionTitle("갚는 중", count = active.size) }
                items(active, key = { it.id }) { l -> LoanCard(l, folderNames[l.folderId], today) { onOpenLoan(l.id) } }
                if (repaid.isNotEmpty()) {
                    item { SectionTitle("다 갚은 대출", count = repaid.size) }
                    items(repaid, key = { it.id }) { l -> LoanCard(l, folderNames[l.folderId], today) { onOpenLoan(l.id) } }
                }
            }
        }
    }
}

@Composable
private fun LoanSummary(principal: Long, monthly: Long, rate: Double, count: Int, nextPayment: String?) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brand.ButtonGradient)
            .padding(18.dp),
    ) {
        Text("총 대출 잔액 · ${count}건", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Text(formatWon(principal).let { if (it == "-") "0원" else it }, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(12.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text("월 이자 합계", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                Text(formatWon(monthly).let { if (it == "-") "0원" else it }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text("평균 금리 (예상)", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                Text(if (rate > 0) "연 ${formatRate(rate)}%" else "-", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        nextPayment?.let {
            Spacer(Modifier.height(10.dp))
            Text("다음 이자 납부 · $it", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

fun formatRate(rate: Double): String =
    if (rate == Math.floor(rate)) rate.toLong().toString() else "%.2f".format(rate).trimEnd('0').trimEnd('.')

@Composable
private fun LoanCard(loan: Loan, folderName: String?, today: LocalDate, onClick: () -> Unit) {
    Panel(onClick = onClick, padding = 14.dp, color = if (loan.repaid) Color(0xFFF7F8FB) else Color.White) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                loan.lender.ifBlank { "대출기관 미입력" },
                color = Brand.Navy,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (loan.kind.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Tag(loan.kind, Brand.Violet)
            }
            if (loan.repaid) {
                Spacer(Modifier.width(6.dp))
                Tag("상환 완료", Brand.Green)
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                formatWon(loan.principal),
                color = if (loan.repaid) Brand.TextSub else Brand.Blue,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.weight(1f))
            folderName?.let { Text(it, color = Brand.TextSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LoanFact("금리", if (loan.rate > 0) "${formatRate(loan.rate)}%" else "-", "예상", Modifier.weight(1f))
            LoanFact("월 이자", formatWon(loan.monthlyInterest), if (loan.interestIsAuto && loan.monthlyInterest > 0) "자동계산" else null, Modifier.weight(1.3f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val next = loan.nextInterestDate(today)
            LoanFact(
                "이자 납부일",
                if (loan.interestDay > 0) "매월 ${loan.interestDay}일" else "-",
                null,
                Modifier.weight(1f),
                dday = if (!loan.repaid) next?.let { ChronoUnit.DAYS.between(today, it) } else null,
            )
            LoanFact(
                "상환 예정일",
                loan.maturity()?.let { formatShortDate(it.toString()) } ?: "-",
                null,
                Modifier.weight(1.3f),
                dday = if (!loan.repaid) loan.daysToMaturity(today) else null,
            )
        }
    }
}

@Composable
private fun LoanFact(label: String, value: String, note: String?, modifier: Modifier = Modifier, dday: Long? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brand.Background)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Brand.TextSub, fontSize = 11.sp)
            note?.let { Text(" · $it", color = Brand.TextSub, fontSize = 10.sp) }
            Spacer(Modifier.weight(1f))
            dday?.let { DdayTag(it) }
        }
        Text(value, color = Brand.Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 표 보기: 옆으로 밀어서 모든 칸을 본다. 맨 아래 합계 줄 */
@Composable
private fun LoanTable(loans: List<Loan>, folderNames: Map<String, String>, today: LocalDate, onOpen: (String) -> Unit) {
    val cols: List<Pair<String, Dp>> = listOf(
        "대출기관" to 120.dp, "대출금액" to 110.dp, "금리" to 64.dp, "월 이자" to 110.dp,
        "납부일" to 80.dp, "상환예정일" to 100.dp, "부동산" to 110.dp,
    )
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Brand.Border, shape)
            .horizontalScroll(rememberScrollState()),
    ) {
        Row(Modifier.background(Brand.CardTint).padding(vertical = 10.dp)) {
            cols.forEach { (name, w) -> TableCell(name, w, bold = true, color = Brand.Navy) }
        }
        loans.forEach { l ->
            Row(
                Modifier.clickable { onOpen(l.id) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val faded = if (l.repaid) Brand.TextSub else Brand.Navy
                TableCell(l.lender.ifBlank { "-" } + if (l.repaid) " (완료)" else "", cols[0].second, bold = true, color = faded)
                TableCell(formatWon(l.principal), cols[1].second, color = if (l.repaid) faded else Brand.Blue, bold = true)
                TableCell(if (l.rate > 0) "${formatRate(l.rate)}%" else "-", cols[2].second, color = faded)
                TableCell(formatWon(l.monthlyInterest), cols[3].second, color = faded)
                TableCell(if (l.interestDay > 0) "매월 ${l.interestDay}일" else "-", cols[4].second, color = faded)
                TableCell(l.maturity()?.let { formatShortDate(it.toString()) } ?: "-", cols[5].second, color = faded)
                TableCell(folderNames[l.folderId] ?: "-", cols[6].second, color = Brand.TextSub)
            }
            HorizontalDivider(color = Brand.Border)
        }
        val t = Loans.totals(loans)
        Row(Modifier.background(Brand.Background).padding(vertical = 10.dp)) {
            TableCell("합계 (갚는 중)", cols[0].second, bold = true, color = Brand.Navy)
            TableCell(formatWon(t.principal), cols[1].second, bold = true, color = Brand.Blue)
            TableCell(if (t.averageRate > 0) "${formatRate(t.averageRate)}%" else "-", cols[2].second, color = Brand.Navy)
            TableCell(formatWon(t.monthlyInterest), cols[3].second, bold = true, color = Brand.Navy)
        }
    }
}

@Composable
private fun TableCell(text: String, width: Dp, bold: Boolean = false, color: Color = Brand.Navy) {
    Text(
        text,
        color = color,
        fontSize = 13.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(width).padding(horizontal = 8.dp),
    )
}

/** 대출 추가·수정 화면. [loanId] 가 "new" 면 새로 만든다. [folderId] 를 주면 그 부동산에 연결해 둔다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoanEditScreen(
    loanId: String,
    folderId: String?,
    onBack: () -> Unit,
    vm: LoanViewModel = viewModel(),
) {
    val loans by vm.loans.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    val isNew = loanId == "new"
    val original = if (isNew) Loan(folderId = folderId) else loans?.firstOrNull { it.id == loanId }
    if (original == null) {
        Box(Modifier.fillMaxSize().background(Brand.Background), contentAlignment = Alignment.Center) {
            if (loans == null) CircularProgressIndicator() else Text("대출을 찾을 수 없습니다.", color = Brand.TextSub)
        }
        return
    }

    var lender by rememberSaveable(original.id) { mutableStateOf(original.lender) }
    var kind by rememberSaveable(original.id) { mutableStateOf(original.kind) }
    var principalText by rememberSaveable(original.id) { mutableStateOf(if (original.principal > 0) "%,d".format(original.principal) else "") }
    var rateText by rememberSaveable(original.id) { mutableStateOf(if (original.rate > 0) formatRate(original.rate) else "") }
    var manualInterest by rememberSaveable(original.id) { mutableStateOf(!original.interestIsAuto) }
    var interestText by rememberSaveable(original.id) {
        mutableStateOf(if (original.monthlyInterestManual > 0) "%,d".format(original.monthlyInterestManual) else "")
    }
    var dayText by rememberSaveable(original.id) { mutableStateOf(if (original.interestDay > 0) "${original.interestDay}" else "") }
    var maturity by rememberSaveable(original.id) { mutableStateOf(original.maturityDate) }
    var linkedFolder by rememberSaveable(original.id) { mutableStateOf(original.folderId) }
    var memo by rememberSaveable(original.id) { mutableStateOf(original.memo) }
    var repaid by rememberSaveable(original.id) { mutableStateOf(original.repaid) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingFolder by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val principal = Loans.parseWon(principalText)
    val rate = if (rateText.isBlank()) 0.0 else Loans.parseRate(rateText)
    val manualValue = if (interestText.isBlank()) 0L else Loans.parseWon(interestText)
    val day = dayText.toIntOrNull()
    val dayValid = dayText.isBlank() || (day != null && day in 1..31)
    val valid = principal != null && rate != null && dayValid && (!manualInterest || manualValue != null)
    val draft = Loan(
        id = original.id,
        lender = lender,
        kind = kind,
        principal = principal ?: 0,
        rate = rate ?: 0.0,
        monthlyInterestManual = if (manualInterest) manualValue ?: 0 else 0,
        interestDay = if (dayText.isBlank()) 0 else day ?: 0,
        maturityDate = maturity,
        folderId = linkedFolder,
        memo = memo,
        repaid = repaid,
    )
    val changed = draft != original
    // 뒤로가기: 고친 내용이 있으면 저장하지 않고 나갈지 묻는다
    BackHandler { if (changed) confirmLeave = true else onBack() }

    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader(if (isNew) "대출 추가" else "대출 수정", onBack = { if (changed) confirmLeave = true else onBack() }) {
                if (!isNew) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "삭제", tint = Brand.Navy)
                    }
                }
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().imePadding().padding(16.dp)) {
                GradientPillButton(
                    text = "저장",
                    onClick = { if (valid) vm.save(draft, onBack) },
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth().alpha(if (valid) 1f else 0.5f),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                FieldLabel("대출기관 (채권자)", "돈을 빌려준 곳 — 은행, 캐피탈, 개인 이름 등")
                OutlinedTextField(
                    value = lender,
                    onValueChange = { lender = it.take(40) },
                    singleLine = true,
                    placeholder = { Text("예: 국민은행 과천지점") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                FieldLabel("대출 종류", null)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Loan.KINDS.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = if (kind == k) "" else k },
                            label = { Text(k) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Blue, selectedLabelColor = Color.White),
                        )
                    }
                }
            }
            Panel {
                FieldLabel("현재 대출금액 (잔액)", "숫자로, 또는 '3억 5000만'처럼 적어도 됩니다")
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.take(20) },
                    singleLine = true,
                    isError = principal == null,
                    suffix = { Text("원") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
                principal?.takeIf { it > 0 }?.let { Text(formatWonDetailed(it), color = Brand.Blue, fontSize = 13.sp) }
                Spacer(Modifier.height(10.dp))
                FieldLabel("금리 (연, 예상)", null)
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.take(6) },
                    singleLine = true,
                    isError = rate == null,
                    suffix = { Text("%") },
                    placeholder = { Text("예: 4.2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("월 이자", color = Brand.Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (manualInterest) "직접 입력" else "자동계산: 대출금액 × 금리 ÷ 12",
                            color = Brand.TextSub,
                            fontSize = 12.sp,
                        )
                    }
                    Text("직접 입력", color = Brand.TextSub, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = manualInterest, onCheckedChange = {
                        manualInterest = it
                        if (it && interestText.isBlank() && draft.monthlyInterestAuto > 0) interestText = "%,d".format(draft.monthlyInterestAuto)
                    })
                }
                if (manualInterest) {
                    OutlinedTextField(
                        value = interestText,
                        onValueChange = { interestText = it.take(15) },
                        singleLine = true,
                        isError = manualValue == null,
                        suffix = { Text("원") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        if (draft.monthlyInterestAuto > 0) "약 ${formatWonDetailed(draft.monthlyInterestAuto)}" else "대출금액과 금리를 넣으면 계산됩니다",
                        color = Brand.Blue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Panel {
                FieldLabel("이자 납부일", "매월 며칠에 이자를 내나요?")
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { v -> dayText = v.filter { it.isDigit() }.take(2) },
                    singleLine = true,
                    isError = !dayValid,
                    prefix = { Text("매월 ") },
                    suffix = { Text("일") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                FieldLabel("상환 예정일 (만기)", "향후 일정과 알림에 들어갑니다")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Brand.Divider, RoundedCornerShape(10.dp))
                        .clickable { pickingDate = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = Brand.Blue)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (maturity.isBlank()) "날짜 고르기" else formatShortDate(maturity),
                        color = if (maturity.isBlank()) Brand.TextSub else Brand.Navy,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (maturity.isNotBlank()) TextButton(onClick = { maturity = "" }) { Text("지우기") }
                }
            }
            Panel {
                FieldLabel("연결한 부동산", "이 대출로 산·담보로 잡힌 부동산 폴더 (선택)")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Brand.Divider, RoundedCornerShape(10.dp))
                        .clickable { pickingFolder = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Text(
                        folders.firstOrNull { it.id == linkedFolder }?.name ?: "연결 안 함",
                        color = if (linkedFolder == null) Brand.TextSub else Brand.Navy,
                        fontSize = 15.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel("메모", null)
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it.take(500) },
                    minLines = 2,
                    placeholder = { Text("중도상환수수료, 금리 변동 시기 등") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("다 갚았어요 (상환 완료)", color = Brand.Navy, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = repaid, onCheckedChange = { repaid = it })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (pickingDate) {
        val initial = runCatching { LocalDate.parse(maturity) }.getOrNull() ?: LocalDate.now().plusYears(1)
        val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { maturity = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    pickingDate = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("취소") } },
        ) { DatePicker(state = state) }
    }
    if (pickingFolder) {
        AlertDialog(
            onDismissRequest = { pickingFolder = false },
            title = { Text("연결할 부동산") },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    item {
                        Text(
                            "연결 안 함",
                            color = Brand.TextSub,
                            modifier = Modifier.fillMaxWidth().clickable { linkedFolder = null; pickingFolder = false }.padding(vertical = 12.dp),
                        )
                    }
                    items(folders.sortedBy { it.name }, key = { it.id }) { f ->
                        Text(
                            f.name,
                            color = if (f.id == linkedFolder) Brand.Blue else Brand.Navy,
                            fontWeight = if (f.id == linkedFolder) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable { linkedFolder = f.id; pickingFolder = false }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingFolder = false }) { Text("닫기") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("이 대출을 삭제할까요?") },
            text = { Text("다 갚은 대출이면 삭제하지 않고 '다 갚았어요'를 켜 두면 기록이 남아요.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(original.id, onBack) }) { Text("삭제", color = Brand.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("저장하지 않고 나갈까요?") },
            text = { Text("고친 내용이 사라집니다.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; onBack() }) { Text("나가기") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("계속 고치기") } },
        )
    }
}

@Composable
private fun FieldLabel(title: String, hint: String?) {
    Text(title, color = Brand.Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    hint?.let { Text(it, color = Brand.TextSub, fontSize = 12.sp) }
    Spacer(Modifier.height(6.dp))
}

/** 폴더 화면에 넣는 그 부동산의 대출 요약 */
@Composable
fun FolderLoans(loans: List<Loan>, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val today = LocalDate.now()
    Panel(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("대출", color = Brand.Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            val t = Loans.totals(loans)
            if (t.count > 0) {
                Spacer(Modifier.width(8.dp))
                Text("${formatWon(t.principal)} · 월 ${formatWon(t.monthlyInterest)}", color = Brand.Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onAdd) { Text("+ 추가") }
        }
        if (loans.isEmpty()) {
            Text("이 부동산에 연결한 대출이 없어요.", color = Brand.TextSub, fontSize = 13.sp)
        }
        Loans.sorted(loans, today).forEach { l ->
            HorizontalDivider(color = Brand.Border, modifier = Modifier.padding(vertical = 6.dp))
            Row(Modifier.fillMaxWidth().clickable { onOpen(l.id) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        l.lender.ifBlank { "대출기관 미입력" } + if (l.repaid) " (상환 완료)" else "",
                        color = if (l.repaid) Brand.TextSub else Brand.Navy,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        listOfNotNull(
                            l.rate.takeIf { it > 0 }?.let { "${formatRate(it)}%" },
                            l.interestDay.takeIf { it > 0 }?.let { "매월 ${it}일" },
                            l.maturity()?.let { "만기 ${formatShortDate(it.toString())}" },
                        ).joinToString(" · ").ifBlank { "-" },
                        color = Brand.TextSub,
                        fontSize = 12.sp,
                    )
                }
                Text(formatWon(l.principal), color = Brand.Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
