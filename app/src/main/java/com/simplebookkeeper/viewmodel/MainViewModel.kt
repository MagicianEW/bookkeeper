// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.simplebookkeeper.BookkeeperApp
import com.simplebookkeeper.data.model.Category
import com.simplebookkeeper.data.model.RecurringRule
import com.simplebookkeeper.data.model.PaymentMethodEntity
import com.simplebookkeeper.data.model.Saving
import com.simplebookkeeper.data.model.SavingType
import com.simplebookkeeper.data.model.Transaction
import com.simplebookkeeper.data.model.TransactionType
import com.simplebookkeeper.data.repository.WebDavConfig
import com.simplebookkeeper.sync.SyncResult
import com.simplebookkeeper.util.RecurringSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val transactionVM by lazy { TransactionViewModel(application) }
    private val savingsVM by lazy { SavingsViewModel(application) }
    private val syncVM by lazy { SyncViewModel(application) }
    val paymentMethodRepository by lazy { (application as BookkeeperApp).paymentMethodRepository }

    val displayYear: StateFlow<Int> = transactionVM.displayYear
    val displayMonth: StateFlow<Int> = transactionVM.displayMonth
    val monthlyIncome: StateFlow<Long> = transactionVM.monthlyIncome
    val monthlyExpense: StateFlow<Long> = transactionVM.monthlyExpense
    val recentTransactions: StateFlow<List<Transaction>> = transactionVM.recentTransactions
    val allCategories: StateFlow<List<Category>> = transactionVM.allCategories
    val categoriesMap: StateFlow<Map<Long, Category>> = transactionVM.categoriesMap
    val availableYears: StateFlow<List<String>> = transactionVM.availableYears
    val monthlyTransactions: StateFlow<List<Transaction>> = transactionVM.monthlyTransactions
    private val app = application as BookkeeperApp

    val searchState = transactionVM.searchState
    val savingsBalance: StateFlow<Long> = savingsVM.savingsBalance
    val allSavings: StateFlow<List<Saving>> = savingsVM.allSavings
    val syncStatus: StateFlow<String?> = syncVM.syncStatus
    val recurringRules: StateFlow<List<RecurringRule>> =
        app.recurringRuleRepository.getAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setDisplayMonth(year: Int, month: Int) = transactionVM.setDisplayMonth(year, month)

    fun addTransaction(transaction: Transaction, onDone: () -> Unit = {}) =
        transactionVM.addTransaction(transaction, onDone)

    fun addRecurringTransaction(transaction: Transaction, rule: RecurringRule, onDone: () -> Unit = {}) =
        transactionVM.addRecurringTransaction(transaction, rule, onDone)

    fun updateTransaction(transaction: Transaction, onDone: () -> Unit = {}) =
        transactionVM.updateTransaction(transaction, onDone)

    fun setRecurringRulePaused(rule: RecurringRule, paused: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = if (paused) {
                rule.copy(isPaused = true, updatedAt = now)
            } else {
                // 恢复时对齐到严格晚于今天的下一个周期，跳过暂停期间的所有期数
                rule.copy(
                    isPaused = false,
                    nextDueDate = RecurringSchedule.nextDueDateAfter(rule.cycle, rule.startDate, now),
                    updatedAt = now
                )
            }
            app.recurringRuleRepository.update(updated)
        }
    }

    fun updateRecurringRule(rule: RecurringRule, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            app.recurringRuleRepository.update(rule.copy(updatedAt = System.currentTimeMillis()))
            onDone()
        }
    }

    suspend fun getRecurringRuleById(id: Long): RecurringRule? =
        app.recurringRuleRepository.getById(id)

    fun deleteRecurringRule(rule: RecurringRule) {
        viewModelScope.launch {
            app.recurringRuleRepository.delete(rule)
        }
    }

    fun deleteTransaction(transaction: Transaction) = transactionVM.deleteTransaction(transaction)

    fun search(
        startDate: Long? = null,
        endDate: Long? = null,
        minAmount: Long? = null,
        maxAmount: Long? = null,
        type: TransactionType? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ) = transactionVM.search(startDate, endDate, minAmount, maxAmount, type, categoryId, keyword)

    suspend fun getYearlySummary(year: Int) = transactionVM.getYearlySummary(year)

    fun deleteTransactionById(id: Long, onDone: () -> Unit = {}) =
        transactionVM.deleteTransactionById(id, onDone)

    fun addCategory(category: Category, onComplete: (() -> Unit)? = null) =
        transactionVM.addCategory(category, onComplete)

    fun updateCategory(category: Category) = transactionVM.updateCategory(category)

    fun deleteCategory(category: Category) = transactionVM.deleteCategory(category)

    suspend fun getTransactionCountByCategory(categoryId: Long): Int =
        transactionVM.getTransactionCountByCategory(categoryId)

    fun addSaving(type: SavingType, amountFen: Long, note: String, date: Date = Date()) =
        savingsVM.addSaving(type, amountFen, note, date)

    fun deleteSaving(saving: Saving) = savingsVM.deleteSaving(saving)

    fun deleteSavingById(id: Long) = savingsVM.deleteSavingById(id)

    fun syncNow(config: WebDavConfig, password: String? = null, onResult: (SyncResult) -> Unit) =
        syncVM.syncNow(config, password, onResult)

    fun downloadFromCloud(config: WebDavConfig, password: String? = null, onResult: (SyncResult) -> Unit) =
        syncVM.downloadFromCloud(config, password, onResult)

    fun clearSyncStatus() = syncVM.clearSyncStatus()

    fun getTransactionsByYear(year: Int): Flow<List<Transaction>> =
        transactionVM.getTransactionsByYear(year)

    suspend fun getTransactionById(id: Long): Transaction? =
        transactionVM.getTransactionById(id)

    fun getTransactionsByYearSnapshot(year: Int): Flow<List<Transaction>> =
        transactionVM.getTransactionsByYearSnapshot(year)
}
