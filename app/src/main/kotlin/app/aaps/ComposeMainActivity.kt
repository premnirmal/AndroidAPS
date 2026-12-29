package app.aaps

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import app.aaps.appshell.navigation.managementScreenMode
import app.aaps.core.data.model.SceneLifecycle
import app.aaps.appshell.AapsAppRoot
import app.aaps.appshell.navigation.AppRoute
import app.aaps.appshell.navigation.ElementNavigator
import app.aaps.appshell.navigation.appNavGraph
import app.aaps.appshell.navigation.handleNotificationAction
import app.aaps.appshell.navigation.handleQuickLaunchAction
import app.aaps.appshell.navigation.handleSearchResultClick
import app.aaps.appshell.navigation.openAlertKinds
import app.aaps.core.interfaces.bgQualityCheck.BgQualityCheck
import app.aaps.core.interfaces.clientcontrol.ClientControlActionDispatcher
import app.aaps.core.interfaces.configuration.Config
import app.aaps.core.interfaces.configuration.ConfigBuilder
import app.aaps.core.interfaces.db.PersistenceLayer
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.interfaces.maintenance.FileListProvider
import app.aaps.core.interfaces.navigation.ElementType
import app.aaps.core.interfaces.notifications.AlarmSound
import app.aaps.core.interfaces.notifications.NotificationId
import app.aaps.core.interfaces.notifications.NotificationManager
import app.aaps.core.interfaces.notifications.NotificationHandle
import app.aaps.core.interfaces.overview.graph.OverviewDataCache
import app.aaps.core.interfaces.plugin.ActivePlugin
import app.aaps.core.interfaces.plugin.PluginPermissions
import app.aaps.core.interfaces.plugin.PluginBase
import app.aaps.core.interfaces.profile.ProfileUtil
import app.aaps.core.interfaces.protection.ExportPasswordDataStore
import app.aaps.core.interfaces.protection.PasswordCheck
import app.aaps.core.interfaces.protection.ProtectionCheck
import app.aaps.core.interfaces.protection.ProtectionResult
import app.aaps.core.interfaces.pump.BolusProgressData
import app.aaps.core.interfaces.queue.CommandQueue
import app.aaps.core.interfaces.resources.ResourceHelper
import app.aaps.core.interfaces.rx.bus.RxBus
import app.aaps.core.interfaces.rx.events.EventShowDialog
import app.aaps.core.interfaces.rx.events.EventRefreshOverview
import app.aaps.core.interfaces.sync.NsClient
import app.aaps.core.interfaces.ui.IconsProvider
import app.aaps.core.interfaces.ui.SnackbarHostPresence
import app.aaps.core.interfaces.ui.UiInteraction
import app.aaps.core.interfaces.ui.UiRestart
import app.aaps.core.interfaces.utils.DateUtil
import app.aaps.core.interfaces.utils.DecimalFormatter
import app.aaps.core.interfaces.utils.fabric.FabricPrivacy
import app.aaps.core.keys.BooleanKey
import app.aaps.core.keys.StringKey
import app.aaps.core.keys.interfaces.Preferences
import app.aaps.core.keys.interfaces.VisibilityContext
import app.aaps.core.utils.isRunningRealPumpTest
import app.aaps.core.objects.crypto.CryptoUtil
import app.aaps.core.ui.compose.FallbackViewModelFactory
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.MetroAppCompatActivity
import app.aaps.core.ui.compose.MetroViewModelFactoryOwner
import app.aaps.core.ui.compose.LocalSnackbarHostState
import app.aaps.core.ui.compose.navigation.NavigationRequest
import app.aaps.core.ui.compose.pump.PumpCommunicationStatus
import app.aaps.implementation.alerts.AndroidAlertPlatform
import app.aaps.implementation.plugin.PluginPermissionsImpl
import app.aaps.implementation.protection.BiometricCheck
import app.aaps.plugins.automation.AutomationRuntime
import app.aaps.plugins.configuration.setupwizard.SWDefinition
import app.aaps.settingsstore.AndroidStorage
import app.aaps.settingsstore.SettingsUnreadableActivity
import app.aaps.trio.TrioUi
import app.aaps.trio.ui.compose.main.TrioMainScreen
import app.aaps.trio.ui.compose.main.trioTabEnterTransition
import app.aaps.trio.ui.compose.main.trioTabExitTransition
import app.aaps.core.interfaces.source.CgmAttention
import app.aaps.core.interfaces.source.CgmDriver
import app.aaps.ui.R as UiR
import app.aaps.ui.compose.alertKinds.pausedUntil
import app.aaps.ui.compose.alertKinds.silentOrOff
import app.aaps.ui.compose.main.showBgSourceShortcut
import app.aaps.ui.compose.aboutDialog.AboutBottomSheet
import app.aaps.ui.compose.configuration.ConfigurationViewModel
import app.aaps.ui.compose.insulinManagement.InsulinManagementViewModel
import app.aaps.ui.compose.main.AppLockGate
import app.aaps.ui.compose.main.AppLockState
import app.aaps.ui.compose.main.MainActionConfirmationDialog
import app.aaps.ui.compose.main.MainScreen
import app.aaps.ui.compose.main.MainViewModel
import app.aaps.ui.compose.main.TrioNavTab
import app.aaps.ui.compose.manageSheet.ManageSheetHost
import app.aaps.ui.compose.manageSheet.ManageViewModel
import app.aaps.ui.compose.loopSheet.LoopActionViewModel
import app.aaps.ui.compose.maintenance.ImportViewModel
import app.aaps.ui.compose.maintenance.MaintenanceViewModel
import app.aaps.ui.compose.overview.chips.ChipsViewModel
import app.aaps.ui.compose.overview.graphs.GraphViewModel
import app.aaps.ui.compose.overview.statusLights.StatusViewModel
import app.aaps.ui.compose.alertKinds.openAlarmOverOtherAppsPage
import app.aaps.ui.compose.permissionsSheet.PermissionsSheet
import app.aaps.ui.compose.permissionsSheet.PermissionsSideEffect
import app.aaps.ui.compose.permissionsSheet.PermissionsViewModel
import app.aaps.ui.compose.profileManagement.viewmodels.ProfileEditorViewModel
import app.aaps.ui.compose.profileManagement.viewmodels.ProfileHelperViewModel
import app.aaps.ui.compose.profileManagement.viewmodels.ProfileManagementViewModel
import app.aaps.ui.compose.quickWizard.viewmodels.QuickWizardManagementViewModel
import app.aaps.ui.compose.runningMode.RunningModeManagementViewModel
import app.aaps.ui.compose.scenesSheet.ScenesViewModel
import app.aaps.ui.compose.scenesSheet.ScenesBottomSheet
import app.aaps.ui.compose.siteRotationDialog.viewModels.SiteRotationManagementViewModel
import app.aaps.ui.compose.stats.viewmodels.StatsViewModel
import app.aaps.ui.compose.tempTarget.TempTargetManagementViewModel
import app.aaps.ui.compose.treatmentsSheet.TreatmentViewModel
import app.aaps.ui.compose.treatments.viewmodels.TreatmentsViewModel
import app.aaps.ui.search.BuiltInSearchables
import app.aaps.ui.search.SearchIndexEntry
import app.aaps.ui.search.SearchViewModel
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dev.zacsweers.metro.Inject
import io.reactivex.rxjava3.disposables.CompositeDisposable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import app.aaps.core.ui.R as CoreUiR

