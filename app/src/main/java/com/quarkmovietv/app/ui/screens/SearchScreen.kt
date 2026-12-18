package com.quarkmovietv.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarkmovietv.app.data.model.LinkStatus
import com.quarkmovietv.app.data.model.QuarkSearchResult
import com.quarkmovietv.app.ui.UiState
import com.quarkmovietv.app.ui.components.QualityTagChip
import com.quarkmovietv.app.ui.components.TvFocusButton
import com.quarkmovietv.app.ui.components.formatFileSize
import com.quarkmovietv.app.ui.theme.TvColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: UiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onSelectHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectResult: (QuarkSearchResult) -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Background)
            .padding(horizontal = 36.dp, vertical = 24.dp)
    ) {
        // Search Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvFocusButton(
                text = "返回",
                icon = Icons.Default.ArrowBack,
                onClick = onBack
            )

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        "输入电影/剧集名，或直接粘贴 pan.quark.cn/s/ 链接",
                        color = TvColors.TextMuted,
                        fontSize = 15.sp
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = TvColors.TextPrimary,
                    focusedBorderColor = TvColors.PrimaryGlow,
                    unfocusedBorderColor = TvColors.Border,
                    focusedContainerColor = TvColors.Surface,
                    unfocusedContainerColor = TvColors.Surface
                ),
                shape = RoundedCornerShape(10.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() })
            )

            TvFocusButton(
                text = "搜索",
                icon = Icons.Default.Search,
                isPrimary = true,
                onClick = onSearch
            )

            TvFocusButton(
                text = "语音",
                icon = Icons.Default.Mic,
                onClick = onVoiceSearch
            )
        }

        Spacer(Modifier.height(10.dp))

        // LAN quick tip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.lanServerUrl?.let { "提示：遥控器打字慢？手机浏览器打开 $it 可远程搜片或推送夸克链接" }
                    ?: "支持多源并发搜索夸克网盘资源并自动实时验活",
                color = TvColors.TextSecondary,
                fontSize = 13.sp
            )
            if (state.userInfo == null) {
                Text(
                    text = "⚠ 尚未登录夸克账号（转存前请先前往设置扫码）",
                    color = TvColors.AccentGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        when {
            state.isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = TvColors.Primary, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "正在多源并发检索「${state.searchQuery}」的夸克网盘资源...",
                            color = TvColors.TextPrimary,
                            fontSize = 17.sp
                        )
                    }
                }
            }

            state.searchResults.isEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (state.searchQuery.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = TvColors.Surface,
                            border = BorderStroke(1.dp, TvColors.Border)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = "未搜索到「${state.searchQuery}」的夸克公开链接",
                                    color = TvColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "建议：1) 缩短片名关键词重试；2) 在「设置」中添加自建或公开 PanSou 搜索源；3) 用手机浏览器打开 ${state.lanServerUrl ?: "手机助手"} 直接推送夸克分享链接一键转存。",
                                    color = TvColors.TextSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp
                                )
                                Spacer(Modifier.height(14.dp))
                                TvFocusButton(
                                    text = "前往设置配置搜索源 / 手机助手",
                                    onClick = onOpenSettings
                                )
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                    }

                    if (state.searchHistory.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "最近搜索",
                                color = TvColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TvFocusButton(
                                text = "清空历史",
                                icon = Icons.Default.Delete,
                                onClick = onClearHistory
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            state.searchHistory.forEach { kw ->
                                TvFocusButton(
                                    text = kw,
                                    onClick = { onSelectHistory(kw) }
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                Text(
                    text = "找到 ${state.searchResults.size} 条夸克分享资源（已自动优先展示验活通过的链接，按确认键预览并一键转存）",
                    color = TvColors.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(state.searchResults, key = { it.pwdId }) { item ->
                        SearchResultRow(
                            item = item,
                            onClick = { onSelectResult(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    item: QuarkSearchResult,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.015f else 1f, label = "rowScale")

    val isInvalid = item.status == LinkStatus.INVALID

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = when {
            focused -> TvColors.SurfaceVariant
            isInvalid -> TvColors.Surface.copy(alpha = 0.55f)
            else -> TvColors.Surface
        },
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) TvColors.PrimaryGlow else TvColors.Border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayTitle,
                    color = if (isInvalid) TvColors.TextMuted else TvColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(item)
                    Text(
                        text = "来源：${item.sourceName}",
                        color = TvColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    if (item.totalSizeBytes > 0L) {
                        Text(
                            text = "· ${formatFileSize(item.totalSizeBytes)}",
                            color = TvColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    item.tags.forEach { tag ->
                        QualityTagChip(tag)
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (focused) TvColors.Primary else TvColors.SurfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "导入夸克",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(item: QuarkSearchResult) {
    val (text, bg, fg) = when (item.status) {
        LinkStatus.VALID -> Triple(
            "✓ 有效 (${item.fileCount}项)",
            Color(0x3310B981),
            TvColors.Success
        )
        LinkStatus.NEED_PASSCODE -> Triple(
            "需提取码",
            Color(0x33F59E0B),
            TvColors.AccentGold
        )
        LinkStatus.INVALID -> Triple(
            "已失效",
            Color(0x33EF4444),
            TvColors.Danger
        )
        LinkStatus.CHECKING -> Triple(
            "验活中...",
            Color(0x333B82F6),
            TvColors.PrimaryGlow
        )
        LinkStatus.UNCHECKED -> Triple(
            "待验证",
            Color(0x3394A3B8),
            TvColors.TextSecondary
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
