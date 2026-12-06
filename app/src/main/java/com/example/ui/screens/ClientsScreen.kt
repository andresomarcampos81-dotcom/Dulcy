package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CandyProduct
import com.example.data.model.ClientProfile
import com.example.data.util.formatMoney
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.LocalDulceriaColors
import com.example.ui.theme.NumericCellTextStyle

@Composable
fun ClientsScreen(
    clients: List<ClientProfile>,
    products: List<CandyProduct>,
    currencySymbol: String,
    isMutating: Boolean,
    openEditorInitially: Boolean = false,
    onEditorInitiallyConsumed: () -> Unit = {},
    onSaveClient: (
        existingClientId: String?,
        name: String,
        address: String,
        phone: String?,
        customPrices: Map<String, Double>
    ) -> Unit,
    onDeleteClient: (String) -> Unit,
    onUseClientInOrder: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember(openEditorInitially) {
        if (openEditorInitially) {
            onEditorInitiallyConsumed()
            mutableStateOf(true)
        } else {
            mutableStateOf(false)
        }
    }
    var editingClient by remember { mutableStateOf<ClientProfile?>(null) }
    var deletingClient by remember { mutableStateOf<ClientProfile?>(null) }

    val filteredClients = remember(clients, searchQuery) {
        if (searchQuery.isBlank()) clients
        else clients.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.address.contains(searchQuery, ignoreCase = true)
        }
    }

    val gridColors = LocalDulceriaColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Clientes y Precios", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${clients.size} clientes registrados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    editingClient = null
                    showEditor = true
                },
                enabled = !isMutating,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("add_client_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Nuevo cliente")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar cliente por nombre o dirección...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredClients.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    title = if (clients.isEmpty()) "Sin clientes registrados" else "Sin coincidencias",
                    subtitle = if (clients.isEmpty()) {
                        "Registra cada cliente con su dirección y precios personalizados para que el sistema los recuerde automáticamente."
                    } else {
                        "Intenta con otro nombre o dirección."
                    },
                    actionLabel = if (clients.isEmpty()) "Registrar primer cliente" else null,
                    onActionClick = if (clients.isEmpty()) {
                        {
                            editingClient = null
                            showEditor = true
                        }
                    } else null
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(filteredClients, key = { _, c -> c.id }) { _, client ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gridColors.gridLine, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = client.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = client.address.ifBlank { "Sin dirección registrada" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!client.phone.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Phone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = client.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    color = if (client.customPrices.isNotEmpty()) gridColors.specialPriceBg else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${client.customPrices.size} precios especiales",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (client.customPrices.isNotEmpty()) gridColors.specialPriceText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = gridColors.gridLine)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onUseClientInOrder(client.id) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("use_client_${client.id}")
                                ) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hacer pedido", style = MaterialTheme.typography.labelMedium)
                                }
                                Row {
                                    OutlinedButton(
                                        onClick = {
                                            editingClient = client
                                            showEditor = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("edit_client_${client.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Precios", style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(onClick = { deletingClient = client }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Eliminar ${client.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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

    if (showEditor) {
        ClientAndPricesEditorDialog(
            client = editingClient,
            products = products,
            currencySymbol = currencySymbol,
            onDismiss = { showEditor = false },
            onSave = { name, address, phone, customPrices ->
                onSaveClient(editingClient?.id, name, address, phone, customPrices)
                showEditor = false
            }
        )
    }

    val toDelete = deletingClient
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingClient = null },
            title = { Text("Eliminar cliente") },
            text = { Text("¿Deseas eliminar a \"${toDelete.name}\" y sus precios personalizados?") },
            dismissButton = {
                TextButton(onClick = { deletingClient = null }) { Text("Cancelar") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClient(toDelete.id)
                        deletingClient = null
                    }
                ) { Text("Eliminar") }
            }
        )
    }
}

@Composable
private fun ClientAndPricesEditorDialog(
    client: ClientProfile?,
    products: List<CandyProduct>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (name: String, address: String, phone: String?, customPrices: Map<String, Double>) -> Unit
) {
    BackHandler(onBack = onDismiss)

    var name by remember(client) { mutableStateOf(client?.name ?: "") }
    var address by remember(client) { mutableStateOf(client?.address ?: "") }
    var phone by remember(client) { mutableStateOf(client?.phone ?: "") }
    var productSearch by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Map of productId -> editable string for custom price (blank = uses basePrice)
    val priceInputs = remember(client, products) {
        mutableStateMapOf<String, String>().apply {
            client?.customPrices?.forEach { (prodId, price) ->
                put(prodId, price.toString())
            }
        }
    }

    val filteredProducts = remember(products, productSearch) {
        if (productSearch.isBlank()) products
        else products.filter { it.name.contains(productSearch, ignoreCase = true) }
    }

    val gridColors = LocalDulceriaColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (client == null) "Nuevo cliente" else "Editar cliente y precios",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Asigna precios especiales por dulce (opcional)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar")
                        }
                    }
                }
                HorizontalDivider(color = gridColors.gridLine)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it.take(100)
                            errorMsg = null
                        },
                        label = { Text("Nombre del cliente *") },
                        placeholder = { Text("Ej. Juanita") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("client_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it.take(250) },
                            label = { Text("Dirección") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("client_address_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.take(40) },
                            label = { Text("Teléfono") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("client_phone_input")
                        )
                    }

                    HorizontalDivider(color = gridColors.gridLine)

                    Text(
                        text = "Tabla de precios personalizados (${products.size} dulces)",
                        style = MaterialTheme.typography.titleSmall
                    )

                    OutlinedTextField(
                        value = productSearch,
                        onValueChange = { productSearch = it },
                        placeholder = { Text("Filtrar dulces...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Spreadsheet table for client custom prices
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.dp, gridColors.gridLine, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(gridColors.gridHeaderBg)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Dulce", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                                Text("Base", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp))
                                Text("Precio Cliente", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(114.dp))
                            }
                            HorizontalDivider(color = gridColors.gridLine)

                            if (filteredProducts.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No hay dulces en el catálogo aún.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    itemsIndexed(filteredProducts, key = { _, p -> p.id }) { idx, product ->
                                        val rowBg = if (idx % 2 == 0) gridColors.zebraEven else gridColors.zebraOdd
                                        val inputVal = priceInputs[product.id] ?: ""
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(rowBg)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ProductThumbnail(product.imageBase64, product.name, size = 34.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = product.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = product.presentationType.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatMoney(product.basePrice, currencySymbol),
                                                style = NumericCellTextStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(68.dp)
                                            )
                                            OutlinedTextField(
                                                value = inputVal,
                                                onValueChange = { raw ->
                                                    val clean = raw.filter { c -> c.isDigit() || c == '.' }
                                                    if (clean.isEmpty()) {
                                                        priceInputs.remove(product.id)
                                                    } else {
                                                        priceInputs[product.id] = clean
                                                    }
                                                },
                                                placeholder = { Text(product.basePrice.toString()) },
                                                prefix = { Text(currencySymbol) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .width(114.dp)
                                                    .testTag("custom_price_${product.id}")
                                            )
                                        }
                                        HorizontalDivider(color = gridColors.gridLine)
                                    }
                                }
                            }
                        }
                    }

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Bottom Save Bar
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) { Text("Cancelar") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (name.isBlank()) {
                                    errorMsg = "El nombre del cliente es obligatorio."
                                } else {
                                    val customMap = buildMap<String, Double> {
                                        priceInputs.forEach { (prodId, rawVal) ->
                                            val parsed = rawVal.toDoubleOrNull()
                                            if (parsed != null && parsed >= 0.0) {
                                                put(prodId, parsed)
                                            }
                                        }
                                    }
                                    onSave(name, address, phone.ifBlank { null }, customMap)
                                }
                            },
                            modifier = Modifier.testTag("save_client_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Guardar cliente y precios")
                        }
                    }
                }
            }
        }
    }
}
