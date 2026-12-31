package com.happyfamily.contract.ui

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.happyfamily.contract.data.Loans
import com.happyfamily.contract.data.PhoneLine
import com.happyfamily.contract.data.PhoneRepository
import com.happyfamily.contract.ui.theme.Brand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class PhoneViewModel(application: Application) : AndroidViewModel(application) {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** null 이면 불러오는 중 */
    val phones: StateFlow<List<PhoneLine>?> = PhoneRepository.phonesFlow()
        .catch { _message.value = friendlyError(it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(p: PhoneLine, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { PhoneRepository.save(p) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "저장하지 못했습니다: ${friendlyError(it)}" }
    }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        runCatching { PhoneRepository.delete(id) }
            .onSuccess { onDone() }
            .onFailure { _message.value = "삭제하지 못했습니다: ${friendlyError(it)}" }
    }

    fun consumeMessage() {
        _message.value = null
    }
}

/** 휴대폰 가입내역 목록 */
@Composable
fun PhonesScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    vm: PhoneViewModel = viewModel(),
) {
    val phones by vm.phones.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    PhonesContent(phones, snackbar, onBack, onOpen, onAdd)
}

@Composable
fun PhonesContent(
    phones: List<PhoneLine>?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    Scaffold(
        containerColor = Brand.Background,
        topBar = { AppHeader("휴대폰 가입내역", onBack = onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                containerColor = Brand.Blue,
                contentColor = Color.White,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("휴대폰 추가") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            phones == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            phones.isEmpty() -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                HintBox("가족 휴대폰의 번호·통신사·요금제·의무유지기간을 적어두면, 약정이 끝나는 날을 일정과 알림으로 알려드려요.")
            }
            else -> {
                val list = PhoneLine.sorted(phones)
                val active = list.filter { !it.ended }
                val fee = PhoneLine.monthlyTotal(list)
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("쓰는 휴대폰", "${active.size}대", Modifier.weight(1f))
                            StatTile("월 요금 합계", if (fee > 0) formatWon(fee) else "-", Modifier.weight(1f))
                        }
                    }
                    items(list, key = { it.id }) { p -> PhoneCard(p, today) { onOpen(p.id) } }
                }
            }
        }
    }
}

@Composable
private fun PhoneCard(p: PhoneLine, today: LocalDate, onClick: () -> Unit) {
    Panel(onClick = onClick, padding = 14.dp, color = if (p.ended) Color(0xFFF7F8FB) else Color.White) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    p.title,
                    color = if (p.ended) Brand.TextSub else Brand.Navy,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (p.owner.isNotBlank() && p.number.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Tag(p.owner, Brand.Violet)
                }
            }
            Spacer(Modifier.width(6.dp))
            if (p.carrier.isNotBlank()) Tag(p.carrier, Brand.Blue)
            if (p.ended) {
                Spacer(Modifier.width(6.dp))
                Tag("해지", Brand.TextSub)
            }
        }
        if (p.plan.isNotBlank() || p.monthlyFee > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                listOfNotNull(p.plan.ifBlank { null }, p.monthlyFee.takeIf { it > 0 }?.let { "월 ${formatWon(it)}" }).joinToString(" · "),
                color = Brand.Navy,
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("가입일 ${p.joinDate.ifBlank { "-" }}" + (p.monthsSinceJoin(today)?.let { " (${it}개월째)" } ?: ""), color = Brand.TextSub, fontSize = 12.sp)
                val end = p.commitmentEnd
                Text(
                    if (end != null) "의무유지 ${p.commitmentLabel} · $end 까지" else "의무유지 ${p.commitmentLabel}",
                    color = Brand.TextSub,
                    fontSize = 12.sp,
                )
            }
            if (!p.ended) {
                val days = p.daysToCommitmentEnd(today)
                when {
                    days == null -> {}
                    days < 0 -> Tag("약정 끝남", Brand.Green)
                    else -> DdayTag(days)
                }
            }
        }
    }
}

