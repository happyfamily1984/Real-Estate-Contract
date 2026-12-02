package com.happyfamily.contract.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.happyfamily.contract.data.FixedExpense
import com.happyfamily.contract.data.Loans
import com.happyfamily.contract.ui.theme.Brand

/** 고정지출 추가·수정. [expenseId] 가 "new" 면 새로 만든다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditScreen(
    expenseId: String,
    folderId: String?,
    onBack: () -> Unit,
    vm: LoanViewModel = viewModel(),
) {
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    val isNew = expenseId == "new"
    val original = if (isNew) FixedExpense(folderId = folderId) else expenses?.firstOrNull { it.id == expenseId }
    if (original == null) {
        Box(Modifier.fillMaxSize().background(Brand.Background), contentAlignment = Alignment.Center) {
            if (expenses == null) CircularProgressIndicator() else Text("고정지출을 찾을 수 없습니다.", color = Brand.TextSub)
        }
        return
    }

    var name by rememberSaveable(original.id) { mutableStateOf(original.name) }
    var category by rememberSaveable(original.id) { mutableStateOf(original.category) }
    var amountText by rememberSaveable(original.id) { mutableStateOf(if (original.amount > 0) "%,d".format(original.amount) else "") }
    var cycle by rememberSaveable(original.id) { mutableStateOf(original.cycle) }
    var dayText by rememberSaveable(original.id) { mutableStateOf(if (original.payDay > 0) "${original.payDay}" else "") }
    var monthText by rememberSaveable(original.id) { mutableStateOf(if (original.payMonth > 0) "${original.payMonth}" else "") }
    var linkedFolder by rememberSaveable(original.id) { mutableStateOf(original.folderId) }
    var memo by rememberSaveable(original.id) { mutableStateOf(original.memo) }
    var ended by rememberSaveable(original.id) { mutableStateOf(original.ended) }
    var pickingFolder by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val amount = Loans.parseWon(amountText)
    val day = dayText.toIntOrNull()
    val month = monthText.toIntOrNull()
    val yearly = cycle == FixedExpense.CYCLE_YEARLY
    val dayValid = dayText.isBlank() || (day != null && day in 1..31)
    val monthValid = !yearly || monthText.isBlank() || (month != null && month in 1..12)
    val valid = amount != null && amount > 0 && dayValid && monthValid && (name.isNotBlank() || category.isNotBlank())
    val draft = FixedExpense(
        id = original.id,
        name = name,
        category = category,
        amount = amount ?: 0,
        cycle = cycle,
        payDay = day?.takeIf { dayText.isNotBlank() } ?: 0,
        payMonth = if (yearly) month?.takeIf { monthText.isNotBlank() } ?: 0 else 0,
        folderId = linkedFolder,
        memo = memo,
        ended = ended,
    )
    val changed = draft != original
    BackHandler { if (changed) confirmLeave = true else onBack() }

    Scaffold(
        containerColor = Brand.Background,
        topBar = {
            AppHeader(if (isNew) "고정지출 추가" else "고정지출 수정", onBack = { if (changed) confirmLeave = true else onBack() }) {
                if (!isNew) {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = "삭제", tint = Brand.Navy) }
                }
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().imePadding().padding(16.dp)) {
                GradientPillButton(
                    text = "저장",
                    onClick = { if (valid) vm.saveExpense(draft, onBack) },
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
                FieldLabel("종류", null)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FixedExpense.CATEGORIES.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = if (category == c) "" else c },
                            label = { Text(c) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Orange, selectedLabelColor = Color.White),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel("이름", "예: 과천 미소가 관리비, 화재보험, 재산세")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Panel {
                FieldLabel("내는 주기", null)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(FixedExpense.CYCLE_MONTHLY to "매월", FixedExpense.CYCLE_YEARLY to "매년").forEach { (key, label) ->
                        FilterChip(
                            selected = cycle == key,
                            onClick = { cycle = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand.Blue, selectedLabelColor = Color.White),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel(if (yearly) "한 번에 내는 금액 (1년)" else "한 달 금액", if (yearly) "한 달로 나눠 합계에 더해요" else null)
                MoneyField(amountText, { amountText = it }, amount == null)
                Spacer(Modifier.height(10.dp))
                FieldLabel("내는 날", "알림과 D-day 에 씁니다 (선택)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (yearly) {
                        OutlinedTextField(
                            value = monthText,
                            onValueChange = { v -> monthText = v.filter { it.isDigit() }.take(2) },
                            singleLine = true,
                            isError = !monthValid,
                            prefix = { Text("매년 ") },
                            suffix = { Text("월") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { v -> dayText = v.filter { it.isDigit() }.take(2) },
                        singleLine = true,
                        isError = !dayValid,
                        prefix = { if (!yearly) Text("매월 ") },
                        suffix = { Text("일") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Panel {
                FieldLabel("연결한 부동산", "선택")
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
                OutlinedTextField(value = memo, onValueChange = { memo = it.take(500) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("더 이상 내지 않아요", color = Brand.Navy, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = ended, onCheckedChange = { ended = it })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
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
            title = { Text("이 고정지출을 삭제할까요?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteExpense(original.id, onBack) }) { Text("삭제", color = Brand.Red) } },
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
