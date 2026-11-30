package app.aaps.cgm.libre2.compose

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import androidx.compose.runtime.rememberCoroutineScope
import app.aaps.cgm.libre2.Libre2HealthConnect
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aaps.cgm.libre2.Libre2ScanOutcome
import app.aaps.cgm.libre2.R
import app.aaps.core.interfaces.pump.BlePreCheck
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.ComposablePluginContent
import app.aaps.core.ui.compose.ToolbarConfig
import app.aaps.core.ui.compose.dialogs.OkCancelDialog
import app.aaps.core.ui.compose.dialogs.OkDialog
import app.aaps.core.ui.compose.metroViewModel
import app.aaps.core.ui.compose.pump.BlePreCheckHost
import app.aaps.core.ui.R as CoreUiR

class Libre2ComposeContent(
    private val pluginName: String,
    private val blePreCheck: BlePreCheck
) : ComposablePluginContent {

    @Composable
    override fun Render(
        setToolbarConfig: (ToolbarConfig) -> Unit,
        onNavigateBack: () -> Unit,
        onSettings: (() -> Unit)?
    ) {
        val viewModel: Libre2ViewModel = metroViewModel()
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val historyTitle = stringResource(R.string.libre2_bg_history)
        val readings by viewModel.readings.collectAsStateWithLifecycle()

        var showHistory by remember { mutableStateOf(false) }
        var showScan by remember { mutableStateOf(false) }
        var showRemoveConfirm by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf<Libre2ScanOutcome?>(null) }

        BackHandler(enabled = showHistory) { showHistory = false }

        LaunchedEffect(showHistory) {
            setToolbarConfig(
                ToolbarConfig(
                    title = if (showHistory) historyTitle else pluginName,
                    navigationIcon = {
                        IconButton(onClick = { if (showHistory) showHistory = false else onNavigateBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(CoreUiR.string.back))
                        }
                    },
                    actions = {
                        onSettings?.let { action ->
                            IconButton(onClick = action) {
                                Icon(Icons.Filled.Settings, contentDescription = stringResource(CoreUiR.string.settings))
                            }
                        }
                    }
                )
            )
        }

        LaunchedEffect(viewModel) {
            viewModel.events.collect { event ->
                when (event) {
                    is Libre2Event.ScanDone -> {
                        showScan = false
                        result = event.outcome
                    }
                }
            }
        }

        // Asks to turn on Bluetooth and grant the permissions when needed.
        BlePreCheckHost(blePreCheck = blePreCheck)

        var hcState by remember { mutableStateOf(Libre2HcState.UNAVAILABLE) }
        suspend fun refreshHc() {
            hcState = when {
                !viewModel.healthConnect.isAvailable() -> Libre2HcState.UNAVAILABLE
                viewModel.healthConnect.isGranted()    -> Libre2HcState.ON
                else                                   -> Libre2HcState.NEEDS_PERMISSION
            }
        }
        val hcScope = rememberCoroutineScope()
        val hcLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { hcScope.launch { refreshHc() } }
        LaunchedEffect(Unit) { refreshHc() }

        if (showHistory) {
            Libre2HistoryScreen(readings = readings, formatDate = viewModel::dateAndTime)
            return
        }

        Libre2Screen(
            state = state,
            formatDate = viewModel::dateAndTime,
            onHistory = { showHistory = true },
            onScan = { showScan = true },
            onReconnect = viewModel::reconnect,
            onRemove = { showRemoveConfirm = true },
            healthConnect = hcState,
            onGrantHealthConnect = { hcLauncher.launch(setOf(Libre2HealthConnect.WRITE_PERMISSION)) }
        )

        if (showScan) NfcScanDialog(scanning = state.scanning, onTag = viewModel::onTag, onDismiss = { showScan = false })

        if (showRemoveConfirm) {
            OkCancelDialog(
                title = stringResource(R.string.libre2_remove_sensor),
                message = stringResource(R.string.libre2_remove_confirm),
                onConfirm = {
                    showRemoveConfirm = false
                    viewModel.removeSensor()
                },
                onDismiss = { showRemoveConfirm = false }
            )
        }

        when (val outcome = result) {
            is Libre2ScanOutcome.Success -> {
                val lines = buildList {
                    add(stringResource(R.string.libre2_scan_ok, outcome.serial, outcome.readings))
                    if (outcome.activated) add(stringResource(R.string.libre2_scan_started))
                    if (outcome.streaming) add(stringResource(R.string.libre2_scan_streaming))
                }
                OkDialog(title = stringResource(R.string.libre2_scan_ok_title), message = lines.joinToString("\n"), onDismiss = { result = null })
            }

            is Libre2ScanOutcome.Failure -> OkDialog(title = stringResource(R.string.libre2_scan_failed_title), message = outcome.reason, onDismiss = { result = null })
            null                         -> Unit
        }
    }
}

/**
 * Keeps NFC reader mode on while the dialog is open. Reader mode sends the tag to us instead of
 * the Libre app, and only reads NFC-V tags, which is what the sensor is.
 */
@Composable
private fun NfcScanDialog(scanning: Boolean, onTag: (Tag) -> Unit, onDismiss: () -> Unit) {
    val activity = LocalActivity.current
    val adapter = remember(activity) { activity?.let { NfcAdapter.getDefaultAdapter(it) } }
    val enabled = adapter?.isEnabled == true

    if (activity != null && adapter != null && enabled) {
        DisposableEffect(activity, adapter) {
            adapter.enableReaderMode(
                activity,
                { tag -> onTag(tag) },
                NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS,
                null
            )
            onDispose { adapter.disableReaderMode(activity) }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!scanning) onDismiss() },
        title = { Text(stringResource(R.string.libre2_scan_title)) },
        text = {
            Column {
                val message = when {
                    adapter == null -> R.string.libre2_nfc_missing
                    !enabled        -> R.string.libre2_nfc_off
                    scanning        -> R.string.libre2_scan_reading
                    else            -> R.string.libre2_scan_hold
                }
                Text(stringResource(message))
                if (scanning) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = AapsSpacing.extraLarge))
            }
        },
        confirmButton = {
            if (adapter != null && !enabled) {
                TextButton(onClick = { activity?.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
                    Text(stringResource(R.string.libre2_open_nfc_settings))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !scanning) { Text(stringResource(CoreUiR.string.cancel)) }
        }
    )
}
