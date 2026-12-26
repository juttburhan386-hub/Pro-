package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoneyOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonthlyRevenueBarChart
import com.example.ui.components.SalesLineChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.CoralContainerLight
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.RoyalBlue
import com.example.util.FinancialCalculator
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.viewmodel.ShopData

@Composable
fun DashboardScreen(
    data: ShopData,
    userDisplayName: String?,
    onNewSale: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenInvoice: (String) -> Unit
) {
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat
    val metrics = data.metrics

    val salesSeries = remember(data.sales) {
        FinancialCalculator.last7DaysSalesSeries(data.sales)
    }
    val monthlySeries = remember(data.sales, data.expenses) {
        FinancialCalculator.last6MonthsRevenueAndProfitSeries(data.sales, data.expenses)
    }
    val topProducts = remember(data.sales) {
        FinancialCalculator.topSellingProducts(data.sales, limit = 5)
    }
    val lowStockProducts = remember(data.products) {
        data.products.filter { it.lowStock || it.outOfStock }.sortedBy { it.stockQty }
    }
    val recentSales = remember(data.sales) { data.sales.take(5) }
    val recentExpenses = remember(data.expenses) { data.expenses.take(4) }
    val recentCustomerActivity = remember(data.sales, data.payments) {
        val paymentItems = data.payments
            .filter { it.partyType == "CUSTOMER" }
            .map { p -> Triple(p.partyName, "Paid ${Formatters.currency(p.amount, sym)}", p.paymentDateMillis) }
        val saleItems = data.sales
            .filter { !it.customerId.isNullOrBlank() }
            .map { s -> Triple(s.customerName, "${s.invoiceNumber} • ${Formatters.currency(s.totalAmount, sym)}", s.saleDateMillis) }
        (paymentItems + saleItems).sortedByDescending { it.third }.take(5)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header Banner
        item {
            DashboardHeroBanner(
                shopName = data.settings.shopName,
                shopLogoBase64 = data.settings.shopLogoBase64,
                userName = userDisplayName ?: "Owner",
                dateLabel = Formatters.date(System.currentTimeMillis(), dateFmt),
                onNewSale = onNewSale,
                onOpenSearch = onOpenSearch,
                onOpenReports = onOpenReports
            )
        }

        // 10 Statistics Cards (Adaptive Grid)
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val cols = if (maxWidth >= 720.dp) 4 else 2
                val cards = listOf(
                    KpiSpec(
                        "Total Sales",
                        Formatters.currency(metrics.totalSales, sym),
                        Icons.Rounded.PointOfSale,
                        listOf(RoyalBlue, CobaltDark),
                        "${data.sales.size} invoices",
                        onNewSale
                    ),
                    KpiSpec(
                        "Today's Sales",
                        Formatters.currency(metrics.todaySales, sym),
                        Icons.Rounded.Today,
                        listOf(Color(0xFF0284C7), Color(0xFF0369A1)),
                        "Today",
                        onNewSale
                    ),
                    KpiSpec(
                        "Total Expenses",
                        Formatters.currency(metrics.totalExpenses, sym),
                        Icons.Rounded.MoneyOff,
                        listOf(CoralExpense, CoralDeep),
                        "${data.expenses.size} entries",
                        onOpenExpenses
                    ),
                    KpiSpec(
                        "Today's Expenses",
                        Formatters.currency(metrics.todayExpenses, sym),
                        Icons.Rounded.ReceiptLong,
                        listOf(Color(0xFFF97316), Color(0xFFEA580C)),
                        "Today",
                        onOpenExpenses
                    ),
                    KpiSpec(
                        "Total Profit",
                        Formatters.currency(metrics.totalProfit, sym),
                        Icons.Rounded.TrendingUp,
                        listOf(EmeraldProfit, EmeraldDeep),
                        "Net P&L",
                        onOpenReports
                    ),
                    KpiSpec(
                        "Monthly Profit",
                        Formatters.currency(metrics.monthlyProfit, sym),
                        Icons.Rounded.AttachMoney,
                        listOf(Color(0xFF0D9488), Color(0xFF0F766E)),
                        "This Month",
                        onOpenReports
                    ),
                    KpiSpec(
                        "Total Products",
                        metrics.totalProducts.toString(),
                        Icons.Rounded.Inventory2,
                        listOf(IndigoAccent, Color(0xFF4338CA)),
                        "${metrics.totalStockUnits} units",
                        onOpenProducts
                    ),
                    KpiSpec(
                        "Low Stock",
                        metrics.lowStockCount.toString(),
                        Icons.Rounded.WarningAmber,
                        if (metrics.lowStockCount > 0) listOf(Color(0xFFE11D48), Color(0xFFBE123C))
                        else listOf(Color(0xFF475569), Color(0xFF334155)),
                        "${metrics.outOfStockCount} out",
                        onOpenInventory
                    ),
                    KpiSpec(
                        "Total Customers",
                        metrics.totalCustomers.toString(),
                        Icons.Rounded.Groups,
                        listOf(Color(0xFF7C3AED), Color(0xFF5B21B6)),
                        "Active",
                        onOpenCustomers
                    ),
                    KpiSpec(
                        "Pending Payments",
                        Formatters.currency(metrics.pendingPayments, sym),
                        Icons.Rounded.AccountBalanceWallet,
                        listOf(AmberDue, AmberDeep),
                        "Receivable",
                        onOpenPayments
                    )
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.chunked(cols).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowCards.forEach { card ->
                                StatKpiCard(
                                    title = card.title,
                                    value = card.value,
                                    icon = card.icon,
                                    gradientColors = card.colors,
                                    subtitle = card.badge,
                                    onClick = card.onClick,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowCards.size < cols) {
                                repeat(cols - rowCards.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Charts Row / Stack
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val wide = maxWidth >= 700.dp
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SalesOverviewCard(salesSeries, Modifier.weight(1f))
                        MonthlyRevenueCard(monthlySeries, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SalesOverviewCard(salesSeries, Modifier.fillMaxWidth())
                        MonthlyRevenueCard(monthlySeries, Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Low-Stock Alerts
        if (data.settings.lowStockAlertsEnabled && lowStockProducts.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(
                        title = "Low-Stock Alerts (${lowStockProducts.size})",
                        actionText = "Manage Stock",
                        onActionClick = onOpenInventory
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CoralExpense.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            lowStockProducts.take(5).forEachIndexed { idx, prod ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenInventory),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "SKU: ${prod.sku} • Min: ${prod.minStockLevel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        label = if (prod.outOfStock) "Out of Stock" else "Left: ${prod.stockQty}",
                                        containerColor = CoralContainerLight,
                                        contentColor = CoralDeep
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top-Selling Products
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = "Top-Selling Products",
                    actionText = "View All",
                    onActionClick = onOpenProducts
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (topProducts.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.AddShoppingCart,
                        title = "No Sales Yet",
                        subtitle = "Complete your first POS sale to track top-selling items.",
                        actionLabel = "Create Sale",
                        onAction = onNewSale
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            topProducts.forEachIndexed { idx, stat ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stat.productName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${stat.unitsSold} sold • Profit ${Formatters.currency(stat.profit, sym)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        Formatters.currency(stat.revenue, sym),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = "Recent Transactions",
                    actionText = "New Sale",
                    onActionClick = onNewSale
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (recentSales.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No Invoices Yet",
                        subtitle = "Your recent customer invoices and receipts will show here."
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            recentSales.forEachIndexed { idx, sale ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenInvoice(sale.id) },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${sale.invoiceNumber} • ${sale.customerName}",
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            Formatters.dateTime(sale.saleDateMillis, dateFmt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.currency(sale.totalAmount, sym),
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusBadge(
                                            label = sale.statusEnum.badgeLabel,
                                            containerColor = when (sale.statusEnum) {
                                                PaymentStatus.PAID -> EmeraldContainerLight
                                                PaymentStatus.PARTIAL -> Color(0xFFFEF3C7)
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
                            }
                        }
                    }
                }
            }
        }

        // Recent Expenses & Customer Activities
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionHeader(
                    title = "Recent Expenses",
                    actionText = "All Expenses",
                    onActionClick = onOpenExpenses
                )
                if (recentExpenses.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            "No operating expenses recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            recentExpenses.forEachIndexed { idx, exp ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exp.category, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${exp.description} • ${Formatters.date(exp.expenseDateMillis, dateFmt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        Formatters.currency(exp.amount, sym),
                                        fontWeight = FontWeight.Bold,
                                        color = CoralDeep
                                    )
                                }
                            }
                        }
                    }
                }

                SectionHeader(
                    title = "Recent Customer Activities",
                    actionText = "Customers",
                    onActionClick = onOpenCustomers
                )
                if (recentCustomerActivity.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            "Link a customer to a sale or payment to track activity.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            recentCustomerActivity.forEachIndexed { idx, (name, detail, time) ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        Formatters.date(time, dateFmt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

private data class KpiSpec(
    val title: String,
    val value: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val colors: List<Color>,
    val badge: String,
    val onClick: () -> Unit
)

@Composable
private fun DashboardHeroBanner(
    shopName: String,
    shopLogoBase64: String?,
    userName: String,
    dateLabel: String,
    onNewSale: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenReports: () -> Unit
) {
    val logoBitmap = remember(shopLogoBase64) { ImageUtils.decodeBase64ToImageBitmap(shopLogoBase64) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(DeepNavy, CobaltDark, RoyalBlue)),
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Shop Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = "Shop Icon",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Welcome Back, $userName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$shopName • $dateLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSearch)
                        .testTag("dashboard_search_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Global Search",
                            tint = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNewSale,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldProfit,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_new_sale_button")
                ) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Sale", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onOpenReports,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_pnl_button")
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Profit & Loss", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SalesOverviewCard(
    salesSeries: List<com.example.util.ChartPoint>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sales Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Last 7 Days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(10.dp))
            SalesLineChart(points = salesSeries)
        }
    }
}

@Composable
private fun MonthlyRevenueCard(
    monthlySeries: List<com.example.util.ChartPoint>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Monthly Revenue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(RoyalBlue, "Sales")
                    LegendDot(EmeraldProfit, "Profit")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            MonthlyRevenueBarChart(points = monthlySeries)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
