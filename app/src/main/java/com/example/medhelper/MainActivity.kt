package com.example.medhelper

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.medhelper.ui.components.LocalMotionConfig
import com.example.medhelper.ui.components.M3AccelerateEasing
import com.example.medhelper.ui.components.M3DecelerateEasing
import com.example.medhelper.ui.components.M3StandardEasing
import com.example.medhelper.ui.components.MPlusBrandBadge
import com.example.medhelper.ui.components.MedHelperBottomBar
import com.example.medhelper.ui.components.MotionConfig
import com.example.medhelper.ui.screens.AddMedicationScreen
import com.example.medhelper.ui.screens.DashboardScreen
import com.example.medhelper.ui.screens.DoctorsScreen
import com.example.medhelper.ui.screens.EmergencyInfoScreen
import com.example.medhelper.ui.screens.FamilyScreen
import com.example.medhelper.ui.screens.GenericFinderScreen
import com.example.medhelper.ui.screens.LogHistoryScreen
import com.example.medhelper.ui.screens.LoginScreen
import com.example.medhelper.ui.screens.LowStockReminderScreen
import com.example.medhelper.ui.screens.MoreScreen
import com.example.medhelper.ui.screens.NearbyPharmaciesScreen
import com.example.medhelper.ui.screens.PrescriptionsScreen
import com.example.medhelper.ui.screens.ProfileScreen
import com.example.medhelper.ui.screens.RegisterScreen
import com.example.medhelper.ui.screens.SettingsScreen
import com.example.medhelper.ui.theme.MedHelperTheme
import com.example.medhelper.viewmodels.AuthViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MedHelperAppContent()
        }
    }
}

@Composable
fun MedHelperAppContent(authViewModel: AuthViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val darkPref by authViewModel.isDarkTheme.collectAsState()
    val reducedPref by authViewModel.reducedMotion.collectAsState()
    val slowMoPref by authViewModel.slowMoMotion.collectAsState()
    val largeTextPref by authViewModel.largeTextEnabled.collectAsState()
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, largeTextPref) {
        Density(
            density = baseDensity.density,
            fontScale = if (largeTextPref) (baseDensity.fontScale * 1.15f).coerceAtMost(1.45f)
            else baseDensity.fontScale
        )
    }
    val useDarkTheme = darkPref ?: isSystemInDarkTheme()

    DisposableEffect(useDarkTheme) {
        val activity = context as? ComponentActivity
        activity?.enableEdgeToEdge(
            statusBarStyle = if (useDarkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (useDarkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )
        onDispose {}
    }

    val systemReduced = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val motionConfig = MotionConfig(
        reducedMotion = reducedPref || systemReduced,
        slowMo = slowMoPref
    )

    CompositionLocalProvider(
        LocalMotionConfig provides motionConfig,
        LocalDensity provides scaledDensity
    ) {
        MedHelperTheme(darkTheme = useDarkTheme) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                MedHelperApp(authViewModel = authViewModel)
            }
        }
    }
}

