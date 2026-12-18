package com.quarkmovietv.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarkmovietv.app.data.model.QuarkDriveFolder
import com.quarkmovietv.app.ui.QrLoginUiState
import com.quarkmovietv.app.ui.UiState
import com.quarkmovietv.app.ui.components.TvFocusButton
import com.quarkmovietv.app.ui.components.formatFileSize
import com.quarkmovietv.app.ui.components.generateQrImageBitmap
import com.quarkmovietv.app.ui.theme.TvColors

@Composable
fun SettingsScreen(
    state: UiState,
    onBack: () -> Unit,
    onStartQrLogin: () -> Unit,
    onLogout: () -> Unit,
    onRefreshFolders: () -> Unit,
    onCreateMovieFolder: () -> Unit,
    onSelectFolder: (QuarkDriveFolder) -> Unit,
    onSelectPlayer: (String) -> Unit,
    onToggleSource: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Background)
            .padding(horizontal = 36.dp, vertical = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TvFocusButton(
                text = "返回首页",
                icon = Icons.Default.ArrowBack,
                onClick = onBack
            )
            Text(
                text = "账号、目录与搜索源设置 · 扫码版 1.0.1",
                color = TvColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left Column: Quark Account + Default Save Folder
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsCard(title = "1. 夸克网盘账号登录") {
                    if (state.userInfo != null) {
                        val u = state.userInfo
                        Text(
                            text = "已登录：${u.nickname}${if (u.isVip) "  [会员]" else ""}",
                            color = TvColors.Success,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (u.totalBytes > 0L) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "空间已用：${formatFileSize(u.usedBytes)} / ${formatFileSize(u.totalBytes)}",
                                color = TvColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvFocusButton(
                                text = "重新扫码",
                                icon = Icons.Default.QrCode2,
                                onClick = onStartQrLogin
                            )
                            TvFocusButton(
                                text = "退出账号",
                                icon = Icons.Default.Logout,
                                onClick = onLogout
                            )
                        }
                    }
                    if (state.userInfo == null || state.qrLogin != QrLoginUiState()) {
                        Text(
                            text = state.qrLogin.statusText,
                            color = TvColors.TextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        if (state.qrLogin.isLoading) {
                            CircularProgressIndicator(color = TvColors.Primary, modifier = Modifier.size(36.dp))
                        } else if (!state.qrLogin.qrContent.isNullOrBlank()) {
                            val qrBmp = remember(state.qrLogin.qrContent) {
                                generateQrImageBitmap(state.qrLogin.qrContent, 360)
                            }
                            if (qrBmp != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(10.dp)
                                ) {
                                    Image(
                                        bitmap = qrBmp,
                                        contentDescription = "夸克扫码登录",
                                        modifier = Modifier.size(168.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        if (state.userInfo == null) TvFocusButton(
                            text = if (state.qrLogin.qrContent == null) "生成夸克登录二维码" else "刷新二维码",
                            icon = Icons.Default.QrCode2,
                            isPrimary = true,
                            onClick = onStartQrLogin
                        )
                    }
                }

                SettingsCard(title = "2. 默认转存目录（当前：/${state.saveDirName}）") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvFocusButton(
                            text = "一键建「极米电影」目录",
                            icon = Icons.Default.CreateNewFolder,
                            isPrimary = true,
                            onClick = onCreateMovieFolder
                        )
                        TvFocusButton(
                            text = "刷新目录",
                            icon = Icons.Default.Refresh,
                            onClick = onRefreshFolders
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (state.isLoadingFolders) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else if (state.driveFolders.isEmpty()) {
                        Text(
                            text = "登录夸克后点击「刷新目录」即可选择网盘文件夹",
                            color = TvColors.TextMuted,
                            fontSize = 13.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.driveFolders.take(8).forEach { folder ->
                                val selected = folder.fid == state.saveDirFid
                                TvFocusButton(
                                    text = if (selected) "✓ ${folder.name}" else folder.name,
                                    isPrimary = selected,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onSelectFolder(folder) }
                                )
                            }
                        }
                    }
                }
            }

            // Right Column: LAN Companion + Target Player + Search Sources
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsCard(title = "3. 手机局域网助手（扫码远程搜片 / 推链接 / 填源）") {
                    val lanUrl = state.lanServerUrl
                    if (lanUrl != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            val qrBmp = remember(lanUrl) { generateQrImageBitmap(lanUrl, 320) }
                            if (qrBmp != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .padding(8.dp)
                                ) {
                                    Image(
                                        bitmap = qrBmp,
                                        contentDescription = "手机助手二维码",
                                        modifier = Modifier.size(126.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lanUrl,
                                    color = TvColors.PrimaryGlow,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "手机与极米连同一 Wi-Fi，扫码打开网页即可：\n• 手机打字远程搜片\n• 粘贴夸克分享链接直存\n• 添加自定义 PanSou 搜索源",
                                    color = TvColors.TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    } else {
                        Text("局域网服务未启动，请确认已连接 Wi-Fi", color = TvColors.TextMuted, fontSize = 13.sp)
                    }
                }

                SettingsCard(title = "4. 导入后默认打开的播放器") {
                    Text(
                        text = "当前包名：${state.targetPlayerPackage}（默认夸克网盘 TV 版）",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    if (state.installedPlayers.isEmpty()) {
                        Text(
                            text = "将自动尝试拉起夸克网盘 TV 版 (com.quark.yun.tv)",
                            color = TvColors.TextMuted,
                            fontSize = 13.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.installedPlayers.take(5).forEach { app ->
                                val selected = app.packageName == state.targetPlayerPackage
                                TvFocusButton(
                                    text = "${if (selected) "✓ " else ""}${app.label} (${app.packageName})",
                                    icon = if (selected) Icons.Default.Check else null,
                                    isPrimary = selected,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onSelectPlayer(app.packageName) }
                                )
                            }
                        }
                    }
                }

                SettingsCard(title = "5. PanSou 聚合搜索源（手机助手可随时新增）") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.customSources.forEach { src ->
                            TvFocusButton(
                                text = "${if (src.enabled) "[已启用]" else "[已关闭]"} ${src.name} · ${src.apiUrl}",
                                isPrimary = src.enabled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onToggleSource(src.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = TvColors.Surface,
        border = BorderStroke(1.dp, TvColors.Border)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                color = TvColors.AccentGold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
