// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.data.dao

import androidx.room.*
import com.simplebookkeeper.data.model.RecurringRule
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringRuleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RecurringRule): Long

    @Update
    suspend fun update(rule: RecurringRule)

    @Delete
    suspend fun delete(rule: RecurringRule)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM recurring_rules WHERE id = :id")
    suspend fun getById(id: Long): RecurringRule?

    @Query("SELECT * FROM recurring_rules ORDER BY createdAt DESC")
    fun getAll(): Flow<List<RecurringRule>>

    @Query("SELECT * FROM recurring_rules ORDER BY createdAt DESC")
    suspend fun getAllSync(): List<RecurringRule>

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()
}
