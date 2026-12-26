package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.PaymentStatus
import com.example.data.model.Purchase
import com.example.data.model.Sale
import com.example.data.model.Supplier
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.util.FinancialCalculator
import com.example.util.Formatters
import com.example.viewmodel.ShopData

@Composable
fun PaymentsScreen(
    data: ShopData,
    isBusy: Boolean,
    initialSaleToPay: Sale? = null,
    onClearInitialSale: () -> Unit = {},
    onRecordCustomerPayment: (Customer, Sale?, Double, PaymentMethod, String, () -> Unit) -> Unit,
    onRecordSupplierPayment: (Supplier, Purchase?, Double, PaymentMethod, String, () -> Unit) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var selectedTab by remember { mutableIntStateOf(0) }

    var payCustomerTarget by remember { mutableStateOf<Pair<Customer, Sale?>?>(null) }
    var paySupplierTarget by remember { mutableStateOf<Pair<Supplier, Purchase?>?>(null) }

    if (initialSaleToPay != null && payCustomerTarget == null) {
        val cust = data.customers.firstOrNull { it.id == initialSaleToPay.customerId }
        if (cust != null) {
            payCustomerTarget = cust to initialSaleToPay
        }
    }

    val unpaidInvoices = remember(data.sales) {
        data.sales.filter { it.remainingBalance > 0.01 }
    }
    val dueCustomers = remember(data.customers) {
        data.customers.filter { it.outstandingBalance > 0.01 }
    }
    val dueSuppliers = remember(data.suppliers) {
        data.suppliers.filter { it.pendingPayment > 0.01 }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatKpiCard(
                title = "Customer Receivable",
                value = Formatters.currency(data.metrics.pendingPayments, sym),
                icon = Icons.Rounded.AccountBalanceWallet,
                gradientColors = listOf(AmberDue, AmberDeep),
                subtitle = "${unpaidInvoices.size} unpaid",
                modifier = Modifier.weight(1f)
            )
            StatKpiCard(
                title = "Supplier Payable",
                value = Formatters.currency(data.metrics.pendingSupplierPayables, sym),
                icon = Icons.Rounded.Payments,
                gradientColors = listOf(CoralExpense, CoralDeep),
                subtitle = "${dueSuppliers.size} due",
                modifier = Modifier.weight(1f)
            )
        }

        // In-app payment reminder banner
        if (unpaidInvoices.isNotEmpty() || dueSuppliers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AmberContainerLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AmberDeep)
                    Text(
                        "Payment Reminder: ${unpaidInvoices.size} customer invoice(s) and ${dueSuppliers.size} supplier balance(s) are pending.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberDeep
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Invoices") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Customers") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Suppliers") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("History") })
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                if (unpaidInvoices.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "All Invoices Paid",
                        subtitle = "No unpaid or partial customer invoices at the moment."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(unpaidInvoices, key = { it.id }) { sale ->
                            val cust = data.customers.firstOrNull { it.id == sale.customerId }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${sale.invoiceNumber} • ${sale.customerName}", fontWeight = FontWeight.Bold)
                                        val phone = cust?.phone?.takeIf { it.isNotBlank() } ?: sale.customerPhone
                                        if (phone.isNotBlank()) {
                                            Text(
                                                phone,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            "Bill: ${Formatters.currency(sale.totalAmount, sym)} • Paid: ${Formatters.currency(sale.paidAmount, sym)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                "Remaining: ${Formatters.currency(sale.remainingBalance, sym)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = CoralDeep
                                            )
                                            StatusBadge(
                                                label = sale.statusEnum.badgeLabel,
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
                                    }
                                    if (cust != null) {
                                        Button(
                                            onClick = { payCustomerTarget = cust to sale },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("pay_invoice_button_${sale.invoiceNumber}")
                                        ) {
                                            Text("Receive Payment")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (dueCustomers.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "No Pending Customer Balances",
                        subtitle = "Customers with outstanding credit balances appear here."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(dueCustomers, key = { it.id }) { cust ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Purchases: ${Formatters.currency(cust.totalPurchases, sym)} • Paid: ${Formatters.currency(cust.totalPaid, sym)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Due: ${Formatters.currency(cust.outstandingBalance, sym)}",
                                            fontWeight = FontWeight.Bold,
                                            color = CoralDeep
                                        )
                                    }
                                    Button(onClick = { payCustomerTarget = cust to null }) {
                                        Text("Record Pay")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (dueSuppliers.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Payments,
                        title = "No Pending Supplier Payables",
                        subtitle = "Supplier purchase balances due appear here."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(dueSuppliers, key = { it.id }) { sup ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sup.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Purchased: ${Formatters.currency(sup.totalPurchaseAmount, sym)} • Paid: ${Formatters.currency(sup.totalPaid, sym)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Payable: ${Formatters.currency(sup.pendingPayment, sym)}",
                                            fontWeight = FontWeight.Bold,
                                            color = CoralDeep
                                        )
                                    }
                                    OutlinedButton(onClick = { paySupplierTarget = sup to null }) {
                                        Text("Pay Supplier")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                if (data.payments.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Payments,
                        title = "No Payment History",
                        subtitle = "Customer collections and supplier payouts are recorded here."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(data.payments, key = { it.id }) { pay ->
                            val isCustomer = pay.partyTypeEnum == PartyType.CUSTOMER
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pay.partyName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${pay.referenceLabel?.let { "$it • " } ?: ""}${pay.methodEnum.label} • ${Formatters.dateTime(pay.paymentDateMillis, dateFmt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (pay.notes.isNotBlank()) {
                                            Text(pay.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.currency(pay.amount, sym),
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCustomer) EmeraldDeep else CoralDeep
                                        )
                                        StatusBadge(
                                            label = if (isCustomer) "Received" else "Paid Out",
                                            containerColor = if (isCustomer) EmeraldContainerLight else CoralContainerLight,
                                            contentColor = if (isCustomer) EmeraldDeep else CoralDeep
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

    payCustomerTarget?.let { (customer, sale) ->
        val maxDue = sale?.remainingBalance ?: customer.outstandingBalance
        RecordPaymentDialog(
            title = if (sale != null) "Receive Payment — ${sale.invoiceNumber}" else "Receive Payment — ${customer.name}",
            subtitle = if (sale != null) "Enter the new payment received for this invoice."
            else "Enter payment received toward outstanding balance.",
            maxAmount = maxDue,
            currencySymbol = sym,
            isBusy = isBusy,
            customerName = customer.name,
            customerPhone = customer.phone.ifBlank { sale?.customerPhone ?: "" },
            originalBillAmount = sale?.totalAmount ?: customer.totalPurchases,
            previouslyPaidAmount = sale?.paidAmount ?: customer.totalPaid,
            onDismiss = {
                payCustomerTarget = null
                onClearInitialSale()
            },
            onSubmit = { amount, method, notes ->
                onRecordCustomerPayment(customer, sale, amount, method, notes) {
                    payCustomerTarget = null
                    onClearInitialSale()
                }
            }
        )
    }

    paySupplierTarget?.let { (supplier, purchase) ->
        val maxDue = purchase?.pendingAmount ?: supplier.pendingPayment
        RecordPaymentDialog(
            title = "Pay Supplier — ${supplier.name}",
            subtitle = if (purchase != null) "PO ${purchase.referenceNumber} • Pending: ${Formatters.currency(maxDue, sym)}"
            else "Pending Payable: ${Formatters.currency(maxDue, sym)}",
            maxAmount = maxDue,
            currencySymbol = sym,
            isBusy = isBusy,
            customerName = supplier.name,
            customerPhone = supplier.contactNumber,
            originalBillAmount = purchase?.totalAmount ?: supplier.totalPurchaseAmount,
            previouslyPaidAmount = purchase?.paidAmount ?: supplier.totalPaid,
            onDismiss = { paySupplierTarget = null },
            onSubmit = { amount, method, notes ->
                onRecordSupplierPayment(supplier, purchase, amount, method, notes) {
                    paySupplierTarget = null
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordPaymentDialog(
    title: String,
    subtitle: String,
    maxAmount: Double,
    currencySymbol: String,
    isBusy: Boolean,
    customerName: String? = null,
    customerPhone: String? = null,
    originalBillAmount: Double? = null,
    previouslyPaidAmount: Double? = null,
    onDismiss: () -> Unit,
    onSubmit: (Double, PaymentMethod, String) -> Unit
) {
    var amountStr by remember(maxAmount) {
        mutableStateOf(
            if (maxAmount > 0.0) {
                if (maxAmount % 1.0 == 0.0) maxAmount.toLong().toString() else maxAmount.toString()
            } else ""
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }

    val parsedAmount = amountStr.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val originalBill = originalBillAmount ?: maxAmount
    val previouslyPaid = previouslyPaidAmount ?: 0.0
    val calculation = remember(originalBill, previouslyPaid, maxAmount, parsedAmount, amountStr) {
        FinancialCalculator.calculatePaymentCollection(
            originalBillInput = originalBill,
            previouslyPaidInput = previouslyPaid,
            currentRemainingInput = maxAmount,
            rawNewPaymentInput = if (amountStr.isBlank()) null else parsedAmount
        )
    }
    val hasValidAmount = calculation.validationError == null && parsedAmount != null && parsedAmount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                // Party & Bill Breakdown Card
                if (!customerName.isNullOrBlank() || originalBillAmount != null || previouslyPaidAmount != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!customerName.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Name", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(customerName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (!customerPhone.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(customerPhone, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (originalBillAmount != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Original Bill", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Formatters.currency(originalBillAmount, currencySymbol), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (previouslyPaidAmount != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Previously Paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Formatters.currency(previouslyPaidAmount, currencySymbol), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = EmeraldDeep)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Remaining Balance", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text(
                                    Formatters.currency(maxAmount, currencySymbol),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CoralDeep
                                )
                            }
                        }
                    }
                }

                LabeledInputField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = "New Payment Amount ($currencySymbol) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amountStr.isNotBlank() && calculation.validationError != null,
                    supportingText = if (amountStr.isNotBlank()) calculation.validationError else null,
                    testTag = "record_payment_amount_input"
                )

                Text("Payment Method", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) },
                            modifier = Modifier.testTag("payment_dialog_method_${m.name.lowercase()}")
                        )
                    }
                }

                // Live Updated Remaining Balance & Status Preview
                val statusContainer = when (calculation.updatedStatus) {
                    PaymentStatus.PAID -> EmeraldContainerLight
                    PaymentStatus.PARTIAL -> AmberContainerLight
                    PaymentStatus.PENDING -> CoralContainerLight
                }
                val statusContent = when (calculation.updatedStatus) {
                    PaymentStatus.PAID -> EmeraldDeep
                    PaymentStatus.PARTIAL -> AmberDeep
                    PaymentStatus.PENDING -> CoralDeep
                }
                Surface(
                    color = statusContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusContent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Updated Balance", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                Formatters.currency(calculation.updatedRemaining, currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusContent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Updated Status", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            StatusBadge(
                                label = calculation.updatedStatus.badgeLabel,
                                containerColor = statusContainer,
                                contentColor = statusContent
                            )
                        }
                    }
                }

                LabeledInputField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && hasValidAmount,
                onClick = {
                    val safeAmt = parsedAmount ?: return@Button
                    if (calculation.validationError == null && safeAmt > 0.0) {
                        onSubmit(safeAmt, method, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_record_payment_button")
            ) {
                Text(if (isBusy) "Saving..." else "Record Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
