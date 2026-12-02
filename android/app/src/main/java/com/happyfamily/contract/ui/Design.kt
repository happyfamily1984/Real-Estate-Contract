package com.happyfamily.contract.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.happyfamily.contract.ui.theme.Brand

/*
 * 앱 전체에서 같이 쓰는 화면 조각들. 모든 화면이 같은 모양(제목줄·카드·섹션 제목·버튼)을 쓰도록 여기 모아 둔다.
 */

/** 화면 맨 위 제목줄. [onBack] 이 있으면 뒤로 버튼, [subtitle] 은 제목 아래 작은 글씨. */
@Composable
fun AppHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    large: Boolean = onBack == null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = if (onBack != null) 4.dp else 20.dp, end = 8.dp, top = if (large) 14.dp else 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로", tint = Brand.Navy)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Brand.Navy,
                fontSize = if (large) 26.sp else 19.sp,
                fontWeight = if (large) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let { Text(it, color = Brand.TextSub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        actions()
    }
}

/** 흰 카드. 그림자 대신 얇은 테두리로 깔끔하게. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: androidx.compose.ui.unit.Dp = 16.dp,
    color: Color = Color.White,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .border(1.dp, Brand.Border, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

/** 섹션 제목 "계약서 3" + 오른쪽 작은 버튼 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Brand.Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        count?.let {
            Spacer(Modifier.width(6.dp))
            Text("$it", color = Brand.Blue, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.weight(1f))
        trailing()
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel, fontSize = 14.sp) }
    }
}

/** 숫자 요약 칸 (대시보드) */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    accent: Color = Brand.Blue,
    tint: Color = Color.White,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(tint)
            .border(1.dp, Brand.Border, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(label, color = Brand.TextSub, fontSize = 12.sp, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        sub?.let { Text(it, color = Brand.TextSub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** 작은 색 라벨 (진행중, 관련서류, D-30 등) */
@Composable
fun Tag(text: String, color: Color = Brand.Blue, background: Color = color.copy(alpha = 0.1f)) {
    Text(
        text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** 남은 날짜 라벨. 가까울수록 진한 색 */
@Composable
fun DdayTag(days: Long) {
    val (text, color) = when {
        days < 0 -> "지남" to Brand.TextSub
        days == 0L -> "오늘" to Brand.Red
        days <= 7 -> "D-$days" to Brand.Red
        days <= 92 -> "D-$days" to Brand.Orange
        days > 730 -> "${days / 365}년 남음" to Brand.Blue
        else -> "D-$days" to Brand.Blue
    }
    Tag(text, color)
}

/** 목록 한 줄: 아이콘 · 제목/설명 · 오른쪽 화살표 */
@Composable
fun MenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    badge: String? = null,
    tint: Color = Brand.Blue,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Brand.Navy, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            subtitle?.let { Text(it, color = Brand.TextSub, fontSize = 12.sp, lineHeight = 16.sp) }
        }
        badge?.let { Tag(it, Color.White, Brand.Blue); Spacer(Modifier.width(6.dp)) }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.TextSub)
    }
}

/** 아래에서 올라오는 선택 창의 한 항목 */
data class SheetAction(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val tint: Color = Brand.Blue,
    val onClick: () -> Unit,
)

/** 아래에서 올라오는 선택 창 ("추가하기" 등). 뒤로가기로 닫힌다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text(
                title,
                color = Brand.Navy,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 20.dp, bottom = 6.dp),
            )
            actions.forEach { a ->
                MenuRow(a.icon, a.title, onClick = { onDismiss(); a.onClick() }, subtitle = a.subtitle, tint = a.tint)
            }
        }
    }
}

/** 안내 문구가 들어간 연한 상자 */
@Composable
fun HintBox(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Brand.CardTint)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, color = Brand.Navy, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}