/** 휴대폰 추가·수정. [phoneId] 가 "new" 면 새로 만든다. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PhoneEditScreen(
    phoneId: String,
    onBack: () -> Unit,
    vm: PhoneViewModel = viewModel(),
) {
    val phones by vm.phones.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    val isNew = phoneId == "new"
    val original = if (isNew) PhoneLine() else phones?.firstOrNull { it.id == phoneId }
    if (original == null) {
        Box(Modifier.fillMaxSize().background(Brand.Background), contentAlignment = Alignment.Center) {
            if (phones == null) CircularProgressIndicator() else Text("가입내역을 찾을 수 없습니다.", color = Brand.TextSub)
        }
        return
    }

    var number by rememberSaveable(original.id) { mutableStateOf(original.number) }
    var owner by rememberSaveable(original.id) { mutableStateOf(original.owner) }
    var carrier by rememberSaveable(original.id) { mutableStateOf(original.carrier) }
    var plan by rememberSaveable(original.id) { mutableStateOf(original.plan) }
    var feeText by rememberSaveable(original.id) { mutableStateOf(if (original.monthlyFee > 0) "%,d".format(original.monthlyFee) else "") }
    var joinDate by rememberSaveable(original.id) { mutableStateOf(original.joinDate) }
    var monthsText by rememberSaveable(original.id) { mutableStateOf(if (original.commitmentMonths > 0) "${original.commitmentMonths}" else "") }
    var memo by rememberSaveable(original.id) { mutableStateOf(original.memo) }
    var ended by rememberSaveable(original.id) { mutableStateOf(original.ended) }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val fee = if (feeText.isBlank()) 0L else Loans.parseWon(feeText)
    val months = if (monthsText.isBlank()) 0 else monthsText.toIntOrNull()
    val monthsValid = months != null && months in 0..120
    val valid = (number.isNotBlank() || owner.isNotBlank()) && fee != null && monthsValid
    val draft = PhoneLine(
        id = original.id,
        number = number.trim(),
        owner = owner.trim(),
        carrier = carrier.trim(),
        plan = plan.trim(),
        monthlyFee = fee ?: 0,
        joinDate = joinDate,
        commitmentMonths = months ?: 0,
        memo = memo,
        ended = ended,
    )
    val changed = draft != original.copy(number = original.number.trim(), owner = original.owner.trim(), carrier = original.carrier.trim(), plan = original.plan.trim())
    BackHandler { if (changed) confirmLeave = true else onBack() }

    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader(if (isNew) "휴대폰 추가" else "휴대폰 수정", onBack = { if (changed) confirmLeave = true else onBack() }) {
                if (!isNew) {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "삭제", tint = Brand.Navy) }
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
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                FieldLabel("휴대폰 번호", null)
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = PhoneLine.formatNumber(it) },
                    singleLine = true,
                    placeholder = { Text("010-1234-5678") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                FieldLabel("누구 폰인가요", "선택 · 예: 본인, 배우자, 아이")
                OutlinedTextField(value = owner, onValueChange = { owner = it.take(20) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Panel {
                FieldLabel("통신사", null)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhoneLine.CARRIERS.forEach { c ->
                        FilterChip(
                            selected = carrier == c,
                            onClick = { carrier = if (carrier == c) "" else c },
                            label = { Text(c) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Blue, selectedLabelColor = Color.White),
                        )
                    }
                }
                if (carrier !in PhoneLine.CARRIERS || carrier == "알뜰폰") {
                    OutlinedTextField(
                        value = carrier,
                        onValueChange = { carrier = it.take(20) },
                        singleLine = true,
                        placeholder = { Text("직접 입력 (예: 헬로모바일)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel("요금제", "예: 5G 프리미어 에센셜")
                OutlinedTextField(value = plan, onValueChange = { plan = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                FieldLabel("월 요금", "선택")
                MoneyField(feeText, { feeText = it }, fee == null)
            }
            Panel {
                FieldLabel("가입일자", "개통한 날")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Brand.Divider, RoundedCornerShape(10.dp))
                        .clickable { pickingDate = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Text(joinDate.ifBlank { "날짜 고르기" }, color = if (joinDate.isBlank()) Brand.TextSub else Brand.Navy, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel("의무유지기간", "위약금 없이 바꿀 수 있을 때까지")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhoneLine.COMMITMENTS.forEach { m ->
                        FilterChip(
                            selected = (months ?: -1) == m,
                            onClick = { monthsText = if (m == 0) "" else "$m" },
                            label = { Text(if (m == 0) "없음" else "${m}개월") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Orange, selectedLabelColor = Color.White),
                        )
                    }
                }
                OutlinedTextField(
                    value = monthsText,
                    onValueChange = { v -> monthsText = v.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    isError = !monthsValid,
                    placeholder = { Text("직접 입력") },
                    suffix = { Text("개월") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                draft.commitmentEnd?.let { end ->
                    Spacer(Modifier.height(8.dp))
                    val days = draft.daysToCommitmentEnd()
                    Text(
                        "$end 에 끝나요" + when {
                            days == null -> ""
                            days < 0 -> " (이미 끝남)"
                            days == 0L -> " (오늘)"
                            else -> " (${days}일 남음)"
                        },
                        color = Brand.Blue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Panel {
                FieldLabel("메모", "예: 기기 할부 남은 금액, 결합할인, 부가서비스")
                OutlinedTextField(value = memo, onValueChange = { memo = it.take(500) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("해지했어요 (지금은 안 써요)", color = Brand.Navy, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = ended, onCheckedChange = { ended = it })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (pickingDate) {
        val initial = runCatching { LocalDate.parse(joinDate) }.getOrNull() ?: LocalDate.now()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { joinDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    pickingDate = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("취소") } },
        ) { DatePicker(state = state) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("이 가입내역을 삭제할까요?") },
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
