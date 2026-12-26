package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.firebase.NewCustomerDraft
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentType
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
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.util.FinancialCalculator
import com.example.util.Formatters
import com.example.viewmodel.ShopData
import java.util.UUID
import kotlin.math.roundToLong

private enum class CustomerInputMode {
    EXISTING,
    NEW
}

@Composable
fun SalesScreen(
    data: ShopData,
    isBusy: Boolean,
    initialTab: Int = 0,
    onCreateSale: (
        customer: Customer?,
        newCustomer: NewCustomerDraft?,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType,
        notes: String,
        clientSaleId: String,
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
    onRecordCustomerPayment: (Customer, Sale?, Double, PaymentMethod, String, () -> Unit) -> Unit,
    onOpenInvoice: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("New Sale") },
                modifier = Modifier.testTag("sales_tab_new")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Sales & Invoices (${data.sales.size})") },
                modifier = Modifier.testTag("sales_tab_history")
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
                onDeleteSale = onDeleteSale,
                onRecordCustomerPayment = onRecordCustomerPayment
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PosNewSaleTab(
    data: ShopData,
    isBusy: Boolean,
    onCreateSale: (
        customer: Customer?,
        newCustomer: NewCustomerDraft?,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType,
        notes: String,
        clientSaleId: String,
        onSuccess: (Sale) -> Unit
    ) -> Unit
) {
    val sym = data.settings.currencySymbol
    var searchQuery by remember { mutableStateOf("") }
    val cartQuantities = remember { mutableStateMapOf<String, Long>() }

    // Customer information directly on the POS page
    var customerMode by remember { mutableStateOf(CustomerInputMode.EXISTING) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerExpanded by remember { mutableStateOf(false) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var newCustomerAddress by remember { mutableStateOf("") }

    // Billing & Payment state
    var discountStr by remember { mutableStateOf("") }
    var applyTax by remember(data.settings.taxEnabled) { mutableStateOf(data.settings.taxEnabled) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var paymentType by remember { mutableStateOf(PaymentType.FULL) }
    var amountReceivedStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var clientSaleId by remember { mutableStateOf(UUID.randomUUID().toString()) }

    val cartLines = remember(data.products, cartQuantities.toMap()) {
        data.products.mapNotNull { product ->
            val qty = cartQuantities[product.id] ?: 0L
            if (qty > 0L) CartLineDraft(product = product, quantity = qty, unitPrice = product.sellingPrice)
            else null
        }
    }

    val subtotal = cartLines.sumOf { it.unitPrice * it.quantity }
    val rawDiscount = discountStr.toDoubleOrNull()
    val discountInvalid = discountStr.isNotBlank() && (rawDiscount == null || rawDiscount < 0.0 || rawDiscount > subtotal)
    val discount = (rawDiscount ?: 0.0).coerceIn(0.0, subtotal)
    val netAfterDiscount = (subtotal - discount).coerceAtLeast(0.0)
    val taxAmount = if (applyTax && data.settings.taxRatePercent > 0.0) {
        ((netAfterDiscount * data.settings.taxRatePercent / 100.0) * 100.0).roundToLong() / 100.0
    } else 0.0
    val totalBill = ((netAfterDiscount + taxAmount) * 100.0).roundToLong() / 100.0

    val parsedAmountReceived = when (paymentType) {
        PaymentType.FULL -> totalBill
        PaymentType.PENDING -> 0.0
        PaymentType.PARTIAL -> if (amountReceivedStr.isBlank()) null else amountReceivedStr.toDoubleOrNull()
    }
    val paymentCalc = remember(totalBill, paymentType, parsedAmountReceived) {
        FinancialCalculator.calculateSalePayment(
            totalBillInput = totalBill,
            selectedPaymentType = paymentType,
            rawAmountReceivedInput = parsedAmountReceived
        )
    }

    val latestSelectedCustomer = selectedCustomer?.let { sel ->
        data.customers.firstOrNull { it.id == sel.id } ?: sel
    }

    val filteredProducts = remember(data.products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        data.products.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }

    fun submitSale() {
        if (isBusy) return
        val hasExistingCustomer = customerMode == CustomerInputMode.EXISTING && latestSelectedCustomer != null
        val hasNewCustomerName = customerMode == CustomerInputMode.NEW && newCustomerName.trim().isNotEmpty()
        val hasNewCustomerPhone = customerMode == CustomerInputMode.NEW && newCustomerPhone.trim().isNotEmpty()
        val hasCreditBalance = paymentCalc.remainingBalance > 0.01

        when {
            cartLines.isEmpty() -> errorMessage = "Add at least one product to complete the sale."
            discountInvalid -> errorMessage = "Enter a valid discount between 0 and subtotal."
            paymentCalc.validationError != null -> errorMessage = paymentCalc.validationError
            customerMode == CustomerInputMode.NEW && (newCustomerName.isNotBlank() || newCustomerPhone.isNotBlank() || newCustomerAddress.isNotBlank()) && newCustomerName.isBlank() -> {
                errorMessage = "Enter the customer's full name."
            }
            customerMode == CustomerInputMode.NEW && hasNewCustomerName && !hasNewCustomerPhone -> {
                errorMessage = "Enter the customer's phone number."
            }
            hasCreditBalance && !hasExistingCustomer && !hasNewCustomerName -> {
                errorMessage = "Select an existing customer or enter a new customer's name and phone for partial/pending payments."
            }
            else -> {
                errorMessage = null
                val customerArg = if (customerMode == CustomerInputMode.EXISTING) latestSelectedCustomer else null
                val newCustomerArg = if (customerMode == CustomerInputMode.NEW && hasNewCustomerName) {
                    NewCustomerDraft(
                        name = newCustomerName.trim(),
                        phone = newCustomerPhone.trim(),
                        address = newCustomerAddress.trim()
                    )
                } else {
                    null
                }
                val idempotencyKey = clientSaleId
                onCreateSale(
                    customerArg,
                    newCustomerArg,
                    cartLines,
                    discount,
                    applyTax,
                    data.settings.taxRatePercent,
                    paymentCalc.amountReceived,
                    paymentMethod,
                    paymentType,
                    notes,
                    idempotencyKey
                ) {
                    cartQuantities.clear()
                    selectedCustomer = null
                    newCustomerName = ""
                    newCustomerPhone = ""
                    newCustomerAddress = ""
                    customerMode = CustomerInputMode.EXISTING
                    discountStr = ""
                    amountReceivedStr = ""
                    notes = ""
                    paymentType = PaymentType.FULL
                    errorMessage = null
                    clientSaleId = UUID.randomUUID().toString()
                }
            }
        }
    }

    val customerCardContent: @Composable () -> Unit = {
        CustomerInformationCard(
            customers = data.customers,
            currencySymbol = sym,
            mode = customerMode,
            onModeChange = { newMode ->
                customerMode = newMode
                errorMessage = null
            },
            selectedCustomer = latestSelectedCustomer,
            customerExpanded = customerExpanded,
            onExpandedChange = { customerExpanded = it },
            onSelectCustomer = { cust ->
                selectedCustomer = cust
                customerExpanded = false
                errorMessage = null
            },
            newName = newCustomerName,
            onNewNameChange = { newCustomerName = it; errorMessage = null },
            newPhone = newCustomerPhone,
            onNewPhoneChange = { newCustomerPhone = it; errorMessage = null },
            newAddress = newCustomerAddress,
            onNewAddressChange = { newCustomerAddress = it }
        )
    }

    val checkoutCardContent: @Composable () -> Unit = {
        CheckoutBillingCard(
            currencySymbol = sym,
            cartItemCount = cartLines.sumOf { it.quantity },
            subtotal = subtotal,
            discountStr = discountStr,
            onDiscountChange = { discountStr = it; errorMessage = null },
            discount = discount,
            discountInvalid = discountInvalid,
            taxRatePercent = data.settings.taxRatePercent,
            applyTax = applyTax,
            onApplyTaxChange = { applyTax = it },
            taxAmount = taxAmount,
            totalBill = totalBill,
            paymentType = paymentType,
            onPaymentTypeChange = { type ->
                paymentType = type
                errorMessage = null
                when (type) {
                    PaymentType.FULL -> amountReceivedStr = ""
                    PaymentType.PENDING -> amountReceivedStr = "0"
                    PaymentType.PARTIAL -> if (amountReceivedStr == "0") amountReceivedStr = ""
                }
            },
            amountReceivedStr = amountReceivedStr,
            onAmountReceivedChange = { amountReceivedStr = it; errorMessage = null },
            paymentCalc = paymentCalc,
            paymentMethod = paymentMethod,
            onPaymentMethodChange = { paymentMethod = it },
            notes = notes,
            onNotesChange = { notes = it },
            errorMessage = errorMessage,
            isBusy = isBusy,
            canSubmit = cartLines.isNotEmpty() && !isBusy && !discountInvalid && paymentCalc.validationError == null,
            onCompleteSale = ::submitSale
        )
    }

    val productItemCard: @Composable (Product) -> Unit = { prod ->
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
                            },
                            modifier = Modifier.testTag("pos_add_product_${prod.sku}")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1.1f),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            productItemCard(prod)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    customerCardContent()
                    checkoutCardContent()
                }
            }
        } else {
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
                        productItemCard(prod)
                    }
                }

                item {
                    customerCardContent()
                }

                if (cartLines.isNotEmpty()) {
                    item {
                        checkoutCardContent()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerInformationCard(
    customers: List<Customer>,
    currencySymbol: String,
    mode: CustomerInputMode,
    onModeChange: (CustomerInputMode) -> Unit,
    selectedCustomer: Customer?,
    customerExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    newName: String,
    onNewNameChange: (String) -> Unit,
    newPhone: String,
    onNewPhoneChange: (String) -> Unit,
    newAddress: String,
    onNewAddressChange: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Customer Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = mode == CustomerInputMode.EXISTING,
                    onClick = { onModeChange(CustomerInputMode.EXISTING) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Select Existing") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_customer_mode_existing")
                )
                FilterChip(
                    selected = mode == CustomerInputMode.NEW,
                    onClick = { onModeChange(CustomerInputMode.NEW) },
                    leadingIcon = {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Add New") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_customer_mode_new")
                )
            }

            if (mode == CustomerInputMode.EXISTING) {
                ExposedDropdownMenuBox(
                    expanded = customerExpanded,
                    onExpandedChange = { onExpandedChange(!customerExpanded) }
                ) {
                    OutlinedTextField(
                        value = selectedCustomer?.let { c ->
                            if (c.phone.isNotBlank()) "${c.name} (${c.phone})" else c.name
                        } ?: "Walk-in Customer",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Customer") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("pos_customer_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = customerExpanded,
                        onDismissRequest = { onExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Walk-in Customer (Full Payment)") },
                            onClick = { onSelectCustomer(null) }
                        )
                        customers.forEach { cust ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(cust.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            buildString {
                                                append(cust.phone.ifBlank { "No phone" })
                                                if (cust.outstandingBalance > 0.01) {
                                                    append(" • Due: ${Formatters.currency(cust.outstandingBalance, currencySymbol)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cust.outstandingBalance > 0.01) CoralDeep else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = { onSelectCustomer(cust) }
                            )
                        }
                    }
                }

                // Auto-filled saved customer details preview
                if (selectedCustomer != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedCustomer.name, fontWeight = FontWeight.Bold)
                                if (selectedCustomer.outstandingBalance > 0.01) {
                                    StatusBadge(
                                        label = "Prev Due: ${Formatters.currency(selectedCustomer.outstandingBalance, currencySymbol)}",
                                        containerColor = CoralContainerLight,
                                        contentColor = CoralDeep
                                    )
                                } else {
                                    StatusBadge(
                                        label = "No Dues",
                                        containerColor = EmeraldContainerLight,
                                        contentColor = EmeraldDeep
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    selectedCustomer.phone.ifBlank { "No phone saved" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectedCustomer.address.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        selectedCustomer.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Direct inline Add New Customer fields
                LabeledInputField(
                    value = newName,
                    onValueChange = onNewNameChange,
                    label = "Customer Full Name *",
                    testTag = "pos_new_customer_name_input"
                )
                LabeledInputField(
                    value = newPhone,
                    onValueChange = onNewPhoneChange,
                    label = "Customer Phone Number *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    testTag = "pos_new_customer_phone_input"
                )
                LabeledInputField(
                    value = newAddress,
                    onValueChange = onNewAddressChange,
                    label = "Customer Address (optional)",
                    testTag = "pos_new_customer_address_input"
                )
                Text(
                    "New customer will be saved automatically and linked to this sale.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckoutBillingCard(
    currencySymbol: String,
    cartItemCount: Long,
    subtotal: Double,
    discountStr: String,
    onDiscountChange: (String) -> Unit,
    discount: Double,
    discountInvalid: Boolean,
    taxRatePercent: Double,
    applyTax: Boolean,
    onApplyTaxChange: (Boolean) -> Unit,
    taxAmount: Double,
    totalBill: Double,
    paymentType: PaymentType,
    onPaymentTypeChange: (PaymentType) -> Unit,
    amountReceivedStr: String,
    onAmountReceivedChange: (String) -> Unit,
    paymentCalc: com.example.util.SalePaymentCalculation,
    paymentMethod: PaymentMethod,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    errorMessage: String?,
    isBusy: Boolean,
    canSubmit: Boolean,
    onCompleteSale: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Checkout & Billing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "$cartItemCount item${if (cartItemCount == 1L) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LabeledInputField(
                    value = discountStr,
                    onValueChange = onDiscountChange,
                    label = "Discount ($currencySymbol)",
                    isError = discountInvalid,
                    supportingText = if (discountInvalid) "Must be between 0 and subtotal" else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    testTag = "pos_discount_input"
                )
                if (taxRatePercent > 0.0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Tax $taxRatePercent%", style = MaterialTheme.typography.labelSmall)
                        Switch(checked = applyTax, onCheckedChange = onApplyTaxChange)
                    }
                }
            }

            // Order Total Banner
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SummaryRow("Subtotal", Formatters.currency(subtotal, currencySymbol))
                    if (discount > 0.0) SummaryRow("Discount", "- ${Formatters.currency(discount, currencySymbol)}")
                    if (taxAmount > 0.0) SummaryRow("Tax", Formatters.currency(taxAmount, currencySymbol))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryRow(
                        "Total Bill",
                        Formatters.currency(totalBill, currencySymbol),
                        bold = true,
                        highlightColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Payment Type Selection directly below Order Total
            Text("Payment Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(PaymentType.FULL, EmeraldProfit, EmeraldContainerLight),
                    Triple(PaymentType.PARTIAL, AmberDue, AmberContainerLight),
                    Triple(PaymentType.PENDING, CoralExpense, CoralContainerLight)
                ).forEach { (type, accentColor, containerColor) ->
                    val selected = paymentType == type
                    Surface(
                        color = if (selected) containerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accentColor else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clickable { onPaymentTypeChange(type) }
                            .testTag("pos_payment_type_${type.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = when (type) {
                                    PaymentType.FULL -> Icons.Rounded.CheckCircle
                                    PaymentType.PARTIAL -> Icons.Rounded.Payments
                                    PaymentType.PENDING -> Icons.Rounded.Schedule
                                },
                                contentDescription = type.label,
                                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = type.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = paymentType == PaymentType.PARTIAL) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabeledInputField(
                        value = amountReceivedStr,
                        onValueChange = onAmountReceivedChange,
                        label = "Amount Received ($currencySymbol) *",
                        isError = paymentCalc.validationError != null,
                        supportingText = paymentCalc.validationError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        testTag = "pos_amount_received_input"
                    )
                }
            }

            // Payment Method Selection (Cash, Bank Transfer, Card, Other)
            Text("Payment Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { onPaymentMethodChange(method) },
                        leadingIcon = {
                            Icon(
                                when (method) {
                                    PaymentMethod.CASH -> Icons.Rounded.Payments
                                    PaymentMethod.BANK_TRANSFER -> Icons.Rounded.AccountBalance
                                    PaymentMethod.CARD -> Icons.Rounded.CreditCard
                                    PaymentMethod.OTHER -> Icons.Rounded.ShoppingCartCheckout
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(method.label) },
                        modifier = Modifier.testTag("pos_payment_method_${method.name.lowercase()}")
                    )
                }
            }

            // Payment Breakdown & Status Box
            val statusColors = paymentStatusColors(paymentCalc.paymentStatus)
            Surface(
                color = statusColors.first.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, statusColors.second.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Payment Status",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColors.second
                        )
                        StatusBadge(
                            label = paymentCalc.paymentStatus.badgeLabel,
                            containerColor = statusColors.second,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("pos_payment_status_badge")
                        )
                    }
                    HorizontalDivider(color = statusColors.second.copy(alpha = 0.25f))
                    SummaryRow("Total Bill", Formatters.currency(paymentCalc.totalBill, currencySymbol), bold = true)
                    SummaryRow(
                        "Amount Received",
                        Formatters.currency(
                            if (paymentCalc.validationError == null) paymentCalc.amountReceived else 0.0,
                            currencySymbol
                        ),
                        highlightColor = EmeraldDeep
                    )
                    SummaryRow(
                        "Remaining Balance",
                        Formatters.currency(paymentCalc.remainingBalance, currencySymbol),
                        bold = true,
                        highlightColor = if (paymentCalc.remainingBalance > 0.01) CoralDeep else EmeraldDeep
                    )
                }
            }

            LabeledInputField(
                value = notes,
                onValueChange = onNotesChange,
                label = "Notes (optional)",
                testTag = "pos_notes_input"
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("pos_error_message")
                )
            }

            Button(
                enabled = canSubmit,
                onClick = onCompleteSale,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("complete_sale_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving Sale...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Complete Sale (${Formatters.currency(totalBill, currencySymbol)})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun paymentStatusColors(status: PaymentStatus): Pair<Color, Color> = when (status) {
    PaymentStatus.PAID -> EmeraldContainerLight to EmeraldDeep
    PaymentStatus.PARTIAL -> AmberContainerLight to AmberDeep
    PaymentStatus.PENDING -> CoralContainerLight to CoralDeep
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
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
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
    onDeleteSale: (Sale) -> Unit,
    onRecordCustomerPayment: (Customer, Sale?, Double, PaymentMethod, String, () -> Unit) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    var editingSale by remember { mutableStateOf<Sale?>(null) }
    var deletingSale by remember { mutableStateOf<Sale?>(null) }
    var collectingSale by remember { mutableStateOf<Pair<Customer, Sale>?>(null) }

    val filtered = remember(data.sales, query, statusFilter) {
        val q = query.trim().lowercase()
        data.sales.filter { s ->
            val matchesQ = q.isEmpty() ||
                s.invoiceNumber.lowercase().contains(q) ||
                s.customerName.lowercase().contains(q) ||
                s.customerPhone.lowercase().contains(q)
            val matchesSt = statusFilter == "All" ||
                s.statusEnum.badgeLabel.equals(statusFilter, ignoreCase = true)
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
            placeholder = "Search invoice #, customer or phone...",
            testTag = "sales_search_input"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "PAID", "PARTIALLY PAID", "PENDING").forEach { st ->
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
                    val linkedCustomer = data.customers.firstOrNull { it.id == sale.customerId }
                    val colors = paymentStatusColors(sale.statusEnum)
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
                                    val phoneText = sale.customerPhone.ifBlank { linkedCustomer?.phone.orEmpty() }
                                    if (phoneText.isNotBlank()) {
                                        Text(
                                            phoneText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${sale.items.sumOf { it.quantity }} items • ${sale.methodEnum.label} • ${Formatters.dateTime(sale.saleDateMillis, dateFmt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = sale.statusEnum.badgeLabel,
                                    containerColor = colors.first,
                                    contentColor = colors.second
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
                                    Text(
                                        "Paid: ${Formatters.currency(sale.paidAmount, sym)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldDeep
                                    )
                                    if (sale.remainingBalance > 0.01) {
                                        Text(
                                            "Remaining: ${Formatters.currency(sale.remainingBalance, sym)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CoralDeep
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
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

                            if (sale.remainingBalance > 0.01 && linkedCustomer != null) {
                                Button(
                                    onClick = { collectingSale = linkedCustomer to sale },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldProfit,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("receive_payment_sale_${sale.invoiceNumber}")
                                ) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Receive Payment (${Formatters.currency(sale.remainingBalance, sym)} Due)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    collectingSale?.let { (customer, sale) ->
        RecordPaymentDialog(
            title = "Receive Payment — ${sale.invoiceNumber}",
            subtitle = "Enter the new payment received for this invoice.",
            maxAmount = sale.remainingBalance,
            currencySymbol = sym,
            isBusy = isBusy,
            customerName = customer.name,
            customerPhone = customer.phone.ifBlank { sale.customerPhone },
            originalBillAmount = sale.totalAmount,
            previouslyPaidAmount = sale.paidAmount,
            onDismiss = { collectingSale = null },
            onSubmit = { amount, method, notes ->
                onRecordCustomerPayment(customer, sale, amount, method, notes) {
                    collectingSale = null
                }
            }
        )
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

@OptIn(ExperimentalLayoutApi::class)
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
    val taxRatio = if (sale.subtotal > sale.discount) sale.taxAmount / (sale.subtotal - sale.discount) else 0.0
    val estTotal = (((sub - disc) * (1.0 + taxRatio.coerceAtLeast(0.0))) * 100.0).roundToLong() / 100.0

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
                    label = "Amount Received ($currencySymbol)",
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
                LabeledInputField(value = notes, onValueChange = { notes = it }, label = "Notes")
                Text("Estimated Total: ${Formatters.currency(estTotal, currencySymbol)}", fontWeight = FontWeight.Bold)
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
                        paid > estTotal + 0.01 -> err = "Paid amount cannot exceed total bill."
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
