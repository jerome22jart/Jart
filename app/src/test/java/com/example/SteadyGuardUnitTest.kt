package com.example

import com.example.adb.AdbKeyStore
import com.example.adb.Ed25519Math
import com.example.adb.Spake2PairingAuth
import com.example.lock.LockClockEngine
import com.example.lock.LockDuration
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey

class SteadyGuardUnitTest {

    @Test
    fun lockClock_ignoresWallClockJumpForwardWithinSameBoot() {
        val start = LockClockEngine.createActive(
            duration = LockDuration.THIRTY_DAYS,
            nowElapsedMs = 1_000_000L,
            nowWallMs = 1_700_000_000_000L,
            bootCount = 10,
            dnsVerifiedHost = "family.cloudflare-dns.com",
            chromePolicyApplied = true,
        )

        // Advance monotonic uptime by 5 minutes, but jump wall clock forward by 60 days!
        val tick = LockClockEngine.advance(
            snapshot = start,
            nowElapsedMs = 1_000_000L + 5L * 60L * 1000L,
            nowWallMs = 1_700_000_000_000L + 60L * 24L * 60L * 60L * 1000L,
            bootCount = 10,
            autoTimeEnabled = false,
        )

        assertFalse("Forward wall clock jump must not expire lock", tick.isExpired)
        assertTrue("Suspicious clock jump should be flagged", tick.suspiciousClockJumpDetected)
        val expectedRemaining = LockDuration.THIRTY_DAYS.durationMs - 5L * 60L * 1000L
        assertEquals(expectedRemaining, tick.remainingMs)
    }

    @Test
    fun lockClock_ignoresWallClockJumpBackwardWithinSameBoot() {
        val start = LockClockEngine.createActive(
            duration = LockDuration.TEN_MINUTES,
            nowElapsedMs = 50_000L,
            nowWallMs = 1_700_000_000_000L,
            bootCount = 3,
            dnsVerifiedHost = "family.cloudflare-dns.com",
            chromePolicyApplied = true,
        )

        val tick = LockClockEngine.advance(
            snapshot = start,
            nowElapsedMs = 50_000L + 120_000L,
            nowWallMs = 1_600_000_000_000L,
            bootCount = 3,
            autoTimeEnabled = true,
        )

        assertFalse(tick.isExpired)
        assertTrue(tick.suspiciousClockJumpDetected)
        assertEquals(LockDuration.TEN_MINUTES.durationMs - 120_000L, tick.remainingMs)
    }

    @Test
    fun lockClock_capsOfflineCreditOnReboot() {
        val start = LockClockEngine.createActive(
            duration = LockDuration.THIRTY_DAYS,
            nowElapsedMs = 500_000L,
            nowWallMs = 1_700_000_000_000L,
            bootCount = 5,
            dnsVerifiedHost = "family.cloudflare-dns.com",
            chromePolicyApplied = true,
        )

        // Rebooted with wall clock pushed ahead 40 days
        val tick = LockClockEngine.advance(
            snapshot = start,
            nowElapsedMs = 60_000L,
            nowWallMs = 1_700_000_000_000L + 40L * 24L * 60L * 60L * 1000L,
            bootCount = 6,
            autoTimeEnabled = true,
        )

        assertFalse("Reboot clock jump must not expire a 30-day lock", tick.isExpired)
        assertTrue(tick.suspiciousClockJumpDetected)
        val expectedAccumulated = 60_000L + LockClockEngine.MAX_OFFLINE_REBOOT_CREDIT_MS
        assertEquals(LockDuration.THIRTY_DAYS.durationMs - expectedAccumulated, tick.remainingMs)
    }

    @Test
    fun lockClock_expiresAfterFullDurationElapsed() {
        val start = LockClockEngine.createActive(
            duration = LockDuration.TEN_MINUTES,
            nowElapsedMs = 10_000L,
            nowWallMs = 1_700_000_000_000L,
            bootCount = 1,
            dnsVerifiedHost = "family.cloudflare-dns.com",
            chromePolicyApplied = true,
        )

        val tick = LockClockEngine.advance(
            snapshot = start,
            nowElapsedMs = 10_000L + LockDuration.TEN_MINUTES.durationMs,
            nowWallMs = 1_700_000_000_000L + LockDuration.TEN_MINUTES.durationMs,
            bootCount = 1,
            autoTimeEnabled = true,
        )

        assertTrue(tick.isExpired)
        assertEquals(0L, tick.remainingMs)
    }

    @Test
    fun ed25519_basePointRoundTripsAndScalarMultMatches() {
        assertTrue(Ed25519Math.isOnCurve(Ed25519Math.BASE_POINT))
        val encoded = Ed25519Math.encodePoint(Ed25519Math.BASE_POINT)
        val decoded = Ed25519Math.decodePoint(encoded)
        assertArrayEquals(encoded, Ed25519Math.encodePoint(decoded))

        val p7 = Ed25519Math.scalarMultiply(Ed25519Math.BASE_POINT, BigInteger.valueOf(7))
        val p3 = Ed25519Math.scalarMultiply(Ed25519Math.BASE_POINT, BigInteger.valueOf(3))
        val p4 = Ed25519Math.scalarMultiply(Ed25519Math.BASE_POINT, BigInteger.valueOf(4))
        assertArrayEquals(
            Ed25519Math.encodePoint(p7),
            Ed25519Math.encodePoint(Ed25519Math.add(p3, p4)),
        )
    }

    @Test
    fun spake2_clientAndServerDeriveMatchingSessionAndEncryptPeerInfo() {
        val secret = ("123456".toByteArray() + ByteArray(64) { it.toByte() })
        val client = Spake2PairingAuth(secret, isClient = true)
        val server = Spake2PairingAuth(secret, isClient = false)

        val clientKey = client.processPeerMessage(server.getMessage())
        val serverKey = server.processPeerMessage(client.getMessage())
        assertArrayEquals(clientKey, serverKey)

        val payload = ByteArray(8192) { (it % 251).toByte() }
        val encrypted = client.encrypt(payload)
        val decrypted = server.decrypt(encrypted)
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun androidRsaPublicKeyEncodingHasExact524ByteStruct() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val encoded = AdbKeyStore.encodeAndroidRsaPublicKey(kp.public as RSAPublicKey)
        assertEquals(524, encoded.size)
    }
}
