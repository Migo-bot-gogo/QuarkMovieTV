package com.quarkmovietv.app.data.network

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class QuarkQrTest {
    private val example = "fake+token/&?=abc%2B0123456789"

    @Test fun qrSurvivesRenderingAndScanning() {
        val session = QuarkApi.parseQrSession("""{"status":2000000,"data":{"members":{"token":"$example"}}}""")
        val size = 360
        val qr = QRCodeWriter().encode(session.qrContent, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 1))
        val pixels = IntArray(size * size) { if (qr[it % size, it / size]) 0xff000000.toInt() else -1 }
        val binary = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(size, size, pixels)))
        val url = QRCodeReader().decode(binary).text.toHttpUrl()
        assertEquals("https", url.scheme)
        assertEquals("su.quark.cn", url.host)
        assertEquals("/4_eMHBJ", url.encodedPath)
        assertEquals(example, url.queryParameter("token"))
        assertEquals("532", url.queryParameter("client_id"))
        assertEquals("weblogin", url.queryParameter("ssb"))
        assertEquals("", url.queryParameter("uc_param_str"))
        assertEquals("S:custom|OPT:SAREA@0|OPT:IMMERSIVE@1|OPT:BACK_BTN_STYLE@0", url.queryParameter("uc_biz_str"))
        assertEquals(5, url.querySize)
    }

    @Test fun pollIdsAreFreshAndTokenIsStable() {
        val initial = QuarkQr.requestUrl()
        val poll = QuarkQr.requestUrl(example)
        assertEquals(setOf("client_id", "v", "request_id"), initial.queryParameterNames)
        assertNotEquals(initial.queryParameter("request_id"), poll.queryParameter("request_id"))
        assertNotEquals(poll.queryParameter("request_id"), QuarkQr.requestUrl(example).queryParameter("request_id"))
        assertEquals(example, poll.queryParameter("token"))
    }

    @Test fun rejectsMissingOrInvalidToken() {
        for (value in listOf("null", "123", "\"\"", "\"  \"")) {
            assertTrue(runCatching {
                QuarkApi.parseQrSession("""{"status":2000000,"data":{"members":{"token":$value}}}""")
            }.isFailure)
        }
    }

    @Test fun waitingAndExpiredAreDifferent() {
        assertEquals(QuarkApi.QrPollResult.Waiting, QuarkApi.parseQrStatus("""{"status":50004001}"""))
        assertEquals(QuarkApi.QrPollResult.Expired, QuarkApi.parseQrStatus("""{"status":50004002}"""))
    }

    @Test fun unknownAndIncompleteResponsesAreErrors() {
        for (body in listOf("""{"status":50001}""", """{"status":2000000}""", "{}")) {
            assertTrue(QuarkApi.parseQrStatus(body) is QuarkApi.QrPollResult.Error)
        }
    }

    @Test fun confirmedResponseRequiresTicket() {
        assertEquals(QuarkApi.QrPollResult.Success("test-only"),
            QuarkApi.parseQrStatus("""{"status":2000000,"data":{"members":{"service_ticket":"test-only"}}}"""))
    }
}
