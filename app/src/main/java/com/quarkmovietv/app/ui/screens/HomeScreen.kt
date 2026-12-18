package com.quarkmovietv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarkmovietv.app.ui.UiState
import com.quarkmovietv.app.ui.components.TvFocusButton
import com.quarkmovietv.app.ui.components.TvPosterCard
import com.quarkmovietv.app.ui.theme.TvColors

@Composable
fun HomeScreen(
    state: UiState,
    onOpenSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onSelectMovie: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchQuarkTv: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Background)
            .padding(horizontal = 36.dp, vertical = 24.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(TvColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "夸克影搜 TV",
                        color = TvColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "选片即搜 · 一键导入夸克网盘 · 目标目录：${state.saveDirName}",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusButton(
                    text = "搜电影",
                    icon = Icons.Default.Search,
                    isPrimary = true,
                    onClick = onOpenSearch
                )
                TvFocusButton(
                    text = "语音搜",
                    icon = Icons.Default.Mic,
                    onClick = onVoiceSearch
                )
                TvFocusButton(
                    text = "夸克TV",
                    icon = Icons.Default.CloudDone,
                    onClick = onLaunchQuarkTv
                )
                TvFocusButton(
                    text = state.userInfo?.nickname?.let { "账号：$it" } ?: "登录 / 设置",
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Recommendation Poster Rows
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            items(state.sections, key = { "${it.type}_${it.tag}" }) { section ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(TvColors.AccentGold)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = section.title,
                                color = TvColors.TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (section.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = TvColors.Primary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (section.items.isEmpty() && !section.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "暂时未加载到片单，请检查网络连接",
                                color = TvColors.TextMuted,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.width(12.dp))
                            TvFocusButton(
                                text = "重试",
                                icon = Icons.Default.Refresh,
                                onClick = onRefresh
                            )
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            items(section.items, key = { it.id }) { movie ->
                                TvPosterCard(
                                    item = movie,
                                    onClick = { onSelectMovie(movie.title) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
