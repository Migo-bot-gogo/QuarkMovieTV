package com.quarkmovietv.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quarkmovietv.app.data.model.QuarkShareFile
import com.quarkmovietv.app.ui.TransferDialogState
import com.quarkmovietv.app.ui.components.TvFocusButton
import com.quarkmovietv.app.ui.components.formatFileSize
import com.quarkmovietv.app.ui.theme.TvColors

@Composable
fun TransferDialog(
    dialog: TransferDialogState,
    saveDirName: String,
    onDismiss: () -> Unit,
    onRetryPasscode: (String) -> Unit,
    onToggleFile: (String) -> Unit,
    onToggleAutoFilter: () -> Unit,
    onConfirmTransfer: () -> Unit,
    onLaunchQuarkTv: () -> Unit
) {
    var passcodeText by remember(dialog.passcodeInput) { mutableStateOf(dialog.passcodeInput) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            color = TvColors.Surface,
            border = BorderStroke(1.5.dp, TvColors.Border)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = dialog.result.displayTitle,
                    color = TvColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "将导入至夸克网盘目录：/$saveDirName  ·  分享链接：${dialog.result.shareUrl}",
                    color = TvColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(16.dp))

                when {
                    dialog.isLoadingFiles -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = TvColors.Primary)
                                Spacer(Modifier.height(12.dp))
                                Text("正在解析夸克分享文件列表...", color = TvColors.TextSecondary)
                            }
                        }
                    }

                    dialog.needPasscode -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "该夸克分享受提取码保护，请输入 4 位提取码：",
                                color = TvColors.AccentGold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = passcodeText,
                                    onValueChange = { passcodeText = it },
                                    singleLine = true,
                                    modifier = Modifier.width(200.dp),
                                    placeholder = { Text("输入提取码") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = TvColors.PrimaryGlow
                                    )
                                )
                                TvFocusButton(
                                    text = "验证提取码",
                                    isPrimary = true,
                                    onClick = { onRetryPasscode(passcodeText.trim()) }
                                )
                            }
                        }
                    }

                    else -> {
                        if (dialog.files.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "已勾选 ${dialog.selectedFids.size} / ${dialog.files.size} 项（按确认键可逐项切换）",
                                    color = TvColors.TextSecondary,
                                    fontSize = 14.sp
                                )
                                TvFocusButton(
                                    text = if (dialog.autoFilterAds) "自动过滤广告：开" else "自动过滤广告：关",
                                    icon = Icons.Default.FilterAlt,
                                    onClick = onToggleAutoFilter
                                )
                            }
                            Spacer(Modifier.height(10.dp))

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(dialog.files, key = { it.fid }) { file ->
                                    ShareFileRow(
                                        file = file,
                                        selected = file.fid in dialog.selectedFids,
                                        onClick = { onToggleFile(file.fid) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (!dialog.message.isNullOrBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (dialog.isError) Color(0x28EF4444) else Color(0x2810B981),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = dialog.message,
                            color = if (dialog.isError) TvColors.Danger else TvColors.Success,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvFocusButton(
                        text = "关闭",
                        onClick = onDismiss
                    )
                    Spacer(Modifier.width(12.dp))
                    if (dialog.transferDone) {
                        TvFocusButton(
                            text = "打开夸克网盘 TV 版观看",
                            icon = Icons.Default.PlayArrow,
                            isPrimary = true,
                            onClick = {
                                onDismiss()
                                onLaunchQuarkTv()
                            }
                        )
                    } else if (!dialog.isLoadingFiles && !dialog.needPasscode && dialog.files.isNotEmpty()) {
                        TvFocusButton(
                            text = if (dialog.isTransferring) "正在导入..." else "一键导入到夸克网盘",
                            icon = if (dialog.isTransferring) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                            isPrimary = true,
                            enabled = !dialog.isTransferring && dialog.selectedFids.isNotEmpty(),
                            onClick = onConfirmTransfer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareFileRow(
    file: QuarkShareFile,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (focused) TvColors.SurfaceVariant else TvColors.Background,
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) TvColors.PrimaryGlow else TvColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (selected) TvColors.PrimaryGlow else TvColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = if (file.isDir) Icons.Default.Folder else Icons.Default.Movie,
                contentDescription = null,
                tint = if (file.isDir) TvColors.AccentGold else TvColors.PrimaryGlow,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = file.fileName,
                color = if (file.isVideoOrSubtitle) TvColors.TextPrimary else TvColors.TextMuted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!file.isDir && file.size > 0L) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = formatFileSize(file.size),
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}
