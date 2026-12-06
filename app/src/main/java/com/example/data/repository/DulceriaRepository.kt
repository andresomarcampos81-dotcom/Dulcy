package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CandyProduct
import com.example.data.model.ClientProfile
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceRecord
import com.example.data.model.MAX_AUTHORIZED_USERS
import com.example.data.model.MAX_PRODUCTS
import com.example.data.model.PresentationType
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.StoreConfig
import com.example.data.model.toCandyProductSafe
import com.example.data.model.toClientProfileSafe
import com.example.data.model.toInvoiceRecordSafe
import com.example.data.model.toStaffProfileSafe
import com.example.data.model.toStoreConfigSafe
import com.example.data.util.OperationType
import com.example.data.util.generatePinSalt
import com.example.data.util.handleFirestoreError
import com.example.data.util.hashPin
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class DulceriaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    private fun currentEmailLower(): String? {
        val user = auth.currentUser ?: return null
        if (!user.isEmailVerified) return null
        return user.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
    }

    /**
     * Finds the existing store for the signed-in Google user (either by UID or invited verified email),
     * claiming their UID seat if they were invited by email. Returns null if the user has no store yet.
     */
    suspend fun findExistingStore(): Result<StoreConfig?> {
        return try {
            val uid = requireUserId()
            val emailLower = currentEmailLower()

            val byUidSnap = db.collection("stores")
                .whereArrayContains("authorizedUids", uid)
                .limit(1)
                .get()
                .await()

            val directStore = byUidSnap.documents.firstOrNull()?.toStoreConfigSafe()
            if (directStore != null) {
                return Result.success(directStore)
            }

            if (emailLower != null) {
                val byEmailSnap = db.collection("stores")
                    .whereArrayContains("authorizedEmails", emailLower)
                    .limit(1)
                    .get()
                    .await()

                val invitedStore = byEmailSnap.documents.firstOrNull()?.toStoreConfigSafe()
                if (invitedStore != null) {
                    if (uid !in invitedStore.authorizedUids && invitedStore.authorizedUids.size < MAX_AUTHORIZED_USERS) {
                        val updatedUids = (invitedStore.authorizedUids + uid).distinct().take(MAX_AUTHORIZED_USERS)
                        db.collection("stores").document(invitedStore.id).update(
                            mapOf(
                                "authorizedUids" to updatedUids,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        return Result.success(invitedStore.copy(authorizedUids = updatedUids))
                    }
                    return Result.success(invitedStore)
                }
            }

            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "stores")
            Result.failure(e)
        }
    }

    suspend fun createInitialStore(
        storeName: String,
        storeAddress: String,
        storePhone: String,
        currencySymbol: String,
        taxRatePercent: Double,
        ownerDisplayName: String,
        ownerPin: String
    ): Result<StoreConfig> {
        var docPath = "stores"
        return try {
            val uid = requireUserId()
            val cleanName = storeName.trim().take(80).ifBlank { "Mi Dulcería" }
            val cleanAddress = storeAddress.trim().take(200)
            val cleanPhone = storePhone.trim().take(40)
            val cleanCurrency = currencySymbol.trim().take(8).ifBlank { "$" }
            val cleanTax = taxRatePercent.coerceIn(0.0, 50.0)
            val emailLower = currentEmailLower() ?: "${uid.take(12)}@usuario.local"
            val pinSalt = generatePinSalt()
            val cleanPin = ownerPin.trim()
            require(cleanPin.length == 4 && cleanPin.all { it.isDigit() }) {
                "El PIN debe tener exactamente 4 dígitos."
            }

            val storeId = "store_${uid.take(18)}_${System.currentTimeMillis()}"
            docPath = "stores/$storeId"

            val payload = mapOf(
                "ownerUid" to uid,
                "storeName" to cleanName,
                "storeAddress" to cleanAddress,
                "storePhone" to cleanPhone,
                "currencySymbol" to cleanCurrency,
                "taxRatePercent" to cleanTax,
                "nextInvoiceNumber" to 1L,
                "authorizedEmails" to listOf(emailLower),
                "authorizedUids" to listOf(uid),
                "pinSalt" to pinSalt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("stores").document(storeId).set(payload).await()

            val seatPayload = mapOf(
                "storeId" to storeId,
                "authorizedUids" to listOf(uid),
                "authorizedEmails" to listOf(emailLower),
                "displayName" to ownerDisplayName.trim().take(60).ifBlank { "Administrador" },
                "email" to emailLower,
                "role" to StaffRole.ADMIN.name,
                "pinHash" to hashPin(pinSalt, cleanPin),
                "seatNumber" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("stores").document(storeId).collection("staff").document("seat_1")
                .set(seatPayload).await()

            val created = db.collection("stores").document(storeId).get().await().toStoreConfigSafe()
                ?: StoreConfig(
                    id = storeId,
                    ownerUid = uid,
                    storeName = cleanName,
                    storeAddress = cleanAddress,
                    storePhone = cleanPhone,
                    currencySymbol = cleanCurrency,
                    taxRatePercent = cleanTax,
                    nextInvoiceNumber = 1L,
                    authorizedEmails = listOf(emailLower),
                    authorizedUids = listOf(uid),
                    pinSalt = pinSalt
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeStore(storeId: String): Flow<StoreConfig?> = flow {
        val uid = requireUserId()
        val path = "stores/$storeId"
        emitAll(
            db.collection("stores").document(storeId)
                .snapshots()
                .map { it.toStoreConfigSafe() }
                .catch { error ->
                    logListenerErrorIfSignedIn(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeProducts(storeId: String, uid: String): Flow<List<CandyProduct>> = flow {
        val emailLower = currentEmailLower()
        val path = "stores/$storeId/products"
        val query = if (emailLower != null) {
            db.collection("stores").document(storeId).collection("products")
                .whereArrayContains("authorizedEmails", emailLower)
        } else {
            db.collection("stores").document(storeId).collection("products")
                .whereArrayContains("authorizedUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toCandyProductSafe() }
                        .sortedWith(compareBy<CandyProduct> { it.sortOrder }.thenBy { it.name.lowercase(Locale.ROOT) })
                }
                .catch { error ->
                    logListenerErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeClients(storeId: String, uid: String): Flow<List<ClientProfile>> = flow {
        val emailLower = currentEmailLower()
        val path = "stores/$storeId/clients"
        val query = if (emailLower != null) {
            db.collection("stores").document(storeId).collection("clients")
                .whereArrayContains("authorizedEmails", emailLower)
        } else {
            db.collection("stores").document(storeId).collection("clients")
                .whereArrayContains("authorizedUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toClientProfileSafe() }
                        .sortedBy { it.name.lowercase(Locale.ROOT) }
                }
                .catch { error ->
                    logListenerErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeInvoices(storeId: String, uid: String): Flow<List<InvoiceRecord>> = flow {
        val emailLower = currentEmailLower()
        val path = "stores/$storeId/invoices"
        val query = if (emailLower != null) {
            db.collection("stores").document(storeId).collection("invoices")
                .whereArrayContains("authorizedEmails", emailLower)
        } else {
            db.collection("stores").document(storeId).collection("invoices")
                .whereArrayContains("authorizedUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toInvoiceRecordSafe() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logListenerErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeStaff(storeId: String, uid: String): Flow<List<StaffProfile>> = flow {
        val emailLower = currentEmailLower()
        val path = "stores/$storeId/staff"
        val query = if (emailLower != null) {
            db.collection("stores").document(storeId).collection("staff")
                .whereArrayContains("authorizedEmails", emailLower)
        } else {
            db.collection("stores").document(storeId).collection("staff")
                .whereArrayContains("authorizedUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toStaffProfileSafe() }
                        .sortedBy { it.seatNumber }
                }
                .catch { error ->
                    logListenerErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveProduct(
        store: StoreConfig,
        existingProductId: String?,
        name: String,
        presentation: PresentationType,
        basePrice: Double,
        imageBase64: String?,
        currentProductCount: Int
    ): Result<Unit> {
        val isCreate = existingProductId.isNullOrBlank()
        var docPath = "stores/${store.id}/products"
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "El nombre del dulce es obligatorio." }
            require(basePrice in 0.0..1_000_000.0) { "Precio inválido." }
            if (isCreate && currentProductCount >= MAX_PRODUCTS) {
                throw IllegalStateException("Alcanzaste el límite máximo de $MAX_PRODUCTS tipos de dulces.")
            }

            val colRef = db.collection("stores").document(store.id).collection("products")
            val docRef = if (isCreate) colRef.document() else colRef.document(existingProductId)
            docPath = docRef.path

            if (isCreate) {
                val payload = buildMap<String, Any> {
                    put("storeId", store.id)
                    put("authorizedUids", store.authorizedUids.take(MAX_AUTHORIZED_USERS))
                    put("authorizedEmails", store.authorizedEmails.take(MAX_AUTHORIZED_USERS))
                    put("name", cleanName)
                    put("presentation", presentation.name)
                    put("basePrice", basePrice)
                    if (!imageBase64.isNullOrBlank()) {
                        put("imageBase64", imageBase64.take(195_000))
                    }
                    put("sortOrder", (currentProductCount + 1).toLong().coerceIn(0L, 1000L))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "presentation" to presentation.name,
                    "basePrice" to basePrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!imageBase64.isNullOrBlank()) {
                    updateMap["imageBase64"] = imageBase64.take(195_000)
                }
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(storeId: String, productId: String): Result<Unit> {
        val docPath = "stores/$storeId/products/$productId"
        return try {
            requireUserId()
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClient(
        store: StoreConfig,
        existingClientId: String?,
        name: String,
        address: String,
        phone: String?,
        customPrices: Map<String, Double>
    ): Result<String> {
        val isCreate = existingClientId.isNullOrBlank()
        var docPath = "stores/${store.id}/clients"
        return try {
            requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "El nombre del cliente es obligatorio." }
            val cleanAddress = address.trim().take(250)
            val cleanPhone = phone?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val cleanPrices = customPrices.entries
                .filter { it.value >= 0.0 && it.value <= 1_000_000.0 }
                .take(MAX_PRODUCTS)
                .associate { it.key to it.value }

            val colRef = db.collection("stores").document(store.id).collection("clients")
            val docRef = if (isCreate) colRef.document() else colRef.document(existingClientId)
            docPath = docRef.path

            if (isCreate) {
                val payload = buildMap<String, Any> {
                    put("storeId", store.id)
                    put("authorizedUids", store.authorizedUids.take(MAX_AUTHORIZED_USERS))
                    put("authorizedEmails", store.authorizedEmails.take(MAX_AUTHORIZED_USERS))
                    put("name", cleanName)
                    put("address", cleanAddress)
                    if (cleanPhone != null) put("phone", cleanPhone)
                    put("customPrices", cleanPrices)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "customPrices" to cleanPrices,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone != null) {
                    updateMap["phone"] = cleanPhone
                } else {
                    updateMap["phone"] = FieldValue.delete()
                }
                docRef.update(updateMap).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(storeId: String, clientId: String): Result<Unit> {
        val docPath = "stores/$storeId/clients/$clientId"
        return try {
            requireUserId()
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createInvoice(
        store: StoreConfig,
        client: ClientProfile,
        staffName: String,
        items: List<InvoiceLineItem>,
        subtotal: Double,
        taxAmount: Double,
        grandTotal: Double,
        notes: String?
    ): Result<InvoiceRecord> {
        val storeRef = db.collection("stores").document(store.id)
        val invoiceRef = storeRef.collection("invoices").document()
        return try {
            requireUserId()
            require(items.isNotEmpty() && items.size <= MAX_PRODUCTS) {
                "El pedido debe contener entre 1 y $MAX_PRODUCTS productos."
            }
            val invoiceNumberStr = "FAC-${store.nextInvoiceNumber.toString().padStart(4, '0')}"
            val cleanNotes = notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val cleanStaff = staffName.trim().take(80).ifBlank { "Mostrador" }

            val itemMaps = items.map { item ->
                mapOf(
                    "productId" to item.productId,
                    "productName" to item.productName,
                    "presentation" to item.presentation,
                    "quantity" to item.quantity,
                    "unitPrice" to item.unitPrice,
                    "lineTotal" to item.lineTotal
                )
            }

            val invoicePayload = buildMap<String, Any> {
                put("storeId", store.id)
                put("authorizedUids", store.authorizedUids.take(MAX_AUTHORIZED_USERS))
                put("authorizedEmails", store.authorizedEmails.take(MAX_AUTHORIZED_USERS))
                put("invoiceNumber", invoiceNumberStr)
                put("clientId", client.id)
                put("clientName", client.name.take(100))
                put("clientAddress", client.address.take(250))
                put("staffName", cleanStaff)
                put("currencySymbol", store.currencySymbol)
                put("taxRatePercent", store.taxRatePercent)
                put("subtotal", subtotal)
                put("taxAmount", taxAmount)
                put("grandTotal", grandTotal)
                if (cleanNotes != null) put("notes", cleanNotes)
                put("items", itemMaps)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(invoiceRef, invoicePayload)
            batch.update(
                storeRef,
                mapOf(
                    "nextInvoiceNumber" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val saved = invoiceRef.get().await().toInvoiceRecordSafe()
                ?: InvoiceRecord(
                    id = invoiceRef.id,
                    storeId = store.id,
                    authorizedUids = store.authorizedUids,
                    authorizedEmails = store.authorizedEmails,
                    invoiceNumber = invoiceNumberStr,
                    clientId = client.id,
                    clientName = client.name,
                    clientAddress = client.address,
                    staffName = cleanStaff,
                    currencySymbol = store.currencySymbol,
                    taxRatePercent = store.taxRatePercent,
                    subtotal = subtotal,
                    taxAmount = taxAmount,
                    grandTotal = grandTotal,
                    notes = cleanNotes,
                    items = items
                )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, invoiceRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(storeId: String, invoiceId: String): Result<Unit> {
        val docPath = "stores/$storeId/invoices/$invoiceId"
        return try {
            requireUserId()
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStoreSettings(
        storeId: String,
        storeName: String,
        storeAddress: String,
        storePhone: String,
        currencySymbol: String,
        taxRatePercent: Double
    ): Result<Unit> {
        val docPath = "stores/$storeId"
        return try {
            requireUserId()
            val cleanName = storeName.trim().take(80)
            require(cleanName.isNotEmpty()) { "El nombre del negocio es obligatorio." }
            val cleanCurrency = currencySymbol.trim().take(8).ifBlank { "$" }
            val cleanTax = taxRatePercent.coerceIn(0.0, 50.0)
            db.document(docPath).update(
                mapOf(
                    "storeName" to cleanName,
                    "storeAddress" to storeAddress.trim().take(200),
                    "storePhone" to storePhone.trim().take(40),
                    "currencySymbol" to cleanCurrency,
                    "taxRatePercent" to cleanTax,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStaffSeat(
        store: StoreConfig,
        seatNumber: Int,
        displayName: String,
        email: String?,
        role: StaffRole,
        newPinOrNull: String?,
        existingPinHash: String?,
        currentStaffList: List<StaffProfile>
    ): Result<Unit> {
        require(seatNumber in 1..MAX_AUTHORIZED_USERS) { "Solo se permiten hasta $MAX_AUTHORIZED_USERS usuarios autorizados." }
        val docId = "seat_$seatNumber"
        val docPath = "stores/${store.id}/staff/$docId"
        return try {
            requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "El nombre del usuario es obligatorio." }
            val cleanEmail = email?.trim()?.lowercase(Locale.ROOT)?.take(120)?.takeIf { it.isNotEmpty() }

            val pinHash = if (!newPinOrNull.isNullOrBlank()) {
                val p = newPinOrNull.trim()
                require(p.length == 4 && p.all { it.isDigit() }) { "El PIN debe ser de 4 dígitos numéricos." }
                hashPin(store.pinSalt, p)
            } else {
                require(!existingPinHash.isNullOrBlank() && existingPinHash.length == 64) {
                    "Debes asignar un PIN de 4 dígitos."
                }
                existingPinHash
            }

            // Recompute up to 3 authorized emails from staff seats + owner email
            val otherEmails = currentStaffList
                .filter { it.seatNumber.toInt() != seatNumber }
                .mapNotNull { it.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { e -> e.isNotBlank() } }
            val ownerEmail = store.authorizedEmails.firstOrNull()
            val mergedEmails = buildList {
                if (ownerEmail != null) add(ownerEmail)
                addAll(otherEmails)
                if (cleanEmail != null) add(cleanEmail)
            }.distinct().take(MAX_AUTHORIZED_USERS)

            val seatRef = db.collection("stores").document(store.id).collection("staff").document(docId)
            val existingSeat = currentStaffList.firstOrNull { it.id == docId }

            if (existingSeat == null) {
                val payload = buildMap<String, Any> {
                    put("storeId", store.id)
                    put("authorizedUids", store.authorizedUids.take(MAX_AUTHORIZED_USERS))
                    put("authorizedEmails", mergedEmails)
                    put("displayName", cleanName)
                    if (cleanEmail != null) put("email", cleanEmail)
                    put("role", role.name)
                    put("pinHash", pinHash)
                    put("seatNumber", seatNumber.toLong())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                seatRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "role" to role.name,
                    "pinHash" to pinHash,
                    "authorizedEmails" to mergedEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanEmail != null) {
                    updateMap["email"] = cleanEmail
                } else {
                    updateMap["email"] = FieldValue.delete()
                }
                seatRef.update(updateMap).await()
            }

            // Sync authorizedEmails across store and subcollections so newly invited Google accounts see all data
            syncAuthorizedEmailsAcrossStore(store, mergedEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeStaffSeat(
        store: StoreConfig,
        seatNumber: Int,
        currentStaffList: List<StaffProfile>
    ): Result<Unit> {
        require(seatNumber in 2..MAX_AUTHORIZED_USERS) { "No se puede eliminar al usuario principal." }
        val docId = "seat_$seatNumber"
        val docPath = "stores/${store.id}/staff/$docId"
        return try {
            requireUserId()
            db.document(docPath).delete().await()
            val ownerEmail = store.authorizedEmails.firstOrNull()
            val remainingEmails = buildList {
                if (ownerEmail != null) add(ownerEmail)
                currentStaffList
                    .filter { it.seatNumber.toInt() != seatNumber }
                    .mapNotNull { it.email?.trim()?.lowercase(Locale.ROOT)?.takeIf { e -> e.isNotBlank() } }
                    .forEach { add(it) }
            }.distinct().take(MAX_AUTHORIZED_USERS)
            syncAuthorizedEmailsAcrossStore(store, remainingEmails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncAuthorizedEmailsAcrossStore(store: StoreConfig, newEmails: List<String>) {
        if (newEmails == store.authorizedEmails) return
        val uid = requireUserId()
        val emailLower = currentEmailLower()
        val storeRef = db.collection("stores").document(store.id)

        val refsToUpdate = mutableListOf(storeRef)
        val subcollections = listOf("products", "clients", "invoices", "staff")
        for (colName in subcollections) {
            val snap = if (emailLower != null) {
                storeRef.collection(colName).whereArrayContains("authorizedEmails", emailLower).get().await()
            } else {
                storeRef.collection(colName).whereArrayContains("authorizedUids", uid).get().await()
            }
            snap.documents.forEach { refsToUpdate.add(it.reference) }
        }

        // Firestore WriteBatch allows up to 500 operations per batch
        refsToUpdate.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "authorizedEmails" to newEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
    }

    private fun logListenerErrorIfSignedIn(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
