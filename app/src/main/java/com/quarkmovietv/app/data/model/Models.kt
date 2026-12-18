package com.quarkmovietv.app.data.model

import kotlinx.serialization.Serializable

data class DoubanItem(
    val id: String,
    val title: String,
    val rate: String,
    val cover: String,
    val isNew: Boolean = false,
    val episodesInfo: String = ""
)

data class RecommendationSection(
    val title: String,
    val type: String,
    val tag: String,
    val items: List<DoubanItem> = emptyList(),
    val isLoading: Boolean = false
)

enum class LinkStatus {
    UNCHECKED,
    CHECKING,
    VALID,
    NEED_PASSCODE,
    INVALID
}

data class QuarkSearchResult(
    val pwdId: String,
    val shareUrl: String,
    val title: String,
    val sourceName: String,
    val passcode: String = "",
    val tags: List<String> = emptyList(),
    val status: LinkStatus = LinkStatus.UNCHECKED,
    val verifiedTitle: String? = null,
    val fileCount: Int = 0,
    val videoCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val stoken: String? = null
) {
    val displayTitle: String
        get() = verifiedTitle?.takeIf { it.isNotBlank() } ?: title
}

data class QuarkShareFile(
    val fid: String,
    val fileName: String,
    val isDir: Boolean,
    val size: Long,
    val shareFidToken: String,
    val isVideoOrSubtitle: Boolean
)

data class QuarkDriveFolder(
    val fid: String,
    val name: String
)

data class QuarkUserInfo(
    val nickname: String,
    val avatarUrl: String = "",
    val isVip: Boolean = false,
    val usedBytes: Long = 0L,
    val totalBytes: Long = 0L
)

data class InstalledPlayerApp(
    val packageName: String,
    val label: String,
    val isQuarkTv: Boolean = false
)

@Serializable
data class CustomSearchSource(
    val id: String,
    val name: String,
    val apiUrl: String,
    val enabled: Boolean = true
)
