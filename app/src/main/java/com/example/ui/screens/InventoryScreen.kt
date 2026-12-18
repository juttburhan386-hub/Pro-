package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MovementType
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LabeledInputField
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.SearchField
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.RoyalBlue
import com.example.util.Formatters
import com.example.viewmodel.ShopData

@Composable
fun InventoryScreen(
    data: ShopData,
    isBusy: Boolean,
    onAdjustStock: (
        productId: String,
        movementType: MovementType,
        quantity: Long,
        reason: String,
        unitCost: Double?,
        onDone: () -> Unit
    ) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showAdjustDialog by remember { mutableStateOf(false) }
    var preselectedProduct by remember { mutableStateOf<Product?>(null) }
    var preselectedType by remember { mutableStateOf(MovementType.STOCK_IN) }

    val lowStock = remember(data.products) { data.products.filter { it.lowStock } }
    val outOfStock = remember(data.products) { data.products.filter { it.outOfStock } }

    Scaffold(
        floatingActionButton = {
            if (data.products.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        preselectedProduct = data.products.firstOrNull()
                        preselectedType = MovementType.STOCK_IN
                        showAdjustDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("inventory_adjust_fab")
                ) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = "Stock Adjustment")
                }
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

            // Top KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    title = "Total Stock Units",
                    value = data.metrics.totalStockUnits.toString(),
                    icon = Icons.Rounded.Inventory,
                    gradientColors = listOf(RoyalBlue, CobaltDark),
                    subtitle = "${data.products.size} SKUs",
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    title = "Inventory Valuation",
                    value = Formatters.currency(data.metrics.inventoryValuationCost, sym),
                    icon = Icons.Rounded.ShoppingBag,
                    gradientColors = listOf(EmeraldProfit, EmeraldDeep),
                    subtitle = "${lowStock.size + outOfStock.size} alerts",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Stock & Alerts") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Purchases") })
            }

            Spacer(modifier = Modifier.height(10.dp))

            SearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search product, SKU, or reason..."
            )
            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    val q = searchQuery.trim().lowercase()
                    val list = data.products
                        .filter {
                            q.isEmpty() || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
                        }
                        .sortedBy { it.stockQty }

                    if (list.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.Inventory,
                            title = "No Inventory Items",
                            subtitle = "Add products in the Products module to manage stock levels."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            if (outOfStock.isNotEmpty() || lowStock.isNotEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = CoralContainerLight),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CoralDeep)
                                            Text(
                                                "${outOfStock.size} out-of-stock, ${lowStock.size} low-stock products need attention.",
                                                color = CoralDeep,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                            items(list, key = { it.id }) { prod ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ProductThumbnail(prod.imageBase64, prod.name, size = 48.dp)
                                        Spacer(modifier = Modifier.padding(6.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "Stock: ${prod.stockQty} • Min: ${prod.minStockLevel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "Value: ${Formatters.currency(prod.totalStockValue, sym)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusBadge(
                                                label = when {
                                                    prod.outOfStock -> "Out"
                                                    prod.lowStock -> "Low"
                                                    else -> "Healthy"
                                                },
                                                containerColor = when {
                                                    prod.outOfStock -> CoralContainerLight
                                                    prod.lowStock -> AmberContainerLight
                                                    else -> EmeraldContainerLight
                                                },
                                                contentColor = when {
                                                    prod.outOfStock -> CoralDeep
                                                    prod.lowStock -> AmberDeep
                                                    else -> EmeraldDeep
                                                }
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    preselectedProduct = prod
                                                    preselectedType = MovementType.STOCK_IN
                                                    showAdjustDialog = true
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null)
                                                Text("Restock")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val q = searchQuery.trim().lowercase()
                    val movements = data.stockMovements.filter {
                        q.isEmpty() ||
                            it.productName.lowercase().contains(q) ||
                            it.productSku.lowercase().contains(q) ||
                            it.reason.lowercase().contains(q)
                    }
                    if (movements.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.History,
                            title = "No Stock Movements",
                            subtitle = "Every stock in, stock out, sale, purchase, and manual adjustment is logged here."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(movements, key = { it.id }) { mov ->
                                val positive = mov.quantityDelta > 0
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${mov.productName} (${mov.movementType.label})",
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                mov.reason,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "${mov.previousQty} -> ${mov.newQty} • ${Formatters.dateTime(mov.occurredAtMillis, dateFmt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadge(
                                            label = if (positive) "+${mov.quantityDelta}" else "${mov.quantityDelta}",
                                            containerColor = if (positive) EmeraldContainerLight else CoralContainerLight,
                                            contentColor = if (positive) EmeraldDeep else CoralDeep
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val q = searchQuery.trim().lowercase()
                    val purchases = data.purchases.filter {
                        q.isEmpty() ||
                            it.supplierName.lowercase().contains(q) ||
                            it.referenceNumber.lowercase().contains(q)
                    }
                    if (purchases.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.ShoppingBag,
                            title = "No Purchase Records",
                            subtitle = "Record supplier purchases in Suppliers to update stock and payables."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(purchases, key = { it.id }) { po ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${po.referenceNumber} • ${po.supplierName}", fontWeight = FontWeight.Bold)
                                            Text(
                                                "${po.items.size} items • ${Formatters.date(po.purchaseDateMillis, dateFmt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (po.pendingAmount > 0.01) {
                                                Text(
                                                    "Pending: ${Formatters.currency(po.pendingAmount, sym)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CoralExpense
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(Formatters.currency(po.totalAmount, sym), fontWeight = FontWeight.Bold)
                                            StatusBadge(
                                                label = po.statusEnum.label,
                                                containerColor = when (po.statusEnum) {
                                                    PaymentStatus.PAID -> EmeraldContainerLight
                                                    PaymentStatus.PARTIAL -> AmberContainerLight
                                                    PaymentStatus.PENDING -> CoralContainerLight
                                                },
                                                contentColor = when (po.statusEnum) {
                                                    PaymentStatus.PAID -> EmeraldDeep
                                                    PaymentStatus.PARTIAL -> AmberDeep
                                                    PaymentStatus.PENDING -> CoralDeep
                                                }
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
    }

    if (showAdjustDialog && data.products.isNotEmpty()) {
        StockAdjustmentDialog(
            products = data.products,
            initialProduct = preselectedProduct ?: data.products.first(),
            initialType = preselectedType,
            isBusy = isBusy,
            onDismiss = { showAdjustDialog = false },
            onSubmit = { prodId, type, qty, reason, cost ->
                onAdjustStock(prodId, type, qty, reason, cost) {
                    showAdjustDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StockAdjustmentDialog(
    products: List<Product>,
    initialProduct: Product,
    initialType: MovementType,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, MovementType, Long, String, Double?) -> Unit
) {
    var selectedProduct by remember { mutableStateOf(initialProduct) }
    var productExpanded by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(initialType) }
    var quantityStr by remember { mutableStateOf("") }
    var unitCostStr by remember { mutableStateOf(initialProduct.purchasePrice.toString()) }
    var reason by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inventory Adjustment", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = productExpanded,
                    onExpandedChange = { productExpanded = !productExpanded }
                ) {
                    OutlinedTextField(
                        value = "${selectedProduct.name} (Stock: ${selectedProduct.stockQty})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Product *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = productExpanded,
                        onDismissRequest = { productExpanded = false }
                    ) {
                        products.forEach { prod ->
                            DropdownMenuItem(
                                text = { Text("${prod.name} (${prod.stockQty})") },
                                onClick = {
                                    selectedProduct = prod
                                    unitCostStr = prod.purchasePrice.toString()
                                    productExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(MovementType.STOCK_IN, MovementType.STOCK_OUT, MovementType.ADJUSTMENT).forEach { m ->
                        FilterChip(
                            selected = type == m,
                            onClick = { type = m; errorText = null },
                            label = { Text(m.label) }
                        )
                    }
                }

                LabeledInputField(
                    value = quantityStr,
                    onValueChange = { quantityStr = it; errorText = null },
                    label = when (type) {
                        MovementType.STOCK_IN -> "Quantity to Add *"
                        MovementType.STOCK_OUT -> "Quantity to Remove *"
                        else -> "New Exact Stock Quantity *"
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "inventory_qty_input"
                )

                if (type == MovementType.STOCK_IN) {
                    LabeledInputField(
                        value = unitCostStr,
                        onValueChange = { unitCostStr = it },
                        label = "Purchase Unit Cost (optional)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }

                LabeledInputField(
                    value = reason,
                    onValueChange = { reason = it; errorText = null },
                    label = "Reason * (e.g., Restock, Damaged, Audit)",
                    testTag = "inventory_reason_input"
                )

                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val q = quantityStr.toLongOrNull()
                    val c = unitCostStr.toDoubleOrNull()
                    when {
                        q == null -> errorText = "Enter a valid quantity."
                        type != MovementType.ADJUSTMENT && q <= 0L -> errorText = "Quantity must be greater than zero."
                        type == MovementType.ADJUSTMENT && q < 0L -> errorText = "Adjusted quantity cannot be negative."
                        type == MovementType.STOCK_OUT && q > selectedProduct.stockQty ->
                            errorText = "Cannot remove $q (only ${selectedProduct.stockQty} in stock)."
                        reason.isBlank() -> errorText = "Reason is required."
                        else -> onSubmit(selectedProduct.id, type, q, reason.trim(), c)
                    }
                },
                modifier = Modifier.testTag("save_adjustment_button")
            ) {
                Text(if (isBusy) "Updating..." else "Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
