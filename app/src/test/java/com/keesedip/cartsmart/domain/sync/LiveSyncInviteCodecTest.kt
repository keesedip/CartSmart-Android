package com.keesedip.cartsmart.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSyncInviteCodecTest {

    @Test
    fun generateProducesHighEntropyValidTokens() {
        val invite = LiveSyncInviteCodec.generate()
        assertEquals(8, invite.roomId.length)
        assertEquals(16, invite.inviteSecret.length)
        assertTrue(invite.code.startsWith("CS-"))
        assertTrue(invite.deepLink.startsWith("cartsmart://join?r="))
        assertTrue(invite.webLink.startsWith("https://cartsmart.cloud.run/j/"))

        val parsedFromCode = LiveSyncInviteCodec.parse(invite.code)
        assertEquals(invite, parsedFromCode)

        val parsedFromLink = LiveSyncInviteCodec.parse(invite.deepLink)
        assertEquals(invite, parsedFromLink)

        val parsedFromWebLink = LiveSyncInviteCodec.parse(invite.webLink)
        assertEquals(invite, parsedFromWebLink)
    }

    @Test
    fun parseExtractsInviteFromFullMessengerMessage() {
        val invite = LiveSyncInvite("K9M42XPQ", "7R3N5B8W4T6Y9H2M")
        val message = LiveSyncInviteCodec.buildMessengerShareText("Supermarkt", "🛒", invite)
        assertTrue(message.contains("https://cartsmart.cloud.run/j/K9M42XPQ-7R3N5B8W4T6Y9H2M"))
        val parsed = LiveSyncInviteCodec.parse(message)
        assertEquals(invite, parsed)
    }

    @Test
    fun parseHandlesReversedQueryParamsAndBareCode() {
        val fromReversed = LiveSyncInviteCodec.parse("cartsmart://join?s=7R3N5B8W4T6Y9H2M&r=K9M42XPQ")
        assertNotNull(fromReversed)
        assertEquals("K9M42XPQ", fromReversed?.roomId)
        assertEquals("7R3N5B8W4T6Y9H2M", fromReversed?.inviteSecret)

        val fromLegacyHttps = LiveSyncInviteCodec.parse(
            "https://keesedip.github.io/CartSmart-Android/join?s=7R3N5B8W4T6Y9H2M&r=K9M42XPQ"
        )
        assertEquals(fromReversed, fromLegacyHttps)

        val fromShortQuery = LiveSyncInviteCodec.parse(
            "https://cartsmart.cloud.run/join?r=K9M42XPQ&s=7R3N5B8W4T6Y9H2M"
        )
        assertEquals(fromReversed, fromShortQuery)

        val fromBare = LiveSyncInviteCodec.parse("  K9M42XPQ-7R3N5B8W4T6Y9H2M  ")
        assertEquals(fromReversed, fromBare)
    }

    @Test
    fun parseRejectsShortOrMalformedCodes() {
        assertNull(LiveSyncInviteCodec.parse(""))
        assertNull(LiveSyncInviteCodec.parse("CS-SHORT-1234567890123456"))
        assertNull(LiveSyncInviteCodec.parse("CS-K9M42XPQ-TOO_SHORT"))
        assertNull(LiveSyncInviteCodec.parse("Hallo Welt ohne Code"))
    }
}
