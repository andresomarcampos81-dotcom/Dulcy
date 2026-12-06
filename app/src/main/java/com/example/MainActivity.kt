package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CandyProduct
import com.example.data.model.ClientProfile
import com.example.data.model.InvoiceRecord
import com.example.data.model.StaffProfile
import com.example.data.model.StoreConfig
import com.example.data.model.UiState
import com.example.data.repository.DulceriaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.CounterLockScreen
import com.example.ui.auth.StoreOnboardingScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.components.BusinessAndUsersDialog
import com.example.ui.components.OperatorSwitchDialog
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.InvoicePreviewDialog
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.OrderSheetScreen
import com.example.ui.screens.ProductsCatalogScreen
import com.example.ui.theme.DulceriaTheme
import com.example.ui.theme.LocalDulceriaColors
import com.example.ui.viewmodel.DulceriaViewModel
import com.example.ui.viewmodel.StoreBootstrapState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DulceriaTheme {
                DulceriaAppRoot()
            }
        }
    }
}

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    ORDER(R.string.nav_order, Icons.Filled.TableChart, Icons.Outlined.TableChart, "tab_order"),
    PRODUCTS(R.string.nav_products, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "tab_products"),
    CLIENTS(R.string.nav_clients, Icons.Filled.People, Icons.Outlined.People, "tab_clients"),
    INVOICES(R.string.nav_invoices, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "tab_invoices")
}

