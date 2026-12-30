// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.data.repository

import com.simplebookkeeper.data.DatabaseManager
import com.simplebookkeeper.data.model.RecurringRule
import kotlinx.coroutines.flow.Flow

/** 订阅 / 定期收入规则仓库 */
class RecurringRuleRepository(
    private val dbManager: DatabaseManager
) {
    fun getAll(): Flow<List<RecurringRule>> = dbManager.recurringRuleDao.getAll()

    suspend fun getAllSync(): List<RecurringRule> = dbManager.recurringRuleDao.getAllSync()

    suspend fun insert(rule: RecurringRule): Long = dbManager.recurringRuleDao.insert(rule)

    suspend fun getById(id: Long): RecurringRule? = dbManager.recurringRuleDao.getById(id)

    suspend fun update(rule: RecurringRule) = dbManager.recurringRuleDao.update(rule)

    suspend fun delete(rule: RecurringRule) = dbManager.recurringRuleDao.delete(rule)

    suspend fun deleteById(id: Long) = dbManager.recurringRuleDao.deleteById(id)
}
