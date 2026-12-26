package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CARD("Card"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PaymentType(val label: String, val shortLabel: String) {
    FULL("Full Payment", "Full"),
    PARTIAL("Partial Payment", "Partial"),
    PENDING("Pending Payment", "Pending");

    companion object {
        fun fromRaw(raw: String?): PaymentType =
            entries.firstOrNull { it.name == raw } ?: FULL
    }
}

enum class PaymentStatus(val label: String, val badgeLabel: String) {
    PAID("Paid", "PAID"),
    PARTIAL("Partially Paid", "PARTIALLY PAID"),
    PENDING("Pending", "PENDING");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MovementType(val label: String) {
    STOCK_IN("Stock In"),
    STOCK_OUT("Stock Out"),
    ADJUSTMENT("Adjustment"),
    SALE("Sale"),
    PURCHASE("Purchase");

    companion object {
        fun fromRaw(raw: String?): MovementType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

enum class PartyType {
    CUSTOMER,
    SUPPLIER;

    companion object {
        fun fromRaw(raw: String?): PartyType =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class InvoicePaperSize(val label: String) {
    A4("A4 Paper"),
    THERMAL_80MM("Thermal 80mm");

    companion object {
        fun fromRaw(raw: String?): InvoicePaperSize =
            entries.firstOrNull { it.name == raw } ?: A4
    }
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String
)

val SUPPORTED_CURRENCIES = listOf(
    CurrencyOption("PKR", "Rs.", "Pakistani Rupee (PKR)"),
    CurrencyOption("USD", "$", "US Dollar (USD)"),
    CurrencyOption("EUR", "€", "Euro (EUR)"),
    CurrencyOption("GBP", "£", "British Pound (GBP)"),
    CurrencyOption("AED", "AED", "UAE Dirham (AED)"),
    CurrencyOption("SAR", "SAR", "Saudi Riyal (SAR)"),
    CurrencyOption("INR", "₹", "Indian Rupee (INR)")
)

val SUPPORTED_DATE_FORMATS = listOf(
    "dd MMM yyyy",
    "dd/MM/yyyy",
    "MM/dd/yyyy",
    "yyyy-MM-dd"
)

val DEFAULT_EXPENSE_CATEGORIES = listOf(
    "Shop Rent",
    "Electricity",
    "Employee Salary",
    "Transportation",
    "Maintenance",
    "Other Expenses"
)

val DEFAULT_PRODUCT_CATEGORIES = listOf(
    "General",
    "Food & Beverages",
    "Electronics",
    "Clothing & Apparel",
    "Groceries",
    "Hardware",
    "Cosmetics",
    "Stationery"
)

@Keep
@IgnoreExtraProperties
data class ShopSettings(
    @DocumentId val id: String = "profile",
    val userId: String = "",
    val shopName: String = "Shop Manager",
    val shopAddress: String = "",
    val shopPhone: String = "",
    val shopLogoBase64: String? = null,
    val currencyCode: String = "PKR",
    val currencySymbol: String = "Rs.",
    val dateFormat: String = "dd MMM yyyy",
    val darkMode: Boolean = false,
    val taxEnabled: Boolean = false,
    val taxRatePercent: Double = 0.0,
    val invoiceFooter: String = "Thank you for your business!",
    val invoicePaperSize: String = InvoicePaperSize.A4.name,
    val lowStockAlertsEnabled: Boolean = true,
    val nextInvoiceNumber: Long = 1001L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mapOf(
            "userId" to uid,
            "shopName" to shopName.ifBlank { "Shop Manager" }.take(100),
            "shopAddress" to shopAddress.take(250),
            "shopPhone" to shopPhone.take(40),
            "shopLogoBase64" to shopLogoBase64?.take(150000),
            "currencyCode" to currencyCode.ifBlank { "PKR" }.take(10),
            "currencySymbol" to currencySymbol.ifBlank { "Rs." }.take(10),
            "dateFormat" to dateFormat.ifBlank { "dd MMM yyyy" }.take(30),
            "darkMode" to darkMode,
            "taxEnabled" to taxEnabled,
            "taxRatePercent" to taxRatePercent.coerceIn(0.0, 100.0),
            "invoiceFooter" to invoiceFooter.take(250),
            "invoicePaperSize" to InvoicePaperSize.fromRaw(invoicePaperSize).name,
            "lowStockAlertsEnabled" to lowStockAlertsEnabled,
            "nextInvoiceNumber" to nextInvoiceNumber.coerceAtLeast(1L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mapOf(
            "shopName" to shopName.ifBlank { "Shop Manager" }.take(100),
            "shopAddress" to shopAddress.take(250),
            "shopPhone" to shopPhone.take(40),
            "shopLogoBase64" to shopLogoBase64?.take(150000),
            "currencyCode" to currencyCode.ifBlank { "PKR" }.take(10),
            "currencySymbol" to currencySymbol.ifBlank { "Rs." }.take(10),
            "dateFormat" to dateFormat.ifBlank { "dd MMM yyyy" }.take(30),
            "darkMode" to darkMode,
            "taxEnabled" to taxEnabled,
            "taxRatePercent" to taxRatePercent.coerceIn(0.0, 100.0),
            "invoiceFooter" to invoiceFooter.take(250),
            "invoicePaperSize" to InvoicePaperSize.fromRaw(invoicePaperSize).name,
            "lowStockAlertsEnabled" to lowStockAlertsEnabled,
            "nextInvoiceNumber" to nextInvoiceNumber.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "General",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stockQty: Long = 0L,
    val minStockLevel: Long = 5L,
    val description: String = "",
    val imageBase64: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val totalStockValue: Double get() = purchasePrice * stockQty
    @get:Exclude val totalRetailValue: Double get() = sellingPrice * stockQty
    @get:Exclude val expectedProfitPerUnit: Double get() = sellingPrice - purchasePrice
    @get:Exclude val expectedTotalProfit: Double get() = expectedProfitPerUnit * stockQty
    @get:Exclude val outOfStock: Boolean get() = stockQty <= 0L
    @get:Exclude val lowStock: Boolean get() = stockQty in 1L..minStockLevel

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mapOf(
            "userId" to uid,
            "name" to name.trim().take(120),
            "sku" to sku.trim().take(60),
            "category" to category.trim().ifBlank { "General" }.take(60),
            "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
            "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
            "stockQty" to stockQty.coerceAtLeast(0L),
            "minStockLevel" to minStockLevel.coerceAtLeast(0L),
            "description" to description.trim().take(500),
            "imageBase64" to imageBase64?.take(150000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mapOf(
            "name" to name.trim().take(120),
            "sku" to sku.trim().take(60),
            "category" to category.trim().ifBlank { "General" }.take(60),
            "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
            "sellingPrice" to sellingPrice.coerceAtLeast(0.0),
            "stockQty" to stockQty.coerceAtLeast(0L),
            "minStockLevel" to minStockLevel.coerceAtLeast(0L),
            "description" to description.trim().take(500),
            "imageBase64" to imageBase64?.take(150000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val productSku: String = "",
    val type: String = MovementType.ADJUSTMENT.name,
    val quantityDelta: Long = 0L,
    val previousQty: Long = 0L,
    val newQty: Long = 0L,
    val unitCost: Double = 0.0,
    val reason: String = "",
    val referenceId: String? = null,
    val occurredAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val movementType: MovementType get() = MovementType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val totalPurchases: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactNumber: String = "",
    val address: String = "",
    val totalPurchaseAmount: Double = 0.0,
    val totalPaid: Double = 0.0,
    val pendingPayment: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SaleLineItem(
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val quantity: Long = 0L,
    val unitPrice: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val lineCost: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "sku" to sku,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "purchasePrice" to purchasePrice,
        "lineTotal" to lineTotal,
        "lineCost" to lineCost
    )
}

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String? = null,
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val items: List<SaleLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val totalCost: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentType: String = "",
    val paymentStatus: String = PaymentStatus.PAID.name,
    val notes: String = "",
    val saleDateMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    @get:Exclude val statusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    @get:Exclude val paymentTypeEnum: PaymentType
        get() = if (paymentType.isNotBlank()) PaymentType.fromRaw(paymentType)
        else when {
            remainingBalance <= 0.01 -> PaymentType.FULL
            paidAmount > 0.01 -> PaymentType.PARTIAL
            else -> PaymentType.PENDING
        }
    @get:Exclude val netRevenue: Double get() = (subtotal - discount).coerceAtLeast(0.0)
    @get:Exclude val grossProfit: Double get() = netRevenue - totalCost
}

@Keep
@IgnoreExtraProperties
data class PurchaseLineItem(
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val quantity: Long = 0L,
    val unitCost: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "sku" to sku,
        "quantity" to quantity,
        "unitCost" to unitCost,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val referenceNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val items: List<PurchaseLineItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val pendingAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PAID.name,
    val notes: String = "",
    val purchaseDateMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val statusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Other Expenses",
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val expenseDateMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partyType: String = PartyType.CUSTOMER.name,
    val partyId: String = "",
    val partyName: String = "",
    val referenceId: String? = null,
    val referenceLabel: String? = null,
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val notes: String = "",
    val paymentDateMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude val partyTypeEnum: PartyType get() = PartyType.fromRaw(partyType)
    @get:Exclude val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}