@Composable
fun MedHelperApp(authViewModel: AuthViewModel) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val motion = LocalMotionConfig.current
    val density = LocalDensity.current
    val shiftPx = remember(density) { with(density) { 30.dp.roundToPx() } }

    val mainTabs = setOf("dashboard", "family", "doctors", "more")
    val showBottomBar = currentRoute in mainTabs
    val gesturesEnabled = currentRoute != "login" && currentRoute != "register"
    val authToken by authViewModel.authToken.collectAsState()

    LaunchedEffect(authToken, currentRoute) {
        if (authToken == null && currentRoute != null && currentRoute !in setOf("login", "register")) {
            navController.navigate("login") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    MPlusBrandBadge(sizeDp = 40)
                    androidx.compose.foundation.layout.Column {
                        Text(
                            text = "Med Help",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Family Care & BD Catalog",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                Spacer(modifier = Modifier.height(8.dp))
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") },
                    selected = currentRoute == "profile",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("profile") {
                            launchSingleTop = true
                        }
                    }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") },
                    selected = currentRoute == "settings",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("settings") {
                            launchSingleTop = true
                        }
                    }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Favorite, contentDescription = "Emergency Info") },
                    label = { Text("Emergency Info") },
                    selected = currentRoute == "emergency_info",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("emergency_info") {
                            launchSingleTop = true
                        }
                    }
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                NavigationDrawerItem(
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Logout",
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    label = { Text("Logout", color = MaterialTheme.colorScheme.error) },
                    selected = false,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    onClick = {
                        scope.launch { drawerState.close() }
                        authViewModel.logout()
                    }
                )
            }
        }
    ) {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    MedHelperBottomBar(
                        currentRoute = currentRoute,
                        navController = navController
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = "login",
                    enterTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        when {
                            // Pattern 6 handoff from Login morph -> Dashboard
                            from == "login" && to == "dashboard" ->
                                fadeIn(tween(motion.scaleMs(150), easing = M3StandardEasing))
                            // Pattern 4 Top-Level: Clean fade-through with zero horizontal slide
                            (from in mainTabs && to in mainTabs) || motion.reducedMotion ->
                                fadeIn(
                                    tween(
                                        durationMillis = motion.scaleMs(150),
                                        delayMillis = motion.scaleMs(60),
                                        easing = M3StandardEasing
                                    )
                                )
                            // Pattern 2 Forward: M3 30dp subtle horizontal shift + fade
                            else ->
                                slideInHorizontally(
                                    animationSpec = tween(motion.scaleMs(320), easing = M3DecelerateEasing),
                                    initialOffsetX = { shiftPx }
                                ) + fadeIn(tween(motion.scaleMs(260), easing = M3DecelerateEasing))
                        }
                    },
                    exitTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        when {
                            from == "login" && to == "dashboard" ->
                                fadeOut(tween(motion.scaleMs(120)))
                            (from in mainTabs && to in mainTabs) || motion.reducedMotion ->
                                fadeOut(tween(motion.scaleMs(90), easing = M3StandardEasing))
                            else ->
                                slideOutHorizontally(
                                    animationSpec = tween(motion.scaleMs(240), easing = M3AccelerateEasing),
                                    targetOffsetX = { -shiftPx }
                                ) + fadeOut(tween(motion.scaleMs(200), easing = M3AccelerateEasing))
                        }
                    },
                    popEnterTransition = {
                        if (motion.reducedMotion) {
                            fadeIn(tween(motion.scaleMs(160), easing = M3StandardEasing))
                        } else {
                            slideInHorizontally(
                                animationSpec = tween(motion.scaleMs(320), easing = M3DecelerateEasing),
                                initialOffsetX = { -shiftPx }
                            ) + fadeIn(tween(motion.scaleMs(260), easing = M3DecelerateEasing))
                        }
                    },
                    popExitTransition = {
                        if (motion.reducedMotion) {
                            fadeOut(tween(motion.scaleMs(140), easing = M3StandardEasing))
                        } else {
                            slideOutHorizontally(
                                animationSpec = tween(motion.scaleMs(240), easing = M3AccelerateEasing),
                                targetOffsetX = { shiftPx }
                            ) + fadeOut(tween(motion.scaleMs(200), easing = M3AccelerateEasing))
                        }
                    }
                ) {
                    composable("login") {
                        LoginScreen(navController = navController)
                    }
                    composable("register") {
                        RegisterScreen(navController = navController)
                    }
                    composable("dashboard") {
                        DashboardScreen(navController = navController, drawerState = drawerState, scope = scope)
                    }
                    composable(
                        route = "add_medication?name={name}&dosage={dosage}",
                        arguments = listOf(
                            navArgument("name") { type = NavType.StringType; defaultValue = "" },
                            navArgument("dosage") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStackEntry ->
                        val initialName = backStackEntry.arguments?.getString("name").orEmpty()
                        val initialDosage = backStackEntry.arguments?.getString("dosage").orEmpty()
                        AddMedicationScreen(
                            navController = navController,
                            drawerState = drawerState,
                            scope = scope,
                            initialName = initialName,
                            initialDosage = initialDosage
                        )
                    }
                    composable("family") {
                        FamilyScreen(navController = navController, drawerState = drawerState, scope = scope)
                    }
                    composable("doctors") {
                        DoctorsScreen(navController = navController, drawerState = drawerState, scope = scope)
                    }
                    composable("more") {
                        MoreScreen(navController = navController, drawerState = drawerState, scope = scope)
                    }
                    composable("profile") {
                        ProfileScreen(navController = navController)
                    }
                    composable("settings") {
                        SettingsScreen(navController = navController)
                    }
                    composable("generic_finder") {
                        GenericFinderScreen(navController = navController)
                    }
                    composable("low_stock_reminder") {
                        LowStockReminderScreen(navController = navController, drawerState = drawerState, scope = scope)
                    }
                    composable("emergency_info") {
                        EmergencyInfoScreen(navController = navController)
                    }
                    composable("log_history") {
                        LogHistoryScreen(navController = navController)
                    }
                    composable("nearby_pharmacies") {
                        NearbyPharmaciesScreen(navController = navController)
                    }
                    composable("prescriptions") {
                        PrescriptionsScreen(navController = navController)
                    }
                }

                BackHandler(enabled = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open) {
                    scope.launch { drawerState.close() }
                }
            }
        }
    }
}
