// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.room.withTransaction
import androidx.lifecycle.viewModelScope
import com.simplebookkeeper.BookkeeperApp
import com.simplebookkeeper.R
import com.simplebookkeeper.data.DataExporter
import com.simplebookkeeper.data.model.Category
import com.simplebookkeeper.data.model.RecurringRule
import com.simplebookkeeper.data.model.Transaction
import com.simplebookkeeper.data.model.TransactionType
import com.simplebookkeeper.data.repository.SavingRepository
import com.simplebookkeeper.data.repository.TransactionRepository
import com.simplebookkeeper.data.repository.WebDavConfig
import com.simplebookkeeper.sync.SyncResult
import com.simplebookkeeper.sync.SyncWorker
import com.simplebookkeeper.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class TransactionUiState(
    val monthlyIncome: Long = 0L,
    val monthlyExpense: Long = 0L,
    val recentTransactions: List<Transaction> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    val availableYears: List<String> = emptyList(),
    val currentYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val currentMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1
)

data class SearchUiState(
    val results: List<Transaction> = emptyList(),
    val isSearching: Boolean = false
)

class TransactionViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BookkeeperApp
    private val repo: TransactionRepository = app.transactionRepository

    private val _displayYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    private val _displayMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val displayYear: StateFlow<Int> = _displayYear.asStateFlow()
    val displayMonth: StateFlow<Int> = _displayMonth.asStateFlow()

    val monthlyIncome: StateFlow<Long> = combine(_displayYear, _displayMonth) { y, m ->
        Pair(y, m)
    }.flatMapLatest { (y, m) ->
        repo.getMonthlyIncome(y, m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val monthlyExpense: StateFlow<Long> = combine(_displayYear, _displayMonth) { y, m ->
        Pair(y, m)
    }.flatMapLatest { (y, m) ->
        repo.getMonthlyExpense(y, m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val recentTransactions: StateFlow<List<Transaction>> =
        repo.getRecentTransactions(30)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<Category>> =
        repo.getAllCategories()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categoriesMap: StateFlow<Map<Long, Category>> = allCategories
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val availableYears: StateFlow<List<String>> =
        repo.getAvailableYears()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyTransactions: StateFlow<List<Transaction>> =
        combine(_displayYear, _displayMonth) { y, m -> Pair(y, m) }
            .flatMapLatest { (y, m) -> repo.getTransactionsByMonth(y, m) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    /** 当前搜索收集协程，新搜索会取消旧的 */
    private var searchJob: Job? = null

    fun setDisplayMonth(year: Int, month: Int) {
        _displayYear.value = year
        _displayMonth.value = month
    }

    fun addTransaction(transaction: Transaction, onDone: () -> Unit = {}) {
        AppLogger.i("TransactionVM", "addTransaction called: id=${transaction.id}, type=${transaction.type}, amount=${transaction.amount}, categoryId=${transaction.categoryId}")
        viewModelScope.launch {
            val result = repo.addTransaction(transaction)
            AppLogger.i("TransactionVM", "repo.addTransaction returned id=$result")
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) {
                AppLogger.i("TransactionVM", "WebDAV enabled, triggering sync")
                SyncWorker.syncNow(app)
            } else {
                AppLogger.i("TransactionVM", "WebDAV disabled, skip sync")
            }
            AppLogger.i("TransactionVM", "调用onDone callback")
            onDone()
        }
    }

    /**
     * 保存首期账目并创建订阅 / 定期收入规则（单事务，避免只写入其中一项）。
     * 后续周期由 RecurringWorker / RecurringTransactionProcessor 自动生成。
     */
    fun addRecurringTransaction(
        transaction: Transaction,
        rule: RecurringRule,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val db = app.dbManager.db
            db.withTransaction {
                db.transactionDao().insert(transaction)
                db.recurringRuleDao().insert(rule)
            }
            app.transactionRepository.refreshAvailableYearsCache()
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) SyncWorker.syncNow(app)
            onDone()
        }
    }

    fun updateTransaction(transaction: Transaction, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.updateTransaction(transaction)
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) SyncWorker.syncNow(app)
            onDone()
        }
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repo.deleteTransaction(transaction)
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) SyncWorker.syncNow(app)
        }
    }

    fun search(
        startDate: Long? = null,
        endDate: Long? = null,
        minAmount: Long? = null,
        maxAmount: Long? = null,
        type: TransactionType? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ) {
        // 旧实现每次调用都新开一个永不结束的 collect：Room Flow 会被永久持有，
        // 每点一次搜索就多一个 DB 观察者，多个收集者还会竞争写 _searchState。
        // 这里先取消上一次的收集，保证同一时刻只有一个。
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _searchState.value = SearchUiState(isSearching = true)
            try {
                repo.search(startDate, endDate, minAmount, maxAmount, type, categoryId, keyword)
                    .catch { e ->
                        AppLogger.e("TransactionViewModel", "搜索失败", e)
                        emit(emptyList())
                    }
                    .collect { results ->
                        _searchState.value = SearchUiState(results = results, isSearching = false)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e("TransactionViewModel", "搜索失败", e)
                _searchState.value = SearchUiState(results = emptyList(), isSearching = false)
            }
        }
    }

    suspend fun getYearlySummary(year: Int): Pair<Long, Long> {
        val income = repo.getYearlyIncome(year)
        val expense = repo.getYearlyExpense(year)
        return Pair(income, expense)
    }

    fun deleteTransactionById(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.deleteTransactionById(id)
            val config = app.settingsRepository.webDavConfig.first()
            if (config.enabled) SyncWorker.syncNow(app)
            onDone()
        }
    }

    fun addCategory(category: Category, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            repo.addCategory(category)
            onComplete?.invoke()
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch { repo.updateCategory(category) }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { repo.deleteCategory(category) }
    }

    /** 查询某分类下的记录数 */
    suspend fun getTransactionCountByCategory(categoryId: Long): Int =
        repo.getTransactionCountByCategory(categoryId)

    fun getTransactionsByYear(year: Int): Flow<List<Transaction>> =
        repo.getTransactionsByYear(year)

    suspend fun getTransactionById(id: Long): Transaction? =
        repo.getTransactionById(id)

    fun getTransactionsByYearSnapshot(year: Int): Flow<List<Transaction>> =
        repo.getTransactionsByYear(year)
}