class ComposeMainActivity : MetroAppCompatActivity() {

    @Inject lateinit var rxBus: RxBus
    @Inject lateinit var snackbarHostPresence: SnackbarHostPresence
    @Inject lateinit var rh: ResourceHelper
    @Inject lateinit var aapsLogger: AAPSLogger
    @Inject lateinit var preferences: Preferences
    @Inject lateinit var uiRestart: UiRestart
    @Inject lateinit var decimalFormatter: DecimalFormatter
    @Inject lateinit var iconsProvider: IconsProvider
    @Inject lateinit var uiInteraction: UiInteraction
    @Inject lateinit var fabricPrivacy: FabricPrivacy
    @Inject lateinit var protectionCheck: ProtectionCheck
    @Inject lateinit var passwordCheck: PasswordCheck
    @Inject lateinit var cryptoUtil: CryptoUtil
    @Inject lateinit var exportPasswordDataStore: ExportPasswordDataStore
    @Inject lateinit var activePlugin: ActivePlugin
    @Inject lateinit var bgQualityCheck: BgQualityCheck
    @Inject lateinit var pluginPermissions: PluginPermissions
    @Inject lateinit var swDefinition: SWDefinition
    @Inject lateinit var nsClient: NsClient
    @Inject lateinit var clientControlActionDispatcher: ClientControlActionDispatcher
    @Inject lateinit var automationRuntime: AutomationRuntime
    @Inject lateinit var configBuilder: ConfigBuilder
    @Inject lateinit var config: Config
    @Inject lateinit var trioUi: TrioUi
    @Inject lateinit var profileUtil: ProfileUtil
    @Inject lateinit var visibilityContext: VisibilityContext
    @Inject lateinit var persistenceLayer: PersistenceLayer
    @Inject lateinit var prefFileList: FileListProvider
    @Inject lateinit var notificationManager: NotificationManager
    @Inject lateinit var alertPlatform: AndroidAlertPlatform
    @Inject lateinit var dateUtil: DateUtil
    @Inject lateinit var builtInSearchables: BuiltInSearchables
    @Inject lateinit var bolusProgressData: BolusProgressData
    @Inject lateinit var commandQueue: CommandQueue
    @Inject lateinit var graphViewModelFactory: GraphViewModel.Factory
    @Inject lateinit var chipsViewModelFactory: ChipsViewModel.Factory
    @Inject lateinit var overviewDataCache: OverviewDataCache

    private var accessTree: ActivityResultLauncher<Uri?>? = null
    private var requestMultiplePermissions: ActivityResultLauncher<Array<String>>? = null
    private var onPermissionResultDenied: ((List<String>) -> Unit)? = null

    /** Set when this activity is recreated because of a `UiRestart` request, so its view models go too. */
    private var rebuildingForRestart = false

    /**
     * The factory `by viewModels()` uses.
     */
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = FallbackViewModelFactory(
            primary = (applicationContext as MetroViewModelFactoryOwner).metroViewModelFactory,
            // Anything the graph does not contribute still has to be buildable. AndroidX creates its
            // own view models through this activity - BiometricPrompt makes a BiometricViewModel -
            // and handing out the Metro factory alone made that throw, taking the biometric prompt
            // down and with it the Configuration screen and profile editing.
            fallback = super.defaultViewModelProviderFactory
        )

    // View models, built by Metro - each carries @ContributesIntoMap and @ViewModelKey.
    private val mainViewModel: MainViewModel by viewModels()
    private val manageViewModel: ManageViewModel by viewModels()
    private val maintenanceViewModel: MaintenanceViewModel by viewModels()
    private val statusViewModel: StatusViewModel by viewModels()
    private val treatmentViewModel: TreatmentViewModel by viewModels()
    private val scenesViewModel: ScenesViewModel by viewModels()
    private val loopActionViewModel: LoopActionViewModel by viewModels()
    private val graphViewModel: GraphViewModel by viewModels {
        viewModelFactory { initializer { graphViewModelFactory.create(overviewDataCache, fullWindow = false) } }
    }
    private val chipsViewModel: ChipsViewModel by viewModels {
        viewModelFactory { initializer { chipsViewModelFactory.create(overviewDataCache) } }
    }
    private val pumpCommunicationStatus by lazy {
        PumpCommunicationStatus(rxBus, commandQueue, rh, lifecycleScope)
    }
    private val treatmentsViewModel: TreatmentsViewModel by viewModels()
    private val insulinManagementViewModel: InsulinManagementViewModel by viewModels()
    private val tempTargetManagementViewModel: TempTargetManagementViewModel by viewModels()
    private val quickWizardManagementViewModel: QuickWizardManagementViewModel by viewModels()
    private val statsViewModel: StatsViewModel by viewModels()
    private val profileHelperViewModel: ProfileHelperViewModel by viewModels()
    private val profileEditorViewModel: ProfileEditorViewModel by viewModels()
    private val profileManagementViewModel: ProfileManagementViewModel by viewModels()
    private val runningModeManagementViewModel: RunningModeManagementViewModel by viewModels()
    private val importViewModel: ImportViewModel by viewModels()
    private val permissionsViewModel: PermissionsViewModel by viewModels()
    private val configurationViewModel: ConfigurationViewModel by viewModels()
    private val siteRotationManagementViewModel: SiteRotationManagementViewModel by viewModels()
    private val searchViewModel: SearchViewModel by viewModels()

