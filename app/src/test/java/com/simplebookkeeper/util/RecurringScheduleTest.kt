// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.util

import com.simplebookkeeper.data.model.RecurringCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 订阅 / 定期收入周期推进、不补记历史期数与暂停恢复测试 */
class RecurringScheduleTest {

    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun date(y: Int, m: Int, d: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d)
        }.timeInMillis

    private fun format(millis: Long): String = fmt.format(java.util.Date(millis))

    @Test
    fun testWeekly_addsSevenDays() {
        val start = date(2026, 1, 15)
        assertEquals("2026-01-22", format(RecurringSchedule.nextDueDate(RecurringCycle.WEEK, start, start)))
        assertEquals("2026-01-29", format(RecurringSchedule.nextDueDate(RecurringCycle.WEEK, date(2026, 1, 22), start)))
    }

    @Test
    fun testMonthly_normalDay_keepsAnchorDay() {
        val start = date(2026, 1, 15)
        val feb = RecurringSchedule.nextDueDate(RecurringCycle.MONTH, start, start)
        assertEquals("2026-02-15", format(feb))
        assertEquals("2026-03-15", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, feb, start)))
    }

    @Test
    fun testMonthly_endOfMonth_clampsAndRecoversToAnchorDay() {
        // 1/31 → 2/28（非闰年）→ 3/31 → 4/30 → 5/31，没有 31 日的月份记在该月最后一天
        val start = date(2026, 1, 31)
        val feb = RecurringSchedule.nextDueDate(RecurringCycle.MONTH, start, start)
        assertEquals("2026-02-28", format(feb))
        val mar = RecurringSchedule.nextDueDate(RecurringCycle.MONTH, feb, start)
        assertEquals("2026-03-31", format(mar))
        val apr = RecurringSchedule.nextDueDate(RecurringCycle.MONTH, mar, start)
        assertEquals("2026-04-30", format(apr))
        assertEquals("2026-05-31", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, apr, start)))
    }

    @Test
    fun testMonthly_day30_clampsToFebruaryLastDayAndRecovers() {
        // 30 日订阅在 2 月记 2 月最后一天，之后回到 30 日
        val start = date(2026, 1, 30)
        val feb = RecurringSchedule.nextDueDate(RecurringCycle.MONTH, start, start)
        assertEquals("2026-02-28", format(feb))
        assertEquals("2026-03-30", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, feb, start)))

        // 闰年 2 月记 2/29
        val leapStart = date(2028, 1, 30)
        assertEquals("2028-02-29", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, leapStart, leapStart)))
    }

    @Test
    fun testMonthly_leapYearFebruary_clampsTo29() {
        val start = date(2028, 1, 31)
        assertEquals("2028-02-29", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, start, start)))
    }

    @Test
    fun testMonthly_fixedDay_afterSkippedPeriods_noDrift() {
        // 从 2/28（收敛日）跨越到 6/30 后，下一期仍回到锚点日 31
        val start = date(2026, 1, 31)
        val feb = date(2026, 2, 28)
        val june30 = date(2026, 6, 30)
        assertEquals("2026-07-31", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, june30, start)))
        assertEquals("2026-03-31", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, feb, start)))
    }

    @Test
    fun testYearly_leapDay_clampsOnNonLeapYearsAndReturnsOnLeapYear() {
        // 2/29 起算：无 2/29 的年份记为 2/28，闰年回到 2/29
        val start = date(2024, 2, 29)
        val y2025 = RecurringSchedule.nextDueDate(RecurringCycle.YEAR, start, start)
        assertEquals("2025-02-28", format(y2025))
        val y2026 = RecurringSchedule.nextDueDate(RecurringCycle.YEAR, y2025, start)
        assertEquals("2026-02-28", format(y2026))
        val y2027 = RecurringSchedule.nextDueDate(RecurringCycle.YEAR, y2026, start)
        assertEquals("2027-02-28", format(y2027))
        val y2028 = RecurringSchedule.nextDueDate(RecurringCycle.YEAR, y2027, start)
        assertEquals("2028-02-29", format(y2028))
    }

    @Test
    fun testDays30_advancesByThirtyNaturalDays() {
        val start = date(2026, 1, 15)
        val d1 = RecurringSchedule.nextDueDate(RecurringCycle.DAYS30, start, start)
        assertEquals("2026-02-14", format(d1))
        assertEquals("2026-03-16", format(RecurringSchedule.nextDueDate(RecurringCycle.DAYS30, d1, start)))
    }

    @Test
    fun testDays360_advancesBy360NaturalDays() {
        val start = date(2026, 1, 1)
        assertEquals("2026-12-27", format(RecurringSchedule.nextDueDate(RecurringCycle.DAYS360, start, start)))
    }

    @Test
    fun testDays30_latestDueDateUpTo_onlyCurrentPeriod() {
        val start = date(2026, 1, 1)
        // 30 日周期：1/31、3/2、4/1、5/1、5/31；5/10 时只取 5/1
        val due = RecurringSchedule.latestDueDateUpTo(RecurringCycle.DAYS30, start, start, date(2026, 5, 10))
        assertEquals("2026-05-01", format(due!!))
    }

    @Test
    fun testDays360_nextDueDateAfter_skipsPausedPeriods() {
        val start = date(2026, 1, 1)
        // 2026-12-27 是第一期，2027-12-22 是第二期；2027-06-01 恢复应落在 2027-12-22
        assertEquals("2027-12-22", format(RecurringSchedule.nextDueDateAfter(RecurringCycle.DAYS360, start, date(2027, 6, 1))))
    }

    @Test
    fun testLatestDueDateUpTo_onlyCurrentPeriod_noHistoricalCatchUp() {
        // 1/10 到期，3/15 才打开 App：只记最近一期 3/10，不补 1/10、2/10
        val start = date(2026, 1, 10)
        val due = RecurringSchedule.latestDueDateUpTo(RecurringCycle.MONTH, start, start, date(2026, 3, 15))
        assertEquals("2026-03-10", format(due!!))
        assertEquals("2026-04-10", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, due, start)))
    }

    @Test
    fun testLatestDueDateUpTo_notDueYet_returnsNull() {
        val start = date(2026, 1, 10)
        assertNull(RecurringSchedule.latestDueDateUpTo(RecurringCycle.MONTH, start, start, date(2026, 1, 9)))
    }

    @Test
    fun testLatestDueDateUpTo_weekly_onlyLastWeek() {
        val start = date(2026, 1, 1)
        // 364 天后（第 53 周当日）只取最后一周，不补前面 52 期
        val due = RecurringSchedule.latestDueDateUpTo(RecurringCycle.WEEK, start, start, date(2026, 12, 31))
        assertEquals("2026-12-31", format(due!!))
    }

    @Test
    fun testNextDueDateAfter_skipsPausedPeriods() {
        // 1/10 首期，5/20 恢复：下一期为 6/10，不会立刻补记 5/10
        val start = date(2026, 1, 10)
        val next = RecurringSchedule.nextDueDateAfter(RecurringCycle.MONTH, start, date(2026, 5, 20))
        assertEquals("2026-06-10", format(next))
    }

    @Test
    fun testNextDueDateAfter_resumeOnDueDate_movesToNextCycle() {
        val start = date(2026, 1, 10)
        assertEquals("2026-02-10", format(RecurringSchedule.nextDueDateAfter(RecurringCycle.MONTH, start, date(2026, 1, 10))))
    }

    @Test
    fun testNextDueDateAfter_monthlyEndOfMonth_keepsAnchorDay() {
        val start = date(2026, 1, 31)
        // 2/20 恢复，下一期应为 2/28（锚点 31 在 2 月收敛）
        assertEquals("2026-02-28", format(RecurringSchedule.nextDueDateAfter(RecurringCycle.MONTH, start, date(2026, 2, 20))))
    }

    @Test
    fun testResolveEditedDates_futureDate_resetsAnchorAndDue() {
        val oldStart = date(2026, 1, 10)
        val oldDue = date(2026, 2, 10)
        val newDue = date(2026, 1, 20)
        val (start, due) = RecurringSchedule.resolveEditedDates(
            oldCycle = RecurringCycle.MONTH,
            oldStartDate = oldStart,
            oldNextDueDate = oldDue,
            newCycle = RecurringCycle.MONTH,
            newNextDueDate = newDue,
            dateChanged = true,
            now = date(2026, 1, 5)
        )
        assertEquals("2026-01-20", format(start))
        assertEquals("2026-01-20", format(due))
        // 后续按新锚点日推进
        assertEquals("2026-02-20", format(RecurringSchedule.nextDueDate(RecurringCycle.MONTH, due, start)))
    }

    @Test
    fun testResolveEditedDates_pastDate_neverTriggersImmediateEntry() {
        val oldStart = date(2026, 1, 10)
        val oldDue = date(2026, 2, 10)
        val chosen = date(2026, 1, 5) // 已过
        val (start, due) = RecurringSchedule.resolveEditedDates(
            oldCycle = RecurringCycle.MONTH,
            oldStartDate = oldStart,
            oldNextDueDate = oldDue,
            newCycle = RecurringCycle.MONTH,
            newNextDueDate = chosen,
            dateChanged = true,
            now = date(2026, 1, 12)
        )
        assertEquals("2026-01-05", format(start))
        assertEquals("2026-02-05", format(due))
    }

    @Test
    fun testResolveEditedDates_cycleOnly_keepsAnchorAndDoesNotBackdate() {
        val oldStart = date(2026, 1, 10)
        val oldDue = date(2026, 3, 10)
        val (start, due) = RecurringSchedule.resolveEditedDates(
            oldCycle = RecurringCycle.MONTH,
            oldStartDate = oldStart,
            oldNextDueDate = oldDue,
            newCycle = RecurringCycle.WEEK,
            newNextDueDate = oldDue,
            dateChanged = false,
            now = date(2026, 4, 1)
        )
        assertEquals("2026-01-10", format(start))
        // 原下次日期 3/10 已过，今天 4/1；1/10 是周六，严格晚于 4/1 的首个周六是 4/4
        assertEquals("2026-04-04", format(due))
    }

    @Test
    fun testResolveEditedDates_noChange_keepsDates() {
        val oldStart = date(2026, 1, 31)
        val oldDue = date(2026, 2, 28)
        val (start, due) = RecurringSchedule.resolveEditedDates(
            oldCycle = RecurringCycle.MONTH,
            oldStartDate = oldStart,
            oldNextDueDate = oldDue,
            newCycle = RecurringCycle.MONTH,
            newNextDueDate = date(2026, 2, 28),
            dateChanged = false,
            now = date(2026, 2, 20)
        )
        assertEquals("2026-01-31", format(start))
        assertEquals("2026-02-28", format(due))
    }
}
