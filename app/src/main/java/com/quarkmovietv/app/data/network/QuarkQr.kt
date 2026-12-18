package com.quarkmovietv.app.data.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.UUID

internal object QuarkQr {
    private const val CLIENT = "532"

    // Each HTTP request has a new ID. The QR token identifies the login session.
    fun requestUrl(token: String? = null): HttpUrl {
        val action = if (token == null) "getTokenForQrcodeLogin" else "getServiceTicketByQrcodeToken"
        return "https://uop.quark.cn/cas/ajax/$action".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", CLIENT)
            .addQueryParameter("v", "1.2")
            .apply { if (token != null) addQueryParameter("token", token) }
            .addQueryParameter("request_id", UUID.randomUUID().toString())
            .build()
    }

    fun scanUrl(token: String): String =
        "https://su.quark.cn/4_eMHBJ".toHttpUrl().newBuilder()
            .addQueryParameter("token", token)
            .addQueryParameter("client_id", CLIENT)
            .addQueryParameter("ssb", "weblogin")
            .addQueryParameter("uc_param_str", "")
            .addQueryParameter("uc_biz_str", "S:custom|OPT:SAREA@0|OPT:IMMERSIVE@1|OPT:BACK_BTN_STYLE@0")
            .build().toString()
}
