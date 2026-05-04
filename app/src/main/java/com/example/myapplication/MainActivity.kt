package com.example.myapplication

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.myapplication.data.ScanEntity
import com.example.myapplication.sharing.buildEmailIntent
import com.example.myapplication.sharing.getScanContentUri
import com.example.myapplication.sharing.launchEmailChooser
import com.example.myapplication.ui.ComposeEmailScreen
import com.example.myapplication.ui.ComposeEmailViewModel
import com.example.myapplication.ui.HomeScreen
import com.example.myapplication.ui.HomeViewModel
import com.example.myapplication.ui.MapViewScreen
import com.example.myapplication.ui.OcrTextScreen
import com.example.myapplication.ui.OnboardingScreen
import com.example.myapplication.ui.PrivacyPolicyScreen
import com.example.myapplication.ui.SettingsScreen
import com.example.myapplication.ui.SettingsViewModel
import com.example.myapplication.ui.theme.ScanMailerTheme
import com.example.myapplication.util.extractTextFromPdf
import com.example.myapplication.util.generateThumbnail
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScanMailerTheme {
                ScanMailerContent()
            }
        }
    }
}

@Composable
private fun ScanMailerContent() {
    val context = LocalContext.current
    val app = context.applicationContext as ScanMailerApp
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()

    val homeViewModel: HomeViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    // Null until DataStore emits real values — prevents the onboarding flash
    val currentSettings by app.settingsRepository.settings.collectAsState(initial = null)

    // Don't render navigation until we know the real onboarding state
    val resolvedSettings = currentSettings ?: return
    val startDestination = if (resolvedSettings.onboardingComplete) "home" else "onboarding"

    // ---- ML Kit Document Scanner setup ----
    val scannerOptions = GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setPageLimit(20)
        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()
    val scanner = GmsDocumentScanning.getClient(scannerOptions)

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            scanResult?.pdf?.let { pdf ->
                scope.launch {
                    val scanId = saveScan(app, pdf.uri, pdf.pageCount)
                    if (scanId != null) {
                        val settings = app.settingsRepository.settings.first()
                        if (settings.autoComposeAfterScan) {
                            navController.navigate("compose_email/$scanId")
                        }
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchScanner(context as ComponentActivity, scanner, scannerLauncher)
        } else {
            Toast.makeText(context, "Camera permission is required to scan.", Toast.LENGTH_LONG)
                .show()
        }
    }

    // Location permission — only requested when user enables it in settings
    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* We don't block on denial — scans just won't have location */ }

    // ---- Shared action helpers ----

    val startScan: () -> Unit = {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Only auto-launch the scanner once onboarding is complete
    var hasLaunchedInitialScan by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(resolvedSettings.onboardingComplete) {
        if (!hasLaunchedInitialScan && resolvedSettings.onboardingComplete) {
            hasLaunchedInitialScan = true
            val settings = app.settingsRepository.settings.first()
            if (settings.openCameraOnLaunch) {
                startScan()
            }
        }
    }

    val openScan: (ScanEntity) -> Unit = { scan ->
        try {
            val uri = getScanContentUri(context, scan.fileName)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open scan"))
        } catch (e: Exception) {
            Toast.makeText(context, "Couldn't open the file.", Toast.LENGTH_LONG).show()
        }
    }

    val shareScan: (ScanEntity) -> Unit = { scan ->
        try {
            val uri = getScanContentUri(context, scan.fileName)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share scan"))
        } catch (e: Exception) {
            Toast.makeText(context, "Couldn't share the file.", Toast.LENGTH_LONG).show()
        }
    }

    val shareEmail: (String, List<String>, String, String?) -> Unit = { fileName, recipients, subject, ocrText ->
        try {
            val uri = getScanContentUri(context, fileName)
            val intent = buildEmailIntent(uri, recipients, subject, ocrText)
            launchEmailChooser(context, intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Couldn't share the file.", Toast.LENGTH_LONG).show()
        }
    }

    // ---- Navigation with transitions ----

    val enterTransition = fadeIn() + slideInHorizontally(initialOffsetX = { it / 4 })
    val exitTransition = fadeOut() + slideOutHorizontally(targetOffsetX = { -it / 4 })
    val popEnterTransition = fadeIn() + slideInHorizontally(initialOffsetX = { -it / 4 })
    val popExitTransition = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 4 })

    Scaffold { _ ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = { enterTransition },
            exitTransition = { exitTransition },
            popEnterTransition = { popEnterTransition },
            popExitTransition = { popExitTransition }
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinish = {
                        scope.launch {
                            app.settingsRepository.setOnboardingComplete(true)
                        }
                        navController.navigate("home") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("home") {
                val scans by homeViewModel.scans.collectAsState()
                val allTags by homeViewModel.allTags.collectAsState()
                val activeFilterTagIds by homeViewModel.activeFilterTagIds.collectAsState()
                val scanTagNames by homeViewModel.scanTagNames.collectAsState()
                val scanRecipientEmails by homeViewModel.scanRecipientEmails.collectAsState()
                val sortMode by homeViewModel.sortMode.collectAsState()
                val searchQuery by homeViewModel.searchQuery.collectAsState()
                HomeScreen(
                    scans = scans,
                    allTags = allTags,
                    activeFilterTagIds = activeFilterTagIds,
                    scanTagNames = scanTagNames,
                    scanRecipientEmails = scanRecipientEmails,
                    sortMode = sortMode,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { homeViewModel.setSearchQuery(it) },
                    onToggleTagFilter = { homeViewModel.toggleTagFilter(it) },
                    onClearTagFilter = { homeViewModel.clearTagFilter() },
                    onCycleSortMode = { homeViewModel.cycleSortMode() },
                    onScanClick = openScan,
                    onEmailClick = { scan ->
                        navController.navigate("compose_email/${scan.id}")
                    },
                    onShareClick = shareScan,
                    onDeleteClick = { scan -> homeViewModel.deleteScan(scan) },
                    onRenameClick = { id, name -> homeViewModel.renameScan(id, name) },
                    onOpenClick = openScan,
                    onTextClick = { scan ->
                        navController.navigate("ocr_text/${scan.id}")
                    },
                    onSettingsClick = { navController.navigate("settings") },
                    onMapClick = { navController.navigate("map") },
                    onFabClick = startScan
                )
            }

            composable("map") {
                val scansWithLocation by homeViewModel.scansWithLocation.collectAsState()
                val scanTagNames by homeViewModel.scanTagNames.collectAsState()
                MapViewScreen(
                    scans = scansWithLocation,
                    scanTagNames = scanTagNames,
                    onScanClick = openScan,
                    onEmailClick = { scan ->
                        navController.navigate("compose_email/${scan.id}")
                    },
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable("settings") {
                val settings by settingsViewModel.settings.collectAsState()
                val recipients by settingsViewModel.recipients.collectAsState()
                val tags by settingsViewModel.tags.collectAsState()
                SettingsScreen(
                    settings = settings,
                    recipients = recipients,
                    tags = tags,
                    onAutoComposeChanged = { settingsViewModel.setAutoComposeAfterScan(it) },
                    onOpenCameraOnLaunchChanged = { settingsViewModel.setOpenCameraOnLaunch(it) },
                    onLocationEnabledChanged = { enabled ->
                        if (enabled) {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasFine) {
                                locationPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        }
                        settingsViewModel.setLocationEnabled(enabled)
                    },
                    onAutoTagEnabledChanged = { settingsViewModel.setAutoTagEnabled(it) },
                    onIncludeTextInEmailChanged = { settingsViewModel.setIncludeTextInEmail(it) },
                    onAddRecipient = { settingsViewModel.addRecipient(it) },
                    onDeleteRecipient = { settingsViewModel.deleteRecipient(it) },
                    onAddTag = { settingsViewModel.addTag(it) },
                    onDeleteTag = { settingsViewModel.deleteTag(it) },
                    onPrivacyPolicyClick = { navController.navigate("privacy_policy") },
                    onHowToUseClick = { navController.navigate("how_to_use") },
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable("privacy_policy") {
                PrivacyPolicyScreen(onBackClick = { navController.popBackStack() })
            }

            // Re-viewable onboarding (informational only, no settings mutation)
            composable("how_to_use") {
                OnboardingScreen(
                    onFinish = { navController.popBackStack() }
                )
            }

            composable(
                route = "ocr_text/{scanId}",
                arguments = listOf(navArgument("scanId") { type = NavType.LongType })
            ) { backStackEntry ->
                val scanId = backStackEntry.arguments?.getLong("scanId") ?: return@composable
                OcrTextScreen(
                    scansFlow = homeViewModel.scans,
                    scanId = scanId,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(
                route = "compose_email/{scanId}",
                arguments = listOf(navArgument("scanId") { type = NavType.LongType })
            ) { backStackEntry ->
                val scanId = backStackEntry.arguments?.getLong("scanId") ?: return@composable
                val composeVm: ComposeEmailViewModel = viewModel(
                    key = "compose_$scanId"
                )
                ComposeEmailScreen(
                    viewModel = composeVm,
                    scanId = scanId,
                    onBackClick = { navController.popBackStack() },
                    onShare = { fileName, recipients, subject, ocrText ->
                        shareEmail(fileName, recipients, subject, ocrText)
                        navController.popBackStack("home", inclusive = false)
                    }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Copies the scanned PDF into app-private storage and inserts a DB row
 * as fast as possible. Thumbnail generation and GPS capture are deferred
 * to a background coroutine so the caller can navigate immediately.
 */
private suspend fun saveScan(app: ScanMailerApp, sourceUri: Uri, pageCount: Int): Long? {
    val now = LocalDateTime.now()
    val fileName = "scan_${now.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}.pdf"
    val displayName = "Scan ${now.format(DateTimeFormatter.ofPattern("MMM dd, h:mm a"))}"

    return try {
        val scansDir = File(app.filesDir, "scans")
        scansDir.mkdirs()

        // Copy the PDF — needed before anything else can reference the file
        withContext(Dispatchers.IO) {
            val destFile = File(scansDir, fileName)
            app.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw Exception("Could not read scanned PDF")
        }

        // Insert DB row immediately so the caller can navigate
        val entity = ScanEntity(
            createdAt = System.currentTimeMillis(),
            displayName = displayName,
            fileName = fileName,
            pageCount = pageCount
        )
        val scanId = app.database.scanDao().insert(entity)

        // Thumbnail + GPS + OCR in background — never blocks the UI.
        // SupervisorJob so failures in one task don't cancel the other.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            launch { try { generateThumbnail(app, fileName) } catch (_: Exception) {} }
            launch {
                try {
                    val locationEnabled = app.settingsRepository.settings.first().locationEnabled
                    if (locationEnabled) {
                        val loc = getDeviceLocation(app)
                        if (loc != null) {
                            app.database.scanDao().updateLocation(scanId, loc.first, loc.second)
                        }
                    }
                } catch (_: Exception) {}
            }
            launch {
                try {
                    val text = extractTextFromPdf(app, fileName)
                    if (text != null) {
                        app.database.scanDao().updateOcrText(scanId, text)
                        // Auto-name: use first few words of detected text
                        val autoName = text.lines()
                            .firstOrNull { it.isNotBlank() }
                            ?.trim()
                            ?.take(50)
                            ?.let { if (it.length == 50) it.substringBeforeLast(' ') + "…" else it }
                        if (!autoName.isNullOrBlank()) {
                            app.database.scanDao().updateDisplayName(scanId, autoName)
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        scanId
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(app, "Couldn't save the PDF.", Toast.LENGTH_LONG).show()
        }
        null
    }
}

/**
 * Gets the device's location. Tries getLastLocation first (instant on
 * emulators and when another app recently used GPS), then falls back to
 * getCurrentLocation for a fresh fix.
 */
@Suppress("MissingPermission")
private suspend fun getDeviceLocation(app: ScanMailerApp): Pair<Double, Double>? {
    val hasPermission = ContextCompat.checkSelfPermission(
        app, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return null

    val client = LocationServices.getFusedLocationProviderClient(app)

    // 1. Try cached / last-known location (instant)
    val lastLoc = suspendCancellableCoroutine { cont ->
        try {
            client.lastLocation
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
        } catch (_: SecurityException) { cont.resume(null) }
    }
    if (lastLoc != null) return Pair(lastLoc.latitude, lastLoc.longitude)

    // 2. Fallback: request a fresh fix (may take a few seconds)
    return suspendCancellableCoroutine { cont ->
        try {
            client.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { loc ->
                if (loc != null) cont.resume(Pair(loc.latitude, loc.longitude))
                else cont.resume(null)
            }.addOnFailureListener { cont.resume(null) }
        } catch (_: SecurityException) { cont.resume(null) }
    }
}

private fun launchScanner(
    activity: ComponentActivity,
    scanner: com.google.mlkit.vision.documentscanner.GmsDocumentScanner,
    launcher: androidx.activity.result.ActivityResultLauncher<IntentSenderRequest>
) {
    scanner.getStartScanIntent(activity)
        .addOnSuccessListener { intentSender ->
            launcher.launch(IntentSenderRequest.Builder(intentSender).build())
        }
        .addOnFailureListener {
            Toast.makeText(activity, "Scan failed. Please try again.", Toast.LENGTH_LONG).show()
        }
}
