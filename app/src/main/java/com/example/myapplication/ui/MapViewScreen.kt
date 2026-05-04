package com.example.myapplication.ui

import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.myapplication.data.ScanEntity
import com.example.myapplication.util.thumbnailFileFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Map View Screen — powered by osmdroid (OpenStreetMap, free, no API key)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapViewScreen(
    scans: List<ScanEntity>,
    scanTagNames: Map<Long, List<String>>,
    onScanClick: (ScanEntity) -> Unit,
    onEmailClick: (ScanEntity) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    // Configure osmdroid user-agent (required by OSM tile usage policy)
    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    // Bottom sheet state
    var selectedScans by remember { mutableStateOf<List<ScanEntity>>(emptyList()) }
    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    // Scans that actually have GPS data
    val locatedScans = remember(scans) {
        scans.filter { it.latitude != null && it.longitude != null }
    }

    // Simple grid-based clustering: group scans within ~200m of each other
    val clusters = remember(locatedScans) {
        clusterScans(locatedScans)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan Map") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                )
            )
        }
    ) { padding ->
        if (locatedScans.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.LocationOff,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No scan locations yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "New scans will appear here automatically",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            val lifecycleOwner = LocalLifecycleOwner.current
            val mapView = remember {
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(
                        org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER
                    )
                    minZoomLevel = 3.0
                    maxZoomLevel = 18.0
                }
            }

            // osmdroid requires onResume/onPause for tile loading
            LaunchedEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> mapView.onResume()
                        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
            }

            // Update markers when cluster data changes
            LaunchedEffect(clusters) {
                mapView.overlays.clear()

                clusters.forEach { cluster ->
                    val marker = Marker(mapView)
                    marker.position = GeoPoint(cluster.latitude, cluster.longitude)
                    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

                    if (cluster.scans.size == 1) {
                        val scan = cluster.scans.first()
                        val thumbFile = thumbnailFileFor(context, scan.fileName)
                        if (thumbFile.exists()) {
                            val bmp = BitmapFactory.decodeFile(thumbFile.absolutePath)
                            if (bmp != null) {
                                val scaled = android.graphics.Bitmap.createScaledBitmap(bmp, 80, 80, true)
                                marker.icon = BitmapDrawable(context.resources, scaled)
                            }
                        }
                        marker.title = scan.displayName
                    } else {
                        marker.title = "${cluster.scans.size} scans"
                    }

                    marker.setOnMarkerClickListener { _, _ ->
                        selectedScans = cluster.scans
                        showBottomSheet = true
                        true
                    }

                    mapView.overlays.add(marker)
                }

                if (clusters.isNotEmpty()) {
                    val points = clusters.map { GeoPoint(it.latitude, it.longitude) }
                    val boundingBox = BoundingBox.fromGeoPoints(ArrayList(points))
                    mapView.post {
                        mapView.zoomToBoundingBox(boundingBox, true, 120)
                        if (mapView.zoomLevelDouble > 16.0) {
                            mapView.controller.setZoom(16.0)
                        }
                    }
                }

                mapView.invalidate()
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                factory = { mapView }
            )
        }
    }

    // -- Bottom sheet with scan list --
    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showBottomSheet = false
                selectedScans = emptyList()
            },
            sheetState = sheetState
        ) {
            Text(
                text = "${selectedScans.size} scan${if (selectedScans.size > 1) "s" else ""} here",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(selectedScans, key = { it.id }) { scan ->
                    BottomSheetScanCard(
                        scan = scan,
                        tagNames = scanTagNames[scan.id] ?: emptyList(),
                        onTap = {
                            showBottomSheet = false
                            onScanClick(scan)
                        },
                        onEmail = {
                            showBottomSheet = false
                            onEmailClick(scan)
                        }
                    )
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Simple grid-based clustering
// ---------------------------------------------------------------------------

private data class ScanCluster(
    val latitude: Double,
    val longitude: Double,
    val scans: List<ScanEntity>
)

/**
 * Groups scans into clusters based on grid cells (~200m at the equator).
 * Scans in the same cell become one cluster at their centroid.
 */
private fun clusterScans(scans: List<ScanEntity>): List<ScanCluster> {
    // ~0.002 degrees ≈ 200m at the equator
    val gridSize = 0.002

    return scans
        .groupBy { scan ->
            val latKey = ((scan.latitude ?: 0.0) / gridSize).toLong()
            val lngKey = ((scan.longitude ?: 0.0) / gridSize).toLong()
            Pair(latKey, lngKey)
        }
        .map { (_, group) ->
            val avgLat = group.mapNotNull { it.latitude }.average()
            val avgLng = group.mapNotNull { it.longitude }.average()
            ScanCluster(avgLat, avgLng, group)
        }
}

// ---------------------------------------------------------------------------
// Bottom sheet scan card
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BottomSheetScanCard(
    scan: ScanEntity,
    tagNames: List<String>,
    onTap: () -> Unit,
    onEmail: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SheetThumbnail(
                pdfFileName = scan.fileName,
                modifier = Modifier
                    .width(48.dp)
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(6.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scan.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateFormat.format(Date(scan.createdAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tagNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        tagNames.forEach { tag ->
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.tertiaryContainer,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            IconButton(onClick = onEmail) {
                Icon(
                    Icons.Default.Email,
                    contentDescription = "Email this scan",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Thumbnail helper for bottom sheet cards
// ---------------------------------------------------------------------------

@Composable
private fun SheetThumbnail(pdfFileName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(pdfFileName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(pdfFileName) {
        withContext(Dispatchers.IO) {
            val file = thumbnailFileFor(context, pdfFileName)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.let {
                    bitmap = it.asImageBitmap()
                }
            }
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = "Scan",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                RoundedCornerShape(6.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Description,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    }
}
