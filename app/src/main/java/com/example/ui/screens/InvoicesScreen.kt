package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.export.InvoiceExportService
import com.example.data.model.InvoiceRecord
import com.example.data.model.PresentationType
import com.example.data.model.StoreConfig
import com.example.data.util.formatMoney
import com.example.data.util.formatQuantity
import com.example.data.util.formatTimestamp
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.LocalDulceriaColors
import com.example.ui.theme.NumericCellTextStyle
import com.example.ui.theme.NumericTotalTextStyle
import kotlinx.coroutines.launch

@Composable
fun InvoicesScreen(
    invoices: List<InvoiceRecord>,
    onOpenInvoice: (InvoiceRecord) -> Unit,
    onDeleteInvoice: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var deletingInvoice by remember { mutableStateOf<InvoiceRecord?>(null) }

    val filtered = remember(invoices, searchQuery) {
        if (searchQuery.isBlank()) invoices
        else invoices.filter {
            it.clientName.contains(searchQuery, ignoreCase = true) ||
                it.invoiceNumber.contains(searchQuery, ignoreCase = true)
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Historial de Facturas", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${invoices.size} facturas emitidas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar por cliente o folio (ej. FAC-0001)...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    title = if (invoices.isEmpty()) "Aún no hay facturas" else "Sin coincidencias",
                    subtitle = if (invoices.isEmpty()) {
                        "Arma un pedido en la pestaña Pedido y presiona \"Generar Factura\" para emitir y guardar tu primera factura."
                    } else {
                        "Prueba buscando otro folio o nombre de cliente."
                    }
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
                itemsIndexed(filtered, key = { _, inv -> inv.id }) { _, invoice ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenInvoice(invoice) }
                            .testTag("invoice_card_${invoice.invoiceNumber}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gridColors.gridLine, RoundedCornerShape(16.dp))
                                .padding(14.dp),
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
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "${invoice.invoiceNumber} · ${invoice.clientName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatTimestamp(invoice.createdAt)} · ${invoice.items.size} productos · ${invoice.staffName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatMoney(invoice.grandTotal, invoice.currencySymbol),
                                    style = NumericCellTextStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = gridColors.successText
                                )
                                IconButton(onClick = { deletingInvoice = invoice }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Eliminar factura ${invoice.invoiceNumber}",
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

    val toDelete = deletingInvoice
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingInvoice = null },
            title = { Text("Eliminar factura") },
            text = { Text("¿Deseas eliminar la factura ${toDelete.invoiceNumber} de ${toDelete.clientName}?") },
            dismissButton = {
                TextButton(onClick = { deletingInvoice = null }) { Text("Cancelar") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(toDelete.id)
                        deletingInvoice = null
                    }
                ) { Text("Eliminar") }
            }
        )
    }
}

