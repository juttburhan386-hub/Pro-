package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DEFAULT_PRODUCT_CATEGORIES
import com.example.data.model.Product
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
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.viewmodel.ShopData

@Composable
fun ProductsScreen(
    data: ShopData,
    isBusy: Boolean,
    onSaveProduct: (Product, () -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    val sym = data.settings.currencySymbol
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var stockFilter by remember { mutableStateOf("All") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    val categories = remember(data.products) {
        listOf("All") + (DEFAULT_PRODUCT_CATEGORIES + data.products.map { it.category }).distinct().sorted()
    }

    val filteredProducts = remember(data.products, searchQuery, selectedCategory, stockFilter) {
        val q = searchQuery.trim().lowercase()
        data.products.filter { p ->
            val matchesSearch = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.category.lowercase().contains(q)
            val matchesCat = selectedCategory == "All" || p.category.equals(selectedCategory, ignoreCase = true)
            val matchesStock = when (stockFilter) {
                "In Stock" -> !p.lowStock && !p.outOfStock
                "Low Stock" -> p.lowStock
                "Out of Stock" -> p.outOfStock
                else -> true
            }
            matchesSearch && matchesCat && matchesStock
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Product")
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
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search products, SKU, category...",
                testTag = "products_search_input"
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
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

            // Stock status chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "In Stock", "Low Stock", "Out of Stock").forEach { st ->
                    FilterChip(
                        selected = stockFilter == st,
                        onClick = { stockFilter = st },
                        label = { Text(st) }
                    )
                }
            }

            // Inventory Totals Summary Bar
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Products", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${filteredProducts.size} SKUs", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total Stock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${filteredProducts.sumOf { it.stockQty }} units", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Stock Value", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            Formatters.currency(filteredProducts.sumOf { it.totalStockValue }, sym),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filteredProducts.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Inventory2,
                    title = if (data.products.isEmpty()) "No Products Added" else "No Matching Products",
                    subtitle = if (data.products.isEmpty()) {
                        "Tap + to add your first product with SKU, pricing, and stock."
                    } else {
                        "Try adjusting your search or category/stock filters."
                    },
                    actionLabel = if (data.products.isEmpty()) "Add Product" else null,
                    onAction = if (data.products.isEmpty()) {
                        {
                            editingProduct = null
                            showEditor = true
                        }
                    } else null
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        ProductCard(
                            product = product,
                            currencySymbol = sym,
                            onEdit = {
                                editingProduct = product
                                showEditor = true
                            },
                            onDelete = { deletingProduct = product }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        ProductEditorDialog(
            initial = editingProduct,
            currencySymbol = sym,
            isBusy = isBusy,
            onDismiss = { showEditor = false },
            onSave = { prod ->
                onSaveProduct(prod) { showEditor = false }
            }
        )
    }

    deletingProduct?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Product",
            message = "Delete \"${target.name}\" (SKU: ${target.sku})? Existing invoices remain intact.",
            onConfirm = {
                onDeleteProduct(target.id)
                deletingProduct = null
            },
            onDismiss = { deletingProduct = null }
        )
    }
}

