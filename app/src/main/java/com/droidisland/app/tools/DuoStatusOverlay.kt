package com.droidisland.app.tools

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact iPhone Duo-style status indicator for the top-right corner when the system status bar is hidden:
 * - Top center: battery percentage integer
 * - Left & right split ring: battery progress (0..50% bottom-to-top left arc, 50..100% top-to-bottom right arc)
 * - Center: Wi-Fi 3-arc + dot icon
 * - Bottom arc: 4 circular dots representing cellular signal strength (0..4)
 */
@Composable
fun DuoStatusOverlay(
    sizeDp: Int = 34,
    showBatteryNumber: Boolean = true,
    showNetworkIcon: Boolean = true,
    showSignalDots: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scale = (sizeDp / 34f).coerceIn(0.6f, 1.8f)

    var batteryPct by remember { mutableIntStateOf(readBatteryPercent(context)) }
    var isCharging by remember { mutableStateOf(readIsCharging(context)) }
    var isWifiConnected by remember { mutableStateOf(readWifiConnected(context)) }
    var mobileDataLabel by remember { mutableStateOf(readMobileDataLabel(context)) }
    var signalBars by remember { mutableIntStateOf(readSignalBars(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                        if (level >= 0) {
                            batteryPct = ((level * 100f) / scale).toInt().coerceIn(0, 100)
                        }
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                    }
                    WifiManager.WIFI_STATE_CHANGED_ACTION,
                    ConnectivityManager.CONNECTIVITY_ACTION -> {
                        isWifiConnected = readWifiConnected(context)
                        mobileDataLabel = readMobileDataLabel(context)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            @Suppress("DEPRECATION")
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        context.registerReceiver(receiver, filter)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            isWifiConnected = readWifiConnected(context)
            mobileDataLabel = readMobileDataLabel(context)
            signalBars = readSignalBars(context)
            delay(3000L)
        }
    }

    val activeBatteryColor = when {
        isCharging -> Color(0xFF30D158)
        batteryPct <= 15 -> Color(0xFFFF453A)
        else -> Color.White
    }
    val trackColor = Color.White.copy(alpha = 0.28f)

    Box(
        modifier = modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val ringStroke = (2.6f * scale).dp.toPx()
            val ringInset = ringStroke / 2f + (1f * scale).dp.toPx()
            val arcSize = Size(w - ringInset * 2f, h - ringInset * 2f)
            val arcTopLeft = Offset(ringInset, ringInset)

            // Split battery ring:
            // Left arc: 126 deg -> 236 deg (sweep +110 deg) fills bottom-to-top for 0..50%
            // Right arc: 304 deg -> 54 deg (sweep +110 deg) fills top-to-bottom for 50..100%
            val leftStart = 126f
            val rightStart = 304f
            val arcSpan = 110f

            drawArc(
                color = trackColor,
                startAngle = leftStart,
                sweepAngle = arcSpan,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = ringStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = trackColor,
                startAngle = rightStart,
                sweepAngle = arcSpan,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = ringStroke, cap = StrokeCap.Round)
            )

            val p = (batteryPct / 100f).coerceIn(0f, 1f)
            val leftFrac = (p / 0.5f).coerceIn(0f, 1f)
            val rightFrac = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)

            if (leftFrac > 0.01f) {
                drawArc(
                    color = activeBatteryColor,
                    startAngle = leftStart,
                    sweepAngle = arcSpan * leftFrac,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                )
            }
            if (rightFrac > 0.01f) {
                drawArc(
                    color = activeBatteryColor,
                    startAngle = rightStart,
                    sweepAngle = arcSpan * rightFrac,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                )
            }

            // Center Wi-Fi symbol only when Wi-Fi is connected and enabled
            if (showNetworkIcon && isWifiConnected) {
                val wifiCy = cy + (2.8f * scale).dp.toPx()
                val wifiDotR = (1.25f * scale).dp.toPx()
                drawCircle(
                    color = Color.White,
                    radius = wifiDotR,
                    center = Offset(cx, wifiCy)
                )
                val wifiStroke = (1.45f * scale).dp.toPx()
                val r1 = (3.5f * scale).dp.toPx()
                val r2 = (6.2f * scale).dp.toPx()
                drawArc(
                    color = Color.White,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(cx - r1, wifiCy - r1),
                    size = Size(r1 * 2f, r1 * 2f),
                    style = Stroke(width = wifiStroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(cx - r2, wifiCy - r2),
                    size = Size(r2 * 2f, r2 * 2f),
                    style = Stroke(width = wifiStroke, cap = StrokeCap.Round)
                )
            }

            // Bottom 4 signal strength dots along the bottom arc
            if (showSignalDots) {
                val ringRadius = (w - ringInset * 2f) / 2f
                val dotRadius = (1.45f * scale).dp.toPx()
                val dotAngles = floatArrayOf(111f, 97f, 83f, 69f)
                for (i in dotAngles.indices) {
                    val rad = dotAngles[i] * (PI.toFloat() / 180f)
                    val dx = cx + ringRadius * cos(rad)
                    val dy = cy + ringRadius * sin(rad)
                    drawCircle(
                        color = if (i < signalBars) Color.White else trackColor,
                        radius = dotRadius,
                        center = Offset(dx, dy)
                    )
                }
            }
        }

        if (showNetworkIcon && !isWifiConnected && mobileDataLabel != null) {
            Text(
                text = mobileDataLabel!!,
                color = Color.White,
                fontSize = (8.5f * scale).sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = (9f * scale).sp,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (0.5f * scale).dp)
            )
        }

        if (showBatteryNumber) {
            Text(
                text = "$batteryPct",
                color = Color.White,
                fontSize = (9.5f * scale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (10f * scale).sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-1.5f * scale).dp)
            )
        }
    }
}

private fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return if (pct in 0..100) pct else 100
}

private fun readIsCharging(context: Context): Boolean {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    return bm?.isCharging == true
}

private fun readWifiConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

private fun readMobileDataLabel(context: Context): String? {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return null
    if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return null

    val netType = runCatching {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            tm?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
        } else {
            @Suppress("DEPRECATION")
            tm?.networkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
        }
    }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)

    return when (netType) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G"
        TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA -> "H+"
        TelephonyManager.NETWORK_TYPE_UMTS,
        TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A,
        TelephonyManager.NETWORK_TYPE_EVDO_B,
        TelephonyManager.NETWORK_TYPE_EHRPD -> "3G"
        TelephonyManager.NETWORK_TYPE_EDGE -> "E"
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_GSM -> "2G"
        else -> "4G"
    }
}

private fun readSignalBars(context: Context): Int {
    return runCatching {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val level = tm.signalStrength?.level ?: 0
            level.coerceIn(0, 4)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (hasPerm) 3 else 0
        }
    }.getOrDefault(0)
}
