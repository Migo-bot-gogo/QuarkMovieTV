package com.quarkmovietv.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quarkmovietv.app.ui.AppRoute
import com.quarkmovietv.app.ui.AppViewModel
import com.quarkmovietv.app.ui.screens.HomeScreen
import com.quarkmovietv.app.ui.screens.SearchScreen
import com.quarkmovietv.app.ui.screens.SettingsScreen
import com.quarkmovietv.app.ui.screens.TransferDialog
import com.quarkmovietv.app.ui.theme.QuarkMovieTvTheme
import com.quarkmovietv.app.ui.theme.TvColors

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                viewModel.navigateToSearch(spoken)
            }
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请对着遥控器说出你想看的电影名称")
        }
        runCatching {
            voiceLauncher.launch(intent)
        }.onFailure {
            viewModel.showToast("当前系统未提供语音识别服务，请用输入法或手机助手搜片")
            viewModel.navigateToSearch("")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuarkMovieTvTheme {
                val state by viewModel.uiState.collectAsState()

                BackHandler(enabled = state.route != AppRoute.HOME || state.transferDialog != null) {
                    if (state.transferDialog != null) {
                        viewModel.dismissTransferDialog()
                    } else {
                        viewModel.navigateTo(AppRoute.HOME)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (state.route) {
                        AppRoute.HOME -> HomeScreen(
                            state = state,
                            onOpenSearch = { viewModel.navigateToSearch("") },
                            onVoiceSearch = { launchVoiceSearch() },
                            onSelectMovie = { title -> viewModel.navigateToSearch(title) },
                            onOpenSettings = { viewModel.navigateTo(AppRoute.SETTINGS) },
                            onLaunchQuarkTv = { viewModel.launchTargetPlayer() },
                            onRefresh = { viewModel.loadRecommendations() }
                        )

                        AppRoute.SEARCH -> SearchScreen(
                            state = state,
                            onBack = { viewModel.navigateTo(AppRoute.HOME) },
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            onSearch = { viewModel.performSearch() },
                            onVoiceSearch = { launchVoiceSearch() },
                            onSelectHistory = { kw -> viewModel.performSearch(kw) },
                            onClearHistory = { viewModel.clearSearchHistory() },
                            onSelectResult = { item -> viewModel.openTransferDialog(item) },
                            onOpenSettings = { viewModel.navigateTo(AppRoute.SETTINGS) }
                        )

                        AppRoute.SETTINGS -> SettingsScreen(
                            state = state,
                            onBack = { viewModel.navigateTo(AppRoute.HOME) },
                            onStartQrLogin = { viewModel.startQrLogin() },
                            onLogout = { viewModel.logoutQuark() },
                            onRefreshFolders = { viewModel.loadDriveFolders() },
                            onCreateMovieFolder = { viewModel.createAndSelectMovieFolder() },
                            onSelectFolder = { viewModel.selectSaveDir(it) },
                            onSelectPlayer = { viewModel.selectTargetPlayer(it) },
                            onToggleSource = { viewModel.toggleCustomSource(it) }
                        )
                    }

                    state.transferDialog?.let { dialog ->
                        TransferDialog(
                            dialog = dialog,
                            saveDirName = state.saveDirName,
                            onDismiss = { viewModel.dismissTransferDialog() },
                            onRetryPasscode = { viewModel.retryDialogWithPasscode(it) },
                            onToggleFile = { viewModel.toggleFileSelection(it) },
                            onToggleAutoFilter = { viewModel.toggleAutoFilterAds() },
                            onConfirmTransfer = { viewModel.confirmTransfer() },
                            onLaunchQuarkTv = { viewModel.launchTargetPlayer() }
                        )
                    }

                    state.toastMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xEE1E293B))
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = msg,
                                color = TvColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
