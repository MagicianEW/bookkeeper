// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.crypto

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.SecureRandom

/**
 * 数据库加密管理
 *
 * 使用 Android Keystore + EncryptedSharedPreferences 存储加密密钥
 * 数据库通过 SQLCipher SupportFactory 实现透明加密
 */
class DatabaseEncryption(context: Context) {

    init {
        // sqlcipher-android 要求在任何数据库操作前显式加载 native 库
        System.loadLibrary("sqlcipher")
    }

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "secure_db_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        private const val KEY_NAME = "db_encryption_key"
    }

    /** 获取或创建 256 位加密密钥 */
    fun getOrCreateKey(): ByteArray {
        val existing = prefs.getString(KEY_NAME, null)
        if (existing != null) {
            return Base64.decode(existing, Base64.DEFAULT)
        }
        val newKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString(KEY_NAME, Base64.encodeToString(newKey, Base64.DEFAULT))
            .apply()
        return newKey
    }

    /** 创建 SQLCipher SupportOpenHelperFactory，传给 Room databaseBuilder */
    fun getSupportFactory(): SupportOpenHelperFactory = SupportOpenHelperFactory(getOrCreateKey())
}
