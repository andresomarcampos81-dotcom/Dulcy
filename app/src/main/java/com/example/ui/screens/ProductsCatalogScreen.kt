package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CandyProduct
import com.example.data.model.MAX_PRODUCTS
import com.example.data.model.PresentationType
import com.example.data.util.compressImageUriToBase64
import com.example.data.util.formatMoney
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.LocalDulceriaColors
import com.example.ui.theme.NumericCellTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProductsCatalogScreen(
    products: List<CandyProduct>,
    currencySymbol: String,
    isMutating: Boolean,
    onSaveProduct: (
        existingProductId: String?,
        name: String,
        presentation: PresentationType,
        basePrice: Double,
        imageBase64: String?
    ) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf<PresentationType?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<CandyProduct?>(null) }
    var deletingProduct by remember { mutableStateOf<CandyProduct?>(null) }

    val filteredProducts = remember(products, searchQuery, selectedFilter) {
        products.filter { prod ->
            val matchesQuery = searchQuery.isBlank() || prod.name.contains(searchQuery, ignoreCase = true)
            val matchesFilter = selectedFilter == null || prod.presentationType == selectedFilter
            matchesQuery && matchesFilter
        }
    }

    val gridColors = LocalDulceriaColors.current
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + 70 Cap Badge + Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Catálogo de Dulces",
                    style = MaterialTheme.typography.titleLarge
                )
                Surface(
                    color = if (products.size >= MAX_PRODUCTS) gridColors.dangerBg else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${products.size} / $MAX_PRODUCTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (products.size >= MAX_PRODUCTS) gridColors.dangerText else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                enabled = !isMutating && products.size < MAX_PRODUCTS,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("add_product_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Nuevo dulce")
            }
        }

        // Search + Filter Chips
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar dulce por nombre...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("Todos") }
                )
            }
            items(PresentationType.entries) { pres ->
                FilterChip(
                    selected = selectedFilter == pres,
                    onClick = { selectedFilter = if (selectedFilter == pres) null else pres },
                    label = { Text(pres.label) }
                )
            }
        }

        // Excel Spreadsheet Table of Products
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        .horizontalScroll(horizontalScroll)
                        .height(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogHeaderCell("#", 40.dp, TextAlign.Center)
                    VerticalDivider(color = gridColors.gridLine)
                    CatalogHeaderCell("Dulce", 210.dp, TextAlign.Start)
                    VerticalDivider(color = gridColors.gridLine)
                    CatalogHeaderCell("Presentación", 104.dp, TextAlign.Center)
                    VerticalDivider(color = gridColors.gridLine)
                    CatalogHeaderCell("Precio base", 104.dp, TextAlign.End)
                    VerticalDivider(color = gridColors.gridLine)
                    CatalogHeaderCell("Acciones", 96.dp, TextAlign.Center)
                }
                HorizontalDivider(color = gridColors.gridLine)

                if (filteredProducts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStatePanel(
                            title = if (products.isEmpty()) "Sin dulces registrados" else "Sin resultados",
                            subtitle = if (products.isEmpty()) {
                                "Agrega hasta 70 dulces con su imagen, presentación y precio."
                            } else {
                                "Prueba con otro nombre o filtro de presentación."
                            },
                            actionLabel = if (products.isEmpty()) "Agregar primer dulce" else null,
                            onActionClick = if (products.isEmpty()) {
                                {
                                    editingProduct = null
                                    showEditor = true
                                }
                            } else null
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(filteredProducts, key = { _, p -> p.id }) { index, product ->
                            val rowBg = if (index % 2 == 0) gridColors.zebraEven else gridColors.zebraOdd
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .horizontalScroll(horizontalScroll)
                                    .height(60.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = NumericCellTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(40.dp)
                                )
                                VerticalDivider(color = gridColors.gridLine)

                                Row(
                                    modifier = Modifier
                                        .width(210.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProductThumbnail(product.imageBase64, product.name, size = 40.dp)
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                Box(
                                    modifier = Modifier.width(104.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = product.presentationType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                VerticalDivider(color = gridColors.gridLine)

                                Text(
                                    text = formatMoney(product.basePrice, currencySymbol),
                                    style = NumericCellTextStyle,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .padding(horizontal = 8.dp)
                                )
                                VerticalDivider(color = gridColors.gridLine)

                                Row(
                                    modifier = Modifier.width(96.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            editingProduct = product
                                            showEditor = true
                                        },
                                        modifier = Modifier.testTag("edit_product_${product.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Editar ${product.name}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingProduct = product },
                                        modifier = Modifier.testTag("delete_product_${product.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Eliminar ${product.name}",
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
    }

    if (showEditor) {
        ProductEditorDialog(
            product = editingProduct,
            currencySymbol = currencySymbol,
            onDismiss = { showEditor = false },
            onSave = { name, pres, price, imgBase64 ->
                onSaveProduct(editingProduct?.id, name, pres, price, imgBase64)
                showEditor = false
            }
        )
    }

    val toDelete = deletingProduct
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Eliminar dulce") },
            text = { Text("¿Deseas eliminar \"${toDelete.name}\" del catálogo?") },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text("Cancelar") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(toDelete.id)
                        deletingProduct = null
                    }
                ) { Text("Eliminar") }
            }
        )
    }
}

@Composable
private fun CatalogHeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp)
    )
}

@Composable
private fun ProductEditorDialog(
    product: CandyProduct?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (name: String, presentation: PresentationType, price: Double, imageBase64: String?) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(product) { mutableStateOf(product?.name ?: "") }
    var presentation by remember(product) { mutableStateOf(product?.presentationType ?: PresentationType.ARROBA) }
    var priceText by remember(product) { mutableStateOf(product?.basePrice?.toString() ?: "") }
    var imageBase64 by remember(product) { mutableStateOf(product?.imageBase64) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker per Google Play Policy
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    compressImageUriToBase64(context, uri)
                }
                if (encoded != null) {
                    imageBase64 = encoded
                } else {
                    errorMsg = "No se pudo procesar la imagen seleccionada."
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (product == null) "Nuevo dulce" else "Editar dulce",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                // Image Picker Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProductThumbnail(imageBase64, "Vista previa", size = 76.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pick_product_image_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (imageBase64 == null) "Subir fotografía" else "Cambiar foto")
                        }
                        if (imageBase64 != null) {
                            TextButton(
                                onClick = { imageBase64 = null },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text("Quitar foto", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(80)
                        errorMsg = null
                    },
                    label = { Text("Nombre del dulce *") },
                    placeholder = { Text("Ej. Chilindrina pequeña") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input")
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it.filter { c -> c.isDigit() || c == '.' }
                        errorMsg = null
                    },
                    label = { Text("Precio base ($currencySymbol) *") },
                    placeholder = { Text("Ej. 39.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_price_input")
                )

                Text(
                    text = "Presentación",
                    style = MaterialTheme.typography.labelLarge
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PresentationType.entries) { pres ->
                        FilterChip(
                            selected = presentation == pres,
                            onClick = { presentation = pres },
                            label = { Text(pres.label) }
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsedPrice = priceText.toDoubleOrNull()
                            when {
                                name.isBlank() -> errorMsg = "Ingresa el nombre del dulce."
                                parsedPrice == null || parsedPrice < 0.0 -> errorMsg = "Ingresa un precio válido."
                                else -> onSave(name, presentation, parsedPrice, imageBase64)
                            }
                        },
                        modifier = Modifier.testTag("save_product_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Guardar producto")
                    }
                }
            }
        }
    }
}
