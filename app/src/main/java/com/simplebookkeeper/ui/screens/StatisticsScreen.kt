// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.simplebookkeeper.R
import com.simplebookkeeper.data.model.TransactionType
import com.simplebookkeeper.ui.components.TransactionItem
import com.simplebookkeeper.ui.theme.ExpenseRed
import com.simplebookkeeper.ui.theme.IncomeGreen
import com.simplebookkeeper.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: MainViewModel,
    onTransactionClick: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var yearlyIncome by remember { mutableLongStateOf(0L) }
    var yearlyExpense by remember { mutableLongStateOf(0L) }
    val availableYears by viewModel.availableYears.collectAsState()
    val categoriesMap by viewModel.categoriesMap.collectAsState()

    // 有数据的年份集合，用于把切换范围收敛到真实数据
    val yearsWithData = remember(availableYears) {
        availableYears.mapNotNull { it.toIntOrNull() }.toSet()
    }

    // 切换边界：有数据时收敛到 [最早年份, 今年]，无数据时退回 2000..今年
    val minSelectableYear = remember(yearsWithData, currentYear) {
        yearsWithData.minOrNull()?.coerceAtMost(currentYear) ?: 2000
    }
    val maxSelectableYear = remember(yearsWithData, currentYear) {
        yearsWithData.maxOrNull()?.coerceAtLeast(currentYear) ?: currentYear
    }

    // 数据里出现了更早/更晚年份时，把当前选中值收敛回合法范围
    LaunchedEffect(minSelectableYear, maxSelectableYear) {
        if (selectedYear < minSelectableYear) selectedYear = minSelectableYear
        if (selectedYear > maxSelectableYear) selectedYear = maxSelectableYear
    }

    // 年度汇总
    LaunchedEffect(selectedYear) {
        scope.launch {
            val (income, expense) = viewModel.getYearlySummary(selectedYear)
            yearlyIncome = income
            yearlyExpense = expense
        }
    }

    // 当年账目
    val yearTransactions by viewModel.getTransactionsByYear(selectedYear).collectAsState(initial = emptyList())

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(R.string.statistics_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(16.dp)
            )
        }

        // 年份切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(
                onClick = { if (selectedYear > minSelectableYear) selectedYear-- },
                enabled = selectedYear > minSelectableYear
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = stringResource(R.string.prev_year))
            }
            Text(
                stringResource(R.string.year_format, selectedYear),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            IconButton(
                onClick = { if (selectedYear < maxSelectableYear) selectedYear++ },
                enabled = selectedYear < maxSelectableYear
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = stringResource(R.string.next_year))
            }
        }

        // 年度汇总卡片
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.year_summary, selectedYear), fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    YearStatItem(stringResource(R.string.yearly_income), yearlyIncome, IncomeGreen)
                    YearStatItem(stringResource(R.string.yearly_expense), yearlyExpense, ExpenseRed)
                    YearStatItem(stringResource(R.string.yearly_balance), yearlyIncome - yearlyExpense,
                        if (yearlyIncome >= yearlyExpense) IncomeGreen else ExpenseRed)
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        Text(
            stringResource(R.string.detail_list),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(yearTransactions, key = { it.id }) { transaction ->
                TransactionItem(
                    transaction = transaction,
                    category = categoriesMap[transaction.categoryId],
                    paymentMethodLabel = transaction.customPaymentMethod,
                    onClick = { onTransactionClick(transaction.id) }
                )
            }
        }
    }
}

@Composable
fun YearStatItem(label: String, amountInCents: Long, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Text("¥%.2f".format(amountInCents / 100.0), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = color)
    }
}
