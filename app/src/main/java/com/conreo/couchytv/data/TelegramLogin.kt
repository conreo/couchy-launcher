package com.conreo.couchytv.data

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

internal enum class TelegramLoginField { Phone, Code, Email, EmailCode, Password }

internal fun normalizeTelegramPhoneNumber(input: String): String? {
    val number = input.trim().filterNot { it.isWhitespace() || it in "-()." }
    return number.takeIf { it.matches(Regex("\\+[1-9][0-9]{3,14}")) }
}

internal fun telegramLoginRequest(field: TelegramLoginField, value: String) = buildJsonObject {
    when (field) {
        TelegramLoginField.Phone -> {
            put("@type", JsonPrimitive("setAuthenticationPhoneNumber"))
            put("phone_number", JsonPrimitive(requireNotNull(normalizeTelegramPhoneNumber(value))))
        }
        TelegramLoginField.Code -> {
            put("@type", JsonPrimitive("checkAuthenticationCode"))
            put("code", JsonPrimitive(value.trim()))
        }
        TelegramLoginField.Email -> {
            put("@type", JsonPrimitive("setAuthenticationEmailAddress"))
            put("email_address", JsonPrimitive(value.trim()))
        }
        TelegramLoginField.EmailCode -> {
            put("@type", JsonPrimitive("checkAuthenticationEmailCode"))
            put("code", buildJsonObject {
                put("@type", JsonPrimitive("emailAddressAuthenticationCode"))
                put("code", JsonPrimitive(value.trim()))
            })
        }
        TelegramLoginField.Password -> {
            put("@type", JsonPrimitive("checkAuthenticationPassword"))
            put("password", JsonPrimitive(value))
        }
    }
}
