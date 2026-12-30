// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper

import android.app.Application
import androidx.work.Configuration
import com.simplebookkeeper.data.DatabaseManager
import com.simplebookkeeper.data.RecurringTransactionProcessor
import com.simplebookkeeper.data.repository.PaymentMethodRepository
import com.simplebookkeeper.data.repository.RecurringRuleRepository
import com.simplebookkeeper.data.repository.SavingRepository
import com.simplebookkeeper.data.repository.SettingsRepository
import com.simplebookkeeper.data.repository.TransactionRepository
import com.simplebookkeeper.security.BiometricAuth
import com.simplebookkeeper.security.PasswordManager
import com.simplebookkeeper.sync.RecurringWorker
import com.simplebookkeeper.sync.SyncWorker
import com.simplebookkeeper.sync.WebDavManager
import com.simplebookkeeper.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BookkeeperApp : Application(), Configuration.Provider {

    /** 数据库管理器（单一数据库架构） */
    val dbManager by lazy { DatabaseManager(this) }

    /** 交易仓库 */
    val transactionRepository by lazy {
        TransactionRepository(dbManager)
    }

    /** 储蓄仓库 */
    val savingRepository by lazy {
        SavingRepository(dbManager.savingDao)
    }

    /** 支付/收款方式仓库 */
    val paymentMethodRepository by lazy {
        PaymentMethodRepository(dbManager.paymentMethodDao)
    }

    /** 订阅 / 定期收入规则仓库 */
    val recurringRuleRepository by lazy { RecurringRuleRepository(dbManager) }

    /** 设置仓库 */
    val settingsRepository by lazy { SettingsRepository(this) }

    /** 应用锁密码管理器（同时用于 ZIP 加密） */
    val passwordManager by lazy { PasswordManager(this) }

    val biometricAuth by lazy { BiometricAuth(this) }
    val webDavManager by lazy { WebDavManager(this) }

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)

        // 初始化数据库（迁移检查 + 验证），随后补记到期的订阅 / 定期收入
        CoroutineScope(Dispatchers.IO).launch {
            dbManager.initialize()
            try {
                RecurringTransactionProcessor.processDue(this@BookkeeperApp)
            } catch (e: Exception) {
                AppLogger.e("BookkeeperApp", "启动补记自动账目失败", e)
            }
        }

        // 调度周期性自动记账检查（每 6 小时）
        RecurringWorker.schedule(this)

        // 启动时根据配置决定是否调度后台同步
        CoroutineScope(Dispatchers.IO).launch {
            val config = settingsRepository.webDavConfig.first()
            if (config.enabled && config.url.isNotBlank()) {
                SyncWorker.schedule(this@BookkeeperApp)
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}
