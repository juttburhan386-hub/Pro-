package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.MovementType
import com.example.data.model.PartyType
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentType
import com.example.data.model.Product
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineItem
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.ShopSettings
import com.example.data.model.StockMovement
import com.example.data.model.Supplier
import com.example.util.FinancialCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToLong

data class CartLineDraft(
    val product: Product,
    val quantity: Long,
    val unitPrice: Double
)

data class PurchaseLineDraft(
    val product: Product,
    val quantity: Long,
    val unitCost: Double
)

data class NewCustomerDraft(
    val name: String,
    val phone: String = "",
    val address: String = ""
)

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in account changed; please retry.")
        }
        return uid
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        expectedUid: String,
        collectionName: String,
        orderField: String? = null,
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId(expectedUid)
        val path = "users/$uid/$collectionName"
        val baseRef = userRoot(uid).collection(collectionName)
        val query: Query = if (orderField != null) {
            baseRef.orderBy(
                orderField,
                if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            )
        } else {
            baseRef
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<ShopSettings> = flow {
        val uid = requireUserId(userId)
        val docRef = userRoot(uid).collection("shop_settings").document("profile")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            ShopSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: ShopSettings(userId = uid)
                    } else {
                        ShopSettings(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> =
        observeCollection(userId, "products", orderField = "name", descending = false)

    fun observeStockMovements(userId: String): Flow<List<StockMovement>> =
        observeCollection(userId, "stock_movements", orderField = "occurredAtMillis", descending = true)

    fun observeCustomers(userId: String): Flow<List<Customer>> =
        observeCollection(userId, "customers", orderField = "name", descending = false)

    fun observeSuppliers(userId: String): Flow<List<Supplier>> =
        observeCollection(userId, "suppliers", orderField = "name", descending = false)

    fun observeSales(userId: String): Flow<List<Sale>> =
        observeCollection(userId, "sales", orderField = "saleDateMillis", descending = true)

    fun observePurchases(userId: String): Flow<List<Purchase>> =
        observeCollection(userId, "purchases", orderField = "purchaseDateMillis", descending = true)

    fun observeExpenses(userId: String): Flow<List<Expense>> =
        observeCollection(userId, "expenses", orderField = "expenseDateMillis", descending = true)

    fun observePayments(userId: String): Flow<List<Payment>> =
        observeCollection(userId, "payments", orderField = "paymentDateMillis", descending = true)

    suspend fun ensureDefaultSettings(userId: String): Result<Unit> {
        var path = "users/$userId/shop_settings/profile"
        return try {
            val uid = requireUserId(userId)
            val ref = userRoot(uid).collection("shop_settings").document("profile")
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(ShopSettings(userId = uid).toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(userId: String, settings: ShopSettings): Result<Unit> {
        var path = "users/$userId/shop_settings/profile"
        return try {
            val uid = requireUserId(userId)
            require(settings.shopName.isNotBlank()) { "Shop name is required." }
            require(settings.taxRatePercent in 0.0..100.0) { "Tax rate must be between 0% and 100%." }
            val ref = userRoot(uid).collection("shop_settings").document("profile")
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = settings.toUpdateMap().toMutableMap()
                if (settings.shopLogoBase64 == null && existing.contains("shopLogoBase64")) {
                    updates["shopLogoBase64"] = FieldValue.delete()
                }
                ref.update(updates).await()
            } else {
                ref.set(settings.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(userId: String, product: Product): Result<String> {
        var path = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            require(product.name.isNotBlank()) { "Product name is required." }
            require(product.sku.isNotBlank()) { "Product ID / SKU is required." }
            require(product.category.isNotBlank()) { "Category is required." }
            require(product.purchasePrice >= 0.0) { "Purchase price cannot be negative." }
            require(product.sellingPrice >= 0.0) { "Selling price cannot be negative." }
            require(product.stockQty >= 0L) { "Stock quantity cannot be negative." }
            require(product.minStockLevel >= 0L) { "Minimum stock level cannot be negative." }

            val col = userRoot(uid).collection("products")
            if (product.id.isBlank()) {
                val docRef = col.document()
                path = docRef.path
                db.runTransaction { tx ->
                    tx.set(docRef, product.toCreateMap(uid))
                    if (product.stockQty > 0L) {
                        val movRef = userRoot(uid).collection("stock_movements").document()
                        tx.set(
                            movRef,
                            buildMovementMap(
                                uid = uid,
                                productId = docRef.id,
                                productName = product.name.trim().take(120),
                                productSku = product.sku.trim().take(60),
                                type = MovementType.STOCK_IN,
                                delta = product.stockQty,
                                previousQty = 0L,
                                newQty = product.stockQty,
                                unitCost = product.purchasePrice,
                                reason = "Initial opening stock",
                                referenceId = null,
                                occurredAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                    docRef.id
                }.await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(product.id)
                path = docRef.path
                val existingSnap = docRef.get().await()
                val oldQty = existingSnap.getLong("stockQty") ?: 0L
                val delta = product.stockQty - oldQty
                db.runTransaction { tx ->
                    val updates = product.toUpdateMap().toMutableMap()
                    if (product.imageBase64 == null && existingSnap.contains("imageBase64")) {
                        updates["imageBase64"] = FieldValue.delete()
                    }
                    tx.update(docRef, updates)
                    if (delta != 0L) {
                        val movRef = userRoot(uid).collection("stock_movements").document()
                        tx.set(
                            movRef,
                            buildMovementMap(
                                uid = uid,
                                productId = product.id,
                                productName = product.name.trim().take(120),
                                productSku = product.sku.trim().take(60),
                                type = MovementType.ADJUSTMENT,
                                delta = delta,
                                previousQty = oldQty,
                                newQty = product.stockQty,
                                unitCost = product.purchasePrice,
                                reason = "Stock updated from product editor",
                                referenceId = null,
                                occurredAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                    product.id
                }.await()
                Result.success(product.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        var path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "Invalid product ID." }
            val ref = userRoot(uid).collection("products").document(productId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(
        userId: String,
        productId: String,
        movementType: MovementType,
        quantityInput: Long,
        reason: String,
        unitCost: Double? = null
    ): Result<Unit> {
        var path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "Select a product." }
            require(reason.isNotBlank()) { "Please provide a reason for this stock adjustment." }
            require(
                movementType == MovementType.STOCK_IN ||
                    movementType == MovementType.STOCK_OUT ||
                    movementType == MovementType.ADJUSTMENT
            ) { "Invalid adjustment type." }
            if (movementType != MovementType.ADJUSTMENT) {
                require(quantityInput > 0L) { "Quantity must be greater than zero." }
            } else {
                require(quantityInput >= 0L) { "Adjusted stock quantity cannot be negative." }
            }

            val prodRef = userRoot(uid).collection("products").document(productId)
            path = prodRef.path
            val movRef = userRoot(uid).collection("stock_movements").document()

            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                if (!snap.exists()) throw IllegalStateException("Product not found.")
                val currentQty = (snap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                val productName = snap.getString("name") ?: "Product"
                val productSku = snap.getString("sku") ?: "SKU"
                val currentCost = snap.getDouble("purchasePrice") ?: 0.0

                val newQty = when (movementType) {
                    MovementType.STOCK_IN -> currentQty + quantityInput
                    MovementType.STOCK_OUT -> {
                        if (currentQty < quantityInput) {
                            throw IllegalStateException("Insufficient stock for $productName (Available: $currentQty).")
                        }
                        currentQty - quantityInput
                    }
                    MovementType.ADJUSTMENT -> quantityInput
                    else -> currentQty
                }
                val delta = newQty - currentQty
                if (delta == 0L) {
                    throw IllegalStateException("New quantity matches current stock ($currentQty).")
                }
                val prodUpdates = mutableMapOf<String, Any>(
                    "stockQty" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val effectiveCost = unitCost?.takeIf { it >= 0.0 } ?: currentCost
                if (movementType == MovementType.STOCK_IN && unitCost != null && unitCost >= 0.0) {
                    prodUpdates["purchasePrice"] = unitCost
                }
                tx.update(prodRef, prodUpdates)
                tx.set(
                    movRef,
                    buildMovementMap(
                        uid = uid,
                        productId = productId,
                        productName = productName,
                        productSku = productSku,
                        type = movementType,
                        delta = delta,
                        previousQty = currentQty,
                        newQty = newQty,
                        unitCost = effectiveCost,
                        reason = reason.trim().take(200),
                        referenceId = null,
                        occurredAtMillis = System.currentTimeMillis()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createSale(
        userId: String,
        customer: Customer?,
        newCustomer: NewCustomerDraft? = null,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmountInput: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType = PaymentType.FULL,
        notes: String,
        saleDateMillis: Long = System.currentTimeMillis(),
        clientSaleId: String? = null
    ): Result<Sale> {
        var path = "users/$userId/sales"
        return try {
            val uid = requireUserId(userId)
            require(cartLines.isNotEmpty()) { "Add at least one product to the sale." }
            require(cartLines.size <= 100) { "A single sale can contain up to 100 line items." }
            require(discount >= 0.0) { "Discount cannot be negative." }
            require(paidAmountInput >= 0.0) { "Amount received cannot be negative." }
            cartLines.forEach { line ->
                require(line.quantity > 0L) { "Quantity for ${line.product.name} must be at least 1." }
                require(line.unitPrice >= 0.0) { "Price for ${line.product.name} cannot be negative." }
            }

            val trimmedNewName = newCustomer?.name?.trim().orEmpty()
            val trimmedNewPhone = newCustomer?.phone?.trim().orEmpty()
            val trimmedNewAddress = newCustomer?.address?.trim().orEmpty()
            val shouldCreateCustomer = customer?.id.isNullOrBlank() && trimmedNewName.isNotBlank()

            val settingsRef = userRoot(uid).collection("shop_settings").document("profile")
            val salesCol = userRoot(uid).collection("sales")
            val safeClientId = clientSaleId?.trim()?.takeIf {
                it.isNotEmpty() && it.length <= 128 && it.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
            }
            val saleRef = if (safeClientId != null) salesCol.document(safeClientId) else salesCol.document()
            path = saleRef.path

            val existingCustomerRef = customer?.id?.takeIf { it.isNotBlank() }?.let {
                userRoot(uid).collection("customers").document(it)
            }
            val newCustomerRef = if (shouldCreateCustomer) {
                userRoot(uid).collection("customers").document()
            } else {
                null
            }

            val createdSale = db.runTransaction { tx ->
                // Guard against duplicate sale creation when same clientSaleId is retried/double-clicked
                val existingSaleSnap = if (safeClientId != null) tx.get(saleRef) else null
                if (existingSaleSnap != null && existingSaleSnap.exists()) {
                    val existingObj = existingSaleSnap.toObject(
                        Sale::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (existingObj != null) return@runTransaction existingObj
                }

                val settingsSnap = tx.get(settingsRef)
                val customerSnap = existingCustomerRef?.let { tx.get(it) }
                val productSnaps = cartLines.map { line ->
                    line to tx.get(userRoot(uid).collection("products").document(line.product.id))
                }

                val currentInvoiceNum = if (settingsSnap.exists()) {
                    (settingsSnap.getLong("nextInvoiceNumber") ?: 1001L).coerceAtLeast(1L)
                } else {
                    1001L
                }
                val invoiceNumber = "INV-$currentInvoiceNum"

                val lineItems = mutableListOf<SaleLineItem>()
                var subtotal = 0.0
                var totalCost = 0.0
                val stockUpdates = mutableListOf<Triple<String, Long, Long>>() // prodId, prev, new

                for ((draft, prodSnap) in productSnaps) {
                    if (!prodSnap.exists()) {
                        throw IllegalStateException("${draft.product.name} no longer exists in inventory.")
                    }
                    val currentStock = (prodSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                    if (currentStock < draft.quantity) {
                        throw IllegalStateException(
                            "Insufficient stock for ${draft.product.name} (Available: $currentStock, Requested: ${draft.quantity})."
                        )
                    }
                    val purchasePrice = (prodSnap.getDouble("purchasePrice") ?: draft.product.purchasePrice).coerceAtLeast(0.0)
                    val lineTotal = roundCurrency(draft.unitPrice * draft.quantity)
                    val lineCost = roundCurrency(purchasePrice * draft.quantity)
                    subtotal += lineTotal
                    totalCost += lineCost
                    val newStock = currentStock - draft.quantity
                    stockUpdates.add(Triple(draft.product.id, currentStock, newStock))
                    lineItems.add(
                        SaleLineItem(
                            productId = draft.product.id,
                            productName = prodSnap.getString("name") ?: draft.product.name,
                            sku = prodSnap.getString("sku") ?: draft.product.sku,
                            quantity = draft.quantity,
                            unitPrice = draft.unitPrice,
                            purchasePrice = purchasePrice,
                            lineTotal = lineTotal,
                            lineCost = lineCost
                        )
                    )
                }

                subtotal = roundCurrency(subtotal)
                totalCost = roundCurrency(totalCost)
                val safeDiscount = roundCurrency(discount.coerceIn(0.0, subtotal))
                val netAfterDiscount = roundCurrency((subtotal - safeDiscount).coerceAtLeast(0.0))
                val taxAmount = if (applyTax && taxRatePercent > 0.0) {
                    roundCurrency(netAfterDiscount * (taxRatePercent / 100.0))
                } else {
                    0.0
                }
                val totalAmount = roundCurrency(netAfterDiscount + taxAmount)

                if (paidAmountInput > totalAmount + 0.01) {
                    throw IllegalStateException("Amount received cannot exceed the total bill.")
                }

                val paymentCalc = FinancialCalculator.calculateSalePayment(
                    totalBillInput = totalAmount,
                    selectedPaymentType = paymentType,
                    rawAmountReceivedInput = when (paymentType) {
                        PaymentType.FULL -> totalAmount
                        PaymentType.PENDING -> 0.0
                        PaymentType.PARTIAL -> paidAmountInput
                    }
                )
                if (paymentCalc.validationError != null) {
                    throw IllegalStateException(paymentCalc.validationError)
                }

                val paidAmount = paymentCalc.amountReceived
                val remainingBalance = paymentCalc.remainingBalance
                val paymentStatus = paymentCalc.paymentStatus

                val hasExistingCustomer = existingCustomerRef != null && customerSnap != null && customerSnap.exists()
                val effectiveCustomerRef = when {
                    hasExistingCustomer -> existingCustomerRef
                    newCustomerRef != null -> newCustomerRef
                    else -> null
                }

                if (effectiveCustomerRef == null && remainingBalance > 0.01) {
                    throw IllegalStateException("Enter customer name and phone number or select a customer for partial or pending payments.")
                }

                // Perform all writes after reads
                if (settingsSnap.exists()) {
                    tx.update(
                        settingsRef,
                        mapOf(
                            "nextInvoiceNumber" to currentInvoiceNum + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        settingsRef,
                        ShopSettings(userId = uid, nextInvoiceNumber = currentInvoiceNum + 1L).toCreateMap(uid)
                    )
                }

                for (i in lineItems.indices) {
                    val item = lineItems[i]
                    val (_, prevQty, newQty) = stockUpdates[i]
                    val prodRef = userRoot(uid).collection("products").document(item.productId)
                    tx.update(
                        prodRef,
                        mapOf(
                            "stockQty" to newQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val movRef = userRoot(uid).collection("stock_movements").document()
                    tx.set(
                        movRef,
                        buildMovementMap(
                            uid = uid,
                            productId = item.productId,
                            productName = item.productName,
                            productSku = item.sku,
                            type = MovementType.SALE,
                            delta = -item.quantity,
                            previousQty = prevQty,
                            newQty = newQty,
                            unitCost = item.purchasePrice,
                            reason = "Sale $invoiceNumber",
                            referenceId = saleRef.id,
                            occurredAtMillis = saleDateMillis
                        )
                    )
                }

                val effectiveCustomerName: String
                val effectiveCustomerPhone: String
                val effectiveCustomerAddress: String

                when {
                    hasExistingCustomer && existingCustomerRef != null && customerSnap != null -> {
                        effectiveCustomerName = (customerSnap.getString("name") ?: customer?.name ?: "Customer").take(120)
                        val savedPhone = customerSnap.getString("phone").orEmpty()
                        val savedAddr = customerSnap.getString("address").orEmpty()
                        effectiveCustomerPhone = savedPhone.ifBlank { customer?.phone.orEmpty() }.take(40)
                        effectiveCustomerAddress = savedAddr.ifBlank { customer?.address.orEmpty() }.take(250)

                        val prevPurchases = customerSnap.getDouble("totalPurchases") ?: 0.0
                        val prevPaid = customerSnap.getDouble("totalPaid") ?: 0.0
                        val prevOutstanding = customerSnap.getDouble("outstandingBalance") ?: 0.0
                        tx.update(
                            existingCustomerRef,
                            mapOf(
                                "totalPurchases" to roundCurrency(prevPurchases + totalAmount),
                                "totalPaid" to roundCurrency(prevPaid + paidAmount),
                                "outstandingBalance" to roundCurrency(prevOutstanding + remainingBalance),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    newCustomerRef != null -> {
                        effectiveCustomerName = trimmedNewName.take(120)
                        effectiveCustomerPhone = trimmedNewPhone.take(40)
                        effectiveCustomerAddress = trimmedNewAddress.take(250)
                        tx.set(
                            newCustomerRef,
                            mapOf(
                                "userId" to uid,
                                "name" to effectiveCustomerName,
                                "phone" to effectiveCustomerPhone,
                                "address" to effectiveCustomerAddress,
                                "totalPurchases" to totalAmount,
                                "totalPaid" to paidAmount,
                                "outstandingBalance" to remainingBalance,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    else -> {
                        effectiveCustomerName = "Walk-in Customer"
                        effectiveCustomerPhone = ""
                        effectiveCustomerAddress = ""
                    }
                }

                if (effectiveCustomerRef != null && paidAmount > 0.0) {
                    val payRef = userRoot(uid).collection("payments").document()
                    tx.set(
                        payRef,
                        buildPaymentMap(
                            uid = uid,
                            partyType = PartyType.CUSTOMER,
                            partyId = effectiveCustomerRef.id,
                            partyName = effectiveCustomerName,
                            referenceId = saleRef.id,
                            referenceLabel = invoiceNumber,
                            amount = paidAmount,
                            paymentMethod = paymentMethod,
                            notes = if (paymentStatus == PaymentStatus.PAID) {
                                "Full payment on $invoiceNumber"
                            } else {
                                "Initial payment on $invoiceNumber"
                            },
                            paymentDateMillis = saleDateMillis
                        )
                    )
                }

                val salePayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "invoiceNumber" to invoiceNumber,
                    "customerName" to effectiveCustomerName,
                    "customerPhone" to effectiveCustomerPhone,
                    "customerAddress" to effectiveCustomerAddress,
                    "items" to lineItems.map { it.toMap() },
                    "subtotal" to subtotal,
                    "discount" to safeDiscount,
                    "taxAmount" to taxAmount,
                    "totalAmount" to totalAmount,
                    "totalCost" to totalCost,
                    "paidAmount" to paidAmount,
                    "remainingBalance" to remainingBalance,
                    "paymentMethod" to paymentMethod.name,
                    "paymentType" to paymentType.name,
                    "paymentStatus" to paymentStatus.name,
                    "notes" to notes.trim().take(300),
                    "saleDateMillis" to saleDateMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (effectiveCustomerRef != null) {
                    salePayload["customerId"] = effectiveCustomerRef.id
                }
                tx.set(saleRef, salePayload)

                Sale(
                    id = saleRef.id,
                    userId = uid,
                    invoiceNumber = invoiceNumber,
                    customerId = effectiveCustomerRef?.id,
                    customerName = effectiveCustomerName,
                    customerPhone = effectiveCustomerPhone,
                    customerAddress = effectiveCustomerAddress,
                    items = lineItems,
                    subtotal = subtotal,
                    discount = safeDiscount,
                    taxAmount = taxAmount,
                    totalAmount = totalAmount,
                    totalCost = totalCost,
                    paidAmount = paidAmount,
                    remainingBalance = remainingBalance,
                    paymentMethod = paymentMethod.name,
                    paymentType = paymentType.name,
                    paymentStatus = paymentStatus.name,
                    notes = notes.trim().take(300),
                    saleDateMillis = saleDateMillis
                )
            }.await()

            Result.success(createdSale)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSaleInvoice(
        userId: String,
        originalSale: Sale,
        updatedLines: List<CartLineDraft>,
        discount: Double,
        paidAmountInput: Double,
        paymentMethod: PaymentMethod,
        notes: String
    ): Result<Unit> {
        var path = "users/$userId/sales/${originalSale.id}"
        return try {
            val uid = requireUserId(userId)
            require(originalSale.id.isNotBlank()) { "Invalid sale ID." }
            require(updatedLines.isNotEmpty()) { "Invoice must contain at least one item." }
            require(discount >= 0.0) { "Discount cannot be negative." }
            require(paidAmountInput >= 0.0) { "Paid amount cannot be negative." }

            val saleRef = userRoot(uid).collection("sales").document(originalSale.id)
            path = saleRef.path
            val customerRef = originalSale.customerId?.takeIf { it.isNotBlank() }?.let {
                userRoot(uid).collection("customers").document(it)
            }

            val allProductIds = (originalSale.items.map { it.productId } + updatedLines.map { it.product.id }).distinct()

            db.runTransaction { tx ->
                val customerSnap = customerRef?.let { tx.get(it) }
                val prodSnaps = allProductIds.associateWith { id ->
                    tx.get(userRoot(uid).collection("products").document(id))
                }

                val oldQtyByProd = originalSale.items.groupBy { it.productId }
                    .mapValues { (_, items) -> items.sumOf { it.quantity } }
                val newQtyByProd = updatedLines.groupBy { it.product.id }
                    .mapValues { (_, items) -> items.sumOf { it.quantity } }

                for (prodId in allProductIds) {
                    val snap = prodSnaps[prodId]
                    val currentStock = (snap?.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                    val oldQ = oldQtyByProd[prodId] ?: 0L
                    val newQ = newQtyByProd[prodId] ?: 0L
                    val netRestore = oldQ - newQ
                    val resultingStock = currentStock + netRestore
                    if (resultingStock < 0L) {
                        val prodName = snap?.getString("name") ?: prodId
                        throw IllegalStateException("Insufficient stock for $prodName.")
                    }
                    if (snap != null && snap.exists() && netRestore != 0L) {
                        tx.update(
                            snap.reference,
                            mapOf(
                                "stockQty" to resultingStock,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val movRef = userRoot(uid).collection("stock_movements").document()
                        tx.set(
                            movRef,
                            buildMovementMap(
                                uid = uid,
                                productId = prodId,
                                productName = snap.getString("name") ?: prodId,
                                productSku = snap.getString("sku") ?: "SKU",
                                type = MovementType.ADJUSTMENT,
                                delta = netRestore,
                                previousQty = currentStock,
                                newQty = resultingStock,
                                unitCost = snap.getDouble("purchasePrice") ?: 0.0,
                                reason = "Invoice ${originalSale.invoiceNumber} edited",
                                referenceId = originalSale.id,
                                occurredAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                }

                val newItems = updatedLines.map { draft ->
                    val snap = prodSnaps[draft.product.id]
                    val cost = snap?.getDouble("purchasePrice") ?: draft.product.purchasePrice
                    SaleLineItem(
                        productId = draft.product.id,
                        productName = snap?.getString("name") ?: draft.product.name,
                        sku = snap?.getString("sku") ?: draft.product.sku,
                        quantity = draft.quantity,
                        unitPrice = draft.unitPrice,
                        purchasePrice = cost,
                        lineTotal = roundCurrency(draft.unitPrice * draft.quantity),
                        lineCost = roundCurrency(cost * draft.quantity)
                    )
                }

                val subtotal = roundCurrency(newItems.sumOf { it.lineTotal })
                val totalCost = roundCurrency(newItems.sumOf { it.lineCost })
                val safeDiscount = roundCurrency(discount.coerceIn(0.0, subtotal))
                val netAfterDiscount = roundCurrency((subtotal - safeDiscount).coerceAtLeast(0.0))
                val taxRatio = if (originalSale.subtotal > originalSale.discount) {
                    originalSale.taxAmount / (originalSale.subtotal - originalSale.discount)
                } else 0.0
                val taxAmount = roundCurrency(netAfterDiscount * taxRatio.coerceAtLeast(0.0))
                val totalAmount = roundCurrency(netAfterDiscount + taxAmount)
                if (paidAmountInput > totalAmount + 0.01) {
                    throw IllegalStateException("Paid amount cannot exceed the total bill.")
                }
                val paidAmount = roundCurrency(paidAmountInput.coerceIn(0.0, totalAmount))
                val remainingBalance = roundCurrency((totalAmount - paidAmount).coerceAtLeast(0.0)).let {
                    if (it <= 0.01) 0.0 else it
                }
                val status = when {
                    remainingBalance <= 0.01 -> PaymentStatus.PAID
                    paidAmount > 0.0 -> PaymentStatus.PARTIAL
                    else -> PaymentStatus.PENDING
                }
                val derivedType = when (status) {
                    PaymentStatus.PAID -> PaymentType.FULL
                    PaymentStatus.PARTIAL -> PaymentType.PARTIAL
                    PaymentStatus.PENDING -> PaymentType.PENDING
                }

                if (customerRef == null && remainingBalance > 0.01) {
                    throw IllegalStateException("Walk-in sales must be paid in full.")
                }

                if (customerRef != null && customerSnap != null && customerSnap.exists()) {
                    val deltaTotal = totalAmount - originalSale.totalAmount
                    val deltaPaid = paidAmount - originalSale.paidAmount
                    val deltaRemaining = remainingBalance - originalSale.remainingBalance
                    val prevPurchases = customerSnap.getDouble("totalPurchases") ?: 0.0
                    val prevPaid = customerSnap.getDouble("totalPaid") ?: 0.0
                    val prevOut = customerSnap.getDouble("outstandingBalance") ?: 0.0
                    tx.update(
                        customerRef,
                        mapOf(
                            "totalPurchases" to max(0.0, roundCurrency(prevPurchases + deltaTotal)),
                            "totalPaid" to max(0.0, roundCurrency(prevPaid + deltaPaid)),
                            "outstandingBalance" to max(0.0, roundCurrency(prevOut + deltaRemaining)),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    saleRef,
                    mapOf(
                        "items" to newItems.map { it.toMap() },
                        "subtotal" to subtotal,
                        "discount" to safeDiscount,
                        "taxAmount" to taxAmount,
                        "totalAmount" to totalAmount,
                        "totalCost" to totalCost,
                        "paidAmount" to paidAmount,
                        "remainingBalance" to remainingBalance,
                        "paymentMethod" to paymentMethod.name,
                        "paymentType" to derivedType.name,
                        "paymentStatus" to status.name,
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSale(userId: String, sale: Sale): Result<Unit> {
        var path = "users/$userId/sales/${sale.id}"
        return try {
            val uid = requireUserId(userId)
            val saleRef = userRoot(uid).collection("sales").document(sale.id)
            path = saleRef.path
            val customerRef = sale.customerId?.takeIf { it.isNotBlank() }?.let {
                userRoot(uid).collection("customers").document(it)
            }
            val prodIds = sale.items.map { it.productId }.distinct()

            db.runTransaction { tx ->
                val customerSnap = customerRef?.let { tx.get(it) }
                val prodSnaps = prodIds.associateWith { id ->
                    tx.get(userRoot(uid).collection("products").document(id))
                }

                sale.items.groupBy { it.productId }.forEach { (prodId, items) ->
                    val snap = prodSnaps[prodId]
                    if (snap != null && snap.exists()) {
                        val restoreQty = items.sumOf { it.quantity }
                        val prevQty = (snap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                        val newQty = prevQty + restoreQty
                        tx.update(
                            snap.reference,
                            mapOf(
                                "stockQty" to newQty,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (restoreQty > 0L) {
                            val movRef = userRoot(uid).collection("stock_movements").document()
                            tx.set(
                                movRef,
                                buildMovementMap(
                                    uid = uid,
                                    productId = prodId,
                                    productName = snap.getString("name") ?: items.first().productName,
                                    productSku = snap.getString("sku") ?: items.first().sku,
                                    type = MovementType.ADJUSTMENT,
                                    delta = restoreQty,
                                    previousQty = prevQty,
                                    newQty = newQty,
                                    unitCost = snap.getDouble("purchasePrice") ?: items.first().purchasePrice,
                                    reason = "Reversed deleted ${sale.invoiceNumber}",
                                    referenceId = sale.id,
                                    occurredAtMillis = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }

                if (customerRef != null && customerSnap != null && customerSnap.exists()) {
                    val prevPurchases = customerSnap.getDouble("totalPurchases") ?: 0.0
                    val prevPaid = customerSnap.getDouble("totalPaid") ?: 0.0
                    val prevOut = customerSnap.getDouble("outstandingBalance") ?: 0.0
                    tx.update(
                        customerRef,
                        mapOf(
                            "totalPurchases" to max(0.0, roundCurrency(prevPurchases - sale.totalAmount)),
                            "totalPaid" to max(0.0, roundCurrency(prevPaid - sale.paidAmount)),
                            "outstandingBalance" to max(0.0, roundCurrency(prevOut - sale.remainingBalance)),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.delete(saleRef)
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomer(userId: String, customer: Customer): Result<Unit> {
        var path = "users/$userId/customers"
        return try {
            val uid = requireUserId(userId)
            require(customer.name.isNotBlank()) { "Customer name is required." }
            val col = userRoot(uid).collection("customers")
            if (customer.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to customer.name.trim().take(120),
                    "phone" to customer.phone.trim().take(40),
                    "address" to customer.address.trim().take(250),
                    "totalPurchases" to 0.0,
                    "totalPaid" to 0.0,
                    "outstandingBalance" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val ref = col.document(customer.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to customer.name.trim().take(120),
                        "phone" to customer.phone.trim().take(40),
                        "address" to customer.address.trim().take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(userId: String, customerId: String): Result<Unit> {
        var path = "users/$userId/customers/$customerId"
        return try {
            val uid = requireUserId(userId)
            val ref = userRoot(uid).collection("customers").document(customerId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSupplier(userId: String, supplier: Supplier): Result<Unit> {
        var path = "users/$userId/suppliers"
        return try {
            val uid = requireUserId(userId)
            require(supplier.name.isNotBlank()) { "Supplier name is required." }
            val col = userRoot(uid).collection("suppliers")
            if (supplier.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to supplier.name.trim().take(120),
                    "contactNumber" to supplier.contactNumber.trim().take(40),
                    "address" to supplier.address.trim().take(250),
                    "totalPurchaseAmount" to 0.0,
                    "totalPaid" to 0.0,
                    "pendingPayment" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val ref = col.document(supplier.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to supplier.name.trim().take(120),
                        "contactNumber" to supplier.contactNumber.trim().take(40),
                        "address" to supplier.address.trim().take(250),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(userId: String, supplierId: String): Result<Unit> {
        var path = "users/$userId/suppliers/$supplierId"
        return try {
            val uid = requireUserId(userId)
            val ref = userRoot(uid).collection("suppliers").document(supplierId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createSupplierPurchase(
        userId: String,
        supplier: Supplier,
        lines: List<PurchaseLineDraft>,
        paidAmountInput: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        purchaseDateMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var path = "users/$userId/purchases"
        return try {
            val uid = requireUserId(userId)
            require(supplier.id.isNotBlank()) { "Select a supplier." }
            require(lines.isNotEmpty()) { "Add at least one product to the purchase." }
            require(lines.size <= 100) { "Maximum 100 items per purchase." }
            require(paidAmountInput >= 0.0) { "Paid amount cannot be negative." }
            lines.forEach {
                require(it.quantity > 0L) { "Quantity for ${it.product.name} must be positive." }
                require(it.unitCost >= 0.0) { "Cost for ${it.product.name} cannot be negative." }
            }

            val supplierRef = userRoot(uid).collection("suppliers").document(supplier.id)
            val purchaseRef = userRoot(uid).collection("purchases").document()
            path = purchaseRef.path
            val refCode = "PO-${(purchaseDateMillis % 1000000L).toString().padStart(4, '0')}"

            db.runTransaction { tx ->
                val supplierSnap = tx.get(supplierRef)
                if (!supplierSnap.exists()) throw IllegalStateException("Supplier not found.")
                val prodSnaps = lines.map { draft ->
                    draft to tx.get(userRoot(uid).collection("products").document(draft.product.id))
                }

                val purchaseItems = mutableListOf<PurchaseLineItem>()
                var totalAmount = 0.0
                val stockInfo = mutableListOf<Triple<String, Long, Long>>()

                for ((draft, prodSnap) in prodSnaps) {
                    if (!prodSnap.exists()) {
                        throw IllegalStateException("${draft.product.name} not found in inventory.")
                    }
                    val prevQty = (prodSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                    val newQty = prevQty + draft.quantity
                    val lineTotal = roundCurrency(draft.unitCost * draft.quantity)
                    totalAmount += lineTotal
                    stockInfo.add(Triple(draft.product.id, prevQty, newQty))
                    purchaseItems.add(
                        PurchaseLineItem(
                            productId = draft.product.id,
                            productName = prodSnap.getString("name") ?: draft.product.name,
                            sku = prodSnap.getString("sku") ?: draft.product.sku,
                            quantity = draft.quantity,
                            unitCost = draft.unitCost,
                            lineTotal = lineTotal
                        )
                    )
                }

                totalAmount = roundCurrency(totalAmount)
                val paidAmount = roundCurrency(paidAmountInput.coerceIn(0.0, totalAmount))
                val pendingAmount = roundCurrency((totalAmount - paidAmount).coerceAtLeast(0.0))
                val status = when {
                    pendingAmount <= 0.01 -> PaymentStatus.PAID
                    paidAmount > 0.0 -> PaymentStatus.PARTIAL
                    else -> PaymentStatus.PENDING
                }

                for (i in purchaseItems.indices) {
                    val item = purchaseItems[i]
                    val (_, prevQty, newQty) = stockInfo[i]
                    val prodRef = userRoot(uid).collection("products").document(item.productId)
                    tx.update(
                        prodRef,
                        mapOf(
                            "stockQty" to newQty,
                            "purchasePrice" to item.unitCost,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val movRef = userRoot(uid).collection("stock_movements").document()
                    tx.set(
                        movRef,
                        buildMovementMap(
                            uid = uid,
                            productId = item.productId,
                            productName = item.productName,
                            productSku = item.sku,
                            type = MovementType.PURCHASE,
                            delta = item.quantity,
                            previousQty = prevQty,
                            newQty = newQty,
                            unitCost = item.unitCost,
                            reason = "Purchase $refCode from ${supplier.name}",
                            referenceId = purchaseRef.id,
                            occurredAtMillis = purchaseDateMillis
                        )
                    )
                }

                val prevTotal = supplierSnap.getDouble("totalPurchaseAmount") ?: 0.0
                val prevPaid = supplierSnap.getDouble("totalPaid") ?: 0.0
                val prevPending = supplierSnap.getDouble("pendingPayment") ?: 0.0
                tx.update(
                    supplierRef,
                    mapOf(
                        "totalPurchaseAmount" to roundCurrency(prevTotal + totalAmount),
                        "totalPaid" to roundCurrency(prevPaid + paidAmount),
                        "pendingPayment" to roundCurrency(prevPending + pendingAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (paidAmount > 0.0) {
                    val payRef = userRoot(uid).collection("payments").document()
                    tx.set(
                        payRef,
                        buildPaymentMap(
                            uid = uid,
                            partyType = PartyType.SUPPLIER,
                            partyId = supplier.id,
                            partyName = supplier.name,
                            referenceId = purchaseRef.id,
                            referenceLabel = refCode,
                            amount = paidAmount,
                            paymentMethod = paymentMethod,
                            notes = "Purchase payment $refCode",
                            paymentDateMillis = purchaseDateMillis
                        )
                    )
                }

                tx.set(
                    purchaseRef,
                    mapOf(
                        "userId" to uid,
                        "referenceNumber" to refCode,
                        "supplierId" to supplier.id,
                        "supplierName" to supplier.name.take(120),
                        "items" to purchaseItems.map { it.toMap() },
                        "totalAmount" to totalAmount,
                        "paidAmount" to paidAmount,
                        "pendingAmount" to pendingAmount,
                        "paymentStatus" to status.name,
                        "notes" to notes.trim().take(300),
                        "purchaseDateMillis" to purchaseDateMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExpense(userId: String, expense: Expense): Result<Unit> {
        var path = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            require(expense.category.isNotBlank()) { "Expense category is required." }
            require(expense.description.isNotBlank()) { "Expense description is required." }
            require(expense.amount > 0.0) { "Expense amount must be greater than zero." }
            val col = userRoot(uid).collection("expenses")
            if (expense.id.isBlank()) {
                val ref = col.document()
                path = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "category" to expense.category.trim().take(60),
                        "description" to expense.description.trim().take(250),
                        "amount" to roundCurrency(expense.amount),
                        "paymentMethod" to expense.methodEnum.name,
                        "expenseDateMillis" to expense.expenseDateMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = col.document(expense.id)
                path = ref.path
                ref.update(
                    mapOf(
                        "category" to expense.category.trim().take(60),
                        "description" to expense.description.trim().take(250),
                        "amount" to roundCurrency(expense.amount),
                        "paymentMethod" to expense.methodEnum.name,
                        "expenseDateMillis" to expense.expenseDateMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            val ref = userRoot(uid).collection("expenses").document(expenseId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCustomerPayment(
        userId: String,
        customer: Customer,
        linkedSale: Sale?,
        amountInput: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        paymentDateMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var path = "users/$userId/payments"
        return try {
            val uid = requireUserId(userId)
            require(customer.id.isNotBlank()) { "Select a customer." }
            require(amountInput > 0.0) { "Payment amount must be greater than zero." }
            val amount = roundCurrency(amountInput)
            val custRef = userRoot(uid).collection("customers").document(customer.id)
            val payRef = userRoot(uid).collection("payments").document()
            path = payRef.path
            val saleRef = linkedSale?.id?.takeIf { it.isNotBlank() }?.let {
                userRoot(uid).collection("sales").document(it)
            }

            db.runTransaction { tx ->
                val custSnap = tx.get(custRef)
                if (!custSnap.exists()) throw IllegalStateException("Customer not found.")
                val saleSnap = saleRef?.let { tx.get(it) }

                val currentOut = custSnap.getDouble("outstandingBalance") ?: 0.0
                val currentPaid = custSnap.getDouble("totalPaid") ?: 0.0
                if (amount > currentOut + 0.01) {
                    throw IllegalStateException("Payment exceeds outstanding balance.")
                }

                if (saleSnap != null && saleSnap.exists()) {
                    val saleTotal = saleSnap.getDouble("totalAmount") ?: 0.0
                    val saleRemaining = saleSnap.getDouble("remainingBalance") ?: 0.0
                    val salePaid = saleSnap.getDouble("paidAmount") ?: 0.0
                    val calc = FinancialCalculator.calculatePaymentCollection(
                        originalBillInput = saleTotal,
                        previouslyPaidInput = salePaid,
                        currentRemainingInput = saleRemaining,
                        rawNewPaymentInput = amount
                    )
                    if (calc.validationError != null) {
                        throw IllegalStateException(calc.validationError)
                    }
                    tx.update(
                        saleSnap.reference,
                        mapOf(
                            "paidAmount" to calc.updatedPaidTotal,
                            "remainingBalance" to calc.updatedRemaining,
                            "paymentStatus" to calc.updatedStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    custRef,
                    mapOf(
                        "totalPaid" to roundCurrency(currentPaid + amount),
                        "outstandingBalance" to max(0.0, roundCurrency(currentOut - amount)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val effectivePartyName = (custSnap.getString("name") ?: customer.name).take(120)
                tx.set(
                    payRef,
                    buildPaymentMap(
                        uid = uid,
                        partyType = PartyType.CUSTOMER,
                        partyId = customer.id,
                        partyName = effectivePartyName,
                        referenceId = linkedSale?.id,
                        referenceLabel = linkedSale?.invoiceNumber,
                        amount = amount,
                        paymentMethod = paymentMethod,
                        notes = notes.ifBlank {
                            if (linkedSale != null) "Payment for ${linkedSale.invoiceNumber}" else "Customer balance payment"
                        },
                        paymentDateMillis = paymentDateMillis
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSupplierPayment(
        userId: String,
        supplier: Supplier,
        linkedPurchase: Purchase?,
        amountInput: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        paymentDateMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var path = "users/$userId/payments"
        return try {
            val uid = requireUserId(userId)
            require(supplier.id.isNotBlank()) { "Select a supplier." }
            require(amountInput > 0.0) { "Payment amount must be greater than zero." }
            val amount = roundCurrency(amountInput)
            val supRef = userRoot(uid).collection("suppliers").document(supplier.id)
            val payRef = userRoot(uid).collection("payments").document()
            path = payRef.path
            val purchaseRef = linkedPurchase?.id?.takeIf { it.isNotBlank() }?.let {
                userRoot(uid).collection("purchases").document(it)
            }

            db.runTransaction { tx ->
                val supSnap = tx.get(supRef)
                if (!supSnap.exists()) throw IllegalStateException("Supplier not found.")
                val purchaseSnap = purchaseRef?.let { tx.get(it) }

                val currentPending = supSnap.getDouble("pendingPayment") ?: 0.0
                val currentPaid = supSnap.getDouble("totalPaid") ?: 0.0
                if (amount > currentPending + 0.01) {
                    throw IllegalStateException("Payment exceeds pending supplier payable.")
                }

                if (purchaseSnap != null && purchaseSnap.exists()) {
                    val purPending = purchaseSnap.getDouble("pendingAmount") ?: 0.0
                    val purPaid = purchaseSnap.getDouble("paidAmount") ?: 0.0
                    if (amount > purPending + 0.01) {
                        throw IllegalStateException("Payment exceeds purchase pending amount.")
                    }
                    val newPending = max(0.0, roundCurrency(purPending - amount))
                    val newPaid = roundCurrency(purPaid + amount)
                    val newStatus = if (newPending <= 0.01) PaymentStatus.PAID else PaymentStatus.PARTIAL
                    tx.update(
                        purchaseSnap.reference,
                        mapOf(
                            "paidAmount" to newPaid,
                            "pendingAmount" to newPending,
                            "paymentStatus" to newStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    supRef,
                    mapOf(
                        "totalPaid" to roundCurrency(currentPaid + amount),
                        "pendingPayment" to max(0.0, roundCurrency(currentPending - amount)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    payRef,
                    buildPaymentMap(
                        uid = uid,
                        partyType = PartyType.SUPPLIER,
                        partyId = supplier.id,
                        partyName = supplier.name,
                        referenceId = linkedPurchase?.id,
                        referenceLabel = linkedPurchase?.referenceNumber,
                        amount = amount,
                        paymentMethod = paymentMethod,
                        notes = notes.ifBlank {
                            if (linkedPurchase != null) "Payment for ${linkedPurchase.referenceNumber}" else "Supplier balance payment"
                        },
                        paymentDateMillis = paymentDateMillis
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        settings: ShopSettings,
        products: List<Product>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        expenses: List<Expense>
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put(
            "settings",
            JSONObject().apply {
                put("shopName", settings.shopName)
                put("shopAddress", settings.shopAddress)
                put("shopPhone", settings.shopPhone)
                put("currencyCode", settings.currencyCode)
                put("currencySymbol", settings.currencySymbol)
                put("dateFormat", settings.dateFormat)
                put("darkMode", settings.darkMode)
                put("taxEnabled", settings.taxEnabled)
                put("taxRatePercent", settings.taxRatePercent)
                put("invoiceFooter", settings.invoiceFooter)
                put("invoicePaperSize", settings.invoicePaperSize)
                put("lowStockAlertsEnabled", settings.lowStockAlertsEnabled)
            }
        )
        root.put(
            "products",
            JSONArray(
                products.map { p ->
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("sku", p.sku)
                        put("category", p.category)
                        put("purchasePrice", p.purchasePrice)
                        put("sellingPrice", p.sellingPrice)
                        put("stockQty", p.stockQty)
                        put("minStockLevel", p.minStockLevel)
                        put("description", p.description)
                    }
                }
            )
        )
        root.put(
            "customers",
            JSONArray(
                customers.map { c ->
                    JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                    }
                }
            )
        )
        root.put(
            "suppliers",
            JSONArray(
                suppliers.map { s ->
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("contactNumber", s.contactNumber)
                        put("address", s.address)
                    }
                }
            )
        )
        root.put(
            "expenses",
            JSONArray(
                expenses.map { e ->
                    JSONObject().apply {
                        put("id", e.id)
                        put("category", e.category)
                        put("description", e.description)
                        put("amount", e.amount)
                        put("paymentMethod", e.paymentMethod)
                        put("expenseDateMillis", e.expenseDateMillis)
                    }
                }
            )
        )
        return root.toString(2)
    }

    suspend fun restoreFromBackupJson(userId: String, jsonText: String): Result<Int> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val root = JSONObject(jsonText)
            var restoredCount = 0
            val batch = db.batch()

            if (root.has("settings")) {
                val s = root.getJSONObject("settings")
                val settings = ShopSettings(
                    userId = uid,
                    shopName = s.optString("shopName", "Shop Manager"),
                    shopAddress = s.optString("shopAddress", ""),
                    shopPhone = s.optString("shopPhone", ""),
                    currencyCode = s.optString("currencyCode", "PKR"),
                    currencySymbol = s.optString("currencySymbol", "Rs."),
                    dateFormat = s.optString("dateFormat", "dd MMM yyyy"),
                    darkMode = s.optBoolean("darkMode", false),
                    taxEnabled = s.optBoolean("taxEnabled", false),
                    taxRatePercent = s.optDouble("taxRatePercent", 0.0),
                    invoiceFooter = s.optString("invoiceFooter", "Thank you for your business!"),
                    invoicePaperSize = s.optString("invoicePaperSize", "A4"),
                    lowStockAlertsEnabled = s.optBoolean("lowStockAlertsEnabled", true)
                )
                val ref = userRoot(uid).collection("shop_settings").document("profile")
                val existingSettings = ref.get().await()
                if (existingSettings.exists()) {
                    batch.update(ref, settings.toUpdateMap())
                } else {
                    batch.set(ref, settings.toCreateMap(uid))
                }
                restoredCount++
            }

            val productsArr = root.optJSONArray("products") ?: JSONArray()
            for (i in 0 until productsArr.length()) {
                val p = productsArr.getJSONObject(i)
                val ref = userRoot(uid).collection("products").document()
                val product = Product(
                    name = p.optString("name", "Item"),
                    sku = p.optString("sku", "SKU-$i"),
                    category = p.optString("category", "General"),
                    purchasePrice = p.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                    sellingPrice = p.optDouble("sellingPrice", 0.0).coerceAtLeast(0.0),
                    stockQty = p.optLong("stockQty", 0L).coerceAtLeast(0L),
                    minStockLevel = p.optLong("minStockLevel", 5L).coerceAtLeast(0L),
                    description = p.optString("description", "")
                )
                batch.set(ref, product.toCreateMap(uid))
                restoredCount++
            }

            val customersArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until customersArr.length()) {
                val c = customersArr.getJSONObject(i)
                val ref = userRoot(uid).collection("customers").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to c.optString("name", "Customer").take(120),
                        "phone" to c.optString("phone", "").take(40),
                        "address" to c.optString("address", "").take(250),
                        "totalPurchases" to 0.0,
                        "totalPaid" to 0.0,
                        "outstandingBalance" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                restoredCount++
            }

            val suppliersArr = root.optJSONArray("suppliers") ?: JSONArray()
            for (i in 0 until suppliersArr.length()) {
                val s = suppliersArr.getJSONObject(i)
                val ref = userRoot(uid).collection("suppliers").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to s.optString("name", "Supplier").take(120),
                        "contactNumber" to s.optString("contactNumber", "").take(40),
                        "address" to s.optString("address", "").take(250),
                        "totalPurchaseAmount" to 0.0,
                        "totalPaid" to 0.0,
                        "pendingPayment" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                restoredCount++
            }

            val expensesArr = root.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until expensesArr.length()) {
                val e = expensesArr.getJSONObject(i)
                val amount = e.optDouble("amount", 0.0)
                if (amount > 0.0) {
                    val ref = userRoot(uid).collection("expenses").document()
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "category" to e.optString("category", "Other Expenses").take(60),
                            "description" to e.optString("description", "Restored expense").ifBlank { "Restored expense" }.take(250),
                            "amount" to roundCurrency(amount),
                            "paymentMethod" to PaymentMethod.fromRaw(e.optString("paymentMethod")).name,
                            "expenseDateMillis" to e.optLong("expenseDateMillis", System.currentTimeMillis()).coerceAtLeast(0L),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    restoredCount++
                }
            }

            batch.commit().await()
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun buildMovementMap(
        uid: String,
        productId: String,
        productName: String,
        productSku: String,
        type: MovementType,
        delta: Long,
        previousQty: Long,
        newQty: Long,
        unitCost: Double,
        reason: String,
        referenceId: String?,
        occurredAtMillis: Long
    ): Map<String, Any> {
        val raw = mapOf(
            "userId" to uid,
            "productId" to productId,
            "productName" to productName.take(120),
            "productSku" to productSku.take(60),
            "type" to type.name,
            "quantityDelta" to delta,
            "previousQty" to previousQty.coerceAtLeast(0L),
            "newQty" to newQty.coerceAtLeast(0L),
            "unitCost" to unitCost.coerceAtLeast(0.0),
            "reason" to reason.ifBlank { "Stock adjustment" }.take(200),
            "referenceId" to referenceId?.take(128),
            "occurredAtMillis" to occurredAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun buildPaymentMap(
        uid: String,
        partyType: PartyType,
        partyId: String,
        partyName: String,
        referenceId: String?,
        referenceLabel: String?,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        paymentDateMillis: Long
    ): Map<String, Any> {
        val raw = mapOf(
            "userId" to uid,
            "partyType" to partyType.name,
            "partyId" to partyId,
            "partyName" to partyName.take(120),
            "referenceId" to referenceId?.take(128),
            "referenceLabel" to referenceLabel?.take(60),
            "amount" to roundCurrency(amount),
            "paymentMethod" to paymentMethod.name,
            "notes" to notes.trim().take(250),
            "paymentDateMillis" to paymentDateMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0
}
