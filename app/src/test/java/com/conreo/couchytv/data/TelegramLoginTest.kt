package com.conreo.couchytv.data

import com.conreo.couchytv.ui.encodeQrMatrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelegramLoginTest {
    @Test fun phoneNumberRequiresAnInternationalNumber() {
        assertEquals("+12025550123", normalizeTelegramPhoneNumber(" +1 (202) 555-0123 "))
        assertNull(normalizeTelegramPhoneNumber("202-555-0123"))
        assertNull(normalizeTelegramPhoneNumber("+1 (202) ext. 42"))
    }

    @Test fun phoneAndVerificationRequestsUseTdlibFields() {
        assertEquals(
            """{"@type":"setAuthenticationPhoneNumber","phone_number":"+12025550123"}""",
            telegramLoginRequest(TelegramLoginField.Phone, "+1 202 555 0123").toString(),
        )
        assertEquals(
            """{"@type":"checkAuthenticationCode","code":"01234"}""",
            telegramLoginRequest(TelegramLoginField.Code, "01234").toString(),
        )
        assertEquals(
            """{"@type":"checkAuthenticationEmailCode","code":{"@type":"emailAddressAuthenticationCode","code":"01234"}}""",
            telegramLoginRequest(TelegramLoginField.EmailCode, "01234").toString(),
        )
        assertEquals(
            """{"@type":"checkAuthenticationPassword","password":" pass "}""",
            telegramLoginRequest(TelegramLoginField.Password, " pass ").toString(),
        )
    }

    @Test fun telegramQrDecodesAtTvDisplaySizeAfterTokenRefresh() {
        val displaySize = 264
        val firstToken = "tg://login?token=FAKE_" + "a".repeat(65)
        val refreshedToken = "tg://login?token=FAKE_" + "b".repeat(65)
        for (link in listOf(firstToken, refreshedToken)) {
            val matrix = encodeQrMatrix(link, px = 512, quietZone = 4)
            val pixels = IntArray(displaySize * displaySize) { index ->
                val x = (index % displaySize) * matrix.width / displaySize
                val y = (index / displaySize) * matrix.height / displaySize
                if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
            val source = RGBLuminanceSource(displaySize, displaySize, pixels)
            assertEquals(link, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
        }
    }
}
