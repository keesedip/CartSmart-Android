package com.keesedip.cartsmart.domain.sync

import java.security.SecureRandom

data class LiveSyncInvite(
    val roomId: String,
    val inviteSecret: String,
) {
    val code: String
        get() = "CS-$roomId-$inviteSecret"

    val deepLink: String
        get() = "cartsmart://join?r=$roomId&s=$inviteSecret"

    val webLink: String
        get() = "https://cartsmart.cloud.run/j/$roomId-$inviteSecret"
}

/**
 * Cryptographic token generator and forgiving parser for CartSmart Messenger invite links/codes.
 * Accepts short HTTPS links (`https://cartsmart.cloud.run/j/ROOM-SECRET`),
 * legacy HTTPS links (`https://keesedip.github.io/CartSmart-Android/join/?r=...&s=...`),
 * deep links (`cartsmart://join?r=...&s=...`), direct codes (`CS-ROOM-SECRET` or `ROOM-SECRET`),
 * or an entire pasted Messenger message containing any of these formats.
 */
object LiveSyncInviteCodec {

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val ROOM_ID_LENGTH = 8
    private const val SECRET_LENGTH = 16

    private val secureRandom = SecureRandom()
    private val validTokenRegex = Regex("^[A-Za-z0-9_-]+$")
    private val shortPathLinkRegex = Regex(
        pattern = """https?://[^\s/]+/j/(?:CS-)?([A-Za-z0-9_]{8,32})-([A-Za-z0-9_]{16,64})\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val queryLinkRegex = Regex(
        pattern = """(?:cartsmart://join|https?://[^\s/]+(?:/CartSmart-Android)?/join/?)\?[^\s]*\br=([A-Za-z0-9_]{8,32})[^\s]*\bs=([A-Za-z0-9_]{16,64})""",
        option = RegexOption.IGNORE_CASE,
    )
    private val queryLinkReverseRegex = Regex(
        pattern = """(?:cartsmart://join|https?://[^\s/]+(?:/CartSmart-Android)?/join/?)\?[^\s]*\bs=([A-Za-z0-9_]{16,64})[^\s]*\br=([A-Za-z0-9_]{8,32})""",
        option = RegexOption.IGNORE_CASE,
    )
    private val prefixedCodeRegex = Regex(
        pattern = """\bCS-([A-Za-z0-9_]{8,32})-([A-Za-z0-9_]{16,64})\b""",
        option = RegexOption.IGNORE_CASE,
    )
    private val bareCodeRegex = Regex(
        pattern = """^([A-Za-z0-9_]{8,32})-([A-Za-z0-9_]{16,64})$""",
    )

    fun generate(): LiveSyncInvite = LiveSyncInvite(
        roomId = randomToken(ROOM_ID_LENGTH),
        inviteSecret = randomToken(SECRET_LENGTH),
    )

    fun buildMessengerShareText(listName: String, listIcon: String, invite: LiveSyncInvite): String = buildString {
        appendLine("$listIcon Gemeinsame Einkaufsliste „$listName“ (CartSmart)")
        appendLine()
        appendLine("Zum Beitreten einfach auf den Link tippen:")
        appendLine(invite.webLink)
        appendLine()
        appendLine("Alternativ Code in CartSmart unter „Teilen → Beitreten“ einfügen:")
        append(invite.code)
    }

    fun parse(rawInput: String?): LiveSyncInvite? {
        if (rawInput.isNullOrBlank()) return null
        val trimmed = rawInput.trim()

        shortPathLinkRegex.find(trimmed)?.let { m ->
            return validated(m.groupValues[1], m.groupValues[2])
        }
        queryLinkRegex.find(trimmed)?.let { m ->
            return validated(m.groupValues[1], m.groupValues[2])
        }
        queryLinkReverseRegex.find(trimmed)?.let { m ->
            return validated(m.groupValues[2], m.groupValues[1])
        }
        prefixedCodeRegex.find(trimmed)?.let { m ->
            return validated(m.groupValues[1], m.groupValues[2])
        }

        val collapsed = trimmed.replace("\\s+".toRegex(), "")
        bareCodeRegex.matchEntire(collapsed)?.let { m ->
            return validated(m.groupValues[1], m.groupValues[2])
        }

        return null
    }

    private fun validated(roomId: String, secret: String): LiveSyncInvite? {
        val cleanRoom = roomId.trim()
        val cleanSecret = secret.trim()
        if (cleanRoom.length !in 8..32 || !validTokenRegex.matches(cleanRoom)) return null
        if (cleanSecret.length !in 16..64 || !validTokenRegex.matches(cleanSecret)) return null
        return LiveSyncInvite(roomId = cleanRoom, inviteSecret = cleanSecret)
    }

    private fun randomToken(length: Int): String {
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = ALPHABET[secureRandom.nextInt(ALPHABET.length)]
        }
        return String(chars)
    }
}
