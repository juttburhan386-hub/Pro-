package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_EXPENSE_CATEGORIES
import com.example.data.model.Expense
import com.example.data.model.PaymentMethod
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.SearchField
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.util.Formatters
import com.example.viewmodel.ShopData

@Composable
fun ExpensesScreen(
    data: ShopData,
    isBusy: Boolean,
    onSaveExpense: (Expense, () -> Unit) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showEditor by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var deletingExpense by remember { mutableStateOf<Expense?>(null) }

    val monthStart = remember { Formatters.startOfMonthMillis() }
    val monthTotal = remember(data.expenses) {
        data.expenses.filter { it.expenseDateMillis >= monthStart }.sumOf { it.amount }
    }

    val categories = remember(data.expenses) {
        listOf("All") + (DEFAULT_EXPENSE_CATEGORIES + data.expenses.map { it.category }).distinct()
    }

    val filtered = remember(data.expenses, query, selectedCategory) {
        val q = query.trim().lowercase()
        data.expenses.filter { e ->
            val matchesQ = q.isEmpty() ||
                e.category.lowercase().contains(q) ||
                e.description.lowercase().contains(q)
            val matchesCat = selectedCategory == "All" || e.category.equals(selectedCategory, ignoreCase = true)
            matchesQ && matchesCat
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExpense = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Expense")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    title = "This Month",
                    value = Formatters.currency(monthTotal, sym),
                    icon = Icons.Rounded.MoneyOff,
                    gradientColors = listOf(CoralExpense, CoralDeep),
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    title = "All-Time Expenses",
                    value = Formatters.currency(data.metrics.totalExpenses, sym),
                    icon = Icons.Rounded.MoneyOff,
                    gradientColors = listOf(Color(0xFFF97316), Color(0xFFEA580C)),
                    subtitle = "${data.expenses.size} items",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search expenses...",
                testTag = "expenses_search_input"
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.MoneyOff,
                    title = "No Expenses Recorded",
                    subtitle = "Tap + to log shop rent, electricity, salary, maintenance, or other expenses.",
                    actionLabel = "Add Expense",
                    onAction = {
                        editingExpense = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filtered, key = { it.id }) { exp ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingExpense = exp
                                    showEditor = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.category, fontWeight = FontWeight.Bold)
                                    Text(
                                        exp.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(
                                            label = exp.methodEnum.label,
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            Formatters.date(exp.expenseDateMillis, dateFmt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        Formatters.currency(exp.amount, sym),
                                        fontWeight = FontWeight.Bold,
                                        color = CoralDeep
                                    )
                                    Row {
                                        IconButton(onClick = {
                                            editingExpense = exp
                                            showEditor = true
                                        }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Expense", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { deletingExpense = exp }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Expense", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ExpenseEditorDialog(
            initial = editingExpense,
            currencySymbol = sym,
            dateFormat = dateFmt,
            isBusy = isBusy,
            onDismiss = { showEditor = false },
            onSave = { exp ->
                onSaveExpense(exp) { showEditor = false }
            }
        )
    }

    deletingExpense?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Expense",
            message = "Delete expense \"${target.description}\" (${Formatters.currency(target.amount, sym)})? Net profit will recalculate automatically.",
            onConfirm = {
                onDeleteExpense(target.id)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExpenseEditorDialog(
    initial: Expense?,
    currencySymbol: String,
    dateFormat: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: DEFAULT_EXPENSE_CATEGORIES.first()) }
    var catExpanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var amountStr by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var method by remember { mutableStateOf(initial?.methodEnum ?: PaymentMethod.CASH) }
    var dateMillis by remember { mutableLongStateOf(initial?.expenseDateMillis ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Expense" else "Edit Expense", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = !catExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        DEFAULT_EXPENSE_CATEGORIES.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                LabeledInputField(
                    value = description,
                    onValueChange = { description = it; errorText = null },
                    label = "Description *",
                    testTag = "expense_description_input"
                )
                LabeledInputField(
                    value = amountStr,
                    onValueChange = { amountStr = it; errorText = null },
                    label = "Amount ($currencySymbol) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "expense_amount_input"
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                    Text("  Date: ${Formatters.date(dateMillis, dateFormat)}")
                }

                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    when {
                        category.isBlank() -> errorText = "Category is required."
                        description.isBlank() -> errorText = "Description is required."
                        amt == null || amt <= 0.0 -> errorText = "Amount must be greater than zero."
                        else -> onSave(
                            Expense(
                                id = initial?.id ?: "",
                                userId = initial?.userId ?: "",
                                category = category.trim(),
                                description = description.trim(),
                                amount = amt,
                                paymentMethod = method.name,
                                expenseDateMillis = dateMillis
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
