package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CandyProduct
import com.example.data.model.ClientProfile
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceRecord
import com.example.data.model.OrderRow
import com.example.data.model.PresentationType
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.data.repository.DulceriaRepository
import com.example.data.util.hashPin
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface StoreBootstrapState {
    data object Loading : StoreBootstrapState
    data object NeedsInitialSetup : StoreBootstrapState
    data class Ready(val storeId: String) : StoreBootstrapState
    data class Error(val message: String) : StoreBootstrapState
}

data class OrderSheetUiState(
    val selectedClient: ClientProfile? = null,
    val rows: List<OrderRow> = emptyList(),
    val subtotal: Double = 0.0,
    val taxRatePercent: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val notes: String = "",
    val currencySymbol: String = "$"
)

@OptIn(ExperimentalCoroutinesApi::class)
class DulceriaViewModel(
    private val repository: DulceriaRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _bootstrapState = MutableStateFlow<StoreBootstrapState>(StoreBootstrapState.Loading)
    val bootstrapState: StateFlow<StoreBootstrapState> = _bootstrapState.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _activeStaffId = MutableStateFlow<String?>(null)
    val activeStaffId: StateFlow<String?> = _activeStaffId.asStateFlow()

    private val _isCounterLocked = MutableStateFlow(false)
    val isCounterLocked: StateFlow<Boolean> = _isCounterLocked.asStateFlow()

    private val _activePreviewInvoice = MutableStateFlow<InvoiceRecord?>(null)
    val activePreviewInvoice: StateFlow<InvoiceRecord?> = _activePreviewInvoice.asStateFlow()

    private val _selectedClientId = MutableStateFlow<String?>(null)
    private val _orderLines = MutableStateFlow<List<Pair<String, Double>>>(emptyList())
    private val _orderNotes = MutableStateFlow("")

    init {
        resolveStore()
    }

    fun resolveStore() {
        viewModelScope.launch {
            _bootstrapState.value = StoreBootstrapState.Loading
            repository.findExistingStore()
                .onSuccess { store ->
                    if (store != null) {
                        _bootstrapState.value = StoreBootstrapState.Ready(store.id)
                    } else {
                        _bootstrapState.value = StoreBootstrapState.NeedsInitialSetup
                    }
                }
                .onFailure { error ->
                    _bootstrapState.value = StoreBootstrapState.Error(
                        error.localizedMessage ?: "No se pudo conectar con tu dulcería."
                    )
                }
        }
    }

    fun createInitialStore(
        storeName: String,
        storeAddress: String,
        storePhone: String,
        currencySymbol: String,
        taxRatePercent: Double,
        ownerDisplayName: String,
        ownerPin: String
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            repository.createInitialStore(
                storeName = storeName,
                storeAddress = storeAddress,
                storePhone = storePhone,
                currencySymbol = currencySymbol,
                taxRatePercent = taxRatePercent,
                ownerDisplayName = ownerDisplayName,
                ownerPin = ownerPin
            ).onSuccess { created ->
                _activeStaffId.value = "seat_1"
                _isCounterLocked.value = false
                _bootstrapState.value = StoreBootstrapState.Ready(created.id)
                _snackbarMessages.tryEmit("¡Dulcería configurada con éxito!")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "Error al crear la dulcería.")
            }
            _isMutating.value = false
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, "Error observing Firestore stream", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Error al sincronizar datos"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val storeState: StateFlow<UiState<StoreConfig?>> = _bootstrapState
        .flatMapLatest { state ->
            when (state) {
                is StoreBootstrapState.Ready -> repository.observeStore(state.storeId)
                else -> flowOf(null)
            }
        }
        .toUiStateFlow("StoreStream")

    val productsState: StateFlow<UiState<List<CandyProduct>>> = _bootstrapState
        .flatMapLatest { state ->
            when (state) {
                is StoreBootstrapState.Ready -> repository.observeProducts(state.storeId, currentUserId)
                else -> flowOf(emptyList())
            }
        }
        .toUiStateFlow("ProductsStream")

    val clientsState: StateFlow<UiState<List<ClientProfile>>> = _bootstrapState
        .flatMapLatest { state ->
            when (state) {
                is StoreBootstrapState.Ready -> repository.observeClients(state.storeId, currentUserId)
                else -> flowOf(emptyList())
            }
        }
        .toUiStateFlow("ClientsStream")

    val invoicesState: StateFlow<UiState<List<InvoiceRecord>>> = _bootstrapState
        .flatMapLatest { state ->
            when (state) {
                is StoreBootstrapState.Ready -> repository.observeInvoices(state.storeId, currentUserId)
                else -> flowOf(emptyList())
            }
        }
        .toUiStateFlow("InvoicesStream")

    val staffState: StateFlow<UiState<List<StaffProfile>>> = _bootstrapState
        .flatMapLatest { state ->
            when (state) {
                is StoreBootstrapState.Ready -> repository.observeStaff(state.storeId, currentUserId)
                else -> flowOf(emptyList())
            }
        }
        .toUiStateFlow("StaffStream")

    val activeStaff: StateFlow<StaffProfile?> = combine(staffState, _activeStaffId) { state, activeId ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val orderSheetState: StateFlow<OrderSheetUiState> = combine(
        storeState,
        productsState,
        clientsState,
        _selectedClientId,
        _orderLines,
        _orderNotes
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val store = (array[0] as? UiState.Success<StoreConfig?>)?.data
        @Suppress("UNCHECKED_CAST")
        val products = (array[1] as? UiState.Success<List<CandyProduct>>)?.data ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val clients = (array[2] as? UiState.Success<List<ClientProfile>>)?.data ?: emptyList()
        val selectedClientId = array[3] as? String
        @Suppress("UNCHECKED_CAST")
        val lines = array[4] as List<Pair<String, Double>>
        val notes = array[5] as String

        val selectedClient = clients.firstOrNull { it.id == selectedClientId }
        val productMap = products.associateBy { it.id }

        val resolvedRows = lines.mapNotNull { (productId, qty) ->
            val product = productMap[productId] ?: return@mapNotNull null
            val customPrice = selectedClient?.customPrices?.get(productId)
            val unitPrice = customPrice ?: product.basePrice
            OrderRow(
                productId = product.id,
                productName = product.name,
                imageBase64 = product.imageBase64,
                presentation = product.presentationType,
                quantity = qty,
                unitPrice = unitPrice,
                customPriceApplied = customPrice != null
            )
        }

        val subtotal = resolvedRows.sumOf { it.lineTotal }
        val taxRate = store?.taxRatePercent ?: 0.0
        val taxAmount = subtotal * (taxRate / 100.0)
        val grandTotal = subtotal + taxAmount

        OrderSheetUiState(
            selectedClient = selectedClient,
            rows = resolvedRows,
            subtotal = subtotal,
            taxRatePercent = taxRate,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            notes = notes,
            currencySymbol = store?.currencySymbol ?: "$"
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = OrderSheetUiState()
    )

    // --- ORDER SHEET ACTIONS ---
    fun selectClientForOrder(clientId: String?) {
        _selectedClientId.value = clientId
    }

    fun addProductToOrder(productId: String) {
        val current = _orderLines.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.first == productId }
        if (existingIdx >= 0) {
            val (id, qty) = current[existingIdx]
            current[existingIdx] = id to (qty + 1.0)
        } else {
            current.add(productId to 1.0)
        }
        _orderLines.value = current
    }

    fun updateOrderQuantity(productId: String, newQuantity: Double) {
        if (newQuantity <= 0.0) {
            removeOrderRow(productId)
            return
        }
        val clamped = newQuantity.coerceAtMost(99999.0)
        _orderLines.value = _orderLines.value.map { (id, qty) ->
            if (id == productId) id to clamped else id to qty
        }
    }

    fun removeOrderRow(productId: String) {
        _orderLines.value = _orderLines.value.filterNot { it.first == productId }
    }

    fun updateOrderNotes(notes: String) {
        _orderNotes.value = notes.take(300)
    }

    fun clearOrder() {
        _orderLines.value = emptyList()
        _orderNotes.value = ""
    }

    fun generateInvoiceFromOrder() {
        val store = (storeState.value as? UiState.Success)?.data ?: return
        val sheet = orderSheetState.value
        val client = sheet.selectedClient
        if (client == null) {
            _snackbarMessages.tryEmit("Selecciona un cliente antes de generar la factura.")
            return
        }
        if (sheet.rows.isEmpty()) {
            _snackbarMessages.tryEmit("Agrega al menos un dulce al pedido.")
            return
        }

        val staffName = activeStaff.value?.displayName ?: "Mostrador"
        val items = sheet.rows.map { row ->
            InvoiceLineItem(
                productId = row.productId,
                productName = row.productName,
                presentation = row.presentation.name,
                quantity = row.quantity,
                unitPrice = row.unitPrice,
                lineTotal = row.lineTotal
            )
        }

        viewModelScope.launch {
            _isMutating.value = true
            repository.createInvoice(
                store = store,
                client = client,
                staffName = staffName,
                items = items,
                subtotal = sheet.subtotal,
                taxAmount = sheet.taxAmount,
                grandTotal = sheet.grandTotal,
                notes = sheet.notes
            ).onSuccess { invoice ->
                _activePreviewInvoice.value = invoice
                clearOrder()
                _snackbarMessages.tryEmit("Factura ${invoice.invoiceNumber} generada.")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo generar la factura.")
            }
            _isMutating.value = false
        }
    }

    fun openInvoicePreview(invoice: InvoiceRecord) {
        _activePreviewInvoice.value = invoice
    }

    fun closeInvoicePreview() {
        _activePreviewInvoice.value = null
    }

    fun deleteInvoice(invoiceId: String) {
        val storeId = (storeState.value as? UiState.Success)?.data?.id ?: return
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteInvoice(storeId, invoiceId)
                .onSuccess { _snackbarMessages.tryEmit("Factura eliminada.") }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al eliminar factura.") }
            _isMutating.value = false
        }
    }

    // --- PRODUCT CRUD ---
    fun saveProduct(
        existingProductId: String?,
        name: String,
        presentation: PresentationType,
        basePrice: Double,
        imageBase64: String?
    ) {
        val store = (storeState.value as? UiState.Success)?.data ?: return
        val currentCount = (productsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _isMutating.value = true
            repository.saveProduct(
                store = store,
                existingProductId = existingProductId,
                name = name,
                presentation = presentation,
                basePrice = basePrice,
                imageBase64 = imageBase64,
                currentProductCount = currentCount
            ).onSuccess {
                _snackbarMessages.tryEmit(
                    if (existingProductId == null) "Dulce agregado al catálogo." else "Dulce actualizado."
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo guardar el producto.")
            }
            _isMutating.value = false
        }
    }

    fun deleteProduct(productId: String) {
        val storeId = (storeState.value as? UiState.Success)?.data?.id ?: return
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteProduct(storeId, productId)
                .onSuccess {
                    removeOrderRow(productId)
                    _snackbarMessages.tryEmit("Dulce eliminado del catálogo.")
                }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al eliminar producto.") }
            _isMutating.value = false
        }
    }

    // --- CLIENT & CUSTOM PRICES CRUD ---
    fun saveClient(
        existingClientId: String?,
        name: String,
        address: String,
        phone: String?,
        customPrices: Map<String, Double>,
        selectInOrderAfterSave: Boolean = false
    ) {
        val store = (storeState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isMutating.value = true
            repository.saveClient(
                store = store,
                existingClientId = existingClientId,
                name = name,
                address = address,
                phone = phone,
                customPrices = customPrices
            ).onSuccess { clientId ->
                if (selectInOrderAfterSave) {
                    _selectedClientId.value = clientId
                }
                _snackbarMessages.tryEmit(
                    if (existingClientId == null) "Cliente y precios guardados." else "Cliente actualizado."
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.localizedMessage ?: "No se pudo guardar el cliente.")
            }
            _isMutating.value = false
        }
    }

    fun deleteClient(clientId: String) {
        val storeId = (storeState.value as? UiState.Success)?.data?.id ?: return
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteClient(storeId, clientId)
                .onSuccess {
                    if (_selectedClientId.value == clientId) {
                        _selectedClientId.value = null
                    }
                    _snackbarMessages.tryEmit("Cliente eliminado.")
                }
                .onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al eliminar cliente.") }
            _isMutating.value = false
        }
    }

    // --- STORE SETTINGS & 3 AUTHORIZED STAFF PIN SWITCHING ---
    fun updateStoreSettings(
        storeName: String,
        storeAddress: String,
        storePhone: String,
        currencySymbol: String,
        taxRatePercent: Double
    ) {
        val storeId = (storeState.value as? UiState.Success)?.data?.id ?: return
        viewModelScope.launch {
            _isMutating.value = true
            repository.updateStoreSettings(
                storeId = storeId,
                storeName = storeName,
                storeAddress = storeAddress,
                storePhone = storePhone,
                currencySymbol = currencySymbol,
                taxRatePercent = taxRatePercent
            ).onSuccess {
                _snackbarMessages.tryEmit("Configuración del negocio actualizada.")
            }.onFailure {
                _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al guardar configuración.")
            }
            _isMutating.value = false
        }
    }

    fun saveStaffSeat(
        seatNumber: Int,
        displayName: String,
        email: String?,
        role: StaffRole,
        newPinOrNull: String?,
        existingPinHash: String?
    ) {
        val store = (storeState.value as? UiState.Success)?.data ?: return
        val currentStaff = (staffState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isMutating.value = true
            repository.saveStaffSeat(
                store = store,
                seatNumber = seatNumber,
                displayName = displayName,
                email = email,
                role = role,
                newPinOrNull = newPinOrNull,
                existingPinHash = existingPinHash,
                currentStaffList = currentStaff
            ).onSuccess {
                _snackbarMessages.tryEmit("Usuario autorizado #$seatNumber guardado.")
            }.onFailure {
                _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al guardar usuario autorizado.")
            }
            _isMutating.value = false
        }
    }

    fun removeStaffSeat(seatNumber: Int) {
        val store = (storeState.value as? UiState.Success)?.data ?: return
        val currentStaff = (staffState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isMutating.value = true
            repository.removeStaffSeat(store, seatNumber, currentStaff)
                .onSuccess {
                    if (_activeStaffId.value == "seat_$seatNumber") {
                        _activeStaffId.value = "seat_1"
                    }
                    _snackbarMessages.tryEmit("Acceso del usuario #$seatNumber revocado.")
                }
                .onFailure {
                    _snackbarMessages.tryEmit(it.localizedMessage ?: "Error al eliminar usuario.")
                }
            _isMutating.value = false
        }
    }

    fun verifyAndSwitchStaffPin(staff: StaffProfile, enteredPin: String): Boolean {
        val store = (storeState.value as? UiState.Success)?.data ?: return false
        val enteredHash = hashPin(store.pinSalt, enteredPin.trim())
        return if (enteredHash == staff.pinHash) {
            _activeStaffId.value = staff.id
            _isCounterLocked.value = false
            _snackbarMessages.tryEmit("Operador activo: ${staff.displayName}")
            true
        } else {
            false
        }
    }

    fun lockCounterScreen() {
        _isCounterLocked.value = true
    }

    fun showMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }
}
