package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CandyProduct
import com.example.data.model.ClientProfile
import com.example.data.model.OrderRow
import com.example.data.util.formatMoney
import com.example.data.util.formatQuantity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.LocalDulceriaColors
import com.example.ui.theme.NumericCellTextStyle
import com.example.ui.theme.NumericTotalTextStyle
import com.example.ui.viewmodel.OrderSheetUiState

@Composable
fun OrderSheetScreen(
    orderState: OrderSheetUiState,
    products: List<CandyProduct>,
    clients: List<ClientProfile>,
    isMutating: Boolean,
    onSelectClient: (String?) -> Unit,
    onAddProduct: (String) -> Unit,
    onUpdateQuantity: (String, Double) -> Unit,
    onRemoveRow: (String) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onClearOrder: () -> Unit,
    onGenerateInvoice: () -> Unit,
    onNavigateToNewClient: () -> Unit,
    onNavigateToProducts: () -> Unit
) {
    var showClientPicker by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var editingQtyRow by remember { mutableStateOf<OrderRow?>(null) }
    var showNotesDialog by remember { mutableStateOf(false) }

    val gridColors = LocalDulceriaColors.current
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. CLIENT SELECTOR BAR
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    1.5.dp,
                    if (orderState.selectedClient != null) MaterialTheme.colorScheme.primary else gridColors.gridLine,
                    RoundedCornerShape(14.dp)
                )
                .clickable { showClientPicker = true }
                .testTag("select_client_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val client = orderState.selectedClient
                        Text(
                            text = client?.name ?: "Seleccionar cliente",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (client != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (client != null) {
                                val customCount = client.customPrices.size
                                val addr = client.address.ifBlank { "Sin dirección" }
                                "$addr · $customCount precios especiales"
                            } else {
                                "Elige un cliente para aplicar sus precios automáticamente"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = "Cambiar cliente",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 2. SPREADSHEET TABLE TOOLBAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Hoja de Pedido (${orderState.rows.size} renglones)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { showNotesDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (orderState.notes.isBlank()) "Nota" else "Nota*", style = MaterialTheme.typography.labelMedium)
                }
                if (orderState.rows.isNotEmpty()) {
                    TextButton(
                        onClick = onClearOrder,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Limpiar", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Button(
                    onClick = { showProductPicker = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_product_to_order_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Agregar dulce", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 3. EXCEL-LIKE SPREADSHEET CONTAINER
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, gridColors.gridLine, RoundedCornerShape(14.dp))
            ) {
                // Locked Excel Column Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(gridColors.gridHeaderBg)
                        .horizontalScroll(horizontalScroll)
                        .height(42.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell("#", 40.dp, TextAlign.Center)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("Producto", 200.dp, TextAlign.Start)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("Presentación", 96.dp, TextAlign.Center)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("Cantidad", 128.dp, TextAlign.Center)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("P. Unitario", 112.dp, TextAlign.End)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("Total", 112.dp, TextAlign.End)
                    VerticalDivider(color = gridColors.gridLine)
                    HeaderCell("Quitar", 56.dp, TextAlign.Center)
                }
                HorizontalDivider(color = gridColors.gridLine, thickness = 1.dp)

                if (orderState.rows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (products.isEmpty()) {
                            EmptyStatePanel(
                                title = "Primero registra tus dulces",
                                subtitle = "Agrega los productos de tu dulcería con su fotografía, precio y presentación.",
                                actionLabel = "Ir a catálogo de dulces",
                                onActionClick = onNavigateToProducts
                            )
                        } else {
                            EmptyStatePanel(
                                title = "Pedido vacío",
                                subtitle = "Toca \"Agregar dulce\" para añadir filas a la hoja de cálculo.",
                                actionLabel = "Agregar dulce al pedido",
                                onActionClick = { showProductPicker = true }
                            )
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(orderState.rows, key = { _, row -> row.productId }) { index, row ->
                            val rowBg = if (index % 2 == 0) gridColors.zebraEven else gridColors.zebraOdd
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .horizontalScroll(horizontalScroll)
                                    .height(62.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // #
                                Text(
                                    text = "${index + 1}",
                                    style = NumericCellTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .width(40.dp)
                                        .padding(horizontal = 4.dp)
                                )
                                VerticalDivider(color = gridColors.gridLine)

                                // Image + Product Name
                                Row(
                                    modifier = Modifier
                                        .width(200.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProductThumbnail(
                                        imageBase64 = row.imageBase64,
                                        contentDescription = row.productName,
                                        size = 38.dp
                                    )
                                    Text(
                                        text = row.productName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                // Presentation
                                Box(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = row.presentation.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                // Interactive Quantity Stepper + Direct Tap Edit
                                Row(
                                    modifier = Modifier
                                        .width(128.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    IconButton(
                                        onClick = { onUpdateQuantity(row.productId, row.quantity - 1.0) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("qty_minus_${row.productId}")
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Disminuir cantidad", modifier = Modifier.size(16.dp))
                                    }
                                    Surface(
                                        onClick = { editingQtyRow = row },
                                        color = MaterialTheme.colorScheme.background,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(1.dp, gridColors.gridLine, RoundedCornerShape(6.dp))
                                            .testTag("qty_cell_${row.productId}")
                                    ) {
                                        Text(
                                            text = formatQuantity(row.quantity),
                                            style = NumericCellTextStyle,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUpdateQuantity(row.productId, row.quantity + 1.0) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("qty_plus_${row.productId}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Aumentar cantidad", modifier = Modifier.size(16.dp))
                                    }
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                // Unit Price (highlights custom price!)
                                Column(
                                    modifier = Modifier
                                        .width(112.dp)
                                        .padding(horizontal = 8.dp),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = formatMoney(row.unitPrice, orderState.currencySymbol),
                                        style = NumericCellTextStyle,
                                        color = if (row.customPriceApplied) gridColors.specialPriceText else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (row.customPriceApplied) {
                                        Surface(
                                            color = gridColors.specialPriceBg,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "Especial",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = gridColors.specialPriceText,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                // Calculated Line Total
                                Box(
                                    modifier = Modifier
                                        .width(112.dp)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Text(
                                        text = formatMoney(row.lineTotal, orderState.currencySymbol),
                                        style = NumericCellTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = gridColors.successText
                                    )
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                // Delete row
                                Box(
                                    modifier = Modifier.width(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconButton(
                                        onClick = { onRemoveRow(row.productId) },
                                        modifier = Modifier.testTag("remove_order_row_${row.productId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Quitar ${row.productName}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = gridColors.gridLine)
                        }
                    }
                }
            }
        }

        // 4. STICKY SUMMARY FOOTER & GENERATE INVOICE CTA
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, gridColors.gridLine)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        if (orderState.taxRatePercent > 0.0) {
                            Text(
                                text = "Subtotal: ${formatMoney(orderState.subtotal, orderState.currencySymbol)}  ·  Imp (${formatQuantity(orderState.taxRatePercent)}%): ${formatMoney(orderState.taxAmount, orderState.currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "TOTAL DEL PEDIDO",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatMoney(orderState.grandTotal, orderState.currencySymbol),
                            style = NumericTotalTextStyle,
                            color = gridColors.successText,
                            modifier = Modifier.testTag("order_grand_total")
                        )
                    }

                    Button(
                        onClick = onGenerateInvoice,
                        enabled = !isMutating && orderState.selectedClient != null && orderState.rows.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("generate_invoice_button")
                    ) {
                        if (isMutating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(id = R.string.generate_invoice))
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS ---
    if (showClientPicker) {
        ClientPickerDialog(
            clients = clients,
            selectedClientId = orderState.selectedClient?.id,
            onDismiss = { showClientPicker = false },
            onSelect = {
                onSelectClient(it)
                showClientPicker = false
            },
            onCreateNewClient = {
                showClientPicker = false
                onNavigateToNewClient()
            }
        )
    }

    if (showProductPicker) {
        ProductPickerDialog(
            products = products,
            selectedClient = orderState.selectedClient,
            currencySymbol = orderState.currencySymbol,
            onDismiss = { showProductPicker = false },
            onPickProduct = {
                onAddProduct(it.id)
                showProductPicker = false
            }
        )
    }

    val qtyTarget = editingQtyRow
    if (qtyTarget != null) {
        QuantityInputDialog(
            row = qtyTarget,
            onDismiss = { editingQtyRow = null },
            onConfirm = { newQty ->
                onUpdateQuantity(qtyTarget.productId, newQty)
                editingQtyRow = null
            }
        )
    }

    if (showNotesDialog) {
        var noteText by remember { mutableStateOf(orderState.notes) }
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            title = { Text("Nota en la factura") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(300) },
                    label = { Text("Observaciones o detalles de entrega") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                TextButton(onClick = { showNotesDialog = false }) { Text("Cancelar") }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNotes(noteText)
                    showNotesDialog = false
                }) { Text("Guardar") }
            }
        )
    }
}

@Composable
private fun HeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp)
    )
}

@Composable
private fun ClientPickerDialog(
    clients: List<ClientProfile>,
    selectedClientId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onCreateNewClient: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var query by remember { mutableStateOf("") }
    val filtered = remember(clients, query) {
        if (query.isBlank()) clients
        else clients.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.address.contains(query, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Seleccionar cliente", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar por nombre o dirección...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        title = "No hay clientes registrados",
                        subtitle = "Registra un cliente con su dirección y precios personalizados.",
                        actionLabel = "Registrar cliente",
                        onActionClick = onCreateNewClient
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, c -> c.id }) { _, client ->
                            val isSelected = client.id == selectedClientId
                            Surface(
                                onClick = { onSelect(client.id) },
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else LocalDulceriaColors.current.gridLine,
                                        RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(client.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${client.address.ifBlank { "Sin dirección" }} · ${client.customPrices.size} precios especiales",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onCreateNewClient,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ir a registrar nuevo cliente")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductPickerDialog(
    products: List<CandyProduct>,
    selectedClient: ClientProfile?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onPickProduct: (CandyProduct) -> Unit
) {
    BackHandler(onBack = onDismiss)
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        if (query.isBlank()) products
        else products.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.presentationType.label.contains(query, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Agregar dulce al pedido", style = MaterialTheme.typography.titleLarge)
                        if (selectedClient != null) {
                            Text(
                                text = "Mostrando precios para ${selectedClient.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar dulce o presentación...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(filtered, key = { _, p -> p.id }) { _, product ->
                        val custom = selectedClient?.customPrices?.get(product.id)
                        val effectivePrice = custom ?: product.basePrice
                        Surface(
                            onClick = { onPickProduct(product) },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ProductThumbnail(product.imageBase64, product.name, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(product.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = product.presentationType.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatMoney(effectivePrice, currencySymbol),
                                        style = NumericCellTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (custom != null) LocalDulceriaColors.current.specialPriceText else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (custom != null) {
                                        Text(
                                            text = "Precio cliente",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalDulceriaColors.current.specialPriceText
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
}

@Composable
private fun QuantityInputDialog(
    row: OrderRow,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var qtyText by remember(row) { mutableStateOf(formatQuantity(row.quantity)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cantidad de ${row.productName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Presentación: ${row.presentation.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = {
                        qtyText = it.filter { c -> c.isDigit() || c == '.' }
                        error = null
                    },
                    label = { Text("Cantidad") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = qtyText.toDoubleOrNull()
                if (parsed == null || parsed <= 0.0) {
                    error = "Ingresa una cantidad mayor a 0."
                } else {
                    onConfirm(parsed)
                }
            }) {
                Text("Aplicar")
            }
        }
    )
}
