package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Customer
import com.example.data.model.PartyType
import com.example.data.model.PaymentMethod
import com.example.data.model.Sale
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.SearchField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.util.Formatters
import com.example.viewmodel.ShopData

@Composable
fun CustomersScreen(
    data: ShopData,
    isBusy: Boolean,
    onSaveCustomer: (Customer, () -> Unit) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onRecordPayment: (Customer, Sale?, Double, PaymentMethod, String, () -> Unit) -> Unit,
    onOpenInvoice: (String) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var query by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var deletingCustomer by remember { mutableStateOf<Customer?>(null) }
    var detailCustomer by remember { mutableStateOf<Customer?>(null) }
    var payingCustomer by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(data.customers, query) {
        val q = query.trim().lowercase()
        data.customers.filter {
            q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Customer")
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
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search customers by name or phone...",
                testTag = "customers_search_input"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Groups,
                    title = "No Customers Yet",
                    subtitle = "Add regular customers to track purchase history and credit balances.",
                    actionLabel = "Add Customer",
                    onAction = {
                        editingCustomer = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filtered, key = { it.id }) { cust ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailCustomer = cust }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                cust.name.take(1).uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, fontWeight = FontWeight.Bold)
                                        if (cust.phone.isNotBlank()) {
                                            Text(cust.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (cust.address.isNotBlank()) {
                                            Text(cust.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingCustomer = cust
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Customer", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { deletingCustomer = cust }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Customer", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Total Purchases", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(Formatters.currency(cust.totalPurchases, sym), fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Total Paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(Formatters.currency(cust.totalPaid, sym), fontWeight = FontWeight.SemiBold, color = EmeraldDeep)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        StatusBadge(
                                            label = Formatters.currency(cust.outstandingBalance, sym),
                                            containerColor = if (cust.outstandingBalance > 0.01) CoralContainerLight else EmeraldContainerLight,
                                            contentColor = if (cust.outstandingBalance > 0.01) CoralDeep else EmeraldDeep
                                        )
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
        CustomerEditorDialog(
            initial = editingCustomer,
            isBusy = isBusy,
            onDismiss = { showEditor = false },
            onSave = { cust -> onSaveCustomer(cust) { showEditor = false } }
        )
    }

    deletingCustomer?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Customer",
            message = "Delete \"${target.name}\"? Historical invoices will keep the customer name.",
            onConfirm = {
                onDeleteCustomer(target.id)
                deletingCustomer = null
            },
            onDismiss = { deletingCustomer = null }
        )
    }

    detailCustomer?.let { cust ->
        val latestCust = data.customers.firstOrNull { it.id == cust.id } ?: cust
        val custSales = data.sales.filter { it.customerId == cust.id }
        val custPayments = data.payments.filter { it.partyTypeEnum == PartyType.CUSTOMER && it.partyId == cust.id }
        AlertDialog(
            onDismissRequest = { detailCustomer = null },
            title = { Text(latestCust.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Phone: ${latestCust.phone.ifBlank { "—" }}")
                    Text("Address: ${latestCust.address.ifBlank { "—" }}")
                    Text(
                        "Total: ${Formatters.currency(latestCust.totalPurchases, sym)} • Paid: ${Formatters.currency(latestCust.totalPaid, sym)} • Due: ${Formatters.currency(latestCust.outstandingBalance, sym)}",
                        fontWeight = FontWeight.SemiBold,
                        color = if (latestCust.outstandingBalance > 0.01) CoralDeep else EmeraldDeep
                    )
                    HorizontalDivider()
                    Text("Purchase History (${custSales.size})", fontWeight = FontWeight.Bold)
                    if (custSales.isEmpty()) {
                        Text("No invoices yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        custSales.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        detailCustomer = null
                                        onOpenInvoice(s.id)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${s.invoiceNumber} (${Formatters.date(s.saleDateMillis, dateFmt)})", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.currency(s.totalAmount, sym), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Payments (${custPayments.size})", fontWeight = FontWeight.Bold)
                    if (custPayments.isEmpty()) {
                        Text("No payments recorded.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        custPayments.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${p.methodEnum.label} • ${Formatters.date(p.paymentDateMillis, dateFmt)}", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.currency(p.amount, sym), color = EmeraldDeep, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (latestCust.outstandingBalance > 0.01) {
                    Button(onClick = {
                        detailCustomer = null
                        payingCustomer = latestCust
                    }) {
                        Text("Collect Payment")
                    }
                } else {
                    TextButton(onClick = { detailCustomer = null }) { Text("Close") }
                }
            },
            dismissButton = {
                if (latestCust.outstandingBalance > 0.01) {
                    TextButton(onClick = { detailCustomer = null }) { Text("Close") }
                }
            }
        )
    }

    payingCustomer?.let { cust ->
        RecordPaymentDialog(
            title = "Collect Payment — ${cust.name}",
            subtitle = "Outstanding Balance: ${Formatters.currency(cust.outstandingBalance, sym)}",
            maxAmount = cust.outstandingBalance,
            currencySymbol = sym,
            isBusy = isBusy,
            onDismiss = { payingCustomer = null },
            onSubmit = { amt, method, notes ->
                onRecordPayment(cust, null, amt, method, notes) { payingCustomer = null }
            }
        )
    }
}

@Composable
private fun CustomerEditorDialog(
    initial: Customer?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer" else "Edit Customer", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledInputField(
                    value = name,
                    onValueChange = { name = it; err = null },
                    label = "Customer Name *",
                    testTag = "customer_name_input"
                )
                LabeledInputField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "Phone Number",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    testTag = "customer_phone_input"
                )
                LabeledInputField(
                    value = address,
                    onValueChange = { address = it },
                    label = "Address",
                    singleLine = false,
                    testTag = "customer_address_input"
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
                    if (name.isBlank()) err = "Customer name is required."
                    else onSave(
                        Customer(
                            id = initial?.id ?: "",
                            userId = initial?.userId ?: "",
                            name = name.trim(),
                            phone = phone.trim(),
                            address = address.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
