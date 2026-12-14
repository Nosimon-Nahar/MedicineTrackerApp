package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.domain.DoseStatus
import com.example.ui.components.DoseKeeperTopBar
import com.example.ui.components.MedicineAlarmDialog
import com.example.ui.screens.AddEditMedicineScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpiryStockScreen
import com.example.ui.screens.FamilyProfilesScreen
import com.example.ui.screens.MedicinesScreen
import com.example.ui.screens.NotificationsBottomSheet
import com.example.ui.screens.ProfileAndSettingsBottomSheet
import com.example.ui.screens.ProfileDetailScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.theme.DoseKeeperTheme
import kotlinx.coroutines.launch

object DoseKeeperRoutes {
    const val DASHBOARD = "dashboard"
    const val MEDICINES = "medicines"
    const val REMINDERS = "reminders"
    const val STOCK = "stock"
    const val FAMILY = "family"
    const val ADD_MEDICINE = "add_medicine?medId={medId}&profileId={profileId}"
    const val PROFILE_DETAIL = "profile_detail/{profileId}"

    fun addMedicine(medId: String? = null, profileId: String = ""): String =
        "add_medicine?medId=${medId.orEmpty()}&profileId=$profileId"

    fun profileDetail(profileId: String): String = "profile_detail/$profileId"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination(
        route = DoseKeeperRoutes.DASHBOARD,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    TopLevelDestination(
        route = DoseKeeperRoutes.MEDICINES,
        labelRes = R.string.nav_medicines,
        selectedIcon = Icons.Filled.Medication,
        unselectedIcon = Icons.Outlined.Medication,
        testTag = "nav_medicines",
    ),
    TopLevelDestination(
        route = DoseKeeperRoutes.REMINDERS,
        labelRes = R.string.nav_reminders,
        selectedIcon = Icons.Filled.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_reminders",
    ),
    TopLevelDestination(
        route = DoseKeeperRoutes.STOCK,
        labelRes = R.string.nav_stock,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_stock",
    ),
    TopLevelDestination(
        route = DoseKeeperRoutes.FAMILY,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
fun DoseKeeperAppRoot(
    viewModel: DoseKeeperViewModel = viewModel(),
    launchIntent: Intent? = null,
    onLaunchIntentHandled: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(launchIntent, uiState.isAuthenticated, uiState.profiles, uiState.medicines) {
        if (launchIntent != null && uiState.isAuthenticated && uiState.profiles.isNotEmpty()) {
            viewModel.handleNotificationIntent(launchIntent)
            onLaunchIntentHandled()
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (!uiState.isAuthenticated) {
        AuthScreen(
            authState = uiState.authState,
            onSwitchMode = { mode -> viewModel.setAuthMode(mode) },
            onLogin = { email, password -> viewModel.submitLogin(email, password) },
            onSignUp = { fullName, email, phone, password, confirm ->
                viewModel.submitSignUp(fullName, email, phone, password, confirm)
            },
            onVerifyCode = { code -> viewModel.submitVerifyCode(code) },
            onForgotPassword = { email -> viewModel.submitForgotPassword(email) },
            onResetPassword = { code, newPw, confirmPw ->
                viewModel.submitResetPassword(code, newPw, confirmPw)
            },
            onResendCode = { purpose -> viewModel.resendAuthCode(purpose) },
            onTryDemo = { viewModel.startDemoAccount() },
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: DoseKeeperRoutes.DASHBOARD

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showProfileSettingsSheet by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasNotificationPermission = granted
            if (granted) {
                viewModel.rescheduleAlarms()
            }
        },
    )

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activeNavRoute = when {
        currentRoute.startsWith("add_medicine") -> DoseKeeperRoutes.MEDICINES
        currentRoute.startsWith("profile_detail") -> DoseKeeperRoutes.FAMILY
        else -> currentRoute
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(DoseKeeperRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    TOP_DESTINATIONS.forEach { dest ->
                        val selected = activeNavRoute == dest.route
                        val label = stringResource(dest.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                )
                            },
                            label = { Text(label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = DoseKeeperTheme.colors.mutedText,
                                unselectedTextColor = DoseKeeperTheme.colors.mutedText,
                            ),
                            modifier = Modifier.testTag(dest.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                    ) {
                        DoseKeeperTopBar(
                            activeProfile = uiState.activeProfile,
                            unreadCount = uiState.unreadNotificationCount,
                            onNotificationsClick = { showNotificationsSheet = true },
                            onProfileSwitchClick = { showProfileSettingsSheet = true },
                        )
                        HorizontalDivider(color = DoseKeeperTheme.colors.cardBorder)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = DoseKeeperTheme.colors.cardBorder)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = activeNavRoute == dest.route
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = DoseKeeperTheme.colors.mutedText,
                                        unselectedTextColor = DoseKeeperTheme.colors.mutedText,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                        }
                    }
                },
                floatingActionButton = {
                    when (currentRoute) {
                        DoseKeeperRoutes.DASHBOARD -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    navController.navigate(DoseKeeperRoutes.addMedicine(profileId = uiState.activeProfileId))
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(stringResource(R.string.add_medicine)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                                modifier = Modifier.testTag("dashboard_add_medicine_button"),
                            )
                        }
                        DoseKeeperRoutes.MEDICINES -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    navController.navigate(DoseKeeperRoutes.addMedicine(profileId = uiState.activeProfileId))
                                },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text(stringResource(R.string.add_medicine)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                                modifier = Modifier.testTag("medicines_add_button"),
                            )
                        }
                        DoseKeeperRoutes.FAMILY -> {
                            ExtendedFloatingActionButton(
                                onClick = { showAddMemberDialog = true },
                                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                text = { Text("Add Member") },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                                modifier = Modifier.testTag("family_add_member_button"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DoseKeeperRoutes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp),
                    ) {
                        composable(DoseKeeperRoutes.DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                onAddMedicine = { profileId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(profileId = profileId))
                                },
                                onEditMedicine = { medId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(medId = medId))
                                },
                                onMarkTaken = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.TAKEN)
                                },
                                onSkipDose = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.SKIPPED)
                                },
                                onUndoDose = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, null)
                                },
                                onNavigateToReminders = { navigateTopLevel(DoseKeeperRoutes.REMINDERS) },
                                onNavigateToStock = { navigateTopLevel(DoseKeeperRoutes.STOCK) },
                            )
                        }

                        composable(DoseKeeperRoutes.MEDICINES) {
                            MedicinesScreen(
                                uiState = uiState,
                                onAddMedicine = { profileId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(profileId = profileId))
                                },
                                onEditMedicine = { medId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(medId = medId))
                                },
                                onDeleteMedicine = { med -> viewModel.deleteMedicine(med) },
                            )
                        }

                        composable(DoseKeeperRoutes.REMINDERS) {
                            RemindersScreen(
                                uiState = uiState,
                                onSelectDate = { day -> viewModel.setReminderDate(day) },
                                onMarkTaken = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.TAKEN)
                                },
                                onSkipDose = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.SKIPPED)
                                },
                                onUndoDose = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, null)
                                },
                                onEditMedicine = { medId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(medId = medId))
                                },
                            )
                        }

                        composable(DoseKeeperRoutes.STOCK) {
                            ExpiryStockScreen(
                                uiState = uiState,
                                onUpdateStock = { medId, newQty -> viewModel.updateStock(medId, newQty) },
                                onEditMedicine = { medId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(medId = medId))
                                },
                            )
                        }

                        composable(DoseKeeperRoutes.FAMILY) {
                            FamilyProfilesScreen(
                                uiState = uiState,
                                showAddDialog = showAddMemberDialog,
                                onDismissAddDialog = { showAddMemberDialog = false },
                                onViewProfile = { profileId ->
                                    navController.navigate(DoseKeeperRoutes.profileDetail(profileId))
                                },
                                onManageMedicines = { profileId ->
                                    viewModel.selectActiveProfile(profileId)
                                    navigateTopLevel(DoseKeeperRoutes.MEDICINES)
                                },
                                onAddMember = { fullName, relation, age, sex, conditions, allergies, phone ->
                                    viewModel.addFamilyMember(fullName, relation, age, sex, conditions, allergies, phone)
                                },
                                onUpdateProfile = { profile -> viewModel.updateProfile(profile) },
                                onDeleteProfile = { profile -> viewModel.deleteProfile(profile) },
                                onSelectRingtone = { ringtone -> viewModel.selectRingtone(ringtone) },
                                onPreviewRingtone = { ringtone -> viewModel.togglePreviewRingtone(ringtone) },
                                onStopRingtonePreview = { viewModel.stopRingtonePreview() },
                                onTestAlarm = { viewModel.triggerTestAlarm() },
                            )
                        }

                        composable(
                            route = DoseKeeperRoutes.ADD_MEDICINE,
                            arguments = listOf(
                                navArgument("medId") { type = NavType.StringType; defaultValue = "" },
                                navArgument("profileId") { type = NavType.StringType; defaultValue = "" },
                            ),
                        ) { backStack ->
                            val medId = backStack.arguments?.getString("medId").orEmpty()
                            val profileIdArg = backStack.arguments?.getString("profileId").orEmpty()
                            val editingMed = uiState.medicines.firstOrNull { it.id == medId }
                            val defaultProfId = profileIdArg.ifBlank { uiState.activeProfileId }

                            AddEditMedicineScreen(
                                uiState = uiState,
                                editingMedicine = editingMed,
                                defaultProfileId = defaultProfId,
                                onPickPhoto = { uri -> viewModel.copyPickedPhoto(uri) },
                                onSave = { med, originalProfileId ->
                                    viewModel.saveMedicine(med, originalProfileId)
                                    navController.popBackStack()
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = DoseKeeperRoutes.PROFILE_DETAIL,
                            arguments = listOf(
                                navArgument("profileId") { type = NavType.StringType },
                            ),
                        ) { backStack ->
                            val profId = backStack.arguments?.getString("profileId").orEmpty()
                            ProfileDetailScreen(
                                uiState = uiState,
                                profileId = profId,
                                onBack = { navController.popBackStack() },
                                onManageMedicines = {
                                    viewModel.selectActiveProfile(profId)
                                    navigateTopLevel(DoseKeeperRoutes.MEDICINES)
                                },
                                onAddMedicineForPerson = { personId ->
                                    navController.navigate(DoseKeeperRoutes.addMedicine(profileId = personId))
                                },
                                onMarkTaken = { slot ->
                                    viewModel.setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.TAKEN)
                                },
                                onUpdateProfile = { profile -> viewModel.updateProfile(profile) },
                                onDeleteProfile = { profile -> viewModel.deleteProfile(profile) },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            uiState = uiState,
            onMarkAllRead = { viewModel.markNotificationsRead() },
            onViewAllReminders = { navigateTopLevel(DoseKeeperRoutes.REMINDERS) },
            onDismiss = { showNotificationsSheet = false },
        )
    }

    if (showProfileSettingsSheet) {
        ProfileAndSettingsBottomSheet(
            uiState = uiState,
            hasNotificationPermission = hasNotificationPermission,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSelectProfile = { profileId -> viewModel.selectActiveProfile(profileId) },
            onManageFamily = if (currentRoute != DoseKeeperRoutes.FAMILY) {
                { navigateTopLevel(DoseKeeperRoutes.FAMILY) }
            } else null,
            onToggleRealClock = { useReal -> viewModel.setUseRealClock(useReal) },
            onSetSimulatedMinutes = { mins -> viewModel.setSimulatedMinutes(mins) },
            onLogout = { viewModel.logout() },
            onDismiss = { showProfileSettingsSheet = false },
        )
    }

    uiState.activeAlarmSlot?.let { alarmSlot ->
        MedicineAlarmDialog(
            slot = alarmSlot,
            ringtone = uiState.selectedRingtone,
            isRinging = uiState.isAlarmRinging,
            onMarkTaken = { viewModel.markActiveAlarmTaken() },
            onSkip = { viewModel.skipActiveAlarm() },
            onSilence = { viewModel.dismissActiveAlarm() },
        )
    }
}
