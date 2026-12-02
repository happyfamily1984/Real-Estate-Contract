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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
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
import com.happyfamily.contract.data.FixedExpense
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

    val expenses: StateFlow<List<com.happyfamily.contract.data.FixedExpense>?> = com.happyfamily.contract.data.ExpenseRepository.expensesFlow()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveExpense(e: com.happyfamily.contract.data.FixedExpense, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { com.happyfamily.contract.data.ExpenseRepository.save(e) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "저장하지 못했습니다: ${friendlyError(it)}" }
    }

    fun deleteExpense(id: String, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { com.happyfamily.contract.data.ExpenseRepository.delete(id) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "삭제하지 못했습니다: ${friendlyError(it)}" }
    }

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
    onOpenExpense: (String) -> Unit = {},
    onAddExpense: () -> Unit = {},
    vm: LoanViewModel = viewModel(),
) {
    val loans by vm.loans.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LoansContent(loans, folders, snackbar, onOpenLoan, onAddLoan, expenses = expenses.orEmpty(), onOpenExpense = onOpenExpense, onAddExpense = onAddExpense)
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
    expenses: List<FixedExpense> = emptyList(),
    onOpenExpense: (String) -> Unit = {},
    onAddExpense: () -> Unit = {},
) {
    var adding by remember { mutableStateOf(false) }
    if (adding) {
        ActionSheet(
            title = "추가하기",
            actions = listOf(
                SheetAction(Icons.Outlined.AccountBalance, "대출", "대출기관·금액·금리·상환방식·납부일·만기", onClick = onAddLoan),
                SheetAction(Icons.AutoMirrored.Outlined.ReceiptLong, "고정지출", "관리비·보험료·재산세 등 매월·매년 나가는 돈", tint = Brand.Orange, onClick = onAddExpense),
            ),
            onDismiss = { adding = false },
        )
    }
    val context = LocalContext.current
    var view by rememberSaveable { mutableStateOf(if (table) LoanView.TABLE else LoanView.CARD) }
    var interestAlarm by remember { mutableStateOf(runCatching { ReminderSettings.loanInterestEnabled(context) }.getOrDefault(true)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val folderNames = folders.associate { it.id to it.name }
    val today = LocalDate.now()

    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader("대출·고정지출", subtitle = "매달 나가는 돈을 한눈에") {
                val (icon, label) = if (view == LoanView.CARD) Icons.Outlined.TableRows to "표로 보기" else Icons.Outlined.ViewAgenda to "카드로 보기"
                IconButton(onClick = { view = if (view == LoanView.CARD) LoanView.TABLE else LoanView.CARD }) {
                    Icon(icon, contentDescription = label, tint = Brand.Navy)
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                containerColor = Brand.Blue,
                contentColor = Color.White,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("추가", fontWeight = FontWeight.Bold) },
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
                val nextLoan = active.mapNotNull { l -> l.nextInterestDate(today)?.let { it to l.lender.ifBlank { "대출" } } }
                val nextExpense = expenses.filter { !it.ended }.mapNotNull { e -> e.nextDate(today)?.let { it to e.name.ifBlank { e.category } } }
                val next = (nextLoan + nextExpense).minByOrNull { it.first }
                LoanSummary(
                    principal = totals.principal,
                    loanPayment = totals.monthlyPayment,
                    interest = totals.monthlyInterest,
                    expenses = FixedExpense.monthlyTotal(expenses),
                    rate = totals.averageRate,
                    count = totals.count,
                    nextPayment = next?.let { "${it.second} ${formatShortDate(it.first.toString())}" },
                )
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("납부일 하루 전 알림 (대출·고정지출)", color = Brand.Navy, fontSize = 14.sp, modifier = Modifier.weight(1f))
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
                item { SectionTitle("대출", count = 0, actionLabel = "+ 추가", onAction = onAddLoan) }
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
                item { SectionTitle("대출", count = active.size) }
                item { LoanTable(sorted, folderNames, today, onOpenLoan) }
            } else {
                item { SectionTitle("대출 · 갚는 중", count = active.size) }
                items(active, key = { it.id }) { l -> LoanCard(l, folderNames[l.folderId], today) { onOpenLoan(l.id) } }
                if (repaid.isNotEmpty()) {
                    item { SectionTitle("다 갚은 대출", count = repaid.size) }
                    items(repaid, key = { it.id }) { l -> LoanCard(l, folderNames[l.folderId], today) { onOpenLoan(l.id) } }
                }
            }
            // 고정지출
            item { SectionTitle("고정지출", count = expenses.count { !it.ended }, actionLabel = "+ 추가", onAction = onAddExpense) }
            if (expenses.isEmpty()) {
                item {
                    Text(
                        "관리비, 보험료, 재산세처럼 매월·매년 나가는 돈을 넣으면 '매달 나가는 돈'에 더해 보여 드려요.",
                        color = Brand.TextSub,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            } else {
                item {
                    Panel(padding = 0.dp) {
                        FixedExpense.sorted(expenses, today).forEachIndexed { i, e ->
                            if (i > 0) HorizontalDivider(color = Brand.Border)
                            ExpenseRow(e, folderNames[e.folderId], today) { onOpenExpense(e.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanSummary(
    principal: Long,
    loanPayment: Long,
    interest: Long,
    expenses: Long,
    rate: Double,
    count: Int,
    nextPayment: String?,
) {
    fun won(v: Long) = formatWon(v).let { if (it == "-") "0원" else it }
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brand.ButtonGradient)
            .padding(18.dp),
    ) {
        Text("매달 나가는 돈", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Text(won(loanPayment + expenses), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(12.dp))
        Row {
            SummaryCell("대출 월 납입", won(loanPayment), "이자 ${won(interest)}", Modifier.weight(1f))
            SummaryCell("고정지출 (월 환산)", won(expenses), null, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row {
            SummaryCell("대출 잔액 · ${count}건", won(principal), null, Modifier.weight(1f))
            SummaryCell("평균 금리 (예상)", if (rate > 0) "연 ${formatRate(round2(rate))}%" else "-", null, Modifier.weight(1f))
        }
        nextPayment?.let {
            Spacer(Modifier.height(10.dp))
            Text("다음 납부 · $it", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SummaryCell(label: String, value: String, sub: String?, modifier: Modifier) {
    Column(modifier.padding(end = 10.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        sub?.let { Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp) }
    }
}

@Composable
private fun ExpenseRow(e: FixedExpense, folderName: String?, today: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.name.ifBlank { e.category.ifBlank { "고정지출" } },
                    color = if (e.ended) Brand.TextSub else Brand.Navy,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (e.category.isNotBlank() && e.category != e.name) {
                    Spacer(Modifier.width(6.dp))
                    Tag(e.category, Brand.Orange)
                }
                if (e.ended) {
                    Spacer(Modifier.width(6.dp))
                    Tag("끝남", Brand.TextSub)
                }
            }
            Text(
                listOfNotNull(e.cycleLabel, folderName).joinToString(" · "),
                color = Brand.TextSub,
                fontSize = 12.sp,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatWon(e.amount), color = if (e.ended) Brand.TextSub else Brand.Navy, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (!e.ended) e.nextDate(today)?.let { DdayTag(ChronoUnit.DAYS.between(today, it)) }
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
            LoanFact(
                "금리",
                if (loan.effectiveRate > 0) "${formatRate(round2(loan.effectiveRate))}%" else "-",
                if (loan.rateIsDerived) "역산" else "예상",
                Modifier.weight(1f),
            )
            if (loan.isAmortizing) {
                LoanFact(
                    "월 납입 · ${loan.repaymentLabel}",
                    formatWon(loan.monthlyPayment),
                    null,
                    Modifier.weight(1.3f),
                    sub = if (loan.effectiveRate > 0) "이자 ${formatWon(loan.monthlyInterest)} · 원금 ${formatWon(loan.monthlyPrincipalPart)}" else null,
                )
            } else {
                LoanFact("월 이자", formatWon(loan.monthlyInterest), if (loan.interestIsAuto && loan.monthlyInterest > 0) "자동계산" else null, Modifier.weight(1.3f))
            }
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
private fun LoanFact(label: String, value: String, note: String?, modifier: Modifier = Modifier, dday: Long? = null, sub: String? = null) {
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
        sub?.let { Text(it, color = Brand.TextSub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** 표 보기: 옆으로 밀어서 모든 칸을 본다. 맨 아래 합계 줄 */
@Composable
private fun LoanTable(loans: List<Loan>, folderNames: Map<String, String>, today: LocalDate, onOpen: (String) -> Unit) {
    val cols: List<Pair<String, Dp>> = listOf(
        "대출기관" to 120.dp, "대출금액" to 110.dp, "금리" to 64.dp, "월 이자" to 105.dp, "월 납입액" to 110.dp,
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
                TableCell(if (l.effectiveRate > 0) "${formatRate(round2(l.effectiveRate))}%" else "-", cols[2].second, color = faded)
                TableCell(formatWon(l.monthlyInterest), cols[3].second, color = faded)
                TableCell(formatWon(l.monthlyPayment) + if (l.isAmortizing) "\n${l.repaymentLabel}" else "", cols[4].second, color = faded)
                TableCell(if (l.interestDay > 0) "매월 ${l.interestDay}일" else "-", cols[5].second, color = faded)
                TableCell(l.maturity()?.let { formatShortDate(it.toString()) } ?: "-", cols[6].second, color = faded)
                TableCell(folderNames[l.folderId] ?: "-", cols[7].second, color = Brand.TextSub)
            }
            HorizontalDivider(color = Brand.Border)
        }
        val t = Loans.totals(loans)
        Row(Modifier.background(Brand.Background).padding(vertical = 10.dp)) {
            TableCell("합계 (갚는 중)", cols[0].second, bold = true, color = Brand.Navy)
            TableCell(formatWon(t.principal), cols[1].second, bold = true, color = Brand.Blue)
            TableCell(if (t.averageRate > 0) "${formatRate(round2(t.averageRate))}%" else "-", cols[2].second, color = Brand.Navy)
            TableCell(formatWon(t.monthlyInterest), cols[3].second, bold = true, color = Brand.Navy)
            TableCell(formatWon(t.monthlyPayment), cols[4].second, bold = true, color = Brand.Navy)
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
    var repayment by rememberSaveable(original.id) { mutableStateOf(original.repayment) }
    var manualPayment by rememberSaveable(original.id) { mutableStateOf(original.monthlyPaymentManual > 0) }
    var paymentText by rememberSaveable(original.id) {
        mutableStateOf(if (original.monthlyPaymentManual > 0) "%,d".format(original.monthlyPaymentManual) else "")
    }
    var termText by rememberSaveable(original.id) { mutableStateOf(if (original.termMonths > 0) "${original.termMonths}" else "") }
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
    val amortizing = repayment != Loan.REPAY_INTEREST
    val paymentValue = if (paymentText.isBlank()) 0L else Loans.parseWon(paymentText)
    val term = termText.toIntOrNull()
    val termValid = termText.isBlank() || (term != null && term in 1..600)
    val valid = principal != null && rate != null && dayValid && termValid &&
        (amortizing || !manualInterest || manualValue != null) && (!amortizing || !manualPayment || paymentValue != null)
    val draft = Loan(
        id = original.id,
        lender = lender,
        kind = kind,
        principal = principal ?: 0,
        rate = rate ?: 0.0,
        monthlyInterestManual = if (!amortizing && manualInterest) manualValue ?: 0 else 0,
        repayment = repayment,
        monthlyPaymentManual = if (amortizing && manualPayment) paymentValue ?: 0 else 0,
        termMonths = if (amortizing && termText.isNotBlank()) term ?: 0 else 0,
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
                FieldLabel("상환 방식", null)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Loan.REPAYMENT_LABELS.forEach { (key, label) ->
                        FilterChip(
                            selected = repayment == key,
                            onClick = { repayment = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Blue, selectedLabelColor = Color.White),
                        )
                    }
                }
                if (amortizing) {
                    Spacer(Modifier.height(10.dp))
                    val fromMaturity = draft.copy(termMonths = 0).remainingMonths()
                    FieldLabel(
                        "남은 상환 기간",
                        fromMaturity?.let { "비우면 상환 예정일까지 ${it}개월로 계산" } ?: "개월 수, 또는 아래 상환 예정일을 넣으세요",
                    )
                    OutlinedTextField(
                        value = termText,
                        onValueChange = { v -> termText = v.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        isError = !termValid,
                        suffix = { Text("개월") },
                        placeholder = { fromMaturity?.let { Text("$it") } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel(
                    "금리 (연, 예상)",
                    if (amortizing) "비워 두고 월 납입액을 넣으면 금리를 거꾸로 계산해요" else "비워 두고 월 이자를 넣으면 금리를 거꾸로 계산해요",
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.take(6) },
                    singleLine = true,
                    isError = rate == null,
                    suffix = { Text("%") },
                    placeholder = { Text(draft.derivedRate?.let { formatRate(round2(it)) } ?: "예: 4.2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                draft.derivedRate?.let {
                    Text(
                        "${if (amortizing) "월 납입액" else "월 이자"}로 계산한 금리: 연 ${formatRate(round2(it))}%",
                        color = Brand.Blue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (!amortizing) {
                    AutoOrManual(
                        title = "월 이자",
                        autoHint = "자동계산: 대출금액 × 금리 ÷ 12",
                        manual = manualInterest,
                        onManual = {
                            manualInterest = it
                            if (it && interestText.isBlank() && draft.monthlyInterestAuto > 0) interestText = "%,d".format(draft.monthlyInterestAuto)
                        },
                    )
                    if (manualInterest) {
                        MoneyField(interestText, { interestText = it }, manualValue == null)
                    } else {
                        Text(
                            if (draft.monthlyInterestAuto > 0) "약 ${formatWonDetailed(draft.monthlyInterestAuto)}" else "대출금액과 금리를 넣으면 계산됩니다",
                            color = Brand.Blue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    AutoOrManual(
                        title = "월 납입액 (원금 + 이자)",
                        autoHint = if (repayment == Loan.REPAY_ANNUITY) "자동계산: 매달 같은 금액" else "자동계산: 첫 달 기준 (매달 조금씩 줄어요)",
                        manual = manualPayment,
                        onManual = {
                            manualPayment = it
                            if (it && paymentText.isBlank()) draft.copy(monthlyPaymentManual = 0).monthlyPaymentAuto?.takeIf { v -> v > 0 }
                                ?.let { v -> paymentText = "%,d".format(v) }
                        },
                    )
                    if (manualPayment) {
                        MoneyField(paymentText, { paymentText = it }, paymentValue == null)
                    } else {
                        val auto = draft.monthlyPaymentAuto
                        Text(
                            if (auto != null && auto > 0) "약 ${formatWonDetailed(auto)}" else "기간(또는 상환 예정일)과 금리를 넣으면 계산됩니다",
                            color = Brand.Blue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (draft.monthlyPayment > 0 && draft.effectiveRate > 0) {
                        Text(
                            "이번 달: 이자 ${formatWon(draft.monthlyInterest)} + 원금 ${formatWon(draft.monthlyPrincipalPart)}",
                            color = Brand.TextSub,
                            fontSize = 13.sp,
                        )
                    }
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

private fun round2(v: Double) = Math.round(v * 100) / 100.0

@Composable
private fun AutoOrManual(title: String, autoHint: String, manual: Boolean, onManual: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Brand.Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(if (manual) "직접 입력" else autoHint, color = Brand.TextSub, fontSize = 12.sp)
        }
        Text("직접 입력", color = Brand.TextSub, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Switch(checked = manual, onCheckedChange = onManual)
    }
}

@Composable
internal fun MoneyField(value: String, onChange: (String) -> Unit, error: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(15)) },
        singleLine = true,
        isError = error,
        suffix = { Text("원") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    Loans.parseWon(value)?.takeIf { it > 0 }?.let { Text(formatWonDetailed(it), color = Brand.Blue, fontSize = 13.sp) }
}

@Composable
internal fun FieldLabel(title: String, hint: String?) {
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
                            l.effectiveRate.takeIf { it > 0 }?.let { "${formatRate(round2(it))}%" },
                            l.takeIf { it.isAmortizing }?.let { "월 ${formatWon(it.monthlyPayment)}" },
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
