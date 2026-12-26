package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CartLineDraft
import com.example.data.firebase.NewCustomerDraft
import com.example.data.firebase.PurchaseLineDraft
import com.example.data.firebase.ShopRepository
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.MovementType
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentType
import com.example.data.model.Product
import com.example.data.model.Purchase
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.data.model.StockMovement
import com.example.data.model.Supplier
import com.example.data.model.UiState
import com.example.util.DashboardMetrics
import com.example.util.FinancialCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShopData(
    val settings: ShopSettings = ShopSettings(),
    val products: List<Product> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(
        totalSales = 0.0,
        todaySales = 0.0,
        totalExpenses = 0.0,
        todayExpenses = 0.0,
        totalProfit = 0.0,
        monthlyProfit = 0.0,
        totalProducts = 0,
        totalStockUnits = 0L,
        inventoryValuationCost = 0.0,
        lowStockCount = 0,
        outOfStockCount = 0,
        totalCustomers = 0,
        pendingPayments = 0.0,
        pendingSupplierPayables = 0.0
    )
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class OpenInvoice(val saleId: String) : UiEvent
}

class ShopViewModel(
    private val repository: ShopRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultSettings(currentUserId)
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $label", root)
        throw root
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<UiState<ShopData>> = combine(
        listOf(
            repository.observeSettings(currentUserId).unwrapFirestoreErrors("settings"),
            repository.observeProducts(currentUserId).unwrapFirestoreErrors("products"),
            repository.observeStockMovements(currentUserId).unwrapFirestoreErrors("stock_movements"),
            repository.observeCustomers(currentUserId).unwrapFirestoreErrors("customers"),
            repository.observeSuppliers(currentUserId).unwrapFirestoreErrors("suppliers"),
            repository.observeSales(currentUserId).unwrapFirestoreErrors("sales"),
            repository.observePurchases(currentUserId).unwrapFirestoreErrors("purchases"),
            repository.observeExpenses(currentUserId).unwrapFirestoreErrors("expenses"),
            repository.observePayments(currentUserId).unwrapFirestoreErrors("payments")
        )
    ) { arr ->
        val settings = arr[0] as ShopSettings
        val products = arr[1] as List<Product>
        val movements = arr[2] as List<StockMovement>
        val customers = arr[3] as List<Customer>
        val suppliers = arr[4] as List<Supplier>
        val sales = arr[5] as List<Sale>
        val purchases = arr[6] as List<Purchase>
        val expenses = arr[7] as List<Expense>
        val payments = arr[8] as List<Payment>
        val metrics = FinancialCalculator.calculateDashboardMetrics(
            products = products,
            sales = sales,
            expenses = expenses,
            customers = customers,
            suppliers = suppliers
        )
        ShopData(
            settings = settings,
            products = products,
            stockMovements = movements,
            customers = customers,
            suppliers = suppliers,
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            payments = payments,
            metrics = metrics
        )
    }
        .map<ShopData, UiState<ShopData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Shop data stream error", root)
            emit(UiState.Error(root.localizedMessage ?: "Unable to sync shop data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private inline fun runAction(
        crossinline block: suspend () -> Result<String>
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.onSuccess { msg ->
                    if (msg.isNotBlank()) _events.emit(UiEvent.ShowMessage(msg, isError = false))
                }.onFailure { err ->
                    _events.emit(
                        UiEvent.ShowMessage(
                            err.localizedMessage ?: "Operation failed. Please check your inputs.",
                            isError = true
                        )
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveProduct(product: Product, onSaved: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveProduct(currentUserId, product)
                    .onSuccess {
                        _events.emit(
                            UiEvent.ShowMessage(
                                if (product.id.isBlank()) "Product added" else "Product updated"
                            )
                        )
                        onSaved()
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to save product", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteProduct(productId: String) = runAction {
        repository.deleteProduct(currentUserId, productId).map { "Product deleted" }
    }

    fun adjustStock(
        productId: String,
        movementType: MovementType,
        quantityInput: Long,
        reason: String,
        unitCost: Double? = null,
        onDone: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adjustStock(
                    userId = currentUserId,
                    productId = productId,
                    movementType = movementType,
                    quantityInput = quantityInput,
                    reason = reason,
                    unitCost = unitCost
                ).onSuccess {
                    _events.emit(UiEvent.ShowMessage("Inventory updated"))
                    onDone()
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to update inventory", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createSale(
        customer: Customer?,
        newCustomer: NewCustomerDraft? = null,
        cartLines: List<CartLineDraft>,
        discount: Double,
        applyTax: Boolean,
        taxRatePercent: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        paymentType: PaymentType = PaymentType.FULL,
        notes: String,
        clientSaleId: String? = null,
        onSuccess: (Sale) -> Unit
    ) {
        if (!_isBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repository.createSale(
                    userId = currentUserId,
                    customer = customer,
                    newCustomer = newCustomer,
                    cartLines = cartLines,
                    discount = discount,
                    applyTax = applyTax,
                    taxRatePercent = taxRatePercent,
                    paidAmountInput = paidAmount,
                    paymentMethod = paymentMethod,
                    paymentType = paymentType,
                    notes = notes,
                    clientSaleId = clientSaleId
                ).onSuccess { sale ->
                    _events.emit(UiEvent.ShowMessage("Invoice ${sale.invoiceNumber} saved (${sale.statusEnum.badgeLabel})"))
                    onSuccess(sale)
                    _events.emit(UiEvent.OpenInvoice(sale.id))
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to complete sale", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateSale(
        originalSale: Sale,
        updatedLines: List<CartLineDraft>,
        discount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.updateSaleInvoice(
                    userId = currentUserId,
                    originalSale = originalSale,
                    updatedLines = updatedLines,
                    discount = discount,
                    paidAmountInput = paidAmount,
                    paymentMethod = paymentMethod,
                    notes = notes
                ).onSuccess {
                    _events.emit(UiEvent.ShowMessage("Invoice ${originalSale.invoiceNumber} updated"))
                    onDone()
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to update invoice", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSale(sale: Sale, onDone: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteSale(currentUserId, sale)
                    .onSuccess {
                        _events.emit(UiEvent.ShowMessage("Invoice ${sale.invoiceNumber} deleted & stock restored"))
                        onDone()
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to delete sale", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveCustomer(customer: Customer, onDone: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveCustomer(currentUserId, customer)
                    .onSuccess {
                        _events.emit(
                            UiEvent.ShowMessage(
                                if (customer.id.isBlank()) "Customer added" else "Customer updated"
                            )
                        )
                        onDone()
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to save customer", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteCustomer(customerId: String) = runAction {
        repository.deleteCustomer(currentUserId, customerId).map { "Customer deleted" }
    }

    fun saveSupplier(supplier: Supplier, onDone: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveSupplier(currentUserId, supplier)
                    .onSuccess {
                        _events.emit(
                            UiEvent.ShowMessage(
                                if (supplier.id.isBlank()) "Supplier added" else "Supplier updated"
                            )
                        )
                        onDone()
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to save supplier", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSupplier(supplierId: String) = runAction {
        repository.deleteSupplier(currentUserId, supplierId).map { "Supplier deleted" }
    }

    fun createSupplierPurchase(
        supplier: Supplier,
        lines: List<PurchaseLineDraft>,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.createSupplierPurchase(
                    userId = currentUserId,
                    supplier = supplier,
                    lines = lines,
                    paidAmountInput = paidAmount,
                    paymentMethod = paymentMethod,
                    notes = notes
                ).onSuccess {
                    _events.emit(UiEvent.ShowMessage("Purchase recorded & inventory updated"))
                    onDone()
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to record purchase", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveExpense(expense: Expense, onDone: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveExpense(currentUserId, expense)
                    .onSuccess {
                        _events.emit(
                            UiEvent.ShowMessage(
                                if (expense.id.isBlank()) "Expense added" else "Expense updated"
                            )
                        )
                        onDone()
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to save expense", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteExpense(expenseId: String) = runAction {
        repository.deleteExpense(currentUserId, expenseId).map { "Expense deleted" }
    }

    fun recordCustomerPayment(
        customer: Customer,
        linkedSale: Sale?,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        if (!_isBusy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                repository.recordCustomerPayment(
                    userId = currentUserId,
                    customer = customer,
                    linkedSale = linkedSale,
                    amountInput = amount,
                    paymentMethod = paymentMethod,
                    notes = notes
                ).onSuccess {
                    _events.emit(UiEvent.ShowMessage("Customer payment recorded"))
                    onDone()
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to record payment", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun recordSupplierPayment(
        supplier: Supplier,
        linkedPurchase: Purchase?,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.recordSupplierPayment(
                    userId = currentUserId,
                    supplier = supplier,
                    linkedPurchase = linkedPurchase,
                    amountInput = amount,
                    paymentMethod = paymentMethod,
                    notes = notes
                ).onSuccess {
                    _events.emit(UiEvent.ShowMessage("Supplier payment recorded"))
                    onDone()
                }.onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to record supplier payment", true))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSettings(settings: ShopSettings, silent: Boolean = false) {
        viewModelScope.launch {
            repository.saveSettings(currentUserId, settings)
                .onSuccess {
                    if (!silent) _events.emit(UiEvent.ShowMessage("Settings saved"))
                }
                .onFailure {
                    _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Failed to save settings", true))
                }
        }
    }

    fun buildBackupJson(data: ShopData): String =
        repository.buildBackupJson(
            settings = data.settings,
            products = data.products,
            customers = data.customers,
            suppliers = data.suppliers,
            expenses = data.expenses
        )

    fun restoreFromBackupJson(jsonText: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreFromBackupJson(currentUserId, jsonText)
                    .onSuccess { count ->
                        _events.emit(UiEvent.ShowMessage("Restored $count records from backup"))
                    }
                    .onFailure {
                        _events.emit(UiEvent.ShowMessage(it.localizedMessage ?: "Invalid backup file", true))
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun emitMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message, isError))
        }
    }

    private companion object {
        const val TAG = "ShopViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
