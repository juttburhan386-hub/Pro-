package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.ShopSettings
import com.example.data.model.Supplier
import com.example.util.FinancialCalculator
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.util.PdfAndCsvExporter
import com.example.util.ReportPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class FinancialAndCsvUnitTest {

    @Test
    fun `profit and loss accurately deducts COGS and operating expenses without double counting`() {
        val now = 1_700_000_000_000L
        val sales = listOf(
            Sale(
                id = "s1",
                invoiceNumber = "INV-1001",
                customerName = "Ali",
                items = listOf(
                    SaleLineItem(
                        productId = "p1",
                        productName = "Large Pizza",
                        sku = "PIZ-1",
                        quantity = 2,
                        unitPrice = 800.0,
                        purchasePrice = 500.0,
                        lineTotal = 1600.0,
                        lineCost = 1000.0
                    )
                ),
                subtotal = 1600.0,
                discount = 100.0,
                taxAmount = 0.0,
                totalAmount = 1500.0,
                totalCost = 1000.0,
                paidAmount = 1000.0,
                remainingBalance = 500.0,
                paymentMethod = PaymentMethod.CASH.name,
                paymentStatus = PaymentStatus.PARTIAL.name,
                saleDateMillis = now
            )
        )
        val expenses = listOf(
            Expense(
                id = "e1",
                category = "Electricity",
                description = "Shop bill",
                amount = 200.0,
                paymentMethod = PaymentMethod.CASH.name,
                expenseDateMillis = now
            )
        )

        val pnl = FinancialCalculator.calculateProfitAndLoss(sales, expenses)
        assertEquals(1500.0, pnl.salesRevenue, 0.01)
        assertEquals(1000.0, pnl.costOfGoodsSold, 0.01)
        assertEquals(500.0, pnl.grossProfit, 0.01)
        assertEquals(200.0, pnl.operatingExpenses, 0.01)
        assertEquals(300.0, pnl.netProfit, 0.01)
    }

    @Test
    fun `dashboard metrics aggregate products, low stock, customers, and dues`() {
        val now = System.currentTimeMillis()
        val products = listOf(
            Product(id = "1", name = "A", sku = "A1", purchasePrice = 100.0, sellingPrice = 150.0, stockQty = 20, minStockLevel = 5),
            Product(id = "2", name = "B", sku = "B1", purchasePrice = 50.0, sellingPrice = 80.0, stockQty = 3, minStockLevel = 5),
            Product(id = "3", name = "C", sku = "C1", purchasePrice = 40.0, sellingPrice = 70.0, stockQty = 0, minStockLevel = 5)
        )
        val sales = listOf(
            Sale(
                id = "s1",
                subtotal = 500.0,
                discount = 0.0,
                totalAmount = 500.0,
                totalCost = 300.0,
                paidAmount = 350.0,
                remainingBalance = 150.0,
                saleDateMillis = now
            )
        )
        val expenses = listOf(
            Expense(id = "e1", category = "Rent", description = "Day", amount = 50.0, expenseDateMillis = now)
        )
        val customers = listOf(Customer(id = "c1", name = "Ali"))
        val suppliers = listOf(Supplier(id = "sup1", name = "ABC", pendingPayment = 400.0))

        val metrics = FinancialCalculator.calculateDashboardMetrics(
            products = products,
            sales = sales,
            expenses = expenses,
            customers = customers,
            suppliers = suppliers,
            nowMillis = now
        )
        assertEquals(3, metrics.totalProducts)
        assertEquals(23L, metrics.totalStockUnits)
        assertEquals(2150.0, metrics.inventoryValuationCost, 0.01)
        assertEquals(2, metrics.lowStockCount)
        assertEquals(1, metrics.outOfStockCount)
        assertEquals(150.0, metrics.pendingPayments, 0.01)
        assertEquals(400.0, metrics.pendingSupplierPayables, 0.01)
        assertEquals(150.0, metrics.totalProfit, 0.01)
    }

    @Test
    fun `currency and CSV escaping format cleanly`() {
        assertEquals("Rs. 1,500", Formatters.currency(1500.0, "Rs."))
        assertEquals("$1,250.50", Formatters.currency(1250.5, "$"))

        val csv = PdfAndCsvExporter.generateCsv(
            headers = listOf("Item", "Notes"),
            rows = listOf(listOf("Pizza, Large", "Quoted \"Special\""))
        )
        assertTrue(csv.contains("\"Pizza, Large\""))
        assertTrue(csv.contains("\"Quoted \"\"Special\"\"\""))
    }

    @Test
    fun `period bounds return expected window for ALL_TIME and CUSTOM`() {
        val (aStart, aEnd) = FinancialCalculator.periodBounds(ReportPeriod.ALL_TIME, null, null)
        assertEquals(null, aStart)
        assertEquals(null, aEnd)

        val (cStart, cEnd) = FinancialCalculator.periodBounds(ReportPeriod.CUSTOM, 100L, 200L)
        assertEquals(100L, cStart)
        assertEquals(200L, cEnd)
    }

    @Test
    fun `model create and update maps omit DocumentId and enforce non-negative bounds`() {
        val product = Product(
            id = "prod_abc",
            name = "  Coffee Beans  ",
            sku = " COF-1 ",
            category = "",
            purchasePrice = -10.0,
            sellingPrice = 450.0,
            stockQty = -3L,
            minStockLevel = 5L
        )
        val createMap = product.toCreateMap("uid_1")
        assertFalse(createMap.containsKey("id"))
        assertFalse(createMap.containsKey("imageBase64"))
        assertEquals("uid_1", createMap["userId"])
        assertEquals("Coffee Beans", createMap["name"])
        assertEquals("COF-1", createMap["sku"])
        assertEquals("General", createMap["category"])
        assertEquals(0.0, createMap["purchasePrice"])
        assertEquals(0L, createMap["stockQty"])

        val settings = ShopSettings(shopName = "Al-Madina Mart")
        val settingsMap = settings.toCreateMap("uid_1")
        assertFalse(settingsMap.containsKey("id"))
        assertEquals("PKR", settingsMap["currencyCode"])
        assertEquals("Rs.", settingsMap["currencySymbol"])
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShopManagerRobolectricTest {

    @Test
    fun `firebase config and app name resources are properly configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Shop Manager", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.contains("ai-studio-android-shopmana"))
        assertFalse(dbId == "(default)")
    }

    @Test
    fun `export file creation and invalid base64 image decoding are safe`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = PdfAndCsvExporter.createExportFile(context, "INV-1001.pdf")
        assertTrue(file.parentFile?.exists() == true)
        assertEquals("INV-1001.pdf", file.name)

        assertNull(ImageUtils.decodeBase64ToBitmap(null))
        assertNull(ImageUtils.decodeBase64ToBitmap("==="))
        assertNull(ImageUtils.decodeBase64ToImageBitmap(""))
    }
}
