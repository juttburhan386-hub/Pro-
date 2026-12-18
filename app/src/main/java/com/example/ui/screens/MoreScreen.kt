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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.RoyalBlue
import com.example.util.Formatters
import com.example.viewmodel.ShopData

data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String? = null,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun MoreScreen(
    data: ShopData,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    val sym = data.settings.currencySymbol
    val items = listOf(
        MoreMenuItem(
            title = "Inventory Management",
            subtitle = "${data.metrics.totalStockUnits} units • Valuation ${Formatters.currency(data.metrics.inventoryValuationCost, sym)}",
            icon = Icons.Rounded.Inventory,
            accent = RoyalBlue,
            badge = if (data.metrics.lowStockCount > 0) "${data.metrics.lowStockCount} low" else null,
            testTag = "more_inventory_item",
            onClick = onOpenInventory
        ),
        MoreMenuItem(
            title = "Expenses",
            subtitle = "Total operating expenses: ${Formatters.currency(data.metrics.totalExpenses, sym)}",
            icon = Icons.Rounded.MoneyOff,
            accent = CoralExpense,
            testTag = "more_expenses_item",
            onClick = onOpenExpenses
        ),
        MoreMenuItem(
            title = "Customers",
            subtitle = "${data.customers.size} registered • Receivable ${Formatters.currency(data.metrics.pendingPayments, sym)}",
            icon = Icons.Rounded.Groups,
            accent = IndigoAccent,
            testTag = "more_customers_item",
            onClick = onOpenCustomers
        ),
        MoreMenuItem(
            title = "Suppliers",
            subtitle = "${data.suppliers.size} suppliers • Payable ${Formatters.currency(data.metrics.pendingSupplierPayables, sym)}",
            icon = Icons.Rounded.LocalShipping,
            accent = EmeraldProfit,
            testTag = "more_suppliers_item",
            onClick = onOpenSuppliers
        ),
        MoreMenuItem(
            title = "Payments & Debt",
            subtitle = "Collect customer dues, pay suppliers & send reminders",
            icon = Icons.Rounded.AccountBalanceWallet,
            accent = AmberDue,
            testTag = "more_payments_item",
            onClick = onOpenPayments
        ),
        MoreMenuItem(
            title = "Global Search & Filters",
            subtitle = "Search products, invoices, customers, suppliers & expenses",
            icon = Icons.Rounded.Search,
            accent = RoyalBlue,
            testTag = "more_search_item",
            onClick = onOpenSearch
        ),
        MoreMenuItem(
            title = "Settings & Backup",
            subtitle = "Shop details, currency (${data.settings.currencyCode}), theme, tax & JSON backup",
            icon = Icons.Rounded.Settings,
            accent = IndigoAccent,
            testTag = "more_settings_item",
            onClick = onOpenSettings
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.title }) { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = item.onClick)
                    .testTag(item.testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = item.accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = item.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.Bold)
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.badge != null) {
                        StatusBadge(
                            label = item.badge,
                            containerColor = CoralContainerLight,
                            contentColor = CoralDeep
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSignOut)
                    .testTag("more_sign_out_item")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign Out",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Sign Out",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "Switch Google account",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}
