// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

package com.simplebookkeeper.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.simplebookkeeper.R
import com.simplebookkeeper.data.model.PaymentMethod
import com.simplebookkeeper.data.model.PaymentMethodEntity
import com.simplebookkeeper.data.model.RecurringCycle
import com.simplebookkeeper.data.model.RecurringRule
import com.simplebookkeeper.data.model.TransactionType
import com.simplebookkeeper.ui.theme.ExpenseRed
import com.simplebookkeeper.ui.theme.IncomeGreen
import com.simplebookkeeper.util.DateTimeUtils
import com.simplebookkeeper.util.Money
import com.simplebookkeeper.util.RecurringSchedule
import com.simplebookkeeper.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RecurringFilter { ALL, EXPENSE, INCOME }

@Composable
private fun cycleLabel(cycle: RecurringCycle): String = when (cycle) {
    RecurringCycle.WEEK -> stringResource(R.string.cycle_week)
    RecurringCycle.MONTH -> stringResource(R.string.cycle_month)
    RecurringCycle.YEAR -> stringResource(R.string.cycle_year)
    RecurringCycle.DAYS30 -> stringResource(R.string.cycle_30_days)
    RecurringCycle.DAYS360 -> stringResource(R.string.cycle_360_days)
}

@Composable
private fun paymentMethodDisplay(rule: RecurringRule): String {
    val base = when (rule.paymentMethod) {
        PaymentMethod.CASH -> stringResource(R.string.cash)
        PaymentMethod.WECHAT -> stringResource(R.string.wechat)
        PaymentMethod.ALIPAY -> stringResource(R.string.alipay)
        PaymentMethod.BANK_CARD -> stringResource(R.string.card)
        PaymentMethod.CREDIT_CARD -> stringResource(R.string.credit_card)
        PaymentMethod.OTHER -> rule.customPaymentMethod ?: stringResource(R.string.other)
    }
    val prefix = if (rule.type == TransactionType.INCOME) {
        stringResource(R.string.collection_method_short, base)
    } else {
        stringResource(R.string.payment_method_short, base)
    }
    return prefix
}

