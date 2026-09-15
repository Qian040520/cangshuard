package com.cangshu.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore AES/GCM 加解密工具。
 *
 * 用于加密本地持久化的敏感配置（AI 助手云端 API Key）。
 * 密钥由系统 Keystore 保管、不可导出，落盘的只是密文，
 * root / 备份导出拿到的也是无法直接使用的乱码。
 *
 * 密文格式：Base64( IV(12B) || cipherText )。
 */
object KeyStoreCrypto {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "cangshu_secret_config"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LEN = 12
    private const val TAG_LEN_BITS = 128

    /** 取（或惰性生成）Keystore 中的 AES 密钥；Keystore 不可用时返回 null（降级为明文存储） */
    private fun secretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generator.generateKey()
        }
    }.getOrNull()

    /** 加密；Keystore 不可用或明文为空时原样返回（调用方按「可能是明文」处理） */
    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return plain
        val key = secretKey() ?: return plain
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        }.getOrElse { plain }
    }

    /** 解密；入参不是合法密文（如历史明文数据）时原样返回，保证旧数据不丢 */
    fun decrypt(stored: String): String {
        if (stored.isEmpty()) return stored
        val key = secretKey() ?: return stored
        return runCatching {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            require(bytes.size > IV_LEN)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LEN_BITS, bytes, 0, IV_LEN))
            String(cipher.doFinal(bytes, IV_LEN, bytes.size - IV_LEN), Charsets.UTF_8)
        }.getOrElse { stored }
    }
}
