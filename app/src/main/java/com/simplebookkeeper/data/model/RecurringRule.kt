// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters

/** 自动记账周期：每周 / 每月 / 每年 / 每 30 日 / 每 360 日 */
enum class RecurringCycle { WEEK, MONTH, YEAR, DAYS30, DAYS360 }

class RecurringConverters {
    @TypeConverter
    fun fromCycle(cycle: RecurringCycle): String = cycle.name

    @TypeConverter
    fun toCycle(name: String): RecurringCycle = RecurringCycle.valueOf(name)
}

/**
 * 订阅 / 定期收入规则。
 *
 * 首个周期由用户在记账页保存时立刻记为一笔普通账目，规则只负责后续周期：
 * - startDate：首期日期（本地零点），决定每月几号 / 每周星期几
 * - nextDueDate：下一期应记账日期（本地零点），自动记账成功后推进到下一周期
 */
@Entity(tableName = "recurring_rules")
@TypeConverters(RecurringConverters::class)
data class RecurringRule(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: TransactionType,
    val amount: Long,                       // 金额（分），正数
    val categoryId: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val customPaymentMethod: String? = null,
    val note: String = "",
    val cycle: RecurringCycle,
    val startDate: Long,                    // 首期日期（本地零点）
    val nextDueDate: Long,                  // 下一期应记账日期（本地零点）
    @ColumnInfo(defaultValue = "0")
    val isPaused: Boolean = false,          // 暂停后不自动记账，恢复时对齐到下一周期
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
