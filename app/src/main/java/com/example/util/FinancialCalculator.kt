package com.example.util

import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentType
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.Supplier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

enum class ReportPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom"),
    ALL_TIME("All Time")
}

data class ProfitLossSummary(
    val grossSales: Double,
    val totalDiscounts: Double,
    val taxCollected: Double,
    val salesRevenue: Double,
    val costOfGoodsSold: Double,
    val grossProfit: Double,
    val operatingExpenses: Double,
    val netProfit: Double,
    val invoiceCount: Int,
    val expenseCount: Int
)

data class DashboardMetrics(
    val totalSales: Double,
    val todaySales: Double,
    val totalExpenses: Double,
    val todayExpenses: Double,
    val totalProfit: Double,
    val monthlyProfit: Double,
    val totalProducts: Int,
    val totalStockUnits: Long,
    val inventoryValuationCost: Double,
    val lowStockCount: Int,
    val outOfStockCount: Int,
    val totalCustomers: Int,
    val pendingPayments: Double,
    val pendingSupplierPayables: Double
)

data class TopProductStat(
    val productId: String,
    val productName: String,
    val sku: String,
    val unitsSold: Long,
    val revenue: Double,
    val profit: Double
)

data class ChartPoint(
    val label: String,
    val value: Double,
    val secondaryValue: Double = 0.0
)

data class CategoryBreakdown(
    val category: String,
    val amount: Double,
    val percentage: Float
)

data class SalePaymentCalculation(
    val totalBill: Double,
    val amountReceived: Double,
    val remainingBalance: Double,
    val paymentStatus: PaymentStatus,
    val paymentType: PaymentType,
    val validationError: String? = null
)

data class PaymentCollectionCalculation(
    val originalBill: Double,
    val previouslyPaid: Double,
    val currentRemaining: Double,
    val newPayment: Double,
    val updatedPaidTotal: Double,
    val updatedRemaining: Double,
    val updatedStatus: PaymentStatus,
    val validationError: String? = null
)

object FinancialCalculator {

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    fun calculateSalePayment(
        totalBillInput: Double,
        selectedPaymentType: PaymentType,
        rawAmountReceivedInput: Double?
    ): SalePaymentCalculation {
        val totalBill = roundCurrency(max(0.0, totalBillInput))
        return when (selectedPaymentType) {
            PaymentType.FULL -> SalePaymentCalculation(
                totalBill = totalBill,
                amountReceived = totalBill,
                remainingBalance = 0.0,
                paymentStatus = PaymentStatus.PAID,
                paymentType = PaymentType.FULL,
                validationError = null
            )
            PaymentType.PENDING -> SalePaymentCalculation(
                totalBill = totalBill,
                amountReceived = 0.0,
                remainingBalance = totalBill,
                paymentStatus = if (totalBill <= 0.01) PaymentStatus.PAID else PaymentStatus.PENDING,
                paymentType = PaymentType.PENDING,
                validationError = null
            )
            PaymentType.PARTIAL -> {
                when {
                    rawAmountReceivedInput == null -> SalePaymentCalculation(
                        totalBill = totalBill,
                        amountReceived = 0.0,
                        remainingBalance = totalBill,
                        paymentStatus = if (totalBill <= 0.01) PaymentStatus.PAID else PaymentStatus.PENDING,
                        paymentType = PaymentType.PARTIAL,
                        validationError = "Enter a valid amount received."
                    )
                    rawAmountReceivedInput < 0.0 -> SalePaymentCalculation(
                        totalBill = totalBill,
                        amountReceived = 0.0,
                        remainingBalance = totalBill,
                        paymentStatus = PaymentStatus.PENDING,
                        paymentType = PaymentType.PARTIAL,
                        validationError = "Amount received cannot be negative."
                    )
                    rawAmountReceivedInput > totalBill + 0.01 -> SalePaymentCalculation(
                        totalBill = totalBill,
                        amountReceived = roundCurrency(rawAmountReceivedInput),
                        remainingBalance = 0.0,
                        paymentStatus = PaymentStatus.PAID,
                        paymentType = PaymentType.PARTIAL,
                        validationError = "Amount received cannot exceed the total bill."
                    )
                    else -> {
                        val received = roundCurrency(rawAmountReceivedInput.coerceIn(0.0, totalBill))
                        val remaining = roundCurrency(max(0.0, totalBill - received))
                        val status = when {
                            remaining <= 0.01 -> PaymentStatus.PAID
                            received > 0.0 -> PaymentStatus.PARTIAL
                            else -> PaymentStatus.PENDING
                        }
                        SalePaymentCalculation(
                            totalBill = totalBill,
                            amountReceived = received,
                            remainingBalance = if (remaining <= 0.01) 0.0 else remaining,
                            paymentStatus = status,
                            paymentType = PaymentType.PARTIAL,
                            validationError = null
                        )
                    }
                }
            }
        }
    }

