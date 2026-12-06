package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.MAX_AUTHORIZED_USERS
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.StoreConfig
import com.example.data.util.decodeBase64Bitmap
import com.example.ui.theme.LocalDulceriaColors

@Composable
fun ProductThumbnail(
    imageBase64: String?,
    contentDescription: String,
    size: Dp = 40.dp
) {
    val bitmap = remember(imageBase64) { decodeBase64Bitmap(imageBase64) }
    val shape = RoundedCornerShape(10.dp)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(1.dp, LocalDulceriaColors.current.gridLine, shape)
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.img_candy_placeholder_1796523642394),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(1.dp, LocalDulceriaColors.current.gridLine, shape)
        )
    }
}

@Composable
fun EmptyStatePanel(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(18.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_candy_placeholder_1796523642394),
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(1.dp, LocalDulceriaColors.current.gridLine, CircleShape),
                contentScale = ContentScale.Crop
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun OperatorSwitchDialog(
    staffList: List<StaffProfile>,
    activeStaff: StaffProfile?,
    onDismiss: () -> Unit,
    onVerifyAndSwitch: (StaffProfile, String) -> Boolean,
    onLockCounter: () -> Unit
) {
    var selectedTarget by remember(activeStaff, staffList) {
        mutableStateOf(staffList.firstOrNull { it.id != activeStaff?.id } ?: activeStaff)
    }
    var pinText by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Cambio rápido de usuario")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Operador actual: ${activeStaff?.displayName ?: "Mostrador"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                staffList.forEach { staff ->
                    val isSelected = selectedTarget?.id == staff.id
                    Surface(
                        onClick = {
                            selectedTarget = staff
                            pinText = ""
                            pinError = null
                        },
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
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${staff.seatNumber}. ${staff.displayName}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = staff.email ?: staff.staffRole.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (staff.id == activeStaff?.id) {
                                Surface(
                                    color = LocalDulceriaColors.current.successBg,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Activo",
                                        color = LocalDulceriaColors.current.successText,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (staffList.size > 1) {
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = {
                            if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                                pinText = it
                                pinError = null
                            }
                        },
                        label = { Text("PIN de 4 dígitos del usuario elegido") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (pinError != null) {
                    Text(
                        text = pinError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
                onLockCounter()
            }) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Bloquear")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedTarget
                    if (target == null) {
                        onDismiss()
                    } else if (staffList.size == 1 || target.id == activeStaff?.id) {
                        onDismiss()
                    } else if (pinText.length != 4) {
                        pinError = "Ingresa los 4 dígitos del PIN."
                    } else if (onVerifyAndSwitch(target, pinText)) {
                        onDismiss()
                    } else {
                        pinError = "PIN incorrecto."
                        pinText = ""
                    }
                }
            ) {
                Text(if (staffList.size > 1 && selectedTarget?.id != activeStaff?.id) "Cambiar usuario" else "Cerrar")
            }
        }
    )
}

@Composable
fun BusinessAndUsersDialog(
    store: StoreConfig,
    staffList: List<StaffProfile>,
    onDismiss: () -> Unit,
    onUpdateStore: (name: String, address: String, phone: String, currency: String, taxRate: Double) -> Unit,
    onSaveStaffSeat: (seatNumber: Int, name: String, email: String?, role: StaffRole, newPin: String?, existingHash: String?) -> Unit,
    onRemoveStaffSeat: (seatNumber: Int) -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var storeName by remember(store) { mutableStateOf(store.storeName) }
    var storeAddress by remember(store) { mutableStateOf(store.storeAddress) }
    var storePhone by remember(store) { mutableStateOf(store.storePhone) }
    var currency by remember(store) { mutableStateOf(store.currencySymbol) }
    var taxText by remember(store) { mutableStateOf(if (store.taxRatePercent == 0.0) "0" else store.taxRatePercent.toString()) }

    var editingSeatNumber by remember { mutableStateOf<Int?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Negocio y 3 Usuarios", style = MaterialTheme.typography.titleLarge)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar configuración")
                        }
                    }
                }
                HorizontalDivider(color = LocalDulceriaColors.current.gridLine)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Business details card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Datos comerciales y factura", style = MaterialTheme.typography.titleMedium)
                            }
                            OutlinedTextField(
                                value = storeName,
                                onValueChange = { storeName = it },
                                label = { Text("Nombre de la dulcería") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = storeAddress,
                                onValueChange = { storeAddress = it },
                                label = { Text("Dirección") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = storePhone,
                                    onValueChange = { storePhone = it },
                                    label = { Text("Teléfono") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f)
                                )
                                OutlinedTextField(
                                    value = currency,
                                    onValueChange = { currency = it.take(6) },
                                    label = { Text("Moneda") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = taxText,
                                    onValueChange = { taxText = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text("Imp. %") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                            Button(
                                onClick = {
                                    onUpdateStore(
                                        storeName,
                                        storeAddress,
                                        storePhone,
                                        currency.ifBlank { "$" },
                                        (taxText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_store_settings_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Guardar datos del negocio")
                            }
                        }
                    }

                    // Max 3 Authorized Users Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Usuarios autorizados", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Máximo $MAX_AUTHORIZED_USERS personas con acceso al sistema",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "${staffList.size} / $MAX_AUTHORIZED_USERS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            for (seat in 1..MAX_AUTHORIZED_USERS) {
                                val profile = staffList.firstOrNull { it.seatNumber.toInt() == seat }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(12.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (profile != null) "Usuario #$seat · ${profile.displayName}" else "Espacio #$seat disponible",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (profile != null) {
                                                Text(
                                                    text = "${profile.staffRole.label} · ${profile.email ?: "Solo PIN mostrador"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Text(
                                                    text = "Toca para autorizar cuenta Google y PIN",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(
                                                onClick = { editingSeatNumber = seat },
                                                modifier = Modifier.testTag("edit_staff_seat_$seat")
                                            ) {
                                                Icon(
                                                    imageVector = if (profile != null) Icons.Default.Edit else Icons.Default.Add,
                                                    contentDescription = "Configurar usuario $seat",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (profile != null && seat > 1) {
                                                IconButton(onClick = { onRemoveStaffSeat(seat) }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Revocar acceso $seat",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cerrar sesión de Google")
                    }
                }
            }
        }
    }

    val activeSeatEdit = editingSeatNumber
    if (activeSeatEdit != null) {
        val existingProfile = staffList.firstOrNull { it.seatNumber.toInt() == activeSeatEdit }
        StaffSeatEditorDialog(
            seatNumber = activeSeatEdit,
            existingProfile = existingProfile,
            onDismiss = { editingSeatNumber = null },
            onSave = { name, email, role, newPin ->
                onSaveStaffSeat(
                    activeSeatEdit,
                    name,
                    email,
                    role,
                    newPin,
                    existingProfile?.pinHash
                )
                editingSeatNumber = null
            }
        )
    }
}

@Composable
private fun StaffSeatEditorDialog(
    seatNumber: Int,
    existingProfile: StaffProfile?,
    onDismiss: () -> Unit,
    onSave: (name: String, email: String?, role: StaffRole, newPin: String?) -> Unit
) {
    var name by remember { mutableStateOf(existingProfile?.displayName ?: "") }
    var email by remember { mutableStateOf(existingProfile?.email ?: "") }
    var role by remember { mutableStateOf(existingProfile?.staffRole ?: if (seatNumber == 1) StaffRole.ADMIN else StaffRole.OPERADOR) }
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Usuario autorizado #$seatNumber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre completo *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo Google autorizado (opcional)") },
                    singleLine = true,
                    enabled = seatNumber > 1,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffRole.entries.forEach { option ->
                        FilterChip(
                            selected = role == option,
                            onClick = { if (seatNumber > 1) role = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                    label = {
                        Text(if (existingProfile == null) "PIN de 4 dígitos *" else "Nuevo PIN (dejar vacío para mantener)")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> errorMsg = "Ingresa el nombre."
                        existingProfile == null && pin.length != 4 -> errorMsg = "Asigna un PIN de 4 dígitos."
                        pin.isNotEmpty() && pin.length != 4 -> errorMsg = "El PIN debe ser de 4 dígitos."
                        else -> onSave(name, email.ifBlank { null }, role, pin.ifBlank { null })
                    }
                }
            ) {
                Text("Guardar")
            }
        }
    )
}