@Composable
private fun ProductCard(
    product: Product,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColors = when {
        product.outOfStock -> CoralContainerLight to CoralDeep
        product.lowStock -> AmberContainerLight to AmberDeep
        else -> EmeraldContainerLight to EmeraldDeep
    }
    val badgeLabel = when {
        product.outOfStock -> "Out of Stock"
        product.lowStock -> "Low Stock: ${product.stockQty}"
        else -> "In Stock: ${product.stockQty}"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProductThumbnail(
                    imageBase64 = product.imageBase64,
                    contentDescription = product.name,
                    size = 56.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "SKU: ${product.sku} • ${product.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            Formatters.currency(product.sellingPrice, currencySymbol),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusBadge(
                            label = badgeLabel,
                            containerColor = badgeColors.first,
                            contentColor = badgeColors.second
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Product", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Product", tint = MaterialTheme.colorScheme.error)
                }
            }

            // Auto-calculated financial metrics
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.currency(product.purchasePrice, currencySymbol), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Unit Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.currency(product.expectedProfitPerUnit, currencySymbol),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (product.expectedProfitPerUnit >= 0) EmeraldDeep else CoralDeep
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Stock Value", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.currency(product.totalStockValue, currencySymbol),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initial: Product?,
    currencySymbol: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "SKU-${(System.currentTimeMillis() % 10000)}") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var catExpanded by remember { mutableStateOf(false) }
    var purchasePriceStr by remember { mutableStateOf(initial?.purchasePrice?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var sellingPriceStr by remember { mutableStateOf(initial?.sellingPrice?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var stockQtyStr by remember { mutableStateOf(initial?.stockQty?.toString() ?: "0") }
    var minStockStr by remember { mutableStateOf(initial?.minStockLevel?.toString() ?: "5") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var imageBase64 by remember { mutableStateOf(initial?.imageBase64) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageBase64 = ImageUtils.uriToResizedBase64(context, uri)
        }
    }

    val pPrice = purchasePriceStr.toDoubleOrNull() ?: 0.0
    val sPrice = sellingPriceStr.toDoubleOrNull() ?: 0.0
    val qty = stockQtyStr.toLongOrNull() ?: 0L
    val previewBitmap = remember(imageBase64) { ImageUtils.decodeBase64ToImageBitmap(imageBase64) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "Add Product" else "Edit Product",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Optional Product Image Picker
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(72.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Product image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.AddAPhoto,
                                    contentDescription = "Add product image",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Column {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Text(if (imageBase64 == null) "Add Product Image" else "Change Image")
                        }
                        if (imageBase64 != null) {
                            TextButton(onClick = { imageBase64 = null }) {
                                Text("Remove Image", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                LabeledInputField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = "Product Name *",
                    testTag = "product_name_input"
                )
                LabeledInputField(
                    value = sku,
                    onValueChange = { sku = it; errorText = null },
                    label = "Product ID / SKU *",
                    testTag = "product_sku_input"
                )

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
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        DEFAULT_PRODUCT_CATEGORIES.forEach { cat ->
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledInputField(
                        value = purchasePriceStr,
                        onValueChange = { purchasePriceStr = it; errorText = null },
                        label = "Purchase Price *",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        testTag = "product_purchase_price_input"
                    )
                    LabeledInputField(
                        value = sellingPriceStr,
                        onValueChange = { sellingPriceStr = it; errorText = null },
                        label = "Selling Price *",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        testTag = "product_selling_price_input"
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledInputField(
                        value = stockQtyStr,
                        onValueChange = { stockQtyStr = it; errorText = null },
                        label = "Stock Qty *",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "product_stock_input"
                    )
                    LabeledInputField(
                        value = minStockStr,
                        onValueChange = { minStockStr = it; errorText = null },
                        label = "Min Stock *",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        testTag = "product_min_stock_input"
                    )
                }

                LabeledInputField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description (optional)",
                    singleLine = false
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Expected Profit/Unit: ${Formatters.currency(sPrice - pPrice, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Value: ${Formatters.currency(pPrice * qty, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val parsedPurchase = purchasePriceStr.toDoubleOrNull()
                    val parsedSelling = sellingPriceStr.toDoubleOrNull()
                    val parsedStock = stockQtyStr.toLongOrNull()
                    val parsedMin = minStockStr.toLongOrNull()
                    when {
                        name.isBlank() -> errorText = "Product name is required."
                        sku.isBlank() -> errorText = "Product SKU is required."
                        category.isBlank() -> errorText = "Category is required."
                        parsedPurchase == null || parsedPurchase < 0.0 -> errorText = "Enter a valid non-negative purchase price."
                        parsedSelling == null || parsedSelling < 0.0 -> errorText = "Enter a valid non-negative selling price."
                        parsedStock == null || parsedStock < 0L -> errorText = "Stock quantity cannot be negative."
                        parsedMin == null || parsedMin < 0L -> errorText = "Minimum stock level cannot be negative."
                        else -> {
                            onSave(
                                Product(
                                    id = initial?.id ?: "",
                                    userId = initial?.userId ?: "",
                                    name = name.trim(),
                                    sku = sku.trim(),
                                    category = category.trim(),
                                    purchasePrice = parsedPurchase,
                                    sellingPrice = parsedSelling,
                                    stockQty = parsedStock,
                                    minStockLevel = parsedMin,
                                    description = description.trim(),
                                    imageBase64 = imageBase64
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