@Composable
private fun DulceriaAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: DulceriaViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        DulceriaViewModel(DulceriaRepository(db), uid)
                    }
                }
            )
            AuthenticatedDulceriaFlow(
                viewModel = viewModel,
                defaultDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Administrador",
                onSignOut = {
                    signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDulceriaFlow(
    viewModel: DulceriaViewModel,
    defaultDisplayName: String,
    onSignOut: () -> Unit
) {
    val bootstrapState by viewModel.bootstrapState.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    when (val boot = bootstrapState) {
        is StoreBootstrapState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Cargando tu dulcería...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is StoreBootstrapState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(boot.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Button(onClick = { viewModel.resolveStore() }) {
                        Text("Reintentar")
                    }
                    Button(onClick = onSignOut) {
                        Text("Cambiar cuenta de Google")
                    }
                }
            }
        }

        is StoreBootstrapState.NeedsInitialSetup -> {
            StoreOnboardingScreen(
                defaultOwnerName = defaultDisplayName,
                isMutating = isMutating,
                onCreateStore = { name, addr, phone, curr, tax, ownerName, pin ->
                    viewModel.createInitialStore(name, addr, phone, curr, tax, ownerName, pin)
                },
                onSignOutClick = onSignOut
            )
        }

        is StoreBootstrapState.Ready -> {
            val storeState by viewModel.storeState.collectAsStateWithLifecycle()
            val productsState by viewModel.productsState.collectAsStateWithLifecycle()
            val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
            val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
            val staffState by viewModel.staffState.collectAsStateWithLifecycle()
            val orderState by viewModel.orderSheetState.collectAsStateWithLifecycle()
            val activeStaff by viewModel.activeStaff.collectAsStateWithLifecycle()
            val isCounterLocked by viewModel.isCounterLocked.collectAsStateWithLifecycle()
            val previewInvoice by viewModel.activePreviewInvoice.collectAsStateWithLifecycle()

            val store = (storeState as? UiState.Success<StoreConfig?>)?.data
            val products = (productsState as? UiState.Success<List<CandyProduct>>)?.data ?: emptyList()
            val clients = (clientsState as? UiState.Success<List<ClientProfile>>)?.data ?: emptyList()
            val invoices = (invoicesState as? UiState.Success<List<InvoiceRecord>>)?.data ?: emptyList()
            val staffList = (staffState as? UiState.Success<List<StaffProfile>>)?.data ?: emptyList()

            if (isCounterLocked && store != null && staffList.isNotEmpty()) {
                CounterLockScreen(
                    storeName = store.storeName,
                    staffList = staffList,
                    onVerifyPin = { staff, pin -> viewModel.verifyAndSwitchStaffPin(staff, pin) },
                    onSignOutClick = onSignOut
                )
                return
            }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(Unit) {
                viewModel.snackbarMessages.collect { message ->
                    snackbarHostState.showSnackbar(message)
                }
            }

            var currentTab by rememberSaveable { mutableStateOf(AppTab.ORDER) }
            var openNewClientOnClientsTab by remember { mutableStateOf(false) }
            var showOperatorSwitch by remember { mutableStateOf(false) }
            var showBusinessSettings by remember { mutableStateOf(false) }

            if (currentTab != AppTab.ORDER) {
                BackHandler { currentTab = AppTab.ORDER }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                title = {
                                    Column {
                                        Text(
                                            text = store?.storeName ?: stringResource(id = R.string.app_name),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${products.size}/70 dulces · ${clients.size} clientes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                actions = {
                                    if (staffList.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                                .border(1.dp, LocalDulceriaColors.current.gridLine, RoundedCornerShape(20.dp))
                                                .clickable { showOperatorSwitch = true }
                                                .testTag("operator_pill_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = "Cambiar operador",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = activeStaff?.displayName ?: "Mostrador",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { showBusinessSettings = true },
                                        modifier = Modifier.testTag("open_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Configuración y usuarios autorizados",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            )
                            HorizontalDivider(color = LocalDulceriaColors.current.gridLine)
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(id = tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(id = tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(Modifier.size(12.dp))
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(id = tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(id = tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val streamError = (productsState as? UiState.Error)?.message
                                ?: (clientsState as? UiState.Error)?.message
                                ?: (invoicesState as? UiState.Error)?.message

                            if (streamError != null) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = streamError,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.size(12.dp))
                                    Button(onClick = { viewModel.resolveStore() }) {
                                        Text("Reintentar sincronización")
                                    }
                                }
                            } else {
                                when (currentTab) {
                                    AppTab.ORDER -> OrderSheetScreen(
                                        orderState = orderState,
                                        products = products,
                                        clients = clients,
                                        isMutating = isMutating,
                                        onSelectClient = { viewModel.selectClientForOrder(it) },
                                        onAddProduct = { viewModel.addProductToOrder(it) },
                                        onUpdateQuantity = { id, qty -> viewModel.updateOrderQuantity(id, qty) },
                                        onRemoveRow = { viewModel.removeOrderRow(it) },
                                        onUpdateNotes = { viewModel.updateOrderNotes(it) },
                                        onClearOrder = { viewModel.clearOrder() },
                                        onGenerateInvoice = { viewModel.generateInvoiceFromOrder() },
                                        onNavigateToNewClient = {
                                            openNewClientOnClientsTab = true
                                            currentTab = AppTab.CLIENTS
                                        },
                                        onNavigateToProducts = { currentTab = AppTab.PRODUCTS }
                                    )

                                    AppTab.PRODUCTS -> ProductsCatalogScreen(
                                        products = products,
                                        currencySymbol = store?.currencySymbol ?: "$",
                                        isMutating = isMutating,
                                        onSaveProduct = { id, name, pres, price, img ->
                                            viewModel.saveProduct(id, name, pres, price, img)
                                        },
                                        onDeleteProduct = { viewModel.deleteProduct(it) }
                                    )

                                    AppTab.CLIENTS -> ClientsScreen(
                                        clients = clients,
                                        products = products,
                                        currencySymbol = store?.currencySymbol ?: "$",
                                        isMutating = isMutating,
                                        openEditorInitially = openNewClientOnClientsTab,
                                        onEditorInitiallyConsumed = { openNewClientOnClientsTab = false },
                                        onSaveClient = { id, name, addr, phone, prices ->
                                            viewModel.saveClient(id, name, addr, phone, prices)
                                        },
                                        onDeleteClient = { viewModel.deleteClient(it) },
                                        onUseClientInOrder = { clientId ->
                                            viewModel.selectClientForOrder(clientId)
                                            currentTab = AppTab.ORDER
                                        }
                                    )

                                    AppTab.INVOICES -> InvoicesScreen(
                                        invoices = invoices,
                                        onOpenInvoice = { viewModel.openInvoicePreview(it) },
                                        onDeleteInvoice = { viewModel.deleteInvoice(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showOperatorSwitch) {
                OperatorSwitchDialog(
                    staffList = staffList,
                    activeStaff = activeStaff,
                    onDismiss = { showOperatorSwitch = false },
                    onVerifyAndSwitch = { staff, pin -> viewModel.verifyAndSwitchStaffPin(staff, pin) },
                    onLockCounter = { viewModel.lockCounterScreen() }
                )
            }

            if (showBusinessSettings && store != null) {
                BusinessAndUsersDialog(
                    store = store,
                    staffList = staffList,
                    onDismiss = { showBusinessSettings = false },
                    onUpdateStore = { name, addr, phone, curr, tax ->
                        viewModel.updateStoreSettings(name, addr, phone, curr, tax)
                    },
                    onSaveStaffSeat = { seat, name, email, role, newPin, existingHash ->
                        viewModel.saveStaffSeat(seat, name, email, role, newPin, existingHash)
                    },
                    onRemoveStaffSeat = { seat -> viewModel.removeStaffSeat(seat) },
                    onSignOut = {
                        showBusinessSettings = false
                        onSignOut()
                    }
                )
            }

            val invoiceToPreview = previewInvoice
            if (invoiceToPreview != null && store != null) {
                InvoicePreviewDialog(
                    store = store,
                    invoice = invoiceToPreview,
                    onDismiss = { viewModel.closeInvoicePreview() },
                    onExportFeedback = { msg -> viewModel.showMessage(msg) }
                )
            }
        }
    }
}