    fun calculatePaymentCollection(
        originalBillInput: Double,
        previouslyPaidInput: Double,
        currentRemainingInput: Double,
        rawNewPaymentInput: Double?
    ): PaymentCollectionCalculation {
        val originalBill = roundCurrency(max(0.0, originalBillInput))
        val previouslyPaid = roundCurrency(max(0.0, previouslyPaidInput))
        val currentRemaining = roundCurrency(max(0.0, currentRemainingInput))

        fun statusFor(paidTotal: Double, remaining: Double): PaymentStatus = when {
            remaining <= 0.01 -> PaymentStatus.PAID
            paidTotal > 0.0 -> PaymentStatus.PARTIAL
            else -> PaymentStatus.PENDING
        }

        return when {
            rawNewPaymentInput == null -> PaymentCollectionCalculation(
                originalBill = originalBill,
                previouslyPaid = previouslyPaid,
                currentRemaining = currentRemaining,
                newPayment = 0.0,
                updatedPaidTotal = previouslyPaid,
                updatedRemaining = currentRemaining,
                updatedStatus = statusFor(previouslyPaid, currentRemaining),
                validationError = "Enter a valid payment amount."
            )
            rawNewPaymentInput <= 0.0 -> PaymentCollectionCalculation(
                originalBill = originalBill,
                previouslyPaid = previouslyPaid,
                currentRemaining = currentRemaining,
                newPayment = 0.0,
                updatedPaidTotal = previouslyPaid,
                updatedRemaining = currentRemaining,
                updatedStatus = statusFor(previouslyPaid, currentRemaining),
                validationError = "Payment amount must be greater than zero."
            )
            rawNewPaymentInput > currentRemaining + 0.01 -> PaymentCollectionCalculation(
                originalBill = originalBill,
                previouslyPaid = previouslyPaid,
                currentRemaining = currentRemaining,
                newPayment = roundCurrency(rawNewPaymentInput),
                updatedPaidTotal = previouslyPaid,
                updatedRemaining = currentRemaining,
                updatedStatus = statusFor(previouslyPaid, currentRemaining),
                validationError = "Payment cannot exceed the remaining balance."
            )
            else -> {
                val safePay = roundCurrency(rawNewPaymentInput.coerceIn(0.0, currentRemaining))
                val updatedPaid = roundCurrency(previouslyPaid + safePay)
                val updatedRem = roundCurrency(max(0.0, currentRemaining - safePay)).let {
                    if (it <= 0.01) 0.0 else it
                }
                PaymentCollectionCalculation(
                    originalBill = originalBill,
                    previouslyPaid = previouslyPaid,
                    currentRemaining = currentRemaining,
                    newPayment = safePay,
                    updatedPaidTotal = updatedPaid,
                    updatedRemaining = updatedRem,
                    updatedStatus = statusFor(updatedPaid, updatedRem),
                    validationError = null
                )
            }
        }
    }

    fun calculateProfitAndLoss(
        sales: List<Sale>,
        expenses: List<Expense>,
        startMillis: Long? = null,
        endMillis: Long? = null
    ): ProfitLossSummary {
        val filteredSales = sales.filter { sale ->
            val t = sale.saleDateMillis
            (startMillis == null || t >= startMillis) && (endMillis == null || t <= endMillis)
        }
        val filteredExpenses = expenses.filter { exp ->
            val t = exp.expenseDateMillis
            (startMillis == null || t >= startMillis) && (endMillis == null || t <= endMillis)
        }

        val grossSales = filteredSales.sumOf { it.subtotal }
        val totalDiscounts = filteredSales.sumOf { it.discount }
        val taxCollected = filteredSales.sumOf { it.taxAmount }
        // Net Sales Revenue = Subtotal - Discounts (excludes pass-through tax if tax is enabled,
        // so tax isn't treated as profit; when tax=0, netRevenue == totalAmount)
        val salesRevenue = filteredSales.sumOf { it.netRevenue }
        val cogs = filteredSales.sumOf { it.totalCost }
        val grossProfit = salesRevenue - cogs
        val operatingExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = grossProfit - operatingExpenses

        return ProfitLossSummary(
            grossSales = grossSales,
            totalDiscounts = totalDiscounts,
            taxCollected = taxCollected,
            salesRevenue = salesRevenue,
            costOfGoodsSold = cogs,
            grossProfit = grossProfit,
            operatingExpenses = operatingExpenses,
            netProfit = netProfit,
            invoiceCount = filteredSales.size,
            expenseCount = filteredExpenses.size
        )
    }