    private var navController: NavHostController? = null
    private val _autoShowNotifications = mutableStateOf(false)
    private val disposable = CompositeDisposable()

    override fun onMembersInjected() {
        setTheme(if (config.TRIO) CoreUiR.style.AppTheme_Trio_NoActionBar else CoreUiR.style.AppTheme_NoActionBar)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (AndroidStorage.failure != null) {
            // The settings cannot be opened, and AAPS is not started. This activity is not injected then (see
            // MainApp.injectMembers): it only hands over. finish() here skips onStart and onResume.
            super.onCreate(savedInstanceState)
            startActivity(Intent(this, SettingsUnreadableActivity::class.java))
            finish()
            return
        }
        // Recreated in another language: the one picked in AAPS (Android 13 and newer), or the phone's while AAPS
        // follows it. Android recreates this screen itself then, and keeps the view models, with the text they built in
        // the old language. So they go. Before super.onCreate, so that none is made from the old store first.
        if (savedInstanceState != null && savedInstanceState.getString(STATE_LANGUAGE) != resources.configuration.locales.toLanguageTags())
            viewModelStore.clear()
        // Bar icon color is kept in sync with the AAPS-effective theme reactively
        // from inside AapsTheme via a SideEffect on WindowInsetsControllerCompat,
        // so a plain enableEdgeToEdge() here is enough.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        updateLauncherComponents()
        // Other apps may not draw over AAPS: an overlay could hide what a tap really does, for example on a bolus
        // confirmation. It also covers the dialogs, because this window stays visible under them. System and
        // accessibility overlays still show. Needs HIDE_OVERLAY_WINDOWS.
        window.setHideOverlayWindows(true)

        // Activity result launchers (from base class)
        accessTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri?.let {
                val lastPathSegment = uri.lastPathSegment ?: ""
                val pathAfterColon = if (lastPathSegment.contains(":")) lastPathSegment.substringAfterLast(":") else lastPathSegment
                val directoryName = pathAfterColon.substringAfterLast("/", pathAfterColon)
                val managedSubdirectories = listOf("preferences", "extra", "exports", "temp")
                if (managedSubdirectories.any { it.equals(directoryName, ignoreCase = true) }) {
                    rxBus.send(
                        EventShowDialog.Error(
                            title = rh.gs(app.aaps.plugins.configuration.R.string.warning_wrong_directory_selected),
                            message = rh.gs(app.aaps.plugins.configuration.R.string.warning_wrong_directory_message, directoryName)
                        )
                    )
                    return@registerForActivityResult
                }
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                preferences.put(StringKey.AapsDirectoryUri, uri.toString())
            }
        }
        requestMultiplePermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val denied = mutableListOf<String>()
            permissions.entries.forEach {
                aapsLogger.info(LTag.CORE, "Permission ${it.key} ${it.value}")
                if (!it.value) denied.add(it.key)
            }
            if (denied.isNotEmpty()) onPermissionResultDenied?.invoke(denied)
            updateButtons()
        }

        onPermissionResultDenied = { denied ->
            permissionsViewModel.onPermissionsDenied(
                deniedPermissions = denied,
                canShowRationale = { ActivityCompat.shouldShowRequestPermissionRationale(this, it) }
            )
        }

        observePreferences()

        setContent {
            MainContent()
        }
    }

    @Composable
    private fun MainContent() {
        // LocalActivity, not a cast of LocalContext: that context is usually a ContextWrapper, where
        // `as? FragmentActivity` is null - and then the biometric prompt cannot be shown at all.
        // Read here so the prompt lambdas below can capture it; the shared host no longer takes one.
        val activity = LocalActivity.current as? FragmentActivity
        AapsAppRoot(
            config = config,
            preferences = preferences,
            dateUtil = dateUtil,
            decimalFormatter = decimalFormatter,
            profileUtil = profileUtil,
            passwordHasher = cryptoUtil,
            passwordCheck = passwordCheck,
            protectionCheck = protectionCheck,
            // The biometric prompt is the only platform-specific part of protection. The host used
            // to be handed the activity; it captures it here instead, which is what let the host
            // itself move to commonMain.
            showBiometricSimple = { title, onSuccess, onFallback, onCancel ->
                if (activity != null) BiometricCheck.biometricPromptSimple(activity, title, rxBus, onSuccess, onFallback, onCancel)
                else onFallback()
            },
            exportPasswordDataStore = exportPasswordDataStore,
            visibilityContext = visibilityContext,
            nsClient = nsClient,
            rxBus = rxBus,
            snackbarHostPresence = snackbarHostPresence,
            clientControlActionDispatcher = clientControlActionDispatcher,
            bolusProgressData = bolusProgressData,
            commandQueue = commandQueue,
            pumpCommunicationStatus = pumpCommunicationStatus,
            // The two per-build bitmaps the shared root cannot paint itself.
            appIcon = { modifier -> Image(painterResource(iconsProvider.getIcon()), null, modifier) },
            splashLogo = { modifier -> Image(painterResource(iconsProvider.getIcon()), null, modifier) },
            // The Activity keeps a reference so an incoming intent can route without the composition.
            onNavControllerReady = { navController = it },
            onClose = { finish() },
            // An instrumented pump test starts with an empty preference store, so without this every
            // one of them would open the wizard instead of the screen it means to drive. The check is
            // androidMain only, which is why the shared root takes it as a parameter.
            suppressSetupWizard = isRunningRealPumpTest(),
            content = { navController -> AppContent(navController) }
        )
    }

    @SuppressLint("BatteryLife")
    @Composable
    private fun AppContent(navController: NavHostController) {
        // Trigger initial refresh when app content first appears (after init completes)
        LaunchedEffect(Unit) { refreshOnResume() }

        // Track last navigated route as a Crashlytics custom key for crash reports
        DisposableEffect(navController) {
            val listener = NavController.OnDestinationChangedListener { _, dest, _ ->
                if (BuildConfig.FIREBASE_ENABLED) {
                    FirebaseCrashlytics.getInstance().setCustomKey("last_route", dest.route ?: "unknown")
                }
            }
            navController.addOnDestinationChangedListener(listener)
            onDispose { navController.removeOnDestinationChangedListener(listener) }
        }

        // The first-run setup wizard used to be opened here, which is why only Android ever offered
        // it. It is in `AapsAppRoot` now, so desktop and iOS get it too; this shell only says when to
        // keep it shut - see `suppressSetupWizard` where AapsAppRoot is called below.

        // Permissions bottom sheet
        val permState by permissionsViewModel.uiState.collectAsStateWithLifecycle()

        // Sheet-scoped snackbar state (separate from the root host so messages
        // triggered from the permissions flow render inside the modal sheet,
        // and never duplicate on the activity's root host).
        val permissionsSnackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(Unit) {
            permissionsViewModel.sideEffect.collect { effect ->
                when (effect) {
                    is PermissionsSideEffect.RequestPermissions ->
                        requestMultiplePermissions?.launch(effect.permissions.toTypedArray())

                    is PermissionsSideEffect.LaunchSpecialPermission ->
                        when {
                            effect.group.permissions.contains(Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) ->
                                try {
                                    startActivity(
                                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = "package:$packageName".toUri()
                                        }
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    permissionsSnackbarHostState.showSnackbar(getString(app.aaps.plugins.configuration.R.string.alert_dialog_permission_battery_optimization_failed))
                                }

                            effect.group.permissions.contains(PluginPermissionsImpl.PERMISSION_SELECT_DIRECTORY)        ->
                                try {
                                    accessTree?.launch(null)
                                } catch (_: Exception) {
                                    permissionsSnackbarHostState.showSnackbar(getString(app.aaps.ui.R.string.permission_directory_picker_error))
                                }

                            effect.group.permissions.contains(Manifest.permission.POST_NOTIFICATIONS)                   ->
                                startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                    }
                                )

                            effect.group.permissions.contains(Manifest.permission.SCHEDULE_EXACT_ALARM)                 ->
                                // Every user can get here now, not only EOPatch users. If a ROM has no screen
                                // for this intent, open the app's own settings page instead of crashing.
                                try {
                                    startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = "package:$packageName".toUri()
                                        }
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    val _ = runCatching {
                                        startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = "package:$packageName".toUri()
                                            }
                                        )
                                    }
                                }

                            effect.group.permissions.contains(PluginPermissionsImpl.PERMISSION_NOTIFICATION_LISTENER)   ->
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

                            // The same page as the setting under Alerts
                            effect.group.permissions.contains(Manifest.permission.SYSTEM_ALERT_WINDOW)                  ->
                                openAlarmOverOtherAppsPage(this@ComposeMainActivity)
                        }

                    is PermissionsSideEffect.ShowError ->
                        permissionsSnackbarHostState.showSnackbar(effect.message)

                    is PermissionsSideEffect.PermanentlyDenied -> {
                        val result = permissionsSnackbarHostState.showSnackbar(
                            message = getString(app.aaps.ui.R.string.permission_denied_go_to_settings),
                            actionLabel = getString(app.aaps.ui.R.string.permission_open_settings),
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = "package:$packageName".toUri()
                                }
                            )
                        }
                    }
                }
            }
        }

        // A sheet is a window of its own, so the lock cover cannot hide it
        if (permState.showSheet && appLock.value == AppLockState.OPEN) {
            PermissionsSheet(
                items = permState.items,
                snackbarHostState = permissionsSnackbarHostState,
                onRequestPermission = { permissionsViewModel.requestPermission(it) },
                onDecline = { permissionsViewModel.decline(it) },
                onDismiss = { permissionsViewModel.dismissSheet() }
            )
        }

        AppLockGate(
            state = appLock.value,
            refusedMessage = stringResource(R.string.authorizationfailed),
            onRefused = { finish() }
        ) {
            AppNavHost(navController)
        }
    }

    @Composable
    private fun AppNavHost(navController: NavHostController) {
        val permState by permissionsViewModel.uiState.collectAsStateWithLifecycle()
        val cobUiState by chipsViewModel.cobUiState.collectAsStateWithLifecycle()
        val appSnackbarHostState = LocalSnackbarHostState.current
        val activeSceneState by mainViewModel.activeSceneState.collectAsStateWithLifecycle()
        val activeSceneCount = if (activeSceneState?.lifecycle == SceneLifecycle.ACTIVE) 1 else 0
        val backStackEntry by navController.currentBackStackEntryAsState()
        var showTrioScenesSheet by remember { mutableStateOf(false) }
        val onTrioScenesClick = {
            scenesViewModel.refreshState()
            showTrioScenesSheet = true
        }
        val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
        val manageSheetState = ManageSheetHost(
            manageViewModel = manageViewModel,
            isSimpleMode = mainState.isSimpleMode,
            onNavigate = { request -> handleNavigationRequest(request, navController) },
            onActionsError = { comment, title ->
                uiInteraction.runAlarm(UiInteraction.KEY_COMMAND_FAILED, comment, title, AlarmSound.BOLUS_ERROR)
            },
        )
        NavHost(
            navController = navController,
            startDestination = AppRoute.Main.route,
            // Trio tabs crossfade into each other, also with the back gesture. Every other
            // navigation keeps the default transitions. The pop transitions are given too:
            // switching back to the overview pops the back stack, and a custom enterTransition
            // would otherwise change the default pop.
            enterTransition = { trioTabEnterTransition() ?: DefaultNavTransitions.enterTransition(this) },
            exitTransition = { trioTabExitTransition() ?: DefaultNavTransitions.exitTransition(this) },
            popEnterTransition = {
                trioTabEnterTransition() ?: DefaultNavTransitions.popEnterTransition(DefaultNavTransitions.enterTransition)(this)
            },
            popExitTransition = {
                trioTabExitTransition() ?: DefaultNavTransitions.popExitTransition(DefaultNavTransitions.exitTransition)(this)
            },
            // The back gesture from a tab to the overview: the same crossfade, run by the gesture.
            predictivePopEnterTransition = { swipeEdge ->
                trioTabEnterTransition() ?: DefaultNavTransitions.predictivePopEnterTransition(this, swipeEdge)
            },
            predictivePopExitTransition = { swipeEdge ->
                trioTabExitTransition() ?: DefaultNavTransitions.predictivePopExitTransition(this, swipeEdge)
            },
            modifier = Modifier.background(MaterialTheme.colorScheme.background)
        ) {
            composable(AppRoute.Main.route) {
                val state by mainViewModel.uiState.collectAsStateWithLifecycle()
                val quickLaunchItems by mainViewModel.quickLaunchItems.collectAsStateWithLifecycle()
                val calcProgress by mainViewModel.calcProgressFlow.collectAsStateWithLifecycle()
                val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
                val currentBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStackEntry?.destination?.route

                // Pump setup button in bottom bar
                val pumpPlugin = activePlugin.activePumpInternal as PluginBase
                val showPumpSetup = (!activePlugin.activePump.isInitialized() || activePlugin.activePump.isSuspended()) &&
                    pumpPlugin.hasComposeContent()
                val pumpSetupPlugin = if (showPumpSetup) pumpPlugin else null

                // BG source shortcut: shown when BG quality check reports FLAT or DOUBLED, or when a CGM driver needs the user
                // (not paired, sign-in failed) - the BG source's counterpart of the uninitialized pump's button.
                val bgQualityState by bgQualityCheck.stateFlow.collectAsStateWithLifecycle()
                val bgSource = activePlugin.activeBgSource
                val bgSourcePlugin = bgSource as PluginBase
                // A client runs no driver of its own: what the master's driver needs is for the master's user
                val attentionFlow = remember(bgSource) { (bgSource as? CgmDriver)?.attention?.takeUnless { config.AAPSCLIENT } }
                val cgmAttention = attentionFlow?.collectAsStateWithLifecycle()?.value
                val showBgSetup = showBgSourceShortcut(bgQualityState, cgmAttention, hasScreen = bgSourcePlugin.hasComposeContent())
                val bgSetupPlugin = if (showBgSetup) bgSourcePlugin else null
                // The driver's need comes first and gets the pump's "!" (no icon); a quality problem keeps its own icon
                val bgQualityBadgeIcon: ImageVector? = if (showBgSetup && cgmAttention == null) when (bgQualityState) {
                    //BgQualityCheck.State.RECALCULATED -> Icons.Filled.Warning
                    BgQualityCheck.State.DOUBLED      -> Icons.Filled.Warning
                    BgQualityCheck.State.FLAT         -> Icons.AutoMirrored.Filled.TrendingFlat
                    else                              -> null
                } else null
                val bgQualityBadgeTint: Color = when (bgQualityState) {
                    BgQualityCheck.State.RECALCULATED                       -> AapsTheme.generalColors.statusWarning
                    BgQualityCheck.State.DOUBLED, BgQualityCheck.State.FLAT -> AapsTheme.generalColors.statusCritical
                    else                                                    -> Color.Unspecified
                }
                val bgQualityBadgeDescription = when {
                    !showBgSetup                                -> null
                    cgmAttention == CgmAttention.NOT_PAIRED     -> stringResource(UiR.string.cgm_attention_not_paired)
                    cgmAttention == CgmAttention.SIGN_IN_FAILED -> stringResource(UiR.string.cgm_attention_sign_in_failed)
                    else                                        -> bgQualityCheck.stateDescription()
                }
                val alertKindChoices by builtInSearchables.alertKindsSettings.choices.collectAsStateWithLifecycle()
                val alertKindPauses by builtInSearchables.alertKindsSettings.pauses.collectAsStateWithLifecycle()

                val onStopBolus = {
                    if (config.AAPSCLIENT) {
                        clientControlActionDispatcher.stopBolus()
                        bolusProgressData.stopPressed()
                    } else {
                        commandQueue.cancelAllBoluses(null)
                    }
                }
                MainScreen(
                    mainViewModel = mainViewModel,
                    uiState = state,
                    aboutDialogData = if (state.showAboutDialog) {
                        mainViewModel.buildAboutDialogData(getString(R.string.app_name))
                    } else null,
                    manageSheetState = manageSheetState,
                    manageViewModel = manageViewModel,
                    maintenanceViewModel = maintenanceViewModel,
                    statusViewModel = statusViewModel,
                    treatmentViewModel = treatmentViewModel,
                    scenesViewModel = scenesViewModel,
                    loopActionViewModel = loopActionViewModel,
                    // Search
                    searchUiState = searchState,
                    searchField = searchViewModel.queryField,
                    onSearchQueryChange = { searchViewModel.onQueryChanged(it) },
                    onSearchClear = { searchViewModel.clearQuery() },
                    onSearchActiveChange = { active ->
                        if (active) searchViewModel.onSearchModeActivated()
                        else searchViewModel.onSearchModeDeactivated()
                    },
                    onSearchResultClick = { entry ->
                        searchViewModel.recordCurrentQuery()
                        handleSearchResultClick(entry, navController)
                    },
                    onSearchHistoryClick = { searchViewModel.onHistorySelected(it) },
                    onSearchHistoryRemove = { searchViewModel.removeFromHistory(it) },
                    onSearchPluginToggle = { plugin -> searchViewModel.togglePlugin(plugin) },
                    onConfirmSearchPluginSwitch = { searchViewModel.confirmPluginSwitch() },
                    onDismissSearchPluginSwitch = { searchViewModel.dismissPluginSwitch() },
                    onConfirmSearchHardwarePump = { searchViewModel.confirmHardwarePump() },
                    onDismissSearchHardwarePump = { searchViewModel.dismissHardwarePump() },
                    onMenuClick = { mainViewModel.openDrawer() },
                    onNavigate = { request -> handleNavigationRequest(request, navController) },
                    onDrawerClosed = { mainViewModel.closeDrawer() },
                    onAboutDialogDismiss = { mainViewModel.setShowAboutDialog(false) },
                    onOpenBatteryHelp = if (mainViewModel.showBatteryHelp) {
                        { mainViewModel.openBatteryHelp() }
                    } else {
                        null
                    },
                    onMaintenanceSheetDismiss = { mainViewModel.setShowMaintenanceSheet(false) },
                    onDirectoryClick = {
                        try {
                            accessTree?.launch(null)
                        } catch (_: Exception) {
                            maintenanceViewModel.emitError("Unable to launch activity. This is an Android issue")
                        }
                    },
                    onLaunchBrowser = { url ->
                        openBrowser(url)
                    },
                    onBringToForeground = {
                        val intent = Intent(this@ComposeMainActivity, ComposeMainActivity::class.java)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                    or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    or Intent.FLAG_ACTIVITY_NO_ANIMATION
                            )
                        startActivity(intent)
                    },
                    onImportSettingsNavigate = { source ->
                        navController.navigate(AppRoute.ImportSettings.createRoute(source.name))
                    },
                    onRecreateActivity = { recreate() },
                    // Notifications
                    notificationsFlow = notificationManager.notifications,
                    onDismissNotification = { notification ->
                        notificationManager.dismiss(NotificationHandle(notification.instanceKey))
                    },
                    onNotificationActionClick = { notification ->
                        handleNotificationAction(notification.id, navController)
                    },
                    autoShowNotificationSheet = _autoShowNotifications.value && appLock.value == AppLockState.OPEN,
                    onAutoShowConsumed = { _autoShowNotifications.value = false },
                    silentAlertKinds = silentOrOff(alertKindChoices),
                    bgAlarmsPausedUntil = pausedUntil(alertKindPauses),
                    onResumeBgAlarms = { builtInSearchables.alertKindsSettings.resumeBgAlarms() },
                    onOpenAlertKinds = { navigator(navController).openAlertKinds() }.takeIf { builtInSearchables.alertKindsSettings.settingsItem != null },
                    pumpSetupPlugin = pumpSetupPlugin,
                    bgSetupPlugin = bgSetupPlugin,
                    bgQualityBadgeIcon = bgQualityBadgeIcon,
                    bgQualityBadgeTint = bgQualityBadgeTint,
                    bgQualityBadgeDescription = bgQualityBadgeDescription,
                    permissionsMissing = permState.hasAnyMissing,
                    onPermissionsClick = {
                        permissionsViewModel.showSheet()
                    },
                    // Toolbar
                    quickLaunchItems = quickLaunchItems,
                    onQuickLaunchActionClick = { action -> navigator(navController).handleQuickLaunchAction(action) },
                    calcProgress = calcProgress,
                    graphViewModel = graphViewModel,
                    chipsViewModel = chipsViewModel,
                    statusLightsDef = builtInSearchables.statusLights,
                    treatmentButtonsDef = builtInSearchables.treatmentButtons,
                    // Pump activity
                    bolusStateFlow = bolusProgressData.state,
                    onStopBolus = onStopBolus,
                    content = if (config.TRIO) {
                        {
                            TrioMainScreen(
                                trioUi = trioUi,
                                mainViewModel = mainViewModel,
                                uiState = state,
                                graphViewModel = graphViewModel,
                                chipsViewModel = chipsViewModel,
                                selectedTab = trioTabForRoute(currentRoute),
                                activeSceneCount = activeSceneCount,
                                onScenesClick = onTrioScenesClick,
                                onTabSelected = { tab -> navigateToTrioTab(tab, navController) },
                                onNavigate = { request -> handleNavigationRequest(request, navController) },
                                pumpNeedsSetup = pumpSetupPlugin != null,
                                notificationsFlow = notificationManager.notifications,
                                onDismissNotification = { notification ->
                                    notificationManager.dismiss(NotificationHandle(notification.instanceKey))
                                },
                                onNotificationActionClick = { notification ->
                                    handleNotificationAction(notification.id, navController)
                                },
                                autoShowNotificationSheet = _autoShowNotifications.value && appLock.value == AppLockState.OPEN,
                                onAutoShowConsumed = { _autoShowNotifications.value = false },
                                bolusStateFlow = bolusProgressData.state,
                                onStopBolus = onStopBolus
                            )
                        }
                    } else null
                )
            }

            appNavGraph(
                navController = navController,
                insulinManagementViewModel = insulinManagementViewModel,
                profileManagementViewModel = profileManagementViewModel,
                profileEditorViewModel = profileEditorViewModel,
                profileHelperViewModel = profileHelperViewModel,
                tempTargetManagementViewModel = tempTargetManagementViewModel,
                quickWizardManagementViewModel = quickWizardManagementViewModel,
                runningModeManagementViewModel = runningModeManagementViewModel,
                importViewModel = importViewModel,
                configurationViewModel = configurationViewModel,
                treatmentsViewModel = treatmentsViewModel,
                statsViewModel = statsViewModel,
                siteRotationManagementViewModel = siteRotationManagementViewModel,
                graphViewModel = graphViewModel,
                chipsViewModel = chipsViewModel,
                rxBus = rxBus,
                activePlugin = activePlugin,
                swDefinition = swDefinition,
                pluginPermissions = pluginPermissions,
                automationRuntime = automationRuntime,
                preferences = preferences,
                rh = rh,
                builtInSearchables = builtInSearchables,
                configBuilder = configBuilder,
                prefFileList = prefFileList,
                persistenceLayer = persistenceLayer,
                visibilityContext = visibilityContext,
                onNavigationRequest = { request, nc -> handleNavigationRequest(request, nc) },
                onShowDeliveryError = { comment, title ->
                    uiInteraction.runAlarm(UiInteraction.KEY_COMMAND_FAILED, comment, rh.gs(title), AlarmSound.BOLUS_ERROR)
                },
                withProtection = { protection, action -> navigator(navController).guarded(protection, action) },
                requestEditModeAuthorization = { onGranted ->
                    protectionCheck.requestAuthorization(ProtectionCheck.Protection.PREFERENCES) { result ->
                        if (result.grantedLevel != null) onGranted()
                    }
                },
                onRefreshPermissions = { permissionsViewModel.refresh() },
                onExecuteQuickWizard = { guid -> mainViewModel.executeQuickWizard(guid) },
                onRequestDirectoryAccess = {
                    try {
                        accessTree?.launch(null)
                    } catch (_: Exception) {
                    }
                },
                onRequestPermission = { group -> permissionsViewModel.requestPermission(group) },
                isTrio = config.TRIO,
                onManageClick = manageSheetState.show,
                onNavigateToTrioTab = { tab -> navigateToTrioTab(tab, navController) },
                searchViewModel = searchViewModel,
                onSearchResultClick = { entry ->
                    searchViewModel.recordCurrentQuery()
                    handleSearchResultClick(entry, navController)
                },
                aboutDialog = { onDismiss ->
                    AboutBottomSheet(
                        data = mainViewModel.buildAboutDialogData(getString(R.string.app_name)),
                        onDismiss = onDismiss,
                        onOpenBatteryHelp = if (mainViewModel.showBatteryHelp) {
                            { mainViewModel.openBatteryHelp() }
                        } else null
                    )
                },
                trioTabScaffold = { selectedTab, title, showTopBar, topBarActions, content ->
                    trioUi.tabScaffold(
                        selectedTab = selectedTab,
                        title = title,
                        carbsRequired = cobUiState.carbsReq,
                        activeSceneCount = activeSceneCount,
                        onScenesClick = onTrioScenesClick,
                        onTabSelected = { tab -> navigateToTrioTab(tab, navController) },
                        onBolusClick = { handleNavigationRequest(NavigationRequest.Element(ElementType.INSULIN), navController) },
                        onCarbsClick = { handleNavigationRequest(NavigationRequest.Element(ElementType.CARBS), navController) },
                        onWizardClick = { handleNavigationRequest(NavigationRequest.Element(ElementType.BOLUS_WIZARD), navController) },
                        showTopBar = showTopBar,
                        topBarActions = topBarActions,
                        content = content
                    )
                },
                maintenanceViewModel = maintenanceViewModel,
                onMaintenanceDirectoryClick = {
                    try {
                        accessTree?.launch(null)
                    } catch (_: Exception) {
                        maintenanceViewModel.emitError("Unable to launch activity. This is an Android issue")
                    }
                },
                onMaintenanceRecreateActivity = { recreate() },
                onMaintenanceLaunchBrowser = { url ->
                    try {
                        CustomTabsIntent.Builder().setShowTitle(true).build()
                            .launchUrl(this@ComposeMainActivity, url.toUri())
                    } catch (_: Exception) {
                        maintenanceViewModel.emitError("Unable to open browser")
                    }
                },
                onMaintenanceBringToForeground = {
                    startActivity(
                        Intent(this@ComposeMainActivity, ComposeMainActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                    )
                },
                onMaintenanceSnackbar = { message -> appSnackbarHostState.showSnackbar(message) },
            )
        }

        if (config.TRIO && appLock.value == AppLockState.OPEN) {
            if (showTrioScenesSheet) {
                val scenesState by scenesViewModel.uiState.collectAsStateWithLifecycle()
                ScenesBottomSheet(
                    onDismiss = { showTrioScenesSheet = false },
                    automationItems = scenesState.items,
                    onItemClick = { mainViewModel.requestAutomationConfirmation(it.eventId) },
                    sceneItems = scenesState.sceneItems,
                    onSceneClick = mainViewModel::requestSceneConfirmation,
                    onEditScenesClick = {
                        handleNavigationRequest(NavigationRequest.Element(ElementType.SCENE_MANAGEMENT), navController)
                    }
                )
            }
            // MainScreen owns these on Home; the other tabs need the same confirmation host.
            if (backStackEntry?.destination?.route != AppRoute.Main.route) {
                val actionConfirmation by mainViewModel.actionConfirmation.collectAsStateWithLifecycle()
                actionConfirmation?.let { confirmation ->
                    MainActionConfirmationDialog(
                        confirmation = confirmation,
                        onConfirm = mainViewModel::executeConfirmableAction,
                        onDismiss = mainViewModel::dismissActionConfirmation
                    )
                }
                // The search in the settings tab can open About and Maintenance too.
                if (mainState.showAboutDialog) {
                    AboutBottomSheet(
                        data = mainViewModel.buildAboutDialogData(getString(R.string.app_name)),
                        onDismiss = { mainViewModel.setShowAboutDialog(false) },
                        onOpenBatteryHelp = if (mainViewModel.showBatteryHelp) {
                            { mainViewModel.openBatteryHelp() }
                        } else null
                    )
                }
                LaunchedEffect(mainState.showMaintenanceSheet) {
                    if (mainState.showMaintenanceSheet) {
                        mainViewModel.setShowMaintenanceSheet(false)
                        navController.navigate(AppRoute.Maintenance.route)
                    }
                }
            }
        }
    }

    private var isProtectionCheckActive = false

    /** Starts covered, so nothing is readable in the frames before the first check. */
    private val appLock = mutableStateOf(AppLockState.CHECKING)

    private fun refreshOnResume() {
        permissionsViewModel.refresh()
        if (notificationManager.notifications.value.any { it.opensList }) {
            _autoShowNotifications.value = true
        }
        if (!isProtectionCheckActive) {
            isProtectionCheckActive = true
            // Covered before asking, or the app is readable behind the prompt
            appLock.value = AppLockState.CHECKING
            protectionCheck.requestProtection(ProtectionCheck.Protection.APPLICATION) { result ->
                isProtectionCheckActive = false
                appLock.value = if (result == ProtectionResult.GRANTED) AppLockState.OPEN else AppLockState.REFUSED
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // A background alarm the user has not answered: nothing in this screen can stop it, so show
        // its alarm screen again (#5338). In onStart and not in onResume: the alarm screen is
        // translucent, so leaving it with Back resumes this activity without starting it, and the
        // alarm screen does not come straight back.
        alertPlatform.unansweredAlarmIntent()?.let { startActivity(it) }
    }

    override fun onResume() {
        super.onResume()
        if (!config.appInitialized) return
        refreshOnResume()
    }

    private fun updateButtons() {
        permissionsViewModel.refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_LANGUAGE, resources.configuration.locales.toLanguageTags())
    }

    private companion object {

        /** The language this screen was shown in, to notice a recreate in another one (see onCreate). */
        const val STATE_LANGUAGE = "appLanguage"
    }

    override fun onDestroy() {
        // A recreate keeps the view models, so after a language change they still showed the texts
        // they had built in the old language ("Buclă închisă" on a Czech screen), and after an import
        // the values from before it. A restart rebuilds them too, as iOS and the desktop do. Cleared
        // here, while Android hands this store to the next activity, so that one starts with none.
        if (rebuildingForRestart) viewModelStore.clear()
        disposable.clear()
        accessTree = null
        requestMultiplePermissions = null
        onPermissionResultDenied = null
        super.onDestroy()
    }

    private fun observePreferences() {
        // Wake lock: initial value applies on startup, subsequent changes update the flag
        lifecycleScope.launch {
            preferences.observe(BooleanKey.OverviewKeepScreenOn).collect { setupWakeLock() }
        }
        // A rebuild asked for by code that cannot reach this activity: `MainApp` once Android has applied a
        // new language, an import applying its settings. Android answers it by recreating; the view models
        // go too, see onDestroy.
        lifecycleScope.launch {
            uiRestart.signal.drop(1).collect {
                rebuildingForRestart = true
                recreate()
            }
        }
        lifecycleScope.launch {
            preferences.observe(BooleanKey.GeneralTrioMode).drop(1).collect {
                updateLauncherComponents()
                rxBus.send(EventRefreshOverview("Trio UI changed"))
                recreate()
            }
        }
    }

    private fun updateLauncherComponents() {
        if (!config.APS) return

        val trioLauncher = ComponentName(this, "app.aaps.TrioLauncher")
        val aapsLauncher = ComponentName(this, "app.aaps.AndroidApsLauncher")
        val enabledLauncher = if (config.TRIO) trioLauncher else aapsLauncher
        val disabledLauncher = if (config.TRIO) aapsLauncher else trioLauncher

        // Enable the new launcher first so the app always has a launcher entry.
        for ((component, state) in listOf(
            enabledLauncher to PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            disabledLauncher to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        )) {
            if (packageManager.getComponentEnabledSetting(component) != state) {
                packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        }
    }

    private fun setupWakeLock() {
        val keepScreenOn = preferences.get(BooleanKey.OverviewKeepScreenOn)
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /**
     * The shared navigator, built with the four actions only Android can perform.
     *
     * The mapping from an element, a search result, a notification or a quick launch tile to a
     * route lives in `:appshell` so every platform behaves the same; what differs is opening a CGM
     * app, opening a browser, launching the directory picker and finishing the activity.
     */
    private fun navigator(navController: NavController) = ElementNavigator(
        navController = navController,
        mainViewModel = mainViewModel,
        activePlugin = activePlugin,
        protectionCheck = protectionCheck,
        configBuilder = configBuilder,
        onOpenCgmApp = { packages -> openCgmApp(packages) },
        onExit = { finish() },
        onRequestDirectoryAccess = {
            try {
                accessTree?.launch(null)
            } catch (_: Exception) {
            }
        },
        onOpenUrl = { url ->
            // No usable browser (none installed, or blocked by Family Link): do nothing rather than crash
            try {
                openBrowser(url)
            } catch (_: ActivityNotFoundException) {
            }
        }
    )

    private fun handleNavigationRequest(request: NavigationRequest, navController: NavController) {
        navigator(navController).handleNavigationRequest(request)
    }

    private fun handleNotificationAction(notificationId: NotificationId, navController: NavController) {
        navigator(navController).handleNotificationAction(notificationId)
    }

    private fun handleSearchResultClick(entry: SearchIndexEntry, navController: NavController) {
        navigator(navController).handleSearchResultClick(entry)
    }

    private fun openBrowser(url: String) {
        try {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabsIntent.launchUrl(this, url.toUri())
        } catch (_: Exception) {
            maintenanceViewModel.emitError("Unable to open browser")
        }
    }

    private fun navigateToTrioTab(tab: TrioNavTab, navController: NavController) {
        if (!config.TRIO) return
        val navigate: (String) -> Unit = { route ->
            navController.navigate(route) {
                launchSingleTop = true
                // A saved screen that can edit must not come back after a lower level was granted.
                restoreState = tab != TrioNavTab.Adjustments
                popUpTo(AppRoute.Main.route) {
                    saveState = true
                }
            }
        }
        when (tab) {
            TrioNavTab.Overview    -> navigate(AppRoute.Main.route)
            TrioNavTab.Adjustments -> protectionCheck.requestAuthorization(ElementType.TEMP_TARGET_MANAGEMENT.protection) { result ->
                result.grantedLevel?.let { granted -> navigate(AppRoute.TrioTreatments.createRoute(managementScreenMode(granted))) }
            }

            TrioNavTab.Treatments  -> navigate(AppRoute.TrioTreatmentList.route)
            TrioNavTab.Settings    -> navigator(navController).guarded(ElementType.SETTINGS.protection) { navigate(AppRoute.TrioSettings.route) }
        }
    }

    private fun trioTabForRoute(route: String?): TrioNavTab = when (route) {
        AppRoute.TrioTreatmentList.route -> TrioNavTab.Treatments
        AppRoute.TrioTreatments.route -> TrioNavTab.Adjustments
        AppRoute.TrioHistory.route -> TrioNavTab.Adjustments
        AppRoute.TrioSettings.route -> TrioNavTab.Settings
        else -> TrioNavTab.Overview
    }

    /** Opens the first of [packages] that is installed: one app, also when the user has two of them. */
    private fun openCgmApp(packages: List<String>) {
        val intent = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) {
            aapsLogger.debug("No CGM app installed of $packages")
            return
        }
        try {
            intent.addCategory(Intent.CATEGORY_LAUNCHER)
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            aapsLogger.debug("Error opening CGM app: ${intent.`package`}")
        }
    }
}
