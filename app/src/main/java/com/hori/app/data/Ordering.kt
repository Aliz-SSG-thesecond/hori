package com.hori.app.data

/**
 * 64-bit MurmurHash3 finalizer: deterministic for a given (uri, seed).
 *
 * Sorting by this key gives a random-looking but stable order, so a feed can
 * reshuffle without ever containing duplicate positions.
 */
fun orderKey(uri: String, seed: Long): Long {
    var x = uri.hashCode().toLong() xor seed
    x = x xor (x ushr 33)
    x *= -0xae502812aa7333L
    x = x xor (x ushr 33)
    x *= -0x3b314601e57a13adL
    x = x xor (x ushr 33)
    return x
}
