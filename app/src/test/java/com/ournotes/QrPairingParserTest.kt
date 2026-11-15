package com.ournotes

import com.ournotes.data.api.PairingConfig
import com.ournotes.data.api.QrPairingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPairingParserTest {

    @Test
    fun `parses canonical ournotes pair URI with credentials`() {
        val raw = "ournotes://pair?v=1&url=https%3A%2F%2Fnotes.example.com%2Fapi%2F&key=rosewood-peony-42&username=alice&password=s%2Becret%261"
        val result = QrPairingParser.parse(raw)

        assertTrue(result.isSuccess)
        assertEquals(
            PairingConfig(
                baseUrl = "https://notes.example.com/api/",
                workspaceKey = "rosewood-peony-42",
                username = "alice",
                password = "s+ecret&1"
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun `parses ournotes pair URI without auth credentials`() {
        val raw = "ournotes://pair?url=https%3A%2F%2Fnotes.example.com&key=shared-key-123"
        val result = QrPairingParser.parse(raw)

        assertTrue(result.isSuccess)
        assertEquals(
            PairingConfig(
                baseUrl = "https://notes.example.com",
                workspaceKey = "shared-key-123",
                username = "",
                password = ""
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun `parses URI alias parameters`() {
        val raw = "ournotes://pair?baseUrl=http%3A%2F%2F192.168.1.20%3A8080&workspaceKey=our-home&user=bob&pass=hunter2"
        val result = QrPairingParser.parse(raw)

        assertTrue(result.isSuccess)
        assertEquals(
            PairingConfig(
                baseUrl = "http://192.168.1.20:8080",
                workspaceKey = "our-home",
                username = "bob",
                password = "hunter2"
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun `parses JSON pairing payload`() {
        val raw = """
            {
              "type": "ournotes-pair",
              "v": 1,
              "url": "https://notes.example.com/",
              "key": "autumn-letters",
              "username": "pair",
              "password": "secret"
            }
        """.trimIndent()
        val result = QrPairingParser.parse(raw)

        assertTrue(result.isSuccess)
        assertEquals(
            PairingConfig(
                baseUrl = "https://notes.example.com/",
                workspaceKey = "autumn-letters",
                username = "pair",
                password = "secret"
            ),
            result.getOrThrow()
        )
    }

    @Test
    fun `rejects non-ournotes URI or plain website QR`() {
        assertTrue(QrPairingParser.parse("https://example.com/hello").isFailure)
        assertTrue(QrPairingParser.parse("WIFI:S:Home;T:WPA;P:pass;;").isFailure)
        assertTrue(QrPairingParser.parse("   ").isFailure)
    }

    @Test
    fun `rejects missing key or invalid server URL`() {
        assertTrue(QrPairingParser.parse("ournotes://pair?url=https%3A%2F%2Fnotes.example.com").isFailure)
        assertTrue(QrPairingParser.parse("ournotes://pair?key=only-key").isFailure)
        assertTrue(QrPairingParser.parse("ournotes://pair?url=ftp%3A%2F%2Fnotes.example.com&key=abc").isFailure)
        assertTrue(QrPairingParser.parse("ournotes://pair?v=2&url=https%3A%2F%2Fnotes.example.com&key=abc").isFailure)
    }
}
