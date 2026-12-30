// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.data

import android.content.Context
import androidx.room.withTransaction
import com.simplebookkeeper.BookkeeperApp
import com.simplebookkeeper.data.model.Transaction
import com.simplebookkeeper.sync.SyncWorker
import com.simplebookkeeper.util.AppLogger
import com.simplebookkeeper.util.RecurringSchedule
import kotlinx.coroutines.flow.first
import java.util.Date

/**
 * 到期订阅 / 定期收入处理器。
 *
 * 触发时机：应用启动、解锁进入主界面、WorkManager 定时检查。
 * 幂等保证：每条规则在单个数据库事务内「重新读取 + 校验 nextDueDate + 插入账目 + 推进下一期」。
 * 即使两个触发源并发执行，后进入事务的一方也会看到已推进的 nextDueDate 而跳过，不会重复记账。
 *
 * 只记当前到期的一期，不补记历史期数；已暂停的规则直接跳过。
 */
object RecurringTransactionProcessor {

    private const val TAG = "RecurringProcessor"

    suspend fun processDue(context: Context): Int {
        val app = context.applicationContext as? BookkeeperApp ?: return 0
        val db = app.dbManager.db
        val ruleDao = app.dbManager.recurringRuleDao
        val txDao = app.dbManager.transactionDao

        val rules = ruleDao.getAllSync()
        if (rules.isEmpty()) return 0

        val today = RecurringSchedule.startOfLocalDay(Date().time)
        var created = 0

        for (rule in rules) {
            if (rule.isPaused || rule.nextDueDate > today) continue
            val due = RecurringSchedule.latestDueDateUpTo(
                cycle = rule.cycle,
                firstDue = rule.nextDueDate,
                anchorDate = rule.startDate,
                now = today
            ) ?: continue

            var inserted = false
            db.withTransaction {
                // 事务内重新读取，避免并发触发导致同一期被记两次
                val fresh = ruleDao.getById(rule.id) ?: return@withTransaction
                if (fresh.isPaused || fresh.nextDueDate != rule.nextDueDate) return@withTransaction

                val nowMillis = System.currentTimeMillis()
                txDao.insert(
                    Transaction(
                        type = fresh.type,
                        amount = fresh.amount,
                        categoryId = fresh.categoryId,
                        paymentMethod = fresh.paymentMethod,
                        customPaymentMethod = fresh.customPaymentMethod,
                        note = fresh.note,
                        date = Date(due),
                        createdAt = nowMillis,
                        updatedAt = nowMillis
                    )
                )
                inserted = true
                val nextDue = RecurringSchedule.nextDueDate(
                    cycle = fresh.cycle,
                    currentDue = due,
                    anchorDate = fresh.startDate
                )
                ruleDao.update(fresh.copy(nextDueDate = nextDue, updatedAt = nowMillis))
            }
            if (inserted) {
                created++
                val nextDue = RecurringSchedule.nextDueDate(rule.cycle, due, rule.startDate)
                AppLogger.i(TAG, "规则 ${rule.id} 自动记账 1 笔（日期=$due，不补历史），下一期=$nextDue")
            }
        }

        if (created > 0) {
            app.transactionRepository.refreshAvailableYearsCache()
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) SyncWorker.syncNow(app)
            AppLogger.i(TAG, "本次共自动记账 $created 笔")
        }
        return created
    }
}