    fun calculateDashboardMetrics(
        products: List<Product>,
        sales: List<Sale>,
        expenses: List<Expense>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardMetrics {
        val todayStart = Formatters.startOfTodayMillis(nowMillis)
        val monthStart = Formatters.startOfMonthMillis(nowMillis)

        val totalPnl = calculateProfitAndLoss(sales, expenses)
        val todayPnl = calculateProfitAndLoss(sales, expenses, startMillis = todayStart, endMillis = nowMillis)
        val monthlyPnl = calculateProfitAndLoss(sales, expenses, startMillis = monthStart, endMillis = nowMillis)

        return DashboardMetrics(
            totalSales = sales.sumOf { it.totalAmount },
            todaySales = sales.filter { it.saleDateMillis >= todayStart }.sumOf { it.totalAmount },
            totalExpenses = totalPnl.operatingExpenses,
            todayExpenses = todayPnl.operatingExpenses,
            totalProfit = totalPnl.netProfit,
            monthlyProfit = monthlyPnl.netProfit,
            totalProducts = products.size,
            totalStockUnits = products.sumOf { it.stockQty },
            inventoryValuationCost = products.sumOf { it.totalStockValue },
            lowStockCount = products.count { it.lowStock || it.outOfStock },
            outOfStockCount = products.count { it.outOfStock },
            totalCustomers = customers.size,
            pendingPayments = sales.sumOf { it.remainingBalance },
            pendingSupplierPayables = suppliers.sumOf { it.pendingPayment }
        )
    }

    fun periodBounds(
        period: ReportPeriod,
        customStartMillis: Long?,
        customEndMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long?, Long?> = when (period) {
        ReportPeriod.DAILY -> Formatters.startOfTodayMillis(nowMillis) to nowMillis
        ReportPeriod.WEEKLY -> Formatters.startOfWeekMillis(nowMillis) to nowMillis
        ReportPeriod.MONTHLY -> Formatters.startOfMonthMillis(nowMillis) to nowMillis
        ReportPeriod.YEARLY -> Formatters.startOfYearMillis(nowMillis) to nowMillis
        ReportPeriod.CUSTOM -> customStartMillis to customEndMillis
        ReportPeriod.ALL_TIME -> null to null
    }

    fun topSellingProducts(sales: List<Sale>, limit: Int = 5): List<TopProductStat> {
        val map = mutableMapOf<String, TopProductStat>()
        for (sale in sales) {
            val saleDiscountRatio = if (sale.subtotal > 0.0) {
                (sale.subtotal - sale.discount).coerceAtLeast(0.0) / sale.subtotal
            } else 1.0
            for (item in sale.items) {
                val netLineRev = item.lineTotal * saleDiscountRatio
                val lineProfit = netLineRev - item.lineCost
                val existing = map[item.productId]
                map[item.productId] = if (existing == null) {
                    TopProductStat(
                        productId = item.productId,
                        productName = item.productName,
                        sku = item.sku,
                        unitsSold = item.quantity,
                        revenue = netLineRev,
                        profit = lineProfit
                    )
                } else {
                    existing.copy(
                        unitsSold = existing.unitsSold + item.quantity,
                        revenue = existing.revenue + netLineRev,
                        profit = existing.profit + lineProfit
                    )
                }
            }
        }
        return map.values.sortedByDescending { it.unitsSold }.take(limit)
    }

    fun last7DaysSalesSeries(sales: List<Sale>, nowMillis: Long = System.currentTimeMillis()): List<ChartPoint> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = Formatters.startOfTodayMillis(nowMillis)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val points = mutableListOf<ChartPoint>()
        repeat(7) {
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val dayEnd = cal.timeInMillis - 1
            val daySales = sales.filter { it.saleDateMillis in dayStart..dayEnd }.sumOf { it.totalAmount }
            points.add(ChartPoint(label = dayFormat.format(Date(dayStart)), value = daySales))
        }
        return points
    }

    fun last6MonthsRevenueAndProfitSeries(
        sales: List<Sale>,
        expenses: List<Expense>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChartPoint> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = Formatters.startOfMonthMillis(nowMillis)
            add(Calendar.MONTH, -5)
        }
        val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        val points = mutableListOf<ChartPoint>()
        repeat(6) {
            val monthStart = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            val monthEnd = cal.timeInMillis - 1
            val pnl = calculateProfitAndLoss(sales, expenses, monthStart, monthEnd)
            points.add(
                ChartPoint(
                    label = monthFormat.format(Date(monthStart)),
                    value = pnl.salesRevenue,
                    secondaryValue = pnl.netProfit.coerceAtLeast(0.0)
                )
            )
        }
        return points
    }

    fun expenseBreakdown(expenses: List<Expense>): List<CategoryBreakdown> {
        val total = expenses.sumOf { it.amount }
        if (total <= 0.0) return emptyList()
        return expenses.groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    amount = sum,
                    percentage = (sum / total * 100.0).toFloat()
                )
            }
            .sortedByDescending { it.amount }
    }
}
