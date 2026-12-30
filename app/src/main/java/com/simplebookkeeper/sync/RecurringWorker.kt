// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.sync

import android.content.Context
import androidx.work.*
import com.simplebookkeeper.data.RecurringTransactionProcessor
import com.simplebookkeeper.util.AppLogger
import java.util.concurrent.TimeUnit

/** 定期检查到期订阅 / 定期收入并自动记账 */
class RecurringWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val count = RecurringTransactionProcessor.processDue(applicationContext)
            AppLogger.i(TAG, "doWork: 自动记账 $count 笔")
            Result.success()
        } catch (e: Exception) {
            AppLogger.e(TAG, "doWork 异常", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RecurringWorker"
        const val WORK_NAME = "recurring_transaction_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RecurringWorker>(6, TimeUnit.HOURS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
