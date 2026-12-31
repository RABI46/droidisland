package com.droidisland.app.island.quicktools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.droidisland.app.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import kotlin.coroutines.resume

private data class ParkingPoint(
    val latitude: Double,
    val longitude: Double,
)

private data class PinnedTicket(
    val uri: Uri,
    val mime: String,
)

private class LocalQuickToolFile(
    context: Context,
    name: String,
) {
    private val file = AtomicFile(File(context.noBackupFilesDir, name))

    private fun definitelyMissing(): Boolean {
        val base = file.baseFile
        return listOf(base, File(base.path + ".bak"), File(base.path + ".new")).all {
            Files.notExists(it.toPath(), LinkOption.NOFOLLOW_LINKS)
        }
    }

    fun <T> read(decode: (List<String>) -> T): Result<T?> =
        readQuickRecord(
            read = { file.readFully() },
            definitelyMissing = ::definitelyMissing,
            decode = { bytes -> decode(bytes.decodeToString(throwOnInvalidSequence = true).lines()) },
        )

    fun store(vararg fields: String): Boolean =
        runCatching {
            val output = file.startWrite()
            try {
                output.write(fields.joinToString("\n").encodeToByteArray())
                file.finishWrite(output)
            } catch (e: Exception) {
                file.failWrite(output)
                throw e
            }
            check(file.readFully().contentEquals(fields.joinToString("\n").encodeToByteArray()))
        }.isSuccess

    fun clear(): Boolean =
        runCatching {
            file.delete()
            definitelyMissing()
        }.getOrDefault(false)
}

private fun readParkingPoint(file: LocalQuickToolFile): Result<ParkingPoint?> =
    file.read { fields ->
        require(fields.size == 2)
        val lat = requireNotNull(fields[0].toDoubleOrNull())
        val lon = requireNotNull(fields[1].toDoubleOrNull())
        require(isParkingPoint(lat, lon))
        ParkingPoint(lat, lon)
    }

private fun hasLocation(
    context: Context,
    permission: String,
): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission") // Checked here and in the foreground permission callback.
private suspend fun currentParkingLocation(context: Context): Location? {
    val fine = hasLocation(context, Manifest.permission.ACCESS_FINE_LOCATION)
    if (!fine && !hasLocation(context, Manifest.permission.ACCESS_COARSE_LOCATION)) return null
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val candidates =
        buildList {
            if (fine) add(LocationManager.GPS_PROVIDER to 13_000L)
            add(LocationManager.NETWORK_PROVIDER to 7_000L)
        }
    for ((provider, limit) in candidates) {
        if (!runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)) continue
        val result =
            withTimeoutOrNull(limit) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    val signal = android.os.CancellationSignal()
                    continuation.invokeOnCancellation { signal.cancel() }
                    try {
                        LocationManagerCompat.getCurrentLocation(
                            manager,
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(context),
                        ) { location -> if (continuation.isActive) continuation.resume(location) }
                    } catch (_: SecurityException) {
                        if (continuation.isActive) continuation.resume(null)
                    } catch (_: IllegalArgumentException) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
        if (result != null &&
            SystemClock.elapsedRealtimeNanos() - result.elapsedRealtimeNanos in 0L..30_000_000_000L &&
            isParkingPoint(result.latitude, result.longitude)
        ) {
            return result
        }
    }
    return null
}

private fun openParkingRoute(
    context: Context,
    point: ParkingPoint,
): Boolean {
    val coords = "${point.latitude},${point.longitude}"
    val walking = Uri.parse("google.navigation:q=$coords&mode=w")
    val fallback =
        Uri
            .parse("https://www.google.com/maps/dir/")
            .buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("destination", coords)
            .appendQueryParameter("travelmode", "walking")
            .build()
    return listOf(walking, fallback).any { uri ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.isSuccess
    }
}

