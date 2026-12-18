package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SearchField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.util.Formatters
import com.example.viewmodel.ShopData

private enum class SearchTypeFilter(val label: String) {
    ALL("All"),
    PRODUCTS("Products"),
    SALES("Sales"),
    CUSTOMERS("Customers"),
    SUPPLIERS("Suppliers"),
    EXPENSES("Expenses")
}

private enum class SearchDateFilter(val label: String) {
    ALL("Any Date"),
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    CUSTOM("Custom Range")
}

private sealed class SearchResultItem {
    abstract val key: String
    abstract val title: String
    abstract val subtitle: String
    abstract val trailingValue: String
    abstract val badgeText: String
    abstract val badgeContainer: Color
    abstract val badgeContent: Color
    abstract val icon: ImageVector

    data class ProductHit(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val trailingValue: String,
        override val badgeText: String,
        override val badgeContainer: Color,
        override val badgeContent: Color,
        override val icon: ImageVector = Icons.Rounded.Inventory2
    ) : SearchResultItem()

    data class SaleHit(
        val saleId: String,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val trailingValue: String,
        override val badgeText: String,
        override val badgeContainer: Color,
        override val badgeContent: Color,
        override val icon: ImageVector = Icons.Rounded.ReceiptLong
    ) : SearchResultItem()

    data class CustomerHit(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val trailingValue: String,
        override val badgeText: String,
        override val badgeContainer: Color,
        override val badgeContent: Color,
        override val icon: ImageVector = Icons.Rounded.Groups
    ) : SearchResultItem()

    data class SupplierHit(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val trailingValue: String,
        override val badgeText: String,
        override val badgeContainer: Color,
        override val badgeContent: Color,
        override val icon: ImageVector = Icons.Rounded.LocalShipping
    ) : SearchResultItem()

