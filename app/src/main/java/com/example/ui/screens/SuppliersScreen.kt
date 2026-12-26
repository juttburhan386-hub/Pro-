package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.firebase.PurchaseLineDraft
import com.example.data.model.PartyType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.Purchase
import com.example.data.model.Supplier
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.SearchField
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.util.Formatters
import com.example.viewmodel.ShopData

@Composable
fun SuppliersScreen(
    data: ShopData,
    isBusy: Boolean,
    onSaveSupplier: (Supplier, () -> Unit) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onCreatePurchase: (Supplier, List<PurchaseLineDraft>, Double, PaymentMethod, String, () -> Unit) -> Unit,
    onRecordSupplierPayment: (Supplier, Purchase?, Double, PaymentMethod, String, () -> Unit) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var deletingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var purchaseSupplier by remember { mutableStateOf<Supplier?>(null) }
    var detailSupplier by remember { mutableStateOf<Supplier?>(null) }
    var paySupplier by remember { mutableStateOf<Supplier?>(null) }

    val filtered = remember(data.suppliers, query) {
        val q = query.trim().lowercase()
        data.suppliers.filter {
            q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.contactNumber.lowercase().contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSupplier = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_supplier_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Supplier")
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

            StatKpiCard(
                title = "Total Supplier Payables Due",
                value = Formatters.currency(data.metrics.pendingSupplierPayables, sym),
                icon = Icons.Rounded.LocalShipping,
                gradientColors = listOf(AmberDue, AmberDeep),
                subtitle = "${data.suppliers.size} suppliers",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search suppliers...",
                testTag = "suppliers_search_input"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.LocalShipping,
                    title = "No Suppliers Added",
                    subtitle = "Add wholesale suppliers to record stock purchases and track payables.",
                    actionLabel = "Add Supplier",
                    onAction = {
                        editingSupplier = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filtered, key = { it.id }) { sup ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailSupplier = sup }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sup.name, fontWeight = FontWeight.Bold)
                                        if (sup.contactNumber.isNotBlank()) {
                                            Text(sup.contactNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (sup.address.isNotBlank()) {
                                            Text(sup.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingSupplier = sup
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Supplier", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { deletingSupplier = sup }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Supplier", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Total Purchased", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(Formatters.currency(sup.totalPurchaseAmount, sym), fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Pending Payment", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        StatusBadge(
                                            label = Formatters.currency(sup.pendingPayment, sym),
                                            containerColor = if (sup.pendingPayment > 0.01) CoralContainerLight else EmeraldContainerLight,
                                            contentColor = if (sup.pendingPayment > 0.01) CoralDeep else EmeraldDeep
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { purchaseSupplier = sup },
                                        enabled = data.products.isNotEmpty(),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).testTag("record_purchase_button")
                                    ) {
                                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("New Purchase")
                                    }
                                    if (sup.pendingPayment > 0.01) {
                                        OutlinedButton(
                                            onClick = { paySupplier = sup },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Pay Due")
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
        SupplierEditorDialog(
            initial = editingSupplier,
            isBusy = isBusy,
            onDismiss = { showEditor = false },
            onSave = { sup -> onSaveSupplier(sup) { showEditor = false } }
        )
    }

    deletingSupplier?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Supplier",
            message = "Delete \"${target.name}\"?",
            onConfirm = {
                onDeleteSupplier(target.id)
                deletingSupplier = null
            },
            onDismiss = { deletingSupplier = null }
        )
    }

    purchaseSupplier?.let { sup ->
        SupplierPurchaseDialog(
            supplier = sup,
            products = data.products,
            currencySymbol = sym,
            isBusy = isBusy,
            onDismiss = { purchaseSupplier = null },
            onSubmit = { lines, paid, method, notes ->
                onCreatePurchase(sup, lines, paid, method, notes) {
                    purchaseSupplier = null
                }
            }
        )
    }

    detailSupplier?.let { sup ->
        val latest = data.suppliers.firstOrNull { it.id == sup.id } ?: sup
        val supPurchases = data.purchases.filter { it.supplierId == sup.id }
        val supPayments = data.payments.filter { it.partyTypeEnum == PartyType.SUPPLIER && it.partyId == sup.id }
        val purchasedProducts = supPurchases.flatMap { it.items }.map { it.productName }.distinct()

        AlertDialog(
            onDismissRequest = { detailSupplier = null },
            title = { Text(latest.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Contact: ${latest.contactNumber.ifBlank { "—" }}")
                    Text("Address: ${latest.address.ifBlank { "—" }}")
                    Text(
                        "Purchased: ${Formatters.currency(latest.totalPurchaseAmount, sym)} • Paid: ${Formatters.currency(latest.totalPaid, sym)} • Pending: ${Formatters.currency(latest.pendingPayment, sym)}",
                        fontWeight = FontWeight.SemiBold,
                        color = if (latest.pendingPayment > 0.01) CoralDeep else EmeraldDeep
                    )
                    if (purchasedProducts.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Supplied Products", fontWeight = FontWeight.Bold)
                        Text(purchasedProducts.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text("Purchase History (${supPurchases.size})", fontWeight = FontWeight.Bold)
                    if (supPurchases.isEmpty()) {
                        Text("No purchase orders yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        supPurchases.forEach { po ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${po.referenceNumber} (${Formatters.date(po.purchaseDateMillis, dateFmt)})", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.currency(po.totalAmount, sym), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Payments (${supPayments.size})", fontWeight = FontWeight.Bold)
                    if (supPayments.isEmpty()) {
                        Text("No payments recorded.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        supPayments.forEach { p ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${p.methodEnum.label} • ${Formatters.date(p.paymentDateMillis, dateFmt)}", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.currency(p.amount, sym), color = EmeraldDeep, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailSupplier = null }) { Text("Close") }
            }
        )
    }

    paySupplier?.let { sup ->
        RecordPaymentDialog(
            title = "Pay Supplier — ${sup.name}",
            subtitle = "Pending Balance: ${Formatters.currency(sup.pendingPayment, sym)}",
            maxAmount = sup.pendingPayment,
            currencySymbol = sym,
            isBusy = isBusy,
            onDismiss = { paySupplier = null },
            onSubmit = { amt, method, notes ->
                onRecordSupplierPayment(sup, null, amt, method, notes) { paySupplier = null }
            }
        )
    }
}

@Composable
private fun SupplierEditorDialog(
    initial: Supplier?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var contact by remember { mutableStateOf(initial?.contactNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Supplier" else "Edit Supplier", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledInputField(
                    value = name,
                    onValueChange = { name = it; err = null },
                    label = "Supplier Name *",
                    testTag = "supplier_name_input"
                )
                LabeledInputField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = "Contact Number",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    testTag = "supplier_contact_input"
                )
                LabeledInputField(
                    value = address,
                    onValueChange = { address = it },
                    label = "Address",
                    singleLine = false
                )
                if (err != null) {
                    Text(err ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    if (name.isBlank()) err = "Supplier name is required."
                    else onSave(
                        Supplier(
                            id = initial?.id ?: "",
                            userId = initial?.userId ?: "",
                            name = name.trim(),
                            contactNumber = contact.trim(),
                            address = address.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_supplier_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupplierPurchaseDialog(
    supplier: Supplier,
    products: List<Product>,
    currencySymbol: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (List<PurchaseLineDraft>, Double, PaymentMethod, String) -> Unit
) {
    val qtyMap = remember { mutableStateMapOf<String, Long>() }
    var paidStr by remember { mutableStateOf("0") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    val lines = products.mapNotNull { prod ->
        val q = qtyMap[prod.id] ?: 0L
        if (q > 0L) PurchaseLineDraft(prod, q, prod.purchasePrice) else null
    }
    val total = lines.sumOf { it.unitCost * it.quantity }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Purchase from ${supplier.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Select products & quantities to restock:", style = MaterialTheme.typography.labelMedium)
                products.forEach { prod ->
                    val q = qtyMap[prod.id] ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Cost: ${Formatters.currency(prod.purchasePrice, currencySymbol)} • Stock: ${prod.stockQty}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                if (q > 1L) qtyMap[prod.id] = q - 1L else qtyMap.remove(prod.id)
                            }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                            }
                            Text(q.toString(), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { qtyMap[prod.id] = q + 1L; err = null }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase")
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Total Purchase: ${Formatters.currency(total, currencySymbol)}", fontWeight = FontWeight.Bold)
                LabeledInputField(
                    value = paidStr,
                    onValueChange = { paidStr = it; err = null },
                    label = "Paid Now ($currencySymbol)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                LabeledInputField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
                if (err != null) {
                    Text(err ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val paid = paidStr.toDoubleOrNull() ?: 0.0
                    when {
                        lines.isEmpty() -> err = "Add at least one product."
                        paid < 0.0 -> err = "Paid amount cannot be negative."
                        else -> onSubmit(lines, paid.coerceAtMost(total), method, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_supplier_purchase_button")
            ) {
                Text(if (isBusy) "Recording..." else "Record Purchase")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
