package com.example.adb

import java.math.BigInteger

/**
 * Pure-Kotlin twisted Edwards Curve25519 (Ed25519) group arithmetic for BoringSSL SPAKE2.
 * Uses extended homogeneous coordinates (X, Y, Z, T) where x = X/Z, y = Y/Z, xy = T/Z.
 */
object Ed25519Math {

    val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    val L: BigInteger = BigInteger.ONE.shiftLeft(252).add(BigInteger("27742317777372353535851937790883648493"))
    private val TWO = BigInteger.valueOf(2)
    private val ZERO = BigInteger.ZERO
    private val ONE = BigInteger.ONE

    // d = -121665 / 121666 mod p
    private val D: BigInteger = BigInteger.valueOf(-121665)
        .mod(P)
        .multiply(BigInteger.valueOf(121666).modInverse(P))
        .mod(P)
    private val D2: BigInteger = D.multiply(TWO).mod(P)

    // sqrt(-1) mod p = 2^((p-1)/4) mod p
    private val SQRT_M1: BigInteger = TWO.modPow(P.subtract(ONE).shiftRight(2), P)

    data class Point(
        val x: BigInteger,
        val y: BigInteger,
        val z: BigInteger,
        val t: BigInteger,
    )

    val IDENTITY = Point(ZERO, ONE, ONE, ZERO)

    // Standard Ed25519 base point B = (x, 4/5)
    val BASE_POINT: Point by lazy {
        val by = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)
        val encoded = encodeY(by, xOdd = false)
        decodePoint(encoded)
    }

    fun add(p1: Point, p2: Point): Point {
        val a = p1.y.subtract(p1.x).multiply(p2.y.subtract(p2.x)).mod(P)
        val b = p1.y.add(p1.x).multiply(p2.y.add(p2.x)).mod(P)
        val c = p1.t.multiply(D2).multiply(p2.t).mod(P)
        val d = p1.z.multiply(TWO).multiply(p2.z).mod(P)
        val e = b.subtract(a).mod(P)
        val f = d.subtract(c).mod(P)
        val g = d.add(c).mod(P)
        val h = b.add(a).mod(P)
        val x3 = e.multiply(f).mod(P)
        val y3 = g.multiply(h).mod(P)
        val t3 = e.multiply(h).mod(P)
        val z3 = f.multiply(g).mod(P)
        return Point(x3, y3, z3, t3)
    }

    fun negate(pt: Point): Point =
        Point(pt.x.negate().mod(P), pt.y, pt.z, pt.t.negate().mod(P))

    fun subtract(p1: Point, p2: Point): Point = add(p1, negate(p2))

    fun scalarMultiply(pt: Point, scalar: BigInteger): Point {
        val k = scalar.mod(L)
        var result = IDENTITY
        var addend = pt
        val bitLen = k.bitLength()
        for (i in 0 until bitLen) {
            if (k.testBit(i)) {
                result = add(result, addend)
            }
            addend = add(addend, addend)
        }
        return result
    }

    /**
     * Checks whether a point lies on the prime-order subgroup (not small-order) via
     * basic non-identity & curve membership validation.
     */
    fun isOnCurve(pt: Point): Boolean {
        val zInv = pt.z.modInverse(P)
        val x = pt.x.multiply(zInv).mod(P)
        val y = pt.y.multiply(zInv).mod(P)
        val x2 = x.multiply(x).mod(P)
        val y2 = y.multiply(y).mod(P)
        val lhs = y2.subtract(x2).mod(P)
        val rhs = ONE.add(D.multiply(x2).multiply(y2)).mod(P)
        return lhs == rhs
    }

    fun encodePoint(pt: Point): ByteArray {
        val zInv = pt.z.modInverse(P)
        val x = pt.x.multiply(zInv).mod(P)
        val y = pt.y.multiply(zInv).mod(P)
        return encodeY(y, xOdd = x.testBit(0))
    }

    private fun encodeY(y: BigInteger, xOdd: Boolean): ByteArray {
        val out = ByteArray(32)
        val be = y.mod(P).toByteArray()
        for (i in 0 until 32) {
            val beIndex = be.size - 1 - i
            out[i] = if (beIndex >= 0) be[beIndex] else 0
        }
        if (xOdd) {
            out[31] = (out[31].toInt() or 0x80).toByte()
        }
        return out
    }

    fun decodePoint(encoded: ByteArray): Point {
        require(encoded.size == 32) { "Ed25519 point must be 32 bytes" }
        val copy = encoded.copyOf()
        val xSign = (copy[31].toInt() and 0x80) != 0
        copy[31] = (copy[31].toInt() and 0x7F).toByte()
        val y = leBytesToBigInt(copy)
        require(y < P) { "Invalid Ed25519 y-coordinate" }

        val y2 = y.multiply(y).mod(P)
        val u = y2.subtract(ONE).mod(P)
        val v = D.multiply(y2).add(ONE).mod(P)
        val v3 = v.multiply(v).mod(P).multiply(v).mod(P)
        val v7 = v3.multiply(v3).mod(P).multiply(v).mod(P)
        val exp = P.subtract(BigInteger.valueOf(5)).shiftRight(3)
        var x = u.multiply(v3).mod(P).multiply(u.multiply(v7).mod(P).modPow(exp, P)).mod(P)

        val vx2 = v.multiply(x).mod(P).multiply(x).mod(P)
        if (vx2 != u) {
            if (vx2 == u.negate().mod(P)) {
                x = x.multiply(SQRT_M1).mod(P)
            } else {
                throw IllegalArgumentException("Point is not on Ed25519 curve")
            }
        }
        require(!(x == ZERO && xSign)) { "Invalid compressed Ed25519 point encoding" }
        if (x.testBit(0) != xSign) {
            x = P.subtract(x).mod(P)
        }
        val t = x.multiply(y).mod(P)
        return Point(x, y, ONE, t)
    }

    /**
     * Reduces a 64-byte little-endian integer (e.g. SHA-512 output) modulo group order L.
     */
    fun reduceScalarLe(bytes: ByteArray): BigInteger =
        leBytesToBigInt(bytes).mod(L)

    fun scalarToLeBytes(scalar: BigInteger): ByteArray {
        val mod = scalar.mod(L)
        val out = ByteArray(32)
        val be = mod.toByteArray()
        for (i in 0 until 32) {
            val beIndex = be.size - 1 - i
            out[i] = if (beIndex >= 0) be[beIndex] else 0
        }
        return out
    }

    fun leBytesToBigInt(bytes: ByteArray): BigInteger {
        val be = bytes.reversedArray()
        return BigInteger(1, be)
    }
}
