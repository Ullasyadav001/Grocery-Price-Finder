package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UiState
import com.example.data.repository.AisleSpendRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.LiveTripScreen
import com.example.ui.screens.ProfileAndCatalogScreen
import com.example.ui.screens.TripHistoryScreen
import com.example.ui.theme.AisleSpendTheme
import com.example.ui.viewmodel.AisleSpendViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest

private const val ROUTE_LIVE_TRIP = "live_trip"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_ANALYTICS = "analytics"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val appDestinations = listOf(
    NavDestination(
        route = ROUTE_LIVE_TRIP,
        label = "Live Trip",
        selectedIcon = Icons.Rounded.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart
    ),
    NavDestination(
        route = ROUTE_HISTORY,
        label = "History",
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History
    ),
    NavDestination(
        route = ROUTE_ANALYTICS,
        label = "Analytics",
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics
    ),
    NavDestination(
        route = ROUTE_SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AisleSpendTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AisleSpendAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName ?: "Karnataka Shopper",
                email = user.email,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun AisleSpendAuthenticatedApp(
    currentUserId: String,
    displayName: String,
    email: String?,
    onSignOut: () -> Unit
) {
    val viewModel: AisleSpendViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                AisleSpendViewModel(
                    repository = AisleSpendRepository(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val storeCatalogState by viewModel.storeCatalogState.collectAsStateWithLifecycle()
    val activeTrip by viewModel.activeTrip.collectAsStateWithLifecycle()
    val activeTripItemsState by viewModel.activeTripItemsState.collectAsStateWithLifecycle()
    val selectedTripItemsState by viewModel.selectedTripItemsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val backendHealth by viewModel.backendHealth.collectAsStateWithLifecycle()
    val isCheckingBackend by viewModel.isCheckingBackend.collectAsStateWithLifecycle()
    val debugLoggingEnabled by viewModel.debugLoggingEnabled.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val allTrips = (tripsState as? UiState.Success)?.data.orEmpty()
    val completedTrips = remember(allTrips) { allTrips.filter { it.status == "completed" } }
    val monthlyCompletedSpend = remember(completedTrips) {
        viewModel.computeCurrentMonthSpend(completedTrips)
    }
    val savedStoreCatalog = (storeCatalogState as? UiState.Success)?.data.orEmpty()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIVE_TRIP
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        appDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        appDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIVE_TRIP
                    ) {
                        composable(ROUTE_LIVE_TRIP) {
                            LiveTripScreen(
                                userProfile = userProfile,
                                activeTrip = activeTrip,
                                activeTripItemsState = activeTripItemsState,
                                savedStoreCatalog = savedStoreCatalog,
                                monthlyCompletedSpendInr = monthlyCompletedSpend,
                                isBusy = isBusy,
                                syncStatus = syncStatus,
                                onStartTrip = viewModel::startNewTrip,
                                onUpdateActiveTripStore = viewModel::updateActiveTripStoreAndBudget,
                                onLookupBarcode = viewModel::resolveBarcodeWithFallback,
                                onAddItem = viewModel::addItemToActiveTrip,
                                onUpdateItemQuantity = viewModel::updateItemQuantity,
                                onCompleteTrip = {
                                    viewModel.completeActiveTrip {
                                        navigateToTab(ROUTE_HISTORY)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            TripHistoryScreen(
                                tripsState = tripsState,
                                selectedTripItemsState = selectedTripItemsState,
                                onSelectTripForDetails = { trip ->
                                    viewModel.loadTripDetailItems(trip.id)
                                },
                                onDuplicateTrip = { trip ->
                                    viewModel.duplicateTrip(trip) {
                                        navigateToTab(ROUTE_LIVE_TRIP)
                                    }
                                },
                                onDeleteTrip = viewModel::deleteTrip
                            )
                        }

                        composable(ROUTE_ANALYTICS) {
                            AnalyticsScreen(
                                userProfile = userProfile,
                                tripsState = tripsState,
                                monthlySpendBuckets = viewModel::computeMonthlyTrends,
                                storeBreakdown = viewModel::computeStoreBreakdown,
                                currentMonthSpend = viewModel::computeCurrentMonthSpend
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            ProfileAndCatalogScreen(
                                userId = currentUserId,
                                userProfile = userProfile,
                                userDisplayName = displayName,
                                userEmail = email,
                                savedStoreCatalog = savedStoreCatalog,
                                syncStatus = syncStatus,
                                backendHealth = backendHealth,
                                isCheckingBackend = isCheckingBackend,
                                debugLoggingEnabled = debugLoggingEnabled,
                                isBusy = isBusy,
                                onTestBackendConnection = viewModel::testBackendConnection,
                                onToggleDebugLogging = viewModel::toggleDebugLogging,
                                onSavePreferences = viewModel::updatePreferences,
                                onUpdateCatalogEntry = { entry, newPrice ->
                                    viewModel.saveCatalogPrice(
                                        barcode = entry.barcode,
                                        storeId = entry.storeId,
                                        storeName = entry.storeName,
                                        productName = entry.productName,
                                        packSize = entry.packSize,
                                        category = entry.category,
                                        unitPriceInr = newPrice
                                    )
                                },
                                onDeleteCatalogEntry = viewModel::deleteCatalogEntry,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
