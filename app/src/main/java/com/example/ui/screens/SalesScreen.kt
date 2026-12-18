package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.firebase.CartLineDraft
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SearchField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.util.Formatters
import com.example.viewmodel.ShopData
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun SalesScreen(
    data: ShopData,
    isBusy: Boolean,
    initialTab: Int = 0,
    onCreateSale: (
        customer: Customer?,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onSuccess: (Sale) -> Unit
    ) -> Unit,
    onUpdateSale: (
        originalSale: Sale,
        updatedLines: List<CartLineDraft>,
        discount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteSale: (Sale) -> Unit,
    onOpenInvoice: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("New Sale") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Sales & Invoices (${data.sales.size})") }
            )
        }

        if (selectedTab == 0) {
            PosNewSaleTab(
                data = data,
                isBusy = isBusy,
                onCreateSale = onCreateSale
            )
        } else {
            SalesHistoryTab(
                data = data,
                isBusy = isBusy,
                onOpenInvoice = onOpenInvoice,
                onUpdateSale = onUpdateSale,
                onDeleteSale = onDeleteSale
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PosNewSaleTab(
    data: ShopData,
    isBusy: Boolean,
    onCreateSale: (
        customer: Customer?,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onSuccess: (Sale) -> Unit
    ) -> Unit
) {
    val sym = data.settings.currencySymbol
    var searchQuery by remember { mutableStateOf("") }
    val cartQuantities = remember { mutableStateMapOf<String, Long>() }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerExpanded by remember { mutableStateOf(false) }
    var discountStr by remember { mutableStateOf("") }
    var applyTax by remember(data.settings.taxEnabled) { mutableStateOf(data.settings.taxEnabled) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var paymentMode by remember { mutableStateOf("FULL") } // FULL, PARTIAL, PENDING
    var paidAmountStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cartLines = remember(data.products, cartQuantities.toMap()) {
        data.products.mapNotNull { product ->
            val qty = cartQuantities[product.id] ?: 0L
            if (qty > 0L) CartLineDraft(product = product, quantity = qty, unitPrice = product.sellingPrice)
            else null
        }
    }

    val subtotal = cartLines.sumOf { it.unitPrice * it.quantity }
    val discount = (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val netAfterDiscount = (subtotal - discount).coerceAtLeast(0.0)
    val taxAmount = if (applyTax && data.settings.taxRatePercent > 0.0) {
        ((netAfterDiscount * data.settings.taxRatePercent / 100.0) * 100.0).roundToLong() / 100.0
    } else 0.0
    val totalAmount = ((netAfterDiscount + taxAmount) * 100.0).roundToLong() / 100.0

    LaunchedEffect(totalAmount, paymentMode) {
        when (paymentMode) {
            "FULL" -> paidAmountStr = if (totalAmount > 0.0) totalAmount.toString() else "0"
            "PENDING" -> paidAmountStr = "0"
        }
    }

    val paidAmount = when (paymentMode) {
        "FULL" -> totalAmount
        "PENDING" -> 0.0
        else -> (paidAmountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalAmount)
    }
    val remainingBalance = max(0.0, ((totalAmount - paidAmount) * 100.0).roundToLong() / 100.0)

    val filteredProducts = remember(data.products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        data.products.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search products to add...",
                testTag = "pos_search_input"
            )
        }

        if (filteredProducts.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.PointOfSale,
                    title = "No Products Available",
                    subtitle = "Add products with stock first before creating a sale."
                )
            }
        } else {
            items(filteredProducts, key = { it.id }) { prod ->
                val qtyInCart = cartQuantities[prod.id] ?: 0L
                val outOfStock = prod.stockQty <= 0L
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (qtyInCart > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (qtyInCart > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProductThumbnail(prod.imageBase64, prod.name, size = 48.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Formatters.currency(prod.sellingPrice, sym)} • Stock: ${prod.stockQty}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (outOfStock) CoralDeep else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (qtyInCart > 0L) {
                                Text(
                                    "Line: ${Formatters.currency(prod.sellingPrice * qtyInCart, sym)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (outOfStock) {
                            StatusBadge("Out", CoralContainerLight, CoralDeep)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (qtyInCart > 1L) cartQuantities[prod.id] = qtyInCart - 1L
                                        else cartQuantities.remove(prod.id)
                                        errorMessage = null
                                    },
                                    enabled = qtyInCart > 0L
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                }
                                Text(
                                    text = qtyInCart.toString(),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = {
                                        if (qtyInCart < prod.stockQty) {
                                            cartQuantities[prod.id] = qtyInCart + 1L
                                            errorMessage = null
                                        } else {
                                            errorMessage = "Only ${prod.stockQty} units available for ${prod.name}."
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Checkout Card
        if (cartLines.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Checkout & Billing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        // Customer Selector
                        ExposedDropdownMenuBox(
                            expanded = customerExpanded,
                            onExpandedChange = { customerExpanded = !customerExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedCustomer?.name ?: "Walk-in Customer",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Customer") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = customerExpanded,
                                onDismissRequest = { customerExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Walk-in Customer") },
                                    onClick = {
                                        selectedCustomer = null
                                        if (paymentMode != "FULL") paymentMode = "FULL"
                                        customerExpanded = false
                                    }
                                )
                                data.customers.forEach { cust ->
                                    DropdownMenuItem(
                                        text = { Text("${cust.name} (${cust.phone.ifBlank { "No phone" }})") },
                                        onClick = {
                                            selectedCustomer = cust
                                            customerExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LabeledInputField(
                                value = discountStr,
                                onValueChange = { discountStr = it; errorMessage = null },
                                label = "Discount ($sym)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                testTag = "pos_discount_input"
                            )
                            if (data.settings.taxRatePercent > 0.0) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Tax ${data.settings.taxRatePercent}%", style = MaterialTheme.typography.labelSmall)
                                    Switch(checked = applyTax, onCheckedChange = { applyTax = it })
                                }
                            }
                        }

                        Text("Payment Method", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = paymentMethod == method,
                                    onClick = { paymentMethod = method },
                                    leadingIcon = {
                                        Icon(
                                            when (method) {
                                                PaymentMethod.CASH -> Icons.Rounded.Payments
                                                PaymentMethod.CARD -> Icons.Rounded.CreditCard
                                                PaymentMethod.OTHER -> Icons.Rounded.ShoppingCartCheckout
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(method.label) }
                                )
                            }
                        }

                        Text("Payment Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("FULL" to "Full Pay", "PARTIAL" to "Partial", "PENDING" to "Pending").forEach { (key, label) ->
                                FilterChip(
                                    selected = paymentMode == key,
                                    onClick = {
                                        if (key != "FULL" && selectedCustomer == null) {
                                            errorMessage = "Select a registered customer for partial or pending payments."
                                        } else {
                                            paymentMode = key
                                            errorMessage = null
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (paymentMode == "PARTIAL") {
                            LabeledInputField(
                                value = paidAmountStr,
                                onValueChange = { paidAmountStr = it; errorMessage = null },
                                label = "Paid Amount ($sym)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                testTag = "pos_paid_amount_input"
                            )
                        }

                        LabeledInputField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = "Notes (optional)"
                        )

                        // Totals Box
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SummaryRow("Subtotal", Formatters.currency(subtotal, sym))
                                if (discount > 0.0) SummaryRow("Discount", "- ${Formatters.currency(discount, sym)}")
                                if (taxAmount > 0.0) SummaryRow("Tax", Formatters.currency(taxAmount, sym))
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                SummaryRow("Total Amount", Formatters.currency(totalAmount, sym), bold = true)
                                SummaryRow("Paid Now", Formatters.currency(paidAmount, sym))
                                if (remainingBalance > 0.01) {
                                    SummaryRow("Remaining Balance", Formatters.currency(remainingBalance, sym), highlightColor = CoralDeep)
                                }
                            }
                        }

                        if (errorMessage != null) {
                            Text(errorMessage ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            enabled = !isBusy,
                            onClick = {
                                if (selectedCustomer == null && remainingBalance > 0.01) {
                                    errorMessage = "Select a customer to leave a remaining balance."
                                } else {
                                    onCreateSale(
                                        selectedCustomer,
                                        cartLines,
                                        discount,
                                        applyTax,
                                        data.settings.taxRatePercent,
                                        paidAmount,
                                        paymentMethod,
                                        notes
                                    ) {
                                        cartQuantities.clear()
                                        discountStr = ""
                                        paidAmountStr = ""
                                        notes = ""
                                        paymentMode = "FULL"
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("complete_sale_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (isBusy) "Processing..." else "Complete Sale (${Formatters.currency(totalAmount, sym)})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold || highlightColor != null) FontWeight.Bold else FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SalesHistoryTab(
    data: ShopData,
    isBusy: Boolean,
    onOpenInvoice: (String) -> Unit,
    onUpdateSale: (Sale, List<CartLineDraft>, Double, Double, PaymentMethod, String, () -> Unit) -> Unit,
    onDeleteSale: (Sale) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var editingSale by remember { mutableStateOf<Sale?>(null) }
    var deletingSale by remember { mutableStateOf<Sale?>(null) }

    val filtered = remember(data.sales, query, statusFilter) {
        val q = query.trim().lowercase()
        data.sales.filter { s ->
            val matchesQ = q.isEmpty() ||
                s.invoiceNumber.lowercase().contains(q) ||
                s.customerName.lowercase().contains(q)
            val matchesSt = statusFilter == "All" || s.statusEnum.label.equals(statusFilter, ignoreCase = true)
            matchesQ && matchesSt
        }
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
            placeholder = "Search invoice # or customer...",
            testTag = "sales_search_input"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Paid", "Partial", "Pending").forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ReceiptLong,
                title = "No Sales Invoices",
                subtitle = "Completed sales and invoices will appear here."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(filtered, key = { it.id }) { sale ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenInvoice(sale.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sale.invoiceNumber} • ${sale.customerName}", fontWeight = FontWeight.Bold)
                                    Text(
                                        "${sale.items.sumOf { it.quantity }} items • ${sale.methodEnum.label} • ${Formatters.dateTime(sale.saleDateMillis, dateFmt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = sale.statusEnum.label,
                                    containerColor = when (sale.statusEnum) {
                                        PaymentStatus.PAID -> EmeraldContainerLight
                                        PaymentStatus.PARTIAL -> AmberContainerLight
                                        PaymentStatus.PENDING -> CoralContainerLight
                                    },
                                    contentColor = when (sale.statusEnum) {
                                        PaymentStatus.PAID -> EmeraldDeep
                                        PaymentStatus.PARTIAL -> AmberDeep
                                        PaymentStatus.PENDING -> CoralDeep
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        "Total: ${Formatters.currency(sale.totalAmount, sym)}",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (sale.remainingBalance > 0.01) {
                                        Text(
                                            "Due: ${Formatters.currency(sale.remainingBalance, sym)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoralDeep
                                        )
                                    }
                                }
                                Row {
                                    OutlinedButton(onClick = { onOpenInvoice(sale.id) }) {
                                        Text("Invoice")
                                    }
                                    IconButton(onClick = { editingSale = sale }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Sale", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { deletingSale = sale }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Sale", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSale?.let { sale ->
        EditSaleDialog(
            sale = sale,
            products = data.products,
            currencySymbol = sym,
            isBusy = isBusy,
            onDismiss = { editingSale = null },
            onSave = { lines, disc, paid, method, notes ->
                onUpdateSale(sale, lines, disc, paid, method, notes) {
                    editingSale = null
                }
            }
        )
    }

    deletingSale?.let { sale ->
        ConfirmDeleteDialog(
            title = "Delete Invoice ${sale.invoiceNumber}",
            message = "Deleting this invoice will restore sold stock back to inventory and adjust customer balance.",
            onConfirm = {
                onDeleteSale(sale)
                deletingSale = null
            },
            onDismiss = { deletingSale = null }
        )
    }
}

@Composable
private fun EditSaleDialog(
    sale: Sale,
    products: List<Product>,
    currencySymbol: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<CartLineDraft>, Double, Double, PaymentMethod, String) -> Unit
) {
    val qtyMap = remember(sale) {
        mutableStateMapOf<String, Long>().apply {
            sale.items.forEach { put(it.productId, it.quantity) }
        }
    }
    var discountStr by remember { mutableStateOf(sale.discount.toString()) }
    var paidStr by remember { mutableStateOf(sale.paidAmount.toString()) }
    var method by remember { mutableStateOf(sale.methodEnum) }
    var notes by remember { mutableStateOf(sale.notes) }
    var err by remember { mutableStateOf<String?>(null) }

    val lineDrafts = sale.items.mapNotNull { orig ->
        val q = qtyMap[orig.productId] ?: 0L
        if (q > 0L) {
            val prod = products.firstOrNull { it.id == orig.productId } ?: Product(
                id = orig.productId,
                name = orig.productName,
                sku = orig.sku,
                purchasePrice = orig.purchasePrice,
                sellingPrice = orig.unitPrice
            )
            CartLineDraft(prod, q, orig.unitPrice)
        } else null
    }
    val sub = lineDrafts.sumOf { it.unitPrice * it.quantity }
    val disc = (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, sub)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${sale.invoiceNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                sale.items.forEach { item ->
                    val q = qtyMap[item.productId] ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Formatters.currency(item.unitPrice, currencySymbol), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (q > 1L) qtyMap[item.productId] = q - 1L }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                            }
                            Text(q.toString(), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { qtyMap[item.productId] = q + 1L }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase")
                            }
                        }
                    }
                }
                LabeledInputField(
                    value = discountStr,
                    onValueChange = { discountStr = it; err = null },
                    label = "Discount ($currencySymbol)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                LabeledInputField(
                    value = paidStr,
                    onValueChange = { paidStr = it; err = null },
                    label = "Paid Amount ($currencySymbol)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                LabeledInputField(value = notes, onValueChange = { notes = it }, label = "Notes")
                Text("New Subtotal: ${Formatters.currency(sub - disc, currencySymbol)}", fontWeight = FontWeight.Bold)
                if (err != null) {
                    Text(err ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val paid = paidStr.toDoubleOrNull()
                    val discount = discountStr.toDoubleOrNull() ?: 0.0
                    when {
                        lineDrafts.isEmpty() -> err = "Keep at least one item."
                        discount < 0.0 -> err = "Discount cannot be negative."
                        paid == null || paid < 0.0 -> err = "Enter a valid paid amount."
                        else -> onSave(lineDrafts, discount, paid, method, notes)
                    }
                }
            ) {
                Text(if (isBusy) "Saving..." else "Update Invoice")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