    data class ExpenseHit(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val trailingValue: String,
        override val badgeText: String,
        override val badgeContainer: Color,
        override val badgeContent: Color,
        override val icon: ImageVector = Icons.Rounded.MoneyOff
    ) : SearchResultItem()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    data: ShopData,
    onBack: () -> Unit,
    onOpenInvoice: (String) -> Unit,
    onNavigateProducts: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigateSuppliers: () -> Unit,
    onNavigateExpenses: () -> Unit
) {
    BackHandler { onBack() }

    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat

    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(SearchTypeFilter.ALL) }
    var categoryFilter by remember { mutableStateOf("All") }
    var paymentFilter by remember { mutableStateOf("All") }
    var stockFilter by remember { mutableStateOf("All") }
    var dateFilter by remember { mutableStateOf(SearchDateFilter.ALL) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val allCategories = remember(data.products, data.expenses) {
        listOf("All") + (data.products.map { it.category } + data.expenses.map { it.category })
            .distinct()
            .sorted()
    }

    val (dateStart, dateEnd) = remember(dateFilter, customStartMillis, customEndMillis) {
        val now = System.currentTimeMillis()
        when (dateFilter) {
            SearchDateFilter.ALL -> null to null
            SearchDateFilter.TODAY -> Formatters.startOfTodayMillis(now) to now
            SearchDateFilter.WEEK -> Formatters.startOfWeekMillis(now) to now
            SearchDateFilter.MONTH -> Formatters.startOfMonthMillis(now) to now
            SearchDateFilter.CUSTOM -> customStartMillis to customEndMillis
        }
    }

    val results = remember(
        data,
        query,
        typeFilter,
        categoryFilter,
        paymentFilter,
        stockFilter,
        dateStart,
        dateEnd
    ) {
        val q = query.trim().lowercase()
        val list = mutableListOf<SearchResultItem>()

        if (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.PRODUCTS) {
            data.products.filter { p ->
                val matchQ = q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.category.lowercase().contains(q) ||
                    p.description.lowercase().contains(q)
                val matchCat = categoryFilter == "All" || p.category.equals(categoryFilter, ignoreCase = true)
                val matchStock = when (stockFilter) {
                    "In Stock" -> !p.lowStock && !p.outOfStock
                    "Low Stock" -> p.lowStock
                    "Out of Stock" -> p.outOfStock
                    else -> true
                }
                matchQ && matchCat && matchStock
            }.forEach { p ->
                val (bg, fg, label) = when {
                    p.outOfStock -> Triple(CoralContainerLight, CoralDeep, "Out of Stock")
                    p.lowStock -> Triple(AmberContainerLight, AmberDeep, "Low (${p.stockQty})")
                    else -> Triple(EmeraldContainerLight, EmeraldDeep, "Stock: ${p.stockQty}")
                }
                list.add(
                    SearchResultItem.ProductHit(
                        key = "prod_${p.id}",
                        title = p.name,
                        subtitle = "Product • SKU: ${p.sku} • ${p.category}",
                        trailingValue = Formatters.currency(p.sellingPrice, sym),
                        badgeText = label,
                        badgeContainer = bg,
                        badgeContent = fg
                    )
                )
            }
        }

        if (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.SALES) {
            data.sales.filter { s ->
                val matchQ = q.isEmpty() ||
                    s.invoiceNumber.lowercase().contains(q) ||
                    s.customerName.lowercase().contains(q) ||
                    s.items.any { it.productName.lowercase().contains(q) }
                val matchPay = paymentFilter == "All" || s.statusEnum.label.equals(paymentFilter, ignoreCase = true)
                val matchDate = (dateStart == null || s.saleDateMillis >= dateStart) &&
                    (dateEnd == null || s.saleDateMillis <= dateEnd)
                matchQ && matchPay && matchDate
            }.forEach { s ->
                val (bg, fg) = when (s.statusEnum) {
                    PaymentStatus.PAID -> EmeraldContainerLight to EmeraldDeep
                    PaymentStatus.PARTIAL -> AmberContainerLight to AmberDeep
                    PaymentStatus.PENDING -> CoralContainerLight to CoralDeep
                }
                list.add(
                    SearchResultItem.SaleHit(
                        saleId = s.id,
                        key = "sale_${s.id}",
                        title = "${s.invoiceNumber} — ${s.customerName}",
                        subtitle = "Sale • ${Formatters.dateTime(s.saleDateMillis, dateFmt)} • ${s.items.size} items",
                        trailingValue = Formatters.currency(s.totalAmount, sym),
                        badgeText = s.statusEnum.label,
                        badgeContainer = bg,
                        badgeContent = fg
                    )
                )
            }
        }

        if (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.CUSTOMERS) {
            data.customers.filter { c ->
                val matchQ = q.isEmpty() ||
                    c.name.lowercase().contains(q) ||
                    c.phone.lowercase().contains(q) ||
                    c.address.lowercase().contains(q)
                val matchPay = when (paymentFilter) {
                    "Pending" -> c.outstandingBalance > 0.01
                    "Paid" -> c.outstandingBalance <= 0.01
                    else -> true
                }
                matchQ && matchPay
            }.forEach { c ->
                val hasDue = c.outstandingBalance > 0.01
                list.add(
                    SearchResultItem.CustomerHit(
                        key = "cust_${c.id}",
                        title = c.name,
                        subtitle = "Customer • ${c.phone.ifBlank { "No phone" }}",
                        trailingValue = Formatters.currency(c.totalPurchases, sym),
                        badgeText = if (hasDue) "Due ${Formatters.currency(c.outstandingBalance, sym)}" else "Settled",
                        badgeContainer = if (hasDue) CoralContainerLight else EmeraldContainerLight,
                        badgeContent = if (hasDue) CoralDeep else EmeraldDeep
                    )
                )
            }
        }

        if (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.SUPPLIERS) {
            data.suppliers.filter { s ->
                val matchQ = q.isEmpty() ||
                    s.name.lowercase().contains(q) ||
                    s.contactNumber.lowercase().contains(q) ||
                    s.address.lowercase().contains(q)
                val matchPay = when (paymentFilter) {
                    "Pending" -> s.pendingPayment > 0.01
                    "Paid" -> s.pendingPayment <= 0.01
                    else -> true
                }
                matchQ && matchPay
            }.forEach { s ->
                val hasDue = s.pendingPayment > 0.01
                list.add(
                    SearchResultItem.SupplierHit(
                        key = "supp_${s.id}",
                        title = s.name,
                        subtitle = "Supplier • ${s.contactNumber.ifBlank { "No phone" }}",
                        trailingValue = Formatters.currency(s.totalPurchaseAmount, sym),
                        badgeText = if (hasDue) "Payable ${Formatters.currency(s.pendingPayment, sym)}" else "Settled",
                        badgeContainer = if (hasDue) AmberContainerLight else EmeraldContainerLight,
                        badgeContent = if (hasDue) AmberDeep else EmeraldDeep
                    )
                )
            }
        }

        if (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.EXPENSES) {
            data.expenses.filter { e ->
                val matchQ = q.isEmpty() ||
                    e.category.lowercase().contains(q) ||
                    e.description.lowercase().contains(q)
                val matchCat = categoryFilter == "All" || e.category.equals(categoryFilter, ignoreCase = true)
                val matchDate = (dateStart == null || e.expenseDateMillis >= dateStart) &&
                    (dateEnd == null || e.expenseDateMillis <= dateEnd)
                matchQ && matchCat && matchDate
            }.forEach { e ->
                list.add(
                    SearchResultItem.ExpenseHit(
                        key = "exp_${e.id}",
                        title = e.category,
                        subtitle = "Expense • ${e.description} • ${Formatters.date(e.expenseDateMillis, dateFmt)}",
                        trailingValue = Formatters.currency(e.amount, sym),
                        badgeText = e.methodEnum.label,
                        badgeContainer = CoralContainerLight,
                        badgeContent = CoralDeep
                    )
                )
            }
        }
        list
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        SearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search products, invoices, customers, expenses...",
            testTag = "global_search_input"
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Transaction / Entity Type Filter
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchTypeFilter.entries.forEach { t ->
                FilterChip(
                    selected = typeFilter == t,
                    onClick = { typeFilter = t },
                    label = { Text(t.label) }
                )
            }
        }

        // Date Filter
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchDateFilter.entries.forEach { df ->
                FilterChip(
                    selected = dateFilter == df,
                    onClick = {
                        if (df == SearchDateFilter.CUSTOM) {
                            showDatePicker = true
                        } else {
                            dateFilter = df
                        }
                    },
                    leadingIcon = if (df == SearchDateFilter.CUSTOM) {
                        { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) }
                    } else null,
                    label = { Text(df.label) }
                )
            }
        }

        // Secondary Filters (Payment Status, Stock Status, Categories)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Paid", "Partial", "Pending").forEach { ps ->
                FilterChip(
                    selected = paymentFilter == ps,
                    onClick = { paymentFilter = ps },
                    label = { Text(if (ps == "All") "Pay: All" else ps) }
                )
            }
            listOf("In Stock", "Low Stock", "Out of Stock").forEach { ss ->
                FilterChip(
                    selected = stockFilter == ss,
                    onClick = { stockFilter = if (stockFilter == ss) "All" else ss },
                    label = { Text(ss) }
                )
            }
            if (allCategories.size > 1) {
                allCategories.drop(1).forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) "All" else cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${results.size} matching record(s)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (results.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = "No Matching Results",
                        subtitle = "Try clearing filters or searching by product name, SKU, customer, or invoice number."
                    )
                }
            } else {
                items(results, key = { it.key }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (item) {
                                    is SearchResultItem.SaleHit -> onOpenInvoice(item.saleId)
                                    is SearchResultItem.ProductHit -> onNavigateProducts()
                                    is SearchResultItem.CustomerHit -> onNavigateCustomers()
                                    is SearchResultItem.SupplierHit -> onNavigateSuppliers()
                                    is SearchResultItem.ExpenseHit -> onNavigateExpenses()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(item.trailingValue, fontWeight = FontWeight.Bold)
                                StatusBadge(
                                    label = item.badgeText,
                                    containerColor = item.badgeContainer,
                                    contentColor = item.badgeContent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        customStartMillis = state.selectedStartDateMillis
                        customEndMillis = state.selectedEndDateMillis?.plus(86_399_999L)
                        dateFilter = SearchDateFilter.CUSTOM
                        showDatePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(420.dp))
        }
    }
}
