package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.DonutBreakdownChart
import com.example.ui.components.MonthlyRevenueBarChart
import com.example.ui.theme.AmberDue
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralExpense
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.RoyalBlue
import com.example.util.FinancialCalculator
import com.example.util.Formatters
import com.example.util.PdfAndCsvExporter
import com.example.util.ReportPeriod
import com.example.viewmodel.ShopData

enum class ReportType(val label: String) {
    PROFIT_LOSS("Profit & Loss"),
    SALES("Sales"),
    EXPENSES("Expenses"),
    INVENTORY("Inventory"),
    CUSTOMERS("Customers"),
    SUPPLIERS("Suppliers"),
    PENDING_PAYMENTS("Pending Dues")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    data: ShopData,
    onNotify: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sym = data.settings.currencySymbol
    val dateFmt = data.settings.dateFormat

    var reportType by remember { mutableStateOf(ReportType.PROFIT_LOSS) }
    var period by remember { mutableStateOf(ReportPeriod.MONTHLY) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val (startMillis, endMillis) = remember(period, customStartMillis, customEndMillis) {
        FinancialCalculator.periodBounds(period, customStartMillis, customEndMillis)
    }

    val filteredSales = remember(data.sales, startMillis, endMillis) {
        data.sales.filter { s ->
            (startMillis == null || s.saleDateMillis >= startMillis) &&
                (endMillis == null || s.saleDateMillis <= endMillis)
        }
    }
    val filteredExpenses = remember(data.expenses, startMillis, endMillis) {
        data.expenses.filter { e ->
            (startMillis == null || e.expenseDateMillis >= startMillis) &&
                (endMillis == null || e.expenseDateMillis <= endMillis)
        }
    }
    val pnl = remember(filteredSales, filteredExpenses) {
        FinancialCalculator.calculateProfitAndLoss(filteredSales, filteredExpenses)
    }
    val monthlySeries = remember(data.sales, data.expenses) {
        FinancialCalculator.last6MonthsRevenueAndProfitSeries(data.sales, data.expenses)
    }
    val expenseCats = remember(filteredExpenses) {
        FinancialCalculator.expenseBreakdown(filteredExpenses)
    }

    // Prepare export payload for current reportType
    fun buildExportPayload(): Triple<List<String>, List<List<String>>, List<Pair<String, String>>> {
        return when (reportType) {
            ReportType.PROFIT_LOSS -> Triple(
                listOf("Metric", "Amount"),
                listOf(
                    listOf("Gross Sales", Formatters.currency(pnl.grossSales, sym)),
                    listOf("Discounts", Formatters.currency(pnl.totalDiscounts, sym)),
                    listOf("Net Sales Revenue", Formatters.currency(pnl.salesRevenue, sym)),
                    listOf("Cost of Goods Sold (COGS)", Formatters.currency(pnl.costOfGoodsSold, sym)),
                    listOf("Gross Profit", Formatters.currency(pnl.grossProfit, sym)),
                    listOf("Operating Expenses", Formatters.currency(pnl.operatingExpenses, sym)),
                    listOf("Net Profit", Formatters.currency(pnl.netProfit, sym)),
                    listOf("Tax Collected", Formatters.currency(pnl.taxCollected, sym))
                ),
                listOf(
                    "Net Sales Revenue" to Formatters.currency(pnl.salesRevenue, sym),
                    "Gross Profit" to Formatters.currency(pnl.grossProfit, sym),
                    "Net Profit" to Formatters.currency(pnl.netProfit, sym)
                )
            )
            ReportType.SALES -> Triple(
                listOf("Invoice", "Customer", "Date", "Total", "Paid", "Due"),
                filteredSales.map { s ->
                    listOf(
                        s.invoiceNumber,
                        s.customerName,
                        Formatters.date(s.saleDateMillis, dateFmt),
                        Formatters.currency(s.totalAmount, sym),
                        Formatters.currency(s.paidAmount, sym),
                        Formatters.currency(s.remainingBalance, sym)
                    )
                },
                listOf(
                    "Invoices" to filteredSales.size.toString(),
                    "Total Sales" to Formatters.currency(filteredSales.sumOf { it.totalAmount }, sym),
                    "COGS" to Formatters.currency(pnl.costOfGoodsSold, sym)
                )
            )
            ReportType.EXPENSES -> Triple(
                listOf("Category", "Description", "Method", "Date", "Amount"),
                filteredExpenses.map { e ->
                    listOf(
                        e.category,
                        e.description,
                        e.methodEnum.label,
                        Formatters.date(e.expenseDateMillis, dateFmt),
                        Formatters.currency(e.amount, sym)
                    )
                },
                listOf(
                    "Expense Entries" to filteredExpenses.size.toString(),
                    "Total Operating Expenses" to Formatters.currency(pnl.operatingExpenses, sym)
                )
            )
            ReportType.INVENTORY -> Triple(
                listOf("Product", "SKU", "Category", "Stock", "Cost", "Value"),
                data.products.map { p ->
                    listOf(
                        p.name,
                        p.sku,
                        p.category,
                        p.stockQty.toString(),
                        Formatters.currency(p.purchasePrice, sym),
                        Formatters.currency(p.totalStockValue, sym)
                    )
                },
                listOf(
                    "Total SKUs" to data.products.size.toString(),
                    "Total Stock Units" to data.metrics.totalStockUnits.toString(),
                    "Inventory Cost Value" to Formatters.currency(data.metrics.inventoryValuationCost, sym)
                )
            )
            ReportType.CUSTOMERS -> Triple(
                listOf("Customer", "Phone", "Purchases", "Paid", "Due"),
                data.customers.map { c ->
                    listOf(
                        c.name,
                        c.phone,
                        Formatters.currency(c.totalPurchases, sym),
                        Formatters.currency(c.totalPaid, sym),
                        Formatters.currency(c.outstandingBalance, sym)
                    )
                },
                listOf(
                    "Total Customers" to data.customers.size.toString(),
                    "Total Receivable" to Formatters.currency(data.customers.sumOf { it.outstandingBalance }, sym)
                )
            )
            ReportType.SUPPLIERS -> Triple(
                listOf("Supplier", "Contact", "Purchased", "Paid", "Pending"),
                data.suppliers.map { s ->
                    listOf(
                        s.name,
                        s.contactNumber,
                        Formatters.currency(s.totalPurchaseAmount, sym),
                        Formatters.currency(s.totalPaid, sym),
                        Formatters.currency(s.pendingPayment, sym)
                    )
                },
                listOf(
                    "Total Suppliers" to data.suppliers.size.toString(),
                    "Total Payable" to Formatters.currency(data.suppliers.sumOf { it.pendingPayment }, sym)
                )
            )
            ReportType.PENDING_PAYMENTS -> {
                val unpaid = data.sales.filter { it.remainingBalance > 0.01 }
                Triple(
                    listOf("Invoice", "Customer", "Total", "Paid", "Due"),
                    unpaid.map { s ->
                        listOf(
                            s.invoiceNumber,
                            s.customerName,
                            Formatters.currency(s.totalAmount, sym),
                            Formatters.currency(s.paidAmount, sym),
                            Formatters.currency(s.remainingBalance, sym)
                        )
                    },
                    listOf(
                        "Unpaid Invoices" to unpaid.size.toString(),
                        "Total Customer Due" to Formatters.currency(unpaid.sumOf { it.remainingBalance }, sym),
                        "Total Supplier Payable" to Formatters.currency(data.metrics.pendingSupplierPayables, sym)
                    )
                )
            }
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                val (headers, rows, summary) = buildExportPayload()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfAndCsvExporter.generateReportPdf(
                        title = "${reportType.label} Report",
                        subtitle = "Period: ${period.label}",
                        shopName = data.settings.shopName,
                        headers = headers,
                        rows = rows,
                        summaryLines = summary,
                        outputStream = out
                    )
                }
                onNotify("Report exported to PDF", false)
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "PDF export failed", true)
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val (headers, rows, _) = buildExportPayload()
                val csv = PdfAndCsvExporter.generateCsv(headers, rows)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onNotify("Report exported to CSV", false)
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "CSV export failed", true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Report Type Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportType.entries.forEach { rt ->
                    FilterChip(
                        selected = reportType == rt,
                        onClick = { reportType = rt },
                        label = { Text(rt.label) }
                    )
                }
            }
        }

        // Period Chips (for time-based reports)
        if (reportType in listOf(ReportType.PROFIT_LOSS, ReportType.SALES, ReportType.EXPENSES)) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = {
                                if (p == ReportPeriod.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    period = p
                                }
                            },
                            leadingIcon = if (p == ReportPeriod.CUSTOM) {
                                { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = {
                                Text(
                                    if (p == ReportPeriod.CUSTOM && customStartMillis != null && customEndMillis != null) {
                                        "${Formatters.date(customStartMillis!!, "dd MMM")} - ${Formatters.date(customEndMillis!!, "dd MMM")}"
                                    } else p.label
                                )
                            }
                        )
                    }
                }
            }
        }

        // Main Report Body
        item {
            when (reportType) {
                ReportType.PROFIT_LOSS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Net Profit Hero Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(
                                        if (pnl.netProfit >= 0) listOf(EmeraldProfit, EmeraldDeep)
                                        else listOf(CoralExpense, CoralDeep)
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Net Profit (${period.label})", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    Formatters.currency(pnl.netProfit, sym),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    "Gross Profit = Revenue - COGS • Net Profit = Gross Profit - Operating Expenses",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        // Accounting Breakdown Card
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Income Statement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                PnlRow("Gross Sales (${pnl.invoiceCount} invoices)", Formatters.currency(pnl.grossSales, sym))
                                PnlRow("Discounts Given", "- ${Formatters.currency(pnl.totalDiscounts, sym)}")
                                PnlRow("Net Sales Revenue", Formatters.currency(pnl.salesRevenue, sym), bold = true, color = RoyalBlue)
                                PnlRow("Cost of Goods Sold (COGS)", "- ${Formatters.currency(pnl.costOfGoodsSold, sym)}", color = AmberDue)
                                HorizontalDivider()
                                PnlRow("Gross Profit", Formatters.currency(pnl.grossProfit, sym), bold = true, color = EmeraldDeep)
                                PnlRow("Operating Expenses (${pnl.expenseCount})", "- ${Formatters.currency(pnl.operatingExpenses, sym)}", color = CoralDeep)
                                HorizontalDivider()
                                PnlRow(
                                    "Net Profit",
                                    Formatters.currency(pnl.netProfit, sym),
                                    bold = true,
                                    color = if (pnl.netProfit >= 0) EmeraldDeep else CoralDeep
                                )
                                if (pnl.taxCollected > 0.0) {
                                    PnlRow("Tax Collected (Pass-through)", Formatters.currency(pnl.taxCollected, sym))
                                }
                            }
                        }

                        // Donut Breakdown + Monthly Bars
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Revenue Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                DonutBreakdownChart(
                                    slices = listOf(
                                        pnl.costOfGoodsSold to AmberDue,
                                        pnl.operatingExpenses to CoralExpense,
                                        pnl.netProfit.coerceAtLeast(0.0) to EmeraldProfit
                                    ),
                                    centerTitle = Formatters.currency(pnl.salesRevenue, sym),
                                    centerSubtitle = "Net Revenue"
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    ReportLegend(AmberDue, "COGS")
                                    ReportLegend(CoralExpense, "Expenses")
                                    ReportLegend(EmeraldProfit, "Net Profit")
                                }
                                HorizontalDivider()
                                Text("6-Month Sales vs Profit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                MonthlyRevenueBarChart(points = monthlySeries)
                            }
                        }
                    }
                }

                ReportType.SALES -> {
                    ReportTableCard(
                        title = "Sales Report (${filteredSales.size} Invoices)",
                        summary = "Total: ${Formatters.currency(filteredSales.sumOf { it.totalAmount }, sym)} • Paid: ${Formatters.currency(filteredSales.sumOf { it.paidAmount }, sym)}",
                        rows = filteredSales.map { s ->
                            Triple("${s.invoiceNumber} • ${s.customerName}", Formatters.date(s.saleDateMillis, dateFmt), Formatters.currency(s.totalAmount, sym))
                        }
                    )
                }

                ReportType.EXPENSES -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (expenseCats.isNotEmpty()) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Expense by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    expenseCats.forEach { cat ->
                                        PnlRow("${cat.category} (${String.format("%.1f", cat.percentage)}%)", Formatters.currency(cat.amount, sym))
                                    }
                                }
                            }
                        }
                        ReportTableCard(
                            title = "Expense Entries (${filteredExpenses.size})",
                            summary = "Total Expenses: ${Formatters.currency(pnl.operatingExpenses, sym)}",
                            rows = filteredExpenses.map { e ->
                                Triple("${e.category}: ${e.description}", Formatters.date(e.expenseDateMillis, dateFmt), Formatters.currency(e.amount, sym))
                            }
                        )
                    }
                }

                ReportType.INVENTORY -> {
                    ReportTableCard(
                        title = "Inventory Valuation (${data.products.size} SKUs)",
                        summary = "Total Units: ${data.metrics.totalStockUnits} • Cost Value: ${Formatters.currency(data.metrics.inventoryValuationCost, sym)}",
                        rows = data.products.map { p ->
                            Triple("${p.name} (${p.sku})", "Stock: ${p.stockQty} • Min: ${p.minStockLevel}", Formatters.currency(p.totalStockValue, sym))
                        }
                    )
                }

                ReportType.CUSTOMERS -> {
                    ReportTableCard(
                        title = "Customer Report (${data.customers.size})",
                        summary = "Total Receivable: ${Formatters.currency(data.metrics.pendingPayments, sym)}",
                        rows = data.customers.map { c ->
                            Triple(c.name, "Purchases: ${Formatters.currency(c.totalPurchases, sym)}", "Due: ${Formatters.currency(c.outstandingBalance, sym)}")
                        }
                    )
                }

                ReportType.SUPPLIERS -> {
                    ReportTableCard(
                        title = "Supplier Report (${data.suppliers.size})",
                        summary = "Total Payable: ${Formatters.currency(data.metrics.pendingSupplierPayables, sym)}",
                        rows = data.suppliers.map { s ->
                            Triple(s.name, "Purchased: ${Formatters.currency(s.totalPurchaseAmount, sym)}", "Pending: ${Formatters.currency(s.pendingPayment, sym)}")
                        }
                    )
                }

                ReportType.PENDING_PAYMENTS -> {
                    val unpaid = data.sales.filter { it.remainingBalance > 0.01 }
                    ReportTableCard(
                        title = "Pending Payments (${unpaid.size} Invoices)",
                        summary = "Receivable: ${Formatters.currency(unpaid.sumOf { it.remainingBalance }, sym)} • Payable: ${Formatters.currency(data.metrics.pendingSupplierPayables, sym)}",
                        rows = unpaid.map { s ->
                            Triple("${s.invoiceNumber} • ${s.customerName}", "Total: ${Formatters.currency(s.totalAmount, sym)}", "Due: ${Formatters.currency(s.remainingBalance, sym)}")
                        }
                    )
                }
            }
        }

        // Export PDF & CSV Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val safeName = reportType.name.lowercase()
                        pdfExportLauncher.launch("shop_manager_${safeName}_report.pdf")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDeep, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_report_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF")
                }

                Button(
                    onClick = {
                        val safeName = reportType.name.lowercase()
                        csvExportLauncher.launch("shop_manager_${safeName}_report.csv")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_report_csv_button")
                ) {
                    Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
        }
    }

    if (showDateRangeDialog) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis
                        if (s != null && e != null) {
                            customStartMillis = s
                            customEndMillis = e + 86_399_999L
                            period = ReportPeriod.CUSTOM
                        }
                        showDateRangeDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(440.dp))
        }
    }
}

@Composable
private fun PnlRow(
    label: String,
    value: String,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun ReportLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ReportTableCard(
    title: String,
    summary: String,
    rows: List<Triple<String, String, String>>
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    summary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
            if (rows.isEmpty()) {
                Text("No matching records for this selection.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                rows.take(50).forEachIndexed { idx, (leftTop, leftSub, rightVal) ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(leftTop, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(leftSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(rightVal, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
