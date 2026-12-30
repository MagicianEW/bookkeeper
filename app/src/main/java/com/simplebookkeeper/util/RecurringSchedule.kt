// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.util

import com.simplebookkeeper.data.model.RecurringCycle
import java.util.Calendar

/**
 * 订阅 / 定期收入的周期日期计算（纯 JVM，便于单元测试）。
 *
 * 所有日期均以「本地时区当天 00:00:00.000」的毫秒时间戳表示，与账目
 * 在 DAO 中按 `strftime(..., 'localtime')` 归月/归日的语义保持一致。
 *
 * 月订阅固定每月同一天：以首期日期的「日」为锚点，按锚点起算的绝对月序推进，
 * 遇到没有该日的月份记在该月最后一天，之后回到锚点日：
 * 31 日锚点 1/31 → 2/28 → 3/31 → 4/30 → 5/31；30 日锚点 1/30 → 2/28 → 3/30；
 * 不会退化成每月 28 号，也不会因跳期或暂停恢复而漂移。
 *
 * 年订阅以首期月日为锚点：2/29 起算时，无 2/29 的年份记为 2/28，闰年仍回到 2/29。
 * 30 日 / 360 日周期按自然日直接推进。
 *
 * 自动记账只记当前到期的一期，不补记历史期数。
 */
object RecurringSchedule {

    /** 迭代上限，防御性保证循环必然终止（约 190 年的周周期） */
    private const val MAX_SCHEDULE_ITERATIONS = 10_000

    /** 计算 currentDue 的下一期日期 */
    fun nextDueDate(cycle: RecurringCycle, currentDue: Long, anchorDate: Long): Long {
        val anchor = cal(anchorDate)
        val current = cal(currentDue)
        val target = Calendar.getInstance().apply {
            clear()
            when (cycle) {
                RecurringCycle.WEEK -> {
                    set(current.get(Calendar.YEAR), current.get(Calendar.MONTH), current.get(Calendar.DAY_OF_MONTH))
                    add(Calendar.DATE, 7)
                }
                RecurringCycle.MONTH -> {
                    // 以锚点月为 0 号，按绝对月序推进，保证每月固定为锚点日
                    val anchorTotalMonths = anchor.get(Calendar.YEAR) * 12 + anchor.get(Calendar.MONTH)
                    val currentTotalMonths = current.get(Calendar.YEAR) * 12 + current.get(Calendar.MONTH)
                    val indexFromAnchor = currentTotalMonths - anchorTotalMonths
                    val targetTotalMonths = anchorTotalMonths + indexFromAnchor + 1
                    val year = targetTotalMonths / 12
                    val month = targetTotalMonths % 12 // Calendar 0-based
                    val day = minOf(anchor.get(Calendar.DAY_OF_MONTH), daysInMonth(year, month + 1))
                    set(year, month, 1)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                RecurringCycle.YEAR -> {
                    val year = current.get(Calendar.YEAR) + 1
                    val month = anchor.get(Calendar.MONTH) // Calendar 0-based
                    // 2/29 起算时，非闰年收敛到 2/28，闰年仍回到 2/29
                    val day = minOf(anchor.get(Calendar.DAY_OF_MONTH), daysInMonth(year, month + 1))
                    set(year, month, 1)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                RecurringCycle.DAYS30, RecurringCycle.DAYS360 -> {
                    set(current.get(Calendar.YEAR), current.get(Calendar.MONTH), current.get(Calendar.DAY_OF_MONTH))
                    add(Calendar.DATE, if (cycle == RecurringCycle.DAYS30) 30 else 360)
                }
            }
        }
        return target.timeInMillis
    }

    /**
     * 返回 [firstDue, now] 区间内最后一期应记账日期；若尚未到期返回 null。
     * 用于「不补记历史期数」：长期未启动 App 时只记当前这一期。
     */
    fun latestDueDateUpTo(
        cycle: RecurringCycle,
        firstDue: Long,
        anchorDate: Long,
        now: Long
    ): Long? {
        val today = startOfLocalDay(now)
        var due = startOfLocalDay(firstDue)
        if (due > today) return null
        var latest: Long? = null
        var guard = 0
        while (due <= today && guard < MAX_SCHEDULE_ITERATIONS) {
            latest = due
            val next = nextDueDate(cycle, due, anchorDate)
            if (next <= due) break // 防御性：保证循环必然终止
            due = next
            guard++
        }
        return latest
    }

    /** 返回严格晚于 now 的下一个周期日，用于暂停恢复后跳过暂停期间的所有期数 */
    fun nextDueDateAfter(cycle: RecurringCycle, anchorDate: Long, now: Long): Long {
        val today = startOfLocalDay(now)
        var due = startOfLocalDay(anchorDate)
        var guard = 0
        while (due <= today && guard < MAX_SCHEDULE_ITERATIONS) {
            val next = nextDueDate(cycle, due, anchorDate)
            if (next <= due) break
            due = next
            guard++
        }
        return due
    }

    /**
     * 编辑规则后的日期参数计算（纯函数，便于单元测试）。
     *
     * 返回 Pair(新 startDate 锚点, 新 nextDueDate)：
     * - 用户修改了收/付款日期：所选日期成为新的锚点日（月/年订阅按该日的「日」推进），
     *   且作为下一期日期；若所选日期已不晚于今天，则下一期对齐到严格晚于今天的首个周期，
     *   避免编辑规则时意外立即产生一笔账目。
     * - 仅修改了周期：保留原锚点日，下一期对齐到严格晚于「原下次日期与今天中较晚者」的新周期，
     *   不提前、不补记历史。
     * - 日期与周期均未改动：保持原值。
     */
    fun resolveEditedDates(
        oldCycle: RecurringCycle,
        oldStartDate: Long,
        oldNextDueDate: Long,
        newCycle: RecurringCycle,
        newNextDueDate: Long,
        dateChanged: Boolean,
        now: Long
    ): Pair<Long, Long> {
        val today = startOfLocalDay(now)
        val newDue = startOfLocalDay(newNextDueDate)
        if (dateChanged) {
            return if (newDue > today) {
                newDue to newDue
            } else {
                // 锚点更新为新日期，但下一期从未来最近的周期开始，编辑本身不产生账目
                newDue to nextDueDateAfter(newCycle, newDue, today)
            }
        }
        if (oldCycle != newCycle) {
            val reference = maxOf(startOfLocalDay(oldNextDueDate), today)
            return startOfLocalDay(oldStartDate) to nextDueDateAfter(newCycle, oldStartDate, reference)
        }
        return startOfLocalDay(oldStartDate) to startOfLocalDay(oldNextDueDate)
    }

    /** 归一到当天 00:00:00.000（本地时区） */
    fun startOfLocalDay(millis: Long): Long = cal(millis).timeInMillis

    private fun cal(millis: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /** month 取值范围 1..12 */
    private fun daysInMonth(year: Int, month: Int): Int {
        val c = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}
