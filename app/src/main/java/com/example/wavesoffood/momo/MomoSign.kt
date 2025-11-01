package com.example.wavesoffood.momo

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object MomoSign {
    fun hmacSHA256(data: String, secretKey: String): String {
        val algo = "HmacSHA256"
        val mac = Mac.getInstance(algo)
        mac.init(SecretKeySpec(secretKey.toByteArray(Charsets.UTF_8), algo))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