@Composable
fun InvoicePreviewDialog(
    store: StoreConfig,
    invoice: InvoiceRecord,
    onDismiss: () -> Unit,
    onExportFeedback: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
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
                            Text("Factura Comercial", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = invoice.invoiceNumber,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar vista previa")
                        }
                    }
                }
                HorizontalDivider(color = gridColors.gridLine)

                // Commercial Invoice Paper Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gridColors.gridLine, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Business Header
                            Surface(
                                color = gridColors.gridHeaderBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = store.storeName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (store.storeAddress.isNotBlank()) {
                                            Text(
                                                text = store.storeAddress,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (store.storePhone.isNotBlank()) {
                                            Text(
                                                text = "Tel: ${store.storePhone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = invoice.invoiceNumber,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = formatTimestamp(invoice.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Atendió: ${invoice.staffName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Client Block
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "CLIENTE: ${invoice.clientName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "DIRECCIÓN: ${invoice.clientAddress.ifBlank { "Sin dirección registrada" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Itemized Table
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, gridColors.gridLine, RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text("Producto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(1.6f))
                                    Text("Cant.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                                    Text("Precio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.End, modifier = Modifier.width(66.dp))
                                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.End, modifier = Modifier.width(74.dp))
                                }

                                invoice.items.forEachIndexed { idx, item ->
                                    val rowBg = if (idx % 2 == 0) gridColors.zebraEven else gridColors.zebraOdd
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rowBg)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1.6f)) {
                                            Text(item.productName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = PresentationType.fromRaw(item.presentation).label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatQuantity(item.quantity),
                                            style = NumericCellTextStyle,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(44.dp)
                                        )
                                        Text(
                                            text = formatMoney(item.unitPrice, invoice.currencySymbol),
                                            style = NumericCellTextStyle,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(66.dp)
                                        )
                                        Text(
                                            text = formatMoney(item.lineTotal, invoice.currencySymbol),
                                            style = NumericCellTextStyle,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(74.dp)
                                        )
                                    }
                                    HorizontalDivider(color = gridColors.gridLine)
                                }
                            }

                            // Totals Box
                            Surface(
                                color = gridColors.gridHeaderBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                                        Text(formatMoney(invoice.subtotal, invoice.currencySymbol), style = NumericCellTextStyle)
                                    }
                                    if (invoice.taxRatePercent > 0.0) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Impuesto (${formatQuantity(invoice.taxRatePercent)}%)", style = MaterialTheme.typography.bodyMedium)
                                            Text(formatMoney(invoice.taxAmount, invoice.currencySymbol), style = NumericCellTextStyle)
                                        }
                                    }
                                    HorizontalDivider(color = gridColors.gridLine, modifier = Modifier.padding(vertical = 4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("TOTAL A PAGAR", style = MaterialTheme.typography.titleMedium, color = gridColors.successText)
                                        Text(
                                            text = formatMoney(invoice.grandTotal, invoice.currencySymbol),
                                            style = NumericTotalTextStyle,
                                            color = gridColors.successText
                                        )
                                    }
                                }
                            }

                            if (!invoice.notes.isNullOrBlank()) {
                                Text(
                                    text = "Notas: ${invoice.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Export Action Bar (PDF + PNG Save & Share)
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, gridColors.gridLine)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isExporting) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Generando archivo...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        val pdf = InvoiceExportService.generatePdfFile(context, store, invoice)
                                        val res = InvoiceExportService.savePdfToDownloads(context, pdf, invoice.invoiceNumber)
                                        isExporting = false
                                        onExportFeedback(
                                            if (res.isSuccess) "PDF guardado en Descargas/MiDulceria"
                                            else "Error al guardar PDF"
                                        )
                                    }
                                },
                                enabled = !isExporting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(id = R.string.save_pdf), maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        val pdf = InvoiceExportService.generatePdfFile(context, store, invoice)
                                        isExporting = false
                                        InvoiceExportService.launchShareIntent(
                                            context = context,
                                            file = pdf,
                                            mimeType = "application/pdf",
                                            title = "Compartir factura ${invoice.invoiceNumber}"
                                        )
                                    }
                                },
                                enabled = !isExporting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_pdf_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(id = R.string.share_pdf), maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        val png = InvoiceExportService.generatePngFile(context, store, invoice)
                                        val res = InvoiceExportService.savePngToPictures(context, png, invoice.invoiceNumber)
                                        isExporting = false
                                        onExportFeedback(
                                            if (res.isSuccess) "Imagen PNG guardada en Imágenes/MiDulceria"
                                            else "Error al guardar imagen PNG"
                                        )
                                    }
                                },
                                enabled = !isExporting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_png_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(id = R.string.save_png), maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        val png = InvoiceExportService.generatePngFile(context, store, invoice)
                                        isExporting = false
                                        InvoiceExportService.launchShareIntent(
                                            context = context,
                                            file = png,
                                            mimeType = "image/png",
                                            title = "Enviar factura por WhatsApp"
                                        )
                                    }
                                },
                                enabled = !isExporting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_png_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(id = R.string.share_whatsapp), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
