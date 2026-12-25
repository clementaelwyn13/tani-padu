package org.umn.tanipadu.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsTopHeight
import org.umn.tanipadu.ui.theme.TaniTheme
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import org.umn.tanipadu.data.ActionResult
import org.umn.tanipadu.ui.components.ConfirmSheet
import org.umn.tanipadu.ui.components.LocalPendingOrders
import org.umn.tanipadu.ui.components.LocalPendingDeliveries
import org.umn.tanipadu.ui.components.SyncIndicator
import org.umn.tanipadu.ui.components.rememberSyncBannerVisible
import org.umn.tanipadu.ui.components.StatusBarIcons
import androidx.compose.ui.graphics.luminance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.data.VerificationStatus
import org.umn.tanipadu.ui.components.LocalSnackbar
import org.umn.tanipadu.ui.screens.admin.AdminActivityScreen
import org.umn.tanipadu.ui.screens.admin.AdminDeliveriesScreen
import org.umn.tanipadu.ui.screens.admin.AdminAnalyticsScreen
import org.umn.tanipadu.ui.screens.admin.AdminHomeScreen
import org.umn.tanipadu.ui.screens.admin.AdminPricesScreen
import org.umn.tanipadu.ui.screens.admin.AdminUsersScreen
import org.umn.tanipadu.ui.screens.auth.LoginScreen
import org.umn.tanipadu.ui.screens.auth.OnboardingScreen
import org.umn.tanipadu.ui.screens.auth.ProfileFormScreen
import org.umn.tanipadu.ui.screens.auth.RegisterScreen
import org.umn.tanipadu.ui.screens.auth.RolePickerScreen
import org.umn.tanipadu.ui.screens.auth.VerificationScreen
import org.umn.tanipadu.ui.screens.buyer.BuyerHomeScreen
import org.umn.tanipadu.ui.screens.buyer.InterestSentScreen
import org.umn.tanipadu.ui.screens.buyer.MarketScreen
import org.umn.tanipadu.ui.screens.buyer.MyOrdersScreen
import org.umn.tanipadu.ui.screens.buyer.OfferDetailScreen
import org.umn.tanipadu.ui.screens.buyer.PriceInfoScreen
import org.umn.tanipadu.ui.screens.buyer.SubmitInterestScreen
import org.umn.tanipadu.ui.screens.common.AccountScreen
import org.umn.tanipadu.ui.screens.common.CameraScreen
import org.umn.tanipadu.ui.screens.common.KendalaScreen
import org.umn.tanipadu.ui.screens.common.PriceDetailScreen
import org.umn.tanipadu.ui.screens.mitra.DeliveryCompletedScreen
import org.umn.tanipadu.ui.screens.mitra.DeliveryDetailScreen
import org.umn.tanipadu.ui.screens.mitra.DeliveryProofType
import org.umn.tanipadu.ui.screens.mitra.MitraHomeScreen
import org.umn.tanipadu.ui.screens.mitra.MitraRouteScreen
import org.umn.tanipadu.ui.screens.mitra.MitraTasksScreen
import org.umn.tanipadu.ui.screens.seller.CheckPriceScreen
import org.umn.tanipadu.ui.screens.seller.IncomingOffersScreen
import org.umn.tanipadu.ui.screens.seller.MySalesScreen
import org.umn.tanipadu.ui.screens.seller.SellOfferScreen
import org.umn.tanipadu.ui.screens.seller.SellerHomeScreen

class SessionViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    val user: StateFlow<Profile?> = combine(repo.currentUserId, repo.profiles) { id, list -> list.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.currentUser())

    val badges: StateFlow<Map<String, Int>> = combine(repo.currentUserId, repo.offers, repo.interests, repo.profiles) { id, offers, interests, profiles ->
        val myOffers = offers.filter { it.penjualId == id }.map { it.id }.toSet()
        mapOf(
            Routes.SELLER_INCOMING to interests.count { it.offerId in myOffers && it.perluTindakanPenjual },
            Routes.ADMIN_ACTIVITY to interests.count { it.kendalaTerbuka },
            Routes.ADMIN_USERS to profiles.count { it.verifikasi == VerificationStatus.MENUNGGU },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val syncMessages = repo.syncMessages

    val sessionLoading = repo.sessionLoading
    val userId = repo.currentUserId
    val syncStatus = repo.syncStatus
    val pendingCount = repo.pendingCount
    val pendingOrders = repo.pendingOrders
    val pendingDeliveries = repo.pendingDeliveries

    suspend fun logout(confirmed: Boolean) = repo.logout(confirmed)
    suspend fun shouldRequestNotifications() = repo.shouldRequestNotifications()
}

private val publicRoutes = setOf(Routes.ONBOARDING, Routes.LOGIN, Routes.REGISTER)

private fun NavHostController.resetTo(route: String) = navigate(route) {
    popUpTo(0) { inclusive = true }
    launchSingleTop = true
}

@Composable
fun TaniPaduApp(vm: SessionViewModel = viewModel()) {
    val sessionLoading by vm.sessionLoading.collectAsStateWithLifecycle()
    val userId by vm.userId.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    var sessionSettled by remember { mutableStateOf(false) }
    if (!sessionLoading && (userId == null || user != null)) sessionSettled = true
    if (!sessionSettled) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val nav = rememberNavController()
    val startRoute = remember { user?.let { if (it.diblokir) Routes.VERIFICATION else Routes.afterLogin(it) } ?: Routes.ONBOARDING }
    val badges by vm.badges.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()
    val pendingOrders by vm.pendingOrders.collectAsStateWithLifecycle()
    val pendingDeliveries by vm.pendingDeliveries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var logoutWarning by remember { mutableStateOf<String?>(null) }
    var loggingOut by remember { mutableStateOf(false) }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabs = tabsFor(user?.peran)
    val showBar = route != null && tabs.any { !it.isAction && it.route == route }
    val fullBleed = route in setOf(Routes.ONBOARDING, Routes.PROFILE_CAMERA, Routes.KENDALA_CAMERA, Routes.SELLER_CAMERA, Routes.MITRA_CAMERA)
    val syncBannerVisible = rememberSyncBannerVisible(syncStatus)
    val showSync = user != null && route !in publicRoutes && !fullBleed && syncBannerVisible
    val heroOnTop = route in setOf(Routes.SELLER_HOME, Routes.BUYER_HOME, Routes.MITRA_HOME, Routes.ADMIN_HOME) && !showSync
    StatusBarIcons(light = heroOnTop || (fullBleed && route != Routes.ONBOARDING) || MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val systemNavPadding = if (showBar || fullBleed) Modifier else Modifier.navigationBarsPadding()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    LaunchedEffect(vm) { vm.syncMessages.collect { toast(it) } }

    val isMitra = user?.peran == org.umn.tanipadu.data.Role.LOGISTIK
    LaunchedEffect(user?.id, isMitra) {
        if (!isMitra) return@LaunchedEffect
        AppGraph.repository.deliveries
            .map { _ -> AppGraph.repository.activeTrips().map { it.id }.toSet() }
            .distinctUntilChanged()
            .collectLatest { trips ->
                while (trips.isNotEmpty()) {
                    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (allowed) AppGraph.repository.shareTripPositions()
                    delay(120_000)
                }
            }
    }

    LaunchedEffect(user, route) {
        val current = user
        when {
            current == null && route != null && route !in publicRoutes -> nav.resetTo(Routes.ONBOARDING)
            current != null && route == Routes.ONBOARDING -> nav.resetTo(Routes.afterLogin(current))
            current?.diblokir == true && route != Routes.VERIFICATION -> nav.resetTo(Routes.VERIFICATION)
            current != null && current.peran == null && route == Routes.PROFILE_SETUP -> nav.resetTo(Routes.ROLE)
            current?.verifikasi == VerificationStatus.BELUM_LENGKAP && route == Routes.VERIFICATION -> nav.resetTo(Routes.PROFILE_SETUP)
            current?.terverifikasi == true && route == Routes.VERIFICATION -> nav.resetTo(Routes.homeOf(current.peran))
        }
    }

    LaunchedEffect(user?.id, route) {
        if (Build.VERSION.SDK_INT >= 33 && user != null &&
            route in setOf(Routes.SELLER_HOME, Routes.BUYER_HOME, Routes.MITRA_HOME, Routes.ADMIN_HOME) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            vm.shouldRequestNotifications()
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun logout(confirmed: Boolean = false) {
        if (loggingOut) return
        loggingOut = true
        scope.launch {
            try {
                when (val result = vm.logout(confirmed)) {
                    ActionResult.Ok -> nav.resetTo(Routes.ONBOARDING)
                    is ActionResult.Error -> if (confirmed || !result.message.startsWith("Ada ")) toast(result.message) else logoutWarning = result.message
                }
            } finally {
                loggingOut = false
            }
        }
    }

    logoutWarning?.let { warning ->
        ConfirmSheet("Keluar dari akun?", warning, "Keluar", { logoutWarning = null; logout(true) },
            { logoutWarning = null }, danger = true)
    }

    fun goHome() {
        user?.let { nav.resetTo(Routes.homeOf(it.peran)) }
    }

    fun switchTab(tab: TabItem) {
        if (tab.isAction) {
            nav.navigate(Routes.sell())
            return
        }
        val home = Routes.homeOf(user?.peran)
        if (tab.route == home) {
            if (!nav.popBackStack(home, inclusive = false)) nav.resetTo(home)
            return
        }
        nav.navigate(tab.route.routeBase()) {
            popUpTo(home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.then(if (showBar) Modifier else Modifier.navigationBarsPadding()).imePadding()) },
        topBar = {
            SyncIndicator(syncStatus, showSync)
        },
        bottomBar = {
            AnimatedVisibility(showBar, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                RoleBottomBar(tabs, route, badges, ::switchTab)
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalSnackbar provides snackbar,
            LocalPendingOrders provides pendingOrders,
            LocalPendingDeliveries provides pendingDeliveries,
        ) {
            NavHost(
                nav,
                startDestination = startRoute,
                modifier = Modifier.padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
                    .then(if (showSync) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
                    .then(systemNavPadding),
                enterTransition = { fadeIn(tween(210, delayMillis = 90)) + slideInHorizontally(tween(300)) { it / 12 } },
                exitTransition = { fadeOut(tween(90)) },
                popEnterTransition = { fadeIn(tween(210, delayMillis = 90)) },
                popExitTransition = { fadeOut(tween(90)) + slideOutHorizontally(tween(200)) { it / 12 } },
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onLogin = { nav.navigate(Routes.LOGIN) }, onRegister = { nav.navigate(Routes.REGISTER) })
                }
                composable(Routes.LOGIN) {
                    LoginScreen(
                        onLoggedIn = { nav.resetTo(it) },
                        onRegister = { nav.navigate(Routes.REGISTER) { popUpTo(Routes.ONBOARDING) } },
                    )
                }
                composable(Routes.REGISTER) {
                    RegisterScreen(
                        onRegistered = { nav.resetTo(Routes.ROLE) },
                        onLogin = { nav.navigate(Routes.LOGIN) { popUpTo(Routes.ONBOARDING) } },
                    )
                }
                composable(Routes.ROLE) {
                    RolePickerScreen(onChosen = { nav.resetTo(Routes.PROFILE_SETUP) })
                }
                composable(Routes.PROFILE_SETUP) { entry ->
                    val foto by entry.savedStateHandle.getStateFlow<String?>("fotoProfil", null).collectAsStateWithLifecycle()
                    ProfileFormScreen(
                        editMode = false,
                        onBack = { if (nav.previousBackStackEntry != null) nav.popBackStack() else logout() },
                        onDone = { nav.resetTo(Routes.VERIFICATION) },
                        onOpenCamera = { nav.navigate(Routes.PROFILE_CAMERA) },
                        fotoResult = foto,
                        onFotoConsumed = { entry.savedStateHandle["fotoProfil"] = null },
                    )
                }
                composable(Routes.PROFILE_EDIT) { entry ->
                    val foto by entry.savedStateHandle.getStateFlow<String?>("fotoProfil", null).collectAsStateWithLifecycle()
                    ProfileFormScreen(
                        editMode = true,
                        onBack = { nav.popBackStack() },
                        onDone = { nav.popBackStack(); toast("Profil tersimpan") },
                        onOpenCamera = { nav.navigate(Routes.PROFILE_CAMERA) },
                        fotoResult = foto,
                        onFotoConsumed = { entry.savedStateHandle["fotoProfil"] = null },
                    )
                }
                composable(Routes.PROFILE_CAMERA) {
                    CameraScreen(
                        title = "Foto Profil",
                        hint = "Posisikan wajah atau logo usaha di tengah",
                        onClose = { nav.popBackStack() },
                        onUse = { res ->
                            nav.previousBackStackEntry?.savedStateHandle?.set("fotoProfil", res)
                            nav.popBackStack()
                        },
                    )
                }
                composable(Routes.VERIFICATION) {
                    val u = user ?: return@composable
                    VerificationScreen(
                        u,
                        onContinue = { goHome() },
                        onReupload = { nav.navigate(Routes.PROFILE_SETUP) },
                        onLogout = { logout() },
                    )
                }
                composable(Routes.ACCOUNT) {
                    val u = user ?: return@composable
                    AccountScreen(u, onBack = { nav.popBackStack() }, onEditProfile = { nav.navigate(Routes.PROFILE_EDIT) },
                        onLogout = { logout(pendingCount > 0) }, pendingCount = pendingCount, loggingOut = loggingOut,
                        onAccountDeleted = { nav.resetTo(Routes.ONBOARDING); toast("Akun sudah dihapus.") })
                }

                composable(Routes.SELLER_HOME) {
                    SellerHomeScreen(
                        onJual = { nav.navigate(Routes.sell()) },
                        onIncoming = { switchTab(tabs.first { it.route == Routes.SELLER_INCOMING }) },
                        onSales = { switchTab(tabs.first { it.route == Routes.SELLER_SALES }) },
                        onPrices = { switchTab(tabs.first { it.route == Routes.SELLER_PRICES }) },
                        onPrice = { nav.navigate(Routes.priceDetail(it)) },
                        onAccount = { nav.navigate(Routes.ACCOUNT) },
                    )
                }
                composable(Routes.SELLER_SALES) {
                    MySalesScreen(
                        onOffer = { nav.navigate(Routes.incoming(it)) },
                        onEdit = { nav.navigate(Routes.sell(it)) },
                        onJual = { nav.navigate(Routes.sell()) },
                    )
                }
                composable(
                    Routes.SELLER_SELL,
                    arguments = listOf(
                        navArgument("offerId") { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("komoditasId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    val foto by entry.savedStateHandle.getStateFlow<String?>("foto", null).collectAsStateWithLifecycle()
                    SellOfferScreen(
                        fotoResult = foto,
                        onFotoConsumed = { entry.savedStateHandle["foto"] = null },
                        onBack = { nav.popBackStack() },
                        onOpenCamera = { nav.navigate(Routes.camera(it)) },
                        onDone = { edited ->
                            if (edited) {
                                nav.popBackStack()
                                toast("Perubahan penjualan disimpan")
                            } else {
                                nav.navigate(Routes.SELLER_SALES) { popUpTo(Routes.SELLER_HOME) }
                                toast("Penjualan disimpan")
                            }
                        },
                    )
                }
                composable(Routes.SELLER_CAMERA) {
                    CameraScreen(
                        onClose = { nav.popBackStack() },
                        onUse = { res ->
                            nav.previousBackStackEntry?.savedStateHandle?.set("foto", res)
                            nav.popBackStack()
                        },
                    )
                }
                composable(
                    Routes.SELLER_INCOMING,
                    arguments = listOf(navArgument("offerId") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { entry ->
                    val focused = entry.arguments?.getString("offerId") != null
                    IncomingOffersScreen(onBack = if (focused) ({ nav.popBackStack() }) else null, onKendala = { nav.navigate(Routes.kendala(it)) })
                }
                composable(Routes.SELLER_PRICES) { CheckPriceScreen(onPrice = { nav.navigate(Routes.priceDetail(it)) }) }
                composable(Routes.PRICE_DETAIL, arguments = listOf(navArgument("komoditasId") { type = NavType.StringType })) {
                    PriceDetailScreen(
                        onBack = { nav.popBackStack() },
                        onSell = { nav.navigate(Routes.sell(komoditasId = it)) },
                        onMarket = { nav.navigate(Routes.market(komoditas = it)) },
                    )
                }

                composable(Routes.BUYER_HOME) {
                    BuyerHomeScreen(
                        onSearch = { switchTab(tabs.first { it.route == Routes.BUYER_MARKET }) },
                        onPrices = { switchTab(tabs.first { it.route == Routes.BUYER_PRICES }) },
                        onPrice = { nav.navigate(Routes.priceDetail(it)) },
                        onOffer = { nav.navigate(Routes.offer(it)) },
                        onSeller = { nav.navigate(Routes.market(it)) },
                        onOrders = { switchTab(tabs.first { it.route == Routes.BUYER_ORDERS }) },
                        onAccount = { nav.navigate(Routes.ACCOUNT) },
                    )
                }
                composable(
                    Routes.BUYER_MARKET,
                    arguments = listOf(
                        navArgument("seller") { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("komoditas") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) {
                    MarketScreen(onOffer = { nav.navigate(Routes.offer(it)) })
                }
                composable(Routes.BUYER_PRICES) { PriceInfoScreen() }
                composable(Routes.KENDALA, arguments = listOf(navArgument("interestId") { type = NavType.StringType })) { entry ->
                    val foto by entry.savedStateHandle.getStateFlow<String?>("fotoKendala", null).collectAsStateWithLifecycle()
                    KendalaScreen(
                        onBack = { nav.popBackStack() },
                        onReported = { toast("Kendala terkirim. Admin akan menanganinya."); nav.popBackStack() },
                        onOpenCamera = { nav.navigate(Routes.kendalaCamera(it)) },
                        fotoResult = foto,
                        onFotoConsumed = { entry.savedStateHandle["fotoKendala"] = null },
                    )
                }
                composable(Routes.KENDALA_CAMERA, arguments = listOf(navArgument("komoditasId") { type = NavType.StringType })) {
                    CameraScreen(
                        title = "Foto Bukti Kendala",
                        hint = "Foto bagian barang yang bermasalah",
                        onClose = { nav.popBackStack() },
                        onUse = { foto ->
                            nav.previousBackStackEntry?.savedStateHandle?.set("fotoKendala", foto)
                            nav.popBackStack()
                        },
                    )
                }
                composable(Routes.BUYER_ORDERS) {
                    MyOrdersScreen(
                        onKendala = { nav.navigate(Routes.kendala(it)) },
                        onOffer = { nav.navigate(Routes.offer(it)) },
                        onMarket = { switchTab(tabs.first { it.route == Routes.BUYER_MARKET }) },
                    )
                }
                composable(Routes.BUYER_OFFER, arguments = listOf(navArgument("offerId") { type = NavType.StringType })) {
                    OfferDetailScreen(
                        onBack = { nav.popBackStack() },
                        onAjukan = { nav.navigate(Routes.ajukan(it)) },
                        onOffer = { nav.navigate(Routes.offer(it)) },
                        onSeller = { nav.navigate(Routes.market(it)) },
                        onOrders = { switchTab(tabs.first { it.route == Routes.BUYER_ORDERS }) },
                    )
                }
                composable(Routes.BUYER_AJUKAN, arguments = listOf(navArgument("offerId") { type = NavType.StringType })) {
                    SubmitInterestScreen(
                        onBack = { nav.popBackStack() },
                        onSent = { id -> nav.navigate(Routes.sent(id)) { popUpTo(Routes.BUYER_HOME) } },
                    )
                }
                composable(Routes.BUYER_SENT, arguments = listOf(navArgument("interestId") { type = NavType.StringType })) { entry ->
                    InterestSentScreen(
                        interestId = entry.arguments?.getString("interestId").orEmpty(),
                        onOrders = { nav.navigate(Routes.BUYER_ORDERS) { popUpTo(Routes.BUYER_HOME) } },
                        onHome = { goHome() },
                    )
                }

                composable(Routes.MITRA_HOME) {
                    MitraHomeScreen(
                        onDelivery = { nav.navigate(Routes.delivery(it)) },
                        onTasks = { switchTab(tabs.first { it.route == Routes.MITRA_TASKS }) },
                        onRoute = { switchTab(tabs.first { it.route == Routes.MITRA_ROUTE }) },
                        onAccount = { nav.navigate(Routes.ACCOUNT) },
                    )
                }
                composable(Routes.MITRA_TASKS) { MitraTasksScreen(onDelivery = { nav.navigate(Routes.delivery(it)) }) }
                composable(Routes.MITRA_ROUTE) { MitraRouteScreen(onDelivery = { nav.navigate(Routes.delivery(it)) }) }
                composable(Routes.MITRA_DETAIL, arguments = listOf(navArgument("deliveryId") { type = NavType.StringType })) { entry ->
                    val foto by entry.savedStateHandle.getStateFlow<String?>("fotoBukti", null).collectAsStateWithLifecycle()
                    val proofType by entry.savedStateHandle.getStateFlow<String?>("jenisBukti", null).collectAsStateWithLifecycle()
                    DeliveryDetailScreen(
                        entry.arguments?.getString("deliveryId").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onCompleted = { id -> nav.navigate(Routes.deliveryCompleted(id)) { popUpTo(Routes.MITRA_DETAIL) { inclusive = true } } },
                        onOpenCamera = { komoditasId, type -> nav.navigate(Routes.mitraCamera(komoditasId, type.name)) },
                        fotoResult = foto,
                        proofTypeResult = DeliveryProofType.entries.firstOrNull { it.name == proofType },
                        onFotoConsumed = {
                            entry.savedStateHandle["fotoBukti"] = null
                            entry.savedStateHandle["jenisBukti"] = null
                        },
                    )
                }
                composable(
                    Routes.MITRA_CAMERA,
                    arguments = listOf(
                        navArgument("komoditasId") { type = NavType.StringType },
                        navArgument("proofType") { type = NavType.StringType },
                    ),
                ) { entry ->
                    CameraScreen(
                        title = when (entry.arguments?.getString("proofType")) {
                            "JEMPUT" -> "Foto Bukti Jemput"
                            "ANTAR" -> "Foto Bukti Antar"
                            else -> "Foto Bukti Gagal Antar"
                        },
                        hint = when (entry.arguments?.getString("proofType")) {
                            "JEMPUT" -> "Foto barang saat diserahkan penjual"
                            "ANTAR" -> "Foto barang saat diterima pembeli"
                            else -> "Foto lokasi tujuan sebagai bukti"
                        },
                        onClose = { nav.popBackStack() },
                        onUse = { res ->
                            nav.previousBackStackEntry?.savedStateHandle?.set("jenisBukti", entry.arguments?.getString("proofType"))
                            nav.previousBackStackEntry?.savedStateHandle?.set("fotoBukti", res)
                            nav.popBackStack()
                        },
                    )
                }

                composable(Routes.MITRA_COMPLETE, arguments = listOf(navArgument("deliveryId") { type = NavType.StringType })) { entry ->
                    DeliveryCompletedScreen(
                        entry.arguments?.getString("deliveryId").orEmpty(),
                        onTasks = { nav.navigate(Routes.MITRA_TASKS) { popUpTo(Routes.MITRA_HOME); launchSingleTop = true } },
                        onHome = { nav.navigate(Routes.MITRA_HOME) { popUpTo(Routes.MITRA_HOME) { inclusive = true }; launchSingleTop = true } },
                    )
                }

                composable(Routes.ADMIN_HOME) {
                    AdminHomeScreen(
                        onKendala = { nav.navigate(Routes.ADMIN_KENDALA) },
                        onDeliveries = { nav.navigate(Routes.ADMIN_DELIVERIES) },
                        onUsers = { nav.navigate(Routes.ADMIN_USERS) { popUpTo(Routes.ADMIN_HOME); launchSingleTop = true; restoreState = false } },
                        onActivity = { switchTab(tabs.first { it.route == Routes.ADMIN_ACTIVITY }) },
                        onPrices = { switchTab(tabs.first { it.route == Routes.ADMIN_PRICES }) },
                        onAccount = { nav.navigate(Routes.ACCOUNT) },
                    )
                }
                composable(Routes.ADMIN_PRICES) { AdminPricesScreen(onPrice = { nav.navigate(Routes.priceDetail(it)) }) }
                composable(Routes.ADMIN_ANALYTICS) { AdminAnalyticsScreen() }
                composable(Routes.ADMIN_USERS) { AdminUsersScreen() }
                composable(Routes.ADMIN_KENDALA) { AdminActivityScreen(onBack = { nav.popBackStack() }, initialKendala = true) }
                composable(Routes.ADMIN_ACTIVITY) { AdminActivityScreen() }
                composable(Routes.ADMIN_DELIVERIES) { AdminDeliveriesScreen(onBack = { nav.popBackStack() }) }
            }
        }
        if (heroOnTop) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(TaniTheme.colors.heroOverlay.copy(alpha = 0.72f)),
            )
        }
        }
    }
}