/** 订阅与定期收入管理页：查看、筛选、编辑、暂停/恢复、停止规则 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringManagementScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onEditRule: (Long) -> Unit
) {
    val rules by viewModel.recurringRules.collectAsState()
    val categoriesMap by viewModel.categoriesMap.collectAsState()
    var filter by remember { mutableStateOf(RecurringFilter.ALL) }
    var pendingDeleteRule by remember { mutableStateOf<RecurringRule?>(null) }

    val filtered = remember(rules, filter) {
        when (filter) {
            RecurringFilter.ALL -> rules
            RecurringFilter.EXPENSE -> rules.filter { it.type == TransactionType.EXPENSE }
            RecurringFilter.INCOME -> rules.filter { it.type == TransactionType.INCOME }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recurring_management), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == RecurringFilter.ALL,
                    onClick = { filter = RecurringFilter.ALL },
                    label = { Text(stringResource(R.string.recurring_filter_all), fontSize = 12.sp) }
                )
                FilterChip(
                    selected = filter == RecurringFilter.EXPENSE,
                    onClick = { filter = RecurringFilter.EXPENSE },
                    label = { Text(stringResource(R.string.recurring_expense), fontSize = 12.sp) }
                )
                FilterChip(
                    selected = filter == RecurringFilter.INCOME,
                    onClick = { filter = RecurringFilter.INCOME },
                    label = { Text(stringResource(R.string.recurring_income), fontSize = 12.sp) }
                )
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.recurring_no_rules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { rule ->
                        RecurringRuleCard(
                            rule = rule,
                            categoryName = categoriesMap[rule.categoryId]?.name.orEmpty(),
                            onEdit = { onEditRule(rule.id) },
                            onPauseToggle = { viewModel.setRecurringRulePaused(rule, !rule.isPaused) },
                            onDelete = { pendingDeleteRule = rule }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            title = { Text(stringResource(R.string.recurring_delete_confirm_title)) },
            text = { Text(stringResource(R.string.recurring_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRecurringRule(rule)
                    pendingDeleteRule = null
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRule = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun RecurringRuleCard(
    rule: RecurringRule,
    categoryName: String,
    onEdit: () -> Unit,
    onPauseToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isIncome = rule.type == TransactionType.INCOME
    val typeLabel = if (isIncome) stringResource(R.string.recurring_income) else stringResource(R.string.recurring_expense)
    val typeColor = if (isIncome) IncomeGreen else ExpenseRed
    val dateFormat = SimpleDateFormat(stringResource(R.string.date_format), Locale.getDefault())
    val scheduleLine = if (rule.isPaused) {
        stringResource(R.string.recurring_paused)
    } else {
        stringResource(R.string.recurring_next_due, dateFormat.format(Date(rule.nextDueDate)))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    typeLabel,
                    fontSize = 12.sp,
                    color = typeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "¥${Money.formatFen(rule.amount)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = typeColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "${cycleLabel(rule.cycle)} · ${paymentMethodDisplay(rule)}" +
                    if (categoryName.isNotEmpty()) " · $categoryName" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                scheduleLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (rule.isPaused) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rule.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    rule.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            HorizontalDivider(modifier = Modifier.padding(top = 10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.edit), fontSize = 12.sp)
                }
                TextButton(onClick = onPauseToggle) {
                    Icon(
                        if (rule.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(if (rule.isPaused) R.string.recurring_resume else R.string.recurring_pause),
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.recurring_stop), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** 编辑订阅 / 定期收入规则：调整金额、下次收/付款日期、周期、分类、方式、备注 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditRecurringRuleScreen(
    viewModel: MainViewModel,
    ruleId: Long,
    onBack: () -> Unit
) {
    val allCategories by viewModel.allCategories.collectAsState()
    var rule by remember { mutableStateOf<RecurringRule?>(null) }
    var loaded by remember { mutableStateOf(false) }

    var amountText by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(Date()) }
    var selectedCycle by remember { mutableStateOf(RecurringCycle.MONTH) }
    var selectedCategoryId by remember { mutableLongStateOf(0L) }
    var selectedPayment by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedCustomMethod by remember { mutableStateOf<String?>(null) }
    var customMethods by remember { mutableStateOf<List<PaymentMethodEntity>>(emptyList()) }
    var note by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(ruleId) {
        val loadedRule = viewModel.getRecurringRuleById(ruleId)
        if (loadedRule != null) {
            rule = loadedRule
            val yuan = loadedRule.amount / 100.0
            amountText = if (yuan == yuan.toLong().toDouble()) yuan.toLong().toString() else yuan.toString()
            selectedDate = Date(loadedRule.nextDueDate)
            selectedCycle = loadedRule.cycle
            selectedCategoryId = loadedRule.categoryId
            selectedPayment = loadedRule.paymentMethod
            selectedCustomMethod = loadedRule.customPaymentMethod
            note = loadedRule.note
        }
        loaded = true
    }

    val currentRule = rule
    LaunchedEffect(currentRule?.type) {
        val type = currentRule?.type ?: return@LaunchedEffect
        viewModel.paymentMethodRepository.getCustomByType(type).collect { list ->
            customMethods = list
        }
    }

    val filteredCategories = remember(currentRule, allCategories) {
        val type = currentRule?.type ?: return@remember emptyList()
        allCategories.filter { it.type == type }
    }

    val dateFormatString = stringResource(R.string.date_format)
    val dateFormat = remember(dateFormatString) { SimpleDateFormat(dateFormatString, Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recurring_edit_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        if (!loaded || currentRule == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v ->
                        if (v.matches(Regex("^\\d{0,10}(\\.\\d{0,2})?\$"))) amountText = v
                    },
                    label = { Text(stringResource(R.string.amount)) },
                    prefix = { Text("¥") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = dateFormat.format(selectedDate),
                    onValueChange = {},
                    label = { Text(stringResource(R.string.recurring_next_payment_date)) },
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true },
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            item {
                Text(
                    stringResource(R.string.recurring_edit_date_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Text(
                    stringResource(
                        if (currentRule.type == TransactionType.INCOME) R.string.recurring_cycle_income
                        else R.string.recurring_cycle_expense
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                val cycles = listOf(
                    RecurringCycle.WEEK to R.string.cycle_week,
                    RecurringCycle.MONTH to R.string.cycle_month,
                    RecurringCycle.YEAR to R.string.cycle_year,
                    RecurringCycle.DAYS30 to R.string.cycle_30_days,
                    RecurringCycle.DAYS360 to R.string.cycle_360_days
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cycles.forEach { (cycle, labelRes) ->
                        FilterChip(
                            selected = selectedCycle == cycle,
                            onClick = { selectedCycle = cycle },
                            label = { Text(stringResource(labelRes), fontSize = 12.sp) }
                        )
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredCategories.forEach { category ->
                        CategoryChip(
                            category = category,
                            selected = selectedCategoryId == category.id,
                            onClick = { selectedCategoryId = category.id }
                        )
                    }
                }
            }

            item {
                Text(
                    stringResource(
                        if (currentRule.type == TransactionType.INCOME) R.string.collection_method
                        else R.string.payment_method
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val standardMethods = listOf(
                        PaymentMethod.CASH to stringResource(R.string.cash),
                        PaymentMethod.WECHAT to stringResource(R.string.wechat),
                        PaymentMethod.ALIPAY to stringResource(R.string.alipay),
                        PaymentMethod.BANK_CARD to stringResource(R.string.card),
                        PaymentMethod.CREDIT_CARD to stringResource(R.string.credit_card)
                    )
                    standardMethods.forEach { (method, label) ->
                        FilterChip(
                            selected = selectedPayment == method && selectedCustomMethod == null,
                            onClick = {
                                selectedPayment = method
                                selectedCustomMethod = null
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                    customMethods.forEach { custom ->
                        FilterChip(
                            selected = selectedCustomMethod == custom.name,
                            onClick = {
                                selectedPayment = PaymentMethod.OTHER
                                selectedCustomMethod = custom.name
                            },
                            label = { Text(custom.name, fontSize = 12.sp) }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )
            }

            item {
                Button(
                    onClick = {
                        val amountFen = Money.yuanToFen(amountText)
                        if (amountFen == null || amountFen <= 0L) return@Button
                        if (selectedCategoryId == 0L) return@Button
                        if (isSaving) return@Button
                        isSaving = true
                        val dateChanged = RecurringSchedule.startOfLocalDay(selectedDate.time) !=
                            RecurringSchedule.startOfLocalDay(currentRule.nextDueDate)
                        val (startDate, nextDueDate) = RecurringSchedule.resolveEditedDates(
                            oldCycle = currentRule.cycle,
                            oldStartDate = currentRule.startDate,
                            oldNextDueDate = currentRule.nextDueDate,
                            newCycle = selectedCycle,
                            newNextDueDate = selectedDate.time,
                            dateChanged = dateChanged,
                            now = System.currentTimeMillis()
                        )
                        val updated = currentRule.copy(
                            amount = amountFen,
                            categoryId = selectedCategoryId,
                            paymentMethod = selectedPayment,
                            customPaymentMethod = selectedCustomMethod,
                            note = note.trim(),
                            cycle = selectedCycle,
                            startDate = startDate,
                            nextDueDate = nextDueDate
                        )
                        viewModel.updateRecurringRule(updated) { onBack() }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.save), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeUtils.localDateToUtcPickerMillis(selectedDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        selectedDate = DateTimeUtils.utcPickerMillisToLocalDate(it)
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
