package com.quarkmovietv.app.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.quarkmovietv.app.data.localserver.LanCompanionServer
import com.quarkmovietv.app.data.model.CustomSearchSource
import com.quarkmovietv.app.data.model.InstalledPlayerApp
import com.quarkmovietv.app.data.model.LinkStatus
import com.quarkmovietv.app.data.model.QuarkDriveFolder
import com.quarkmovietv.app.data.model.QuarkSearchResult
import com.quarkmovietv.app.data.model.QuarkShareFile
import com.quarkmovietv.app.data.model.QuarkUserInfo
import com.quarkmovietv.app.data.model.RecommendationSection
import com.quarkmovietv.app.data.network.DoubanApi
import com.quarkmovietv.app.data.network.QuarkApi
import com.quarkmovietv.app.data.network.SearchEngine
import com.quarkmovietv.app.data.prefs.AppPrefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppRoute { HOME, SEARCH, SETTINGS }

data class TransferDialogState(
    val result: QuarkSearchResult,
    val isLoadingFiles: Boolean = true,
    val stoken: String = "",
    val passcodeInput: String = "",
    val needPasscode: Boolean = false,
    val files: List<QuarkShareFile> = emptyList(),
    val selectedFids: Set<String> = emptySet(),
    val autoFilterAds: Boolean = true,
    val isTransferring: Boolean = false,
    val transferDone: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

data class QrLoginUiState(
    val isLoading: Boolean = false,
    val qrContent: String? = null,
    val statusText: String = "点击下方按钮生成夸克扫码登录二维码"
)

data class UiState(
    val route: AppRoute = AppRoute.HOME,
    val sections: List<RecommendationSection> = emptyList(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<QuarkSearchResult> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val userInfo: QuarkUserInfo? = null,
    val saveDirFid: String = "0",
    val saveDirName: String = "网盘根目录",
    val driveFolders: List<QuarkDriveFolder> = emptyList(),
    val isLoadingFolders: Boolean = false,
    val targetPlayerPackage: String = AppPrefs.DEFAULT_QUARK_TV_PKG,
    val installedPlayers: List<InstalledPlayerApp> = emptyList(),
    val customSources: List<CustomSearchSource> = emptyList(),
    val lanServerUrl: String? = null,
    val qrLogin: QrLoginUiState = QrLoginUiState(),
    val transferDialog: TransferDialogState? = null,
    val toastMessage: String? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPrefs(application)
    private val _uiState = MutableStateFlow(
        UiState(
            saveDirFid = prefs.saveDirFid,
            saveDirName = prefs.saveDirName,
            targetPlayerPackage = prefs.targetPlayerPackage,
            searchHistory = prefs.getSearchHistory(),
            customSources = prefs.getCustomSources()
        )
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var qrPollJob: Job? = null
    private var lanServer: LanCompanionServer? = null

    init {
        loadRecommendations()
        refreshUserInfo()
        scanInstalledPlayers()
        startLanCompanion()
    }

    private fun startLanCompanion() {
        val server = LanCompanionServer(
            onSearchPush = { kw ->
                viewModelScope.launch {
                    showToast("收到手机搜片：$kw")
                    navigateToSearch(kw)
                }
            },
            onLinkPush = { linkText ->
                viewModelScope.launch {
                    val pwdId = QuarkApi.extractPwdId(linkText)
                    if (pwdId != null) {
                        val pass = QuarkApi.extractPasscode(linkText)
                        showToast("收到手机推送的夸克链接，正在解析...")
                        openTransferDialog(
                            QuarkSearchResult(
                                pwdId = pwdId,
                                shareUrl = "https://pan.quark.cn/s/$pwdId",
                                title = "手机推送的夸克分享 ($pwdId)",
                                sourceName = "手机助手",
                                passcode = pass
                            )
                        )
                    }
                }
            },
            onSourcePush = { name, url ->
                viewModelScope.launch {
                    prefs.addCustomSource(name, url)
                    _uiState.update { it.copy(customSources = prefs.getCustomSources()) }
                    showToast("已添加搜索源：$name")
                }
            }
        )
        lanServer = server
        val url = server.start()
        _uiState.update { it.copy(lanServerUrl = url) }
    }

    override fun onCleared() {
        super.onCleared()
        qrPollJob?.cancel()
        lanServer?.stop()
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(3200)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    fun navigateTo(route: AppRoute) {
        if (route != AppRoute.SETTINGS) {
            qrPollJob?.cancel()
            _uiState.update { it.copy(qrLogin = QrLoginUiState()) }
        }
        _uiState.update { it.copy(route = route) }
        if (route == AppRoute.SETTINGS && prefs.quarkCookie.isNotBlank()) {
            loadDriveFolders()
        }
    }

    fun navigateToSearch(initialQuery: String = "") {
        navigateTo(AppRoute.SEARCH)
        _uiState.update { it.copy(searchQuery = initialQuery) }
        if (initialQuery.isNotBlank()) {
            performSearch(initialQuery)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun loadRecommendations() {
        val initialSections = listOf(
            RecommendationSection("热门电影", "movie", "热门", isLoading = true),
            RecommendationSection("最新上映", "movie", "最新", isLoading = true),
            RecommendationSection("豆瓣高分", "movie", "豆瓣高分", isLoading = true),
            RecommendationSection("热门剧集", "tv", "热门", isLoading = true),
            RecommendationSection("热门动漫", "tv", "日本动画", isLoading = true)
        )
        _uiState.update { it.copy(sections = initialSections) }

        viewModelScope.launch {
            initialSections.forEachIndexed { index, sec ->
                launch {
                    val items = DoubanApi.fetchSubjects(sec.type, sec.tag, limit = 16)
                    _uiState.update { state ->
                        val updated = state.sections.toMutableList()
                        if (index < updated.size) {
                            updated[index] = updated[index].copy(items = items, isLoading = false)
                        }
                        state.copy(sections = updated)
                    }
                }
            }
        }
    }

    fun performSearch(query: String = _uiState.value.searchQuery) {
        val kw = query.trim()
        if (kw.isEmpty()) return
        prefs.addSearchHistory(kw)
        _uiState.update {
            it.copy(
                searchQuery = kw,
                searchHistory = prefs.getSearchHistory(),
                isSearching = true,
                searchResults = emptyList()
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val rawResults = SearchEngine.searchAll(kw, prefs.getCustomSources())
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = rawResults.map { r -> r.copy(status = LinkStatus.CHECKING) }
                )
            }

            // Concurrently verify top 12 links via Quark official API (works even anonymously)
            val cookie = prefs.quarkCookie
            val toVerify = rawResults.take(12)
            toVerify.map { item ->
                async {
                    val verified = SearchEngine.verifyResult(item, cookie)
                    _uiState.update { state ->
                        val next = state.searchResults.map {
                            if (it.pwdId == verified.pwdId) verified else it
                        }.sortedBy { r ->
                            when (r.status) {
                                LinkStatus.VALID -> 0
                                LinkStatus.NEED_PASSCODE -> 1
                                LinkStatus.CHECKING -> 2
                                LinkStatus.UNCHECKED -> 3
                                LinkStatus.INVALID -> 4
                            }
                        }
                        state.copy(searchResults = next)
                    }
                }
            }.awaitAll()
        }
    }

    fun clearSearchHistory() {
        prefs.clearSearchHistory()
        _uiState.update { it.copy(searchHistory = emptyList()) }
    }

    fun openTransferDialog(result: QuarkSearchResult) {
        val autoFilter = prefs.autoFilterAds
        _uiState.update {
            it.copy(
                transferDialog = TransferDialogState(
                    result = result,
                    isLoadingFiles = true,
                    passcodeInput = result.passcode,
                    autoFilterAds = autoFilter
                )
            )
        }
        loadShareFilesForDialog(result.pwdId, result.passcode)
    }

    fun dismissTransferDialog() {
        _uiState.update { it.copy(transferDialog = null) }
    }

    fun retryDialogWithPasscode(passcode: String) {
        val dialog = _uiState.value.transferDialog ?: return
        _uiState.update {
            it.copy(
                transferDialog = dialog.copy(
                    passcodeInput = passcode,
                    isLoadingFiles = true,
                    needPasscode = false,
                    message = null,
                    isError = false
                )
            )
        }
        loadShareFilesForDialog(dialog.result.pwdId, passcode)
    }

    private fun loadShareFilesForDialog(pwdId: String, passcode: String) {
        viewModelScope.launch {
            val cookie = prefs.quarkCookie
            val tokenRes = QuarkApi.getShareToken(pwdId, passcode, cookie)
            if (tokenRes.status == LinkStatus.NEED_PASSCODE) {
                _uiState.update { state ->
                    state.copy(
                        transferDialog = state.transferDialog?.copy(
                            isLoadingFiles = false,
                            needPasscode = true,
                            message = "该分享需要提取码，请输入后重试",
                            isError = true
                        )
                    )
                }
                return@launch
            }
            if (tokenRes.status != LinkStatus.VALID || tokenRes.stoken.isBlank()) {
                _uiState.update { state ->
                    state.copy(
                        transferDialog = state.transferDialog?.copy(
                            isLoadingFiles = false,
                            message = tokenRes.message.ifBlank { "该夸克分享链接已失效" },
                            isError = true
                        )
                    )
                }
                return@launch
            }

            val filesRes = QuarkApi.getShareFiles(pwdId, tokenRes.stoken, "0", cookie)
            filesRes.onSuccess { files ->
                val dialog = _uiState.value.transferDialog ?: return@onSuccess
                val selected = if (dialog.autoFilterAds) {
                    val useful = files.filter { it.isVideoOrSubtitle }.map { it.fid }.toSet()
                    if (useful.isNotEmpty()) useful else files.map { it.fid }.toSet()
                } else {
                    files.map { it.fid }.toSet()
                }
                _uiState.update { state ->
                    state.copy(
                        transferDialog = state.transferDialog?.copy(
                            isLoadingFiles = false,
                            stoken = tokenRes.stoken,
                            files = files,
                            selectedFids = selected,
                            message = if (files.isEmpty()) "该分享目录为空" else null,
                            isError = files.isEmpty()
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        transferDialog = state.transferDialog?.copy(
                            isLoadingFiles = false,
                            message = err.message ?: "读取分享文件失败",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun toggleFileSelection(fid: String) {
        _uiState.update { state ->
            val dialog = state.transferDialog ?: return@update state
            val next = if (fid in dialog.selectedFids) {
                dialog.selectedFids - fid
            } else {
                dialog.selectedFids + fid
            }
            state.copy(transferDialog = dialog.copy(selectedFids = next))
        }
    }

    fun toggleAutoFilterAds() {
        val nextFilter = !prefs.autoFilterAds
        prefs.autoFilterAds = nextFilter
        _uiState.update { state ->
            val dialog = state.transferDialog ?: return@update state
            val nextSelected = if (nextFilter) {
                val useful = dialog.files.filter { it.isVideoOrSubtitle }.map { it.fid }.toSet()
                if (useful.isNotEmpty()) useful else dialog.files.map { it.fid }.toSet()
            } else {
                dialog.files.map { it.fid }.toSet()
            }
            state.copy(
                transferDialog = dialog.copy(
                    autoFilterAds = nextFilter,
                    selectedFids = nextSelected
                )
            )
        }
    }

    fun confirmTransfer() {
        val dialog = _uiState.value.transferDialog ?: return
        if (prefs.quarkCookie.isBlank()) {
            _uiState.update {
                it.copy(
                    transferDialog = dialog.copy(
                        message = "尚未登录夸克网盘！请先点击右上角「设置」用手机夸克扫码登录。",
                        isError = true
                    )
                )
            }
            return
        }
        val selectedFiles = dialog.files.filter { it.fid in dialog.selectedFids }
        if (selectedFiles.isEmpty()) {
            _uiState.update {
                it.copy(transferDialog = dialog.copy(message = "请至少勾选一个文件", isError = true))
            }
            return
        }

        _uiState.update {
            it.copy(
                transferDialog = dialog.copy(
                    isTransferring = true,
                    message = "正在导入到「${prefs.saveDirName}」...",
                    isError = false
                )
            )
        }

        viewModelScope.launch {
            val res = QuarkApi.saveShareFiles(
                cookie = prefs.quarkCookie,
                pwdId = dialog.result.pwdId,
                stoken = dialog.stoken,
                files = selectedFiles,
                targetDirFid = prefs.saveDirFid
            )
            _uiState.update { state ->
                state.copy(
                    transferDialog = state.transferDialog?.copy(
                        isTransferring = false,
                        transferDone = res.success,
                        message = res.message,
                        isError = !res.success
                    )
                )
            }
        }
    }

    fun startQrLogin() {
        qrPollJob?.cancel()
        fun showQr(state: QrLoginUiState) = _uiState.update { it.copy(qrLogin = state) }
        fun stopWith(message: String) = showQr(QrLoginUiState(statusText = message))
        showQr(QrLoginUiState(isLoading = true, statusText = "正在获取新二维码…"))
        qrPollJob = viewModelScope.launch {
            val session = QuarkApi.createQrLoginSession().getOrElse {
                stopWith("获取二维码失败，请检查网络后重试")
                return@launch
            }
            val waiting = QrLoginUiState(qrContent = session.qrContent, statusText = "用手机夸克 App 扫码，在手机上确认登录")
            showQr(waiting)
            var errors = 0
            while (isActive) {
                delay(2000)
                when (val poll = QuarkApi.pollQrLoginStatus(session.token)) {
                    QuarkApi.QrPollResult.Waiting -> {
                        if (errors > 0) showQr(waiting)
                        errors = 0
                    }
                    QuarkApi.QrPollResult.Expired -> {
                        stopWith("二维码已过期，请重新生成")
                        return@launch
                    }
                    is QuarkApi.QrPollResult.Error -> {
                        if (++errors >= 3) {
                            stopWith("${poll.message}，请重新生成二维码")
                            return@launch
                        }
                        showQr(waiting.copy(statusText = "${poll.message}，正在重试…"))
                    }
                    is QuarkApi.QrPollResult.Success -> {
                        showQr(QrLoginUiState(isLoading = true, statusText = "扫码已确认，正在验证账号…"))
                        val cookie = QuarkApi.exchangeCookie(poll.serviceTicket).getOrElse {
                            stopWith("未能完成登录，请重新扫码")
                            return@launch
                        }
                        val user = QuarkApi.fetchUserInfo(cookie).getOrElse {
                            stopWith("账号验证失败，请重新扫码")
                            return@launch
                        }
                        prefs.quarkCookie = cookie
                        prefs.cachedNickname = user.nickname
                        _uiState.update { it.copy(userInfo = user, qrLogin = QrLoginUiState()) }
                        showToast("夸克登录成功：${user.nickname}")
                        loadDriveFolders()
                        return@launch
                    }
                }
            }
        }
    }

    fun refreshUserInfo(showResultToast: Boolean = false) {
        val cookie = prefs.quarkCookie
        if (cookie.isBlank()) {
            _uiState.update { it.copy(userInfo = null) }
            return
        }
        viewModelScope.launch {
            QuarkApi.fetchUserInfo(cookie).onSuccess { info ->
                if (prefs.quarkCookie != cookie) return@launch
                prefs.cachedNickname = info.nickname
                _uiState.update { it.copy(userInfo = info) }
                if (showResultToast) showToast("夸克登录成功：${info.nickname}")
            }.onFailure {
                if (showResultToast) showToast("Cookie 校验失败：${it.message}")
            }
        }
    }

    fun logoutQuark() {
        qrPollJob?.cancel()
        prefs.clearAuth()
        _uiState.update {
            it.copy(
                userInfo = null,
                driveFolders = emptyList(),
                qrLogin = QrLoginUiState(statusText = "已退出登录，可重新扫码")
            )
        }
        showToast("已退出夸克账号")
    }

    fun loadDriveFolders() {
        val cookie = prefs.quarkCookie
        if (cookie.isBlank()) return
        _uiState.update { it.copy(isLoadingFolders = true) }
        viewModelScope.launch {
            val res = QuarkApi.listMyFolders(cookie, "0")
            val folders = listOf(QuarkDriveFolder("0", "网盘根目录")) + res.getOrDefault(emptyList())
            _uiState.update { it.copy(driveFolders = folders, isLoadingFolders = false) }
        }
    }

    fun selectSaveDir(folder: QuarkDriveFolder) {
        prefs.saveDirFid = folder.fid
        prefs.saveDirName = folder.name
        _uiState.update { it.copy(saveDirFid = folder.fid, saveDirName = folder.name) }
        showToast("默认转存目录已设为：${folder.name}")
    }

    fun createAndSelectMovieFolder() {
        val cookie = prefs.quarkCookie
        if (cookie.isBlank()) {
            showToast("请先登录夸克账号")
            return
        }
        viewModelScope.launch {
            QuarkApi.createFolder(cookie, "0", "极米电影").onSuccess { folder ->
                selectSaveDir(folder)
                loadDriveFolders()
            }.onFailure { err ->
                showToast("创建目录失败（可能已存在）：${err.message}")
                loadDriveFolders()
            }
        }
    }

    fun toggleCustomSource(id: String) {
        val updated = prefs.getCustomSources().map {
            if (it.id == id) it.copy(enabled = !it.enabled) else it
        }
        prefs.saveCustomSources(updated)
        _uiState.update { it.copy(customSources = updated) }
    }

    fun removeCustomSource(id: String) {
        prefs.removeCustomSource(id)
        _uiState.update { it.copy(customSources = prefs.getCustomSources()) }
    }

    fun selectTargetPlayer(pkg: String) {
        prefs.targetPlayerPackage = pkg
        _uiState.update { it.copy(targetPlayerPackage = pkg) }
        showToast("默认观看应用已更新")
    }

    fun scanInstalledPlayers() {
        val pm = getApplication<Application>().packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val leanbackIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) }

        val resolved = (pm.queryIntentActivities(intent, 0) + pm.queryIntentActivities(leanbackIntent, 0))
            .distinctBy { it.activityInfo.packageName }

        val keywords = listOf("quark", "夸克", "player", "播放", "kodi", "vidhub", "nova", "dangbei", "当贝", "vlc", "mx", "nplayer", "emby", "jellyfin")
        val apps = resolved.mapNotNull { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == getApplication<Application>().packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty()
            val isQuark = pkg == AppPrefs.DEFAULT_QUARK_TV_PKG ||
                pkg.contains("quark", true) ||
                label.contains("夸克")
            val isMedia = isQuark || keywords.any { pkg.contains(it, true) || label.contains(it, true) }
            if (!isMedia) return@mapNotNull null
            InstalledPlayerApp(packageName = pkg, label = label.ifBlank { pkg }, isQuarkTv = isQuark)
        }.sortedByDescending { it.isQuarkTv }

        _uiState.update { it.copy(installedPlayers = apps) }
    }

    fun launchTargetPlayer(): Boolean {
        val ctx = getApplication<Application>()
        val pm = ctx.packageManager
        val candidates = buildList {
            add(prefs.targetPlayerPackage)
            add(AppPrefs.DEFAULT_QUARK_TV_PKG)
            _uiState.value.installedPlayers.filter { it.isQuarkTv }.forEach { add(it.packageName) }
        }.distinct()

        for (pkg in candidates) {
            val launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg)
                ?: pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(launchIntent)
                return true
            }
        }
        showToast("未检测到「夸克网盘 TV 版」，请确认极米投影仪上已安装")
        return false
    }
}
