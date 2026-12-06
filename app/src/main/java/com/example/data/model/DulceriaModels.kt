package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val MAX_PRODUCTS = 70
const val MAX_AUTHORIZED_USERS = 3

enum class PresentationType(val label: String, val shortLabel: String) {
    ARROBA("Fardo", "Fardo"),
    BOLSA("Bolsa", "Bolsa"),
    CAJA("Caja", "Caja"),
    LIBRA("Libra", "Libra"),
    UNIDAD("Unidad", "Unidad"),
    DOCENA("Docena", "Docena"),
    PAQUETE("Paquete", "Paquete");

    companion object {
        fun fromRaw(raw: String?): PresentationType =
            entries.firstOrNull { it.name == raw } ?: UNIDAD
    }
}

enum class StaffRole(val label: String) {
    ADMIN("Administrador"),
    OPERADOR("Operador");

    companion object {
        fun fromRaw(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: OPERADOR
    }
}

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val storeName: String = "Mi Dulcería",
    val storeAddress: String = "",
    val storePhone: String = "",
    val currencySymbol: String = "$",
    val taxRatePercent: Double = 0.0,
    val nextInvoiceNumber: Long = 1L,
    val authorizedEmails: List<String> = emptyList(),
    val authorizedUids: List<String> = emptyList(),
    val pinSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CandyProduct(
    @DocumentId val id: String = "",
    val storeId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val authorizedEmails: List<String> = emptyList(),
    val name: String = "",
    val presentation: String = PresentationType.UNIDAD.name,
    val basePrice: Double = 0.0,
    val imageBase64: String? = null,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val presentationType: PresentationType
        get() = PresentationType.fromRaw(presentation)
}

@Keep
@IgnoreExtraProperties
data class ClientProfile(
    @DocumentId val id: String = "",
    val storeId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val authorizedEmails: List<String> = emptyList(),
    val name: String = "",
    val address: String = "",
    val phone: String? = null,
    val customPrices: Map<String, Double> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val productId: String = "",
    val productName: String = "",
    val presentation: String = PresentationType.UNIDAD.name,
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0
) {
    val presentationType: PresentationType
        get() = PresentationType.fromRaw(presentation)
}

@Keep
@IgnoreExtraProperties
data class InvoiceRecord(
    @DocumentId val id: String = "",
    val storeId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val authorizedEmails: List<String> = emptyList(),
    val invoiceNumber: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientAddress: String = "",
    val staffName: String = "",
    val currencySymbol: String = "$",
    val taxRatePercent: Double = 0.0,
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val notes: String? = null,
    val items: List<InvoiceLineItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffProfile(
    @DocumentId val id: String = "",
    val storeId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val authorizedEmails: List<String> = emptyList(),
    val displayName: String = "",
    val email: String? = null,
    val role: String = StaffRole.OPERADOR.name,
    val pinHash: String = "",
    val seatNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val staffRole: StaffRole
        get() = StaffRole.fromRaw(role)
}

data class OrderRow(
    val productId: String,
    val productName: String,
    val imageBase64: String?,
    val presentation: PresentationType,
    val quantity: Double,
    val unitPrice: Double,
    val customPriceApplied: Boolean
) {
    val lineTotal: Double
        get() = quantity * unitPrice
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

// --- TYPE-SAFE NUMBER COERCION DESERIALIZERS ---
// Firestore stores whole numbers as Long and decimals as Double; coerce safely to avoid ClassCastException.

fun DocumentSnapshot.toStoreConfigSafe(): StoreConfig? {
    if (!exists()) return null
    val data = data ?: return null
    return StoreConfig(
        id = id,
        ownerUid = data["ownerUid"] as? String ?: "",
        storeName = data["storeName"] as? String ?: "Mi Dulcería",
        storeAddress = data["storeAddress"] as? String ?: "",
        storePhone = data["storePhone"] as? String ?: "",
        currencySymbol = data["currencySymbol"] as? String ?: "$",
        taxRatePercent = (data["taxRatePercent"] as? Number)?.toDouble() ?: 0.0,
        nextInvoiceNumber = (data["nextInvoiceNumber"] as? Number)?.toLong() ?: 1L,
        authorizedEmails = (data["authorizedEmails"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        authorizedUids = (data["authorizedUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        pinSalt = data["pinSalt"] as? String ?: "",
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toCandyProductSafe(): CandyProduct? {
    if (!exists()) return null
    val data = data ?: return null
    return CandyProduct(
        id = id,
        storeId = data["storeId"] as? String ?: "",
        authorizedUids = (data["authorizedUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        authorizedEmails = (data["authorizedEmails"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        name = data["name"] as? String ?: "",
        presentation = data["presentation"] as? String ?: PresentationType.UNIDAD.name,
        basePrice = (data["basePrice"] as? Number)?.toDouble() ?: 0.0,
        imageBase64 = data["imageBase64"] as? String,
        sortOrder = (data["sortOrder"] as? Number)?.toLong() ?: 0L,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toClientProfileSafe(): ClientProfile? {
    if (!exists()) return null
    val data = data ?: return null
    val rawPrices = data["customPrices"] as? Map<*, *> ?: emptyMap<Any, Any>()
    val parsedPrices = buildMap<String, Double> {
        rawPrices.forEach { (k, v) ->
            val key = k as? String
            val num = (v as? Number)?.toDouble()
            if (key != null && num != null) {
                put(key, num)
            }
        }
    }
    return ClientProfile(
        id = id,
        storeId = data["storeId"] as? String ?: "",
        authorizedUids = (data["authorizedUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        authorizedEmails = (data["authorizedEmails"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        name = data["name"] as? String ?: "",
        address = data["address"] as? String ?: "",
        phone = data["phone"] as? String,
        customPrices = parsedPrices,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toInvoiceRecordSafe(): InvoiceRecord? {
    if (!exists()) return null
    val data = data ?: return null
    val rawItems = data["items"] as? List<*> ?: emptyList<Any>()
    val parsedItems = rawItems.mapNotNull { entry ->
        val map = entry as? Map<*, *> ?: return@mapNotNull null
        InvoiceLineItem(
            productId = map["productId"] as? String ?: "",
            productName = map["productName"] as? String ?: "",
            presentation = map["presentation"] as? String ?: PresentationType.UNIDAD.name,
            quantity = (map["quantity"] as? Number)?.toDouble() ?: 0.0,
            unitPrice = (map["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (map["lineTotal"] as? Number)?.toDouble() ?: 0.0
        )
    }
    return InvoiceRecord(
        id = id,
        storeId = data["storeId"] as? String ?: "",
        authorizedUids = (data["authorizedUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        authorizedEmails = (data["authorizedEmails"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        invoiceNumber = data["invoiceNumber"] as? String ?: "",
        clientId = data["clientId"] as? String ?: "",
        clientName = data["clientName"] as? String ?: "",
        clientAddress = data["clientAddress"] as? String ?: "",
        staffName = data["staffName"] as? String ?: "",
        currencySymbol = data["currencySymbol"] as? String ?: "$",
        taxRatePercent = (data["taxRatePercent"] as? Number)?.toDouble() ?: 0.0,
        subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
        taxAmount = (data["taxAmount"] as? Number)?.toDouble() ?: 0.0,
        grandTotal = (data["grandTotal"] as? Number)?.toDouble() ?: 0.0,
        notes = data["notes"] as? String,
        items = parsedItems,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

fun DocumentSnapshot.toStaffProfileSafe(): StaffProfile? {
    if (!exists()) return null
    val data = data ?: return null
    return StaffProfile(
        id = id,
        storeId = data["storeId"] as? String ?: "",
        authorizedUids = (data["authorizedUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        authorizedEmails = (data["authorizedEmails"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        displayName = data["displayName"] as? String ?: "",
        email = data["email"] as? String,
        role = data["role"] as? String ?: StaffRole.OPERADOR.name,
        pinHash = data["pinHash"] as? String ?: "",
        seatNumber = (data["seatNumber"] as? Number)?.toLong() ?: 1L,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}