@Composable
internal fun QuickParkingCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(context) { LocalQuickToolFile(context, "island_quick_parking") }
    var record by remember(file) { mutableStateOf(readParkingPoint(file)) }
    val point = record.getOrNull()
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Int?>(null) }

    fun savePoint() {
        if (busy || record.isFailure) return
        val expected = record
        busy = true
        feedback = null
        scope.launch {
            try {
                val location = currentParkingLocation(context)
                if (location == null) {
                    feedback = R.string.quick_parking_no_location
                } else {
                    val current = readParkingPoint(file)
                    if (!sameReadableRecord(expected, current)) {
                        record = current
                        feedback = R.string.quick_parking_storage_error
                    } else if (file.store(location.latitude.toString(), location.longitude.toString())) {
                        record = Result.success(ParkingPoint(location.latitude, location.longitude))
                        feedback = R.string.quick_parking_saved
                    } else {
                        record = Result.failure(IllegalStateException("Parking write unconfirmed"))
                        feedback = R.string.quick_parking_storage_error
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    val requestLocation =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasLocation(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                hasLocation(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            ) {
                savePoint()
            } else {
                feedback = R.string.quick_parking_permission_needed
            }
        }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.quick_parking_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    feedback ?: when {
                        record.isFailure -> R.string.quick_record_read_error
                        busy -> R.string.quick_parking_searching
                        point != null -> R.string.quick_parking_saved
                        else -> R.string.quick_parking_help
                    },
                ),
            )
            if (record.isFailure) {
                TextButton(onClick = {
                    record = readParkingPoint(file)
                    feedback = null
                }) { Text(stringResource(R.string.quick_list_retry)) }
            }
            TextButton(
                enabled = !busy && record.isSuccess,
                onClick = {
                    if (hasLocation(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                        hasLocation(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                    ) {
                        savePoint()
                    } else {
                        requestLocation.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                },
            ) { Text(stringResource(R.string.quick_parking_save)) }
            point?.let { saved ->
                Row {
                    TextButton(onClick = {
                        if (!openParkingRoute(context, saved)) feedback = R.string.quick_parking_route_error
                    }) { Text(stringResource(R.string.quick_parking_route)) }
                    TextButton(enabled = !busy, onClick = {
                        val current = readParkingPoint(file)
                        if (!sameReadableRecord(record, current)) {
                            record = current
                            feedback = R.string.quick_parking_storage_error
                        } else if (file.clear()) {
                            record = Result.success(null)
                            feedback = null
                        } else {
                            record = Result.failure(IllegalStateException("Parking removal unconfirmed"))
                            feedback = R.string.quick_parking_storage_error
                        }
                    }) { Text(stringResource(R.string.quick_pin_remove)) }
                }
            }
        }
    }
}

private fun readTicket(file: LocalQuickToolFile): Result<PinnedTicket?> =
    file.read { fields ->
        require(fields.size == 2)
        val uri = Uri.parse(fields[0])
        val mime = fields[1]
        require(uri.scheme == "content" && ticketMimeAllowed(mime))
        PinnedTicket(uri, mime)
    }

private fun releaseTicket(
    context: Context,
    uri: Uri,
) {
    runCatching { context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

@Composable
internal fun QuickTicketCard() {
    val context = LocalContext.current
    val file = remember(context) { LocalQuickToolFile(context, "island_quick_ticket") }
    var record by remember(file) { mutableStateOf(readTicket(file)) }
    val ticket = record.getOrNull()
    var feedback by remember { mutableStateOf<Int?>(null) }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val current = readTicket(file)
            if (!sameReadableRecord(record, current)) {
                record = current
                feedback = R.string.quick_ticket_storage_error
                return@rememberLauncherForActivityResult
            }
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            if (uri.scheme != "content" || mime == null || !ticketMimeAllowed(mime) ||
                uri.toString().any { it == '\n' || it == '\r' }
            ) {
                feedback = R.string.quick_ticket_bad_type
                return@rememberLauncherForActivityResult
            }
            // Only undo a permission acquired here, never a pre-existing permission.
            val alreadyHeld = runCatching {
                context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            }.getOrDefault(true)
            val hasGrant =
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.isSuccess
            val previous = current.getOrNull()
            val normalizedMime = mime.trim().lowercase(java.util.Locale.ROOT)
            if (!hasGrant) {
                feedback = R.string.quick_ticket_access_error
            } else if (!file.store(uri.toString(), normalizedMime)) {
                val observed = readTicket(file).map { it?.uri?.toString() }
                if (shouldReleaseNewTicketGrant(alreadyHeld, previous?.uri?.toString(), uri.toString(), observed)) {
                    releaseTicket(context, uri)
                }
                record = Result.failure(IllegalStateException("Ticket write unconfirmed"))
                feedback = R.string.quick_ticket_storage_error
            } else {
                record = Result.success(PinnedTicket(uri, normalizedMime))
                if (previous != null && previous.uri != uri) releaseTicket(context, previous.uri)
                feedback = null
            }
        }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.quick_ticket_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(feedback ?: when {
                record.isFailure -> R.string.quick_record_read_error
                ticket != null -> R.string.quick_ticket_pinned
                else -> R.string.quick_ticket_help
            }))
            if (record.isFailure) {
                TextButton(onClick = {
                    record = readTicket(file)
                    feedback = null
                }) { Text(stringResource(R.string.quick_list_retry)) }
            }
            TextButton(enabled = record.isSuccess, onClick = { pick.launch(arrayOf("application/pdf", "image/*")) }) {
                Text(stringResource(if (ticket == null) R.string.quick_ticket_choose else R.string.quick_ticket_replace))
            }
            ticket?.let { pinned ->
                Row {
                    TextButton(onClick = {
                        val opened =
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW)
                                        .setDataAndType(pinned.uri, pinned.mime)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                )
                            }.isSuccess
                        feedback = if (opened) null else R.string.quick_ticket_open_error
                    }) { Text(stringResource(R.string.quick_ticket_open)) }
                    TextButton(onClick = {
                        val current = readTicket(file)
                        if (!sameReadableRecord(record, current)) {
                            record = current
                            feedback = R.string.quick_ticket_storage_error
                        } else if (file.clear()) {
                            releaseTicket(context, pinned.uri)
                            record = Result.success(null)
                            feedback = null
                        } else {
                            record = Result.failure(IllegalStateException("Ticket removal unconfirmed"))
                            feedback = R.string.quick_ticket_storage_error
                        }
                    }) { Text(stringResource(R.string.quick_pin_remove)) }
                }
            }
        }
    }
}
