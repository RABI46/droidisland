package com.droidisland.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors

/** Never report a platform write as confirmed merely because it did not throw. */
internal fun confirmSettingsWrite(
    directWrite: () -> Boolean,
    fallbackWrite: () -> Boolean,
    readBackMatches: () -> Boolean,
): Boolean {
    fun attempt(write: () -> Boolean): Boolean = runCatching { write() && readBackMatches() }.getOrDefault(false)
    return attempt(directWrite) || attempt(fallbackWrite)
}

/** Clock may be deliberately left visible by Duo. Match complete slot names only. */
internal fun statusBarBlacklistIndicatesHidden(blacklist: String?): Boolean {
    val slots =
        blacklist
            .orEmpty()
            .split(',')
            .map(String::trim)
            .toSet()
    return "battery" in slots && "wifi" in slots && ("clock" in slots || "notification_icons" in slots)
}

/** A successful null blacklist means no custom blacklist; a failed read means unknown. */
internal fun observeStatusBarHidden(readBlacklist: () -> String?): Boolean? =
    runCatching { statusBarBlacklistIndicatesHidden(readBlacklist()) }.getOrNull()

/** Never take a new restoration snapshot from an unavailable observation. */
internal fun statusBarWriteMayProceed(observed: Boolean?, backupPending: Boolean): Boolean =
    observed != null || backupPending

object ShizukuHelper {
    private const val TAG = "ShizukuHelper"
    const val SHIZUKU_PERMISSION_REQUEST_CODE = 4001
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private const val ICON_BLACKLIST_FULL = "no_calling,call_strength,alarm_clock,rotate,headset,data_saver,ime,sync_failing,sync_active,nfc,tty,speakerphone,cdma_eri,data_connection,phone_evdo_signal,phone_signal,secure,managed_profile,connected_display,vpn,bluetooth,nothing_earphone,camera,microphone,location,status_bar_mute,volume,zen,screen_record,cast,network_speed,ethernet,satellite,wifi,hotspot,vowifi,volte,vonr,stacked_mobile,mobile,airplane,battery,sensors_off,cell,ims_volte,wifi_calling,battery_saver,power_saver,clock,time,mute,vibrate,bt,bluetooth_connected,bluetooth_battery,bt_battery,bt_connected,hearing_aid,bluetooth_hearing_aid,headphone,earphone,earphones,alarm,dnd,do_not_disturb,nfc_on,gps,eye_protect,notification,notifications,notification_icons,notification_badge,notification_badges,badges,more_notifications,app_badge,app_icon,new_message,message,mail,sms"

    fun isShizukuInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (_: Throwable) {
            false
        }

    fun isShizukuAvailable(): Boolean =
        try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

    fun hasShizukuPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return try {
            if (Shizuku.isPreV11()) {
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun hasWriteSecureSettings(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun requestShizukuPermission(): Boolean =
        try {
            if (isShizukuAvailable() && !hasShizukuPermission()) {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                true
            } else {
                false
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to request Shizuku permission (${e.javaClass.simpleName})")
            false
        }

    internal fun readSecureSettingsGrantState(context: Context): SecureSettingsGrantState {
        val available = isShizukuAvailable()
        return SecureSettingsGrantState(
            directGranted = hasWriteSecureSettings(context),
            shizukuAvailable = available,
            shizukuGranted = available && hasShizukuPermission(),
        )
    }

    /** Called only by the explicit grant button, never by lifecycle refresh. */
    internal fun grantOwnWriteSecureSettingsFromUserAction(
        context: Context,
        onResult: (Boolean) -> Unit,
    ) {
        val app = context.applicationContext
        executor.execute {
            val success =
                confirmUserRequestedSecureSettingsGrant(
                    readState = { readSecureSettingsGrantState(app) },
                    grant = {
                        isShellPackageName(app.packageName) && executeSync(
                            LiteralShellCommand.of("pm", "grant", app.packageName, "android.permission.WRITE_SECURE_SETTINGS"),
                        )
                    },
                )
            mainHandler.post { onResult(success && hasWriteSecureSettings(app)) }
        }
    }

    internal fun executeAsync(
        command: LiteralShellCommand,
        onResult: ((Boolean) -> Unit)? = null,
    ) {
        executor.execute {
            val success = executeSync(command)
            if (onResult != null) {
                mainHandler.post { onResult(success) }
            }
        }
    }

    /** Recheck a queued feature command before dispatch; an already running shell command cannot be recalled. */
    internal fun executeAsyncIf(command: LiteralShellCommand, canExecute: () -> Boolean) {
        executor.execute {
            if (runCatching(canExecute).getOrDefault(false)) executeSync(command)
        }
    }

    /** Serialize writes with the existing shell executor, and report only a verified result on main. */
    internal fun executeVerifiedSettingWrite(
        directWrite: () -> Boolean,
        fallbackCommand: LiteralShellCommand?,
        readBackMatches: () -> Boolean,
        beforeWrite: () -> Boolean = { true },
        onResult: (Boolean) -> Unit,
    ) {
        executor.execute {
            val confirmed = confirmSettingsWrite(
                { beforeWrite() && directWrite() },
                { beforeWrite() && fallbackCommand?.let(::executeSync) == true },
                readBackMatches,
            )
            mainHandler.post { onResult(confirmed) }
        }
    }

    private fun executeSync(command: LiteralShellCommand): Boolean {
        if (!isShizukuAvailable() || !hasShizukuPermission()) {
            Log.w(TAG, "Shell command refused: Shizuku is not available or not authorised")
            return false
        }
        return runShellCommand(command)
    }

    private fun executeWithOutputSync(command: LiteralShellCommand): String? {
        if (isShizukuAvailable() && hasShizukuPermission()) {
            try {
                val method =
                    Shizuku::class.java.getDeclaredMethod(
                        "newProcess",
                        Array<String>::class.java,
                        Array<String>::class.java,
                        String::class.java,
                    )
                method.isAccessible = true
                val process = method.invoke(null, arrayOf("sh", "-c", command.script), null, null) as java.lang.Process
                val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
                return if (process.waitFor() == 0) output.trim() else null
            } catch (e: Throwable) {
                Log.e(TAG, "Shizuku read failed (${e.javaClass.simpleName})")
            }
        }
        return null
    }

    private const val PREFS_NAME = "shizuku_statusbar_backup_prefs"
    private const val KEY_SAVED_ICON_BLACKLIST = "saved_icon_blacklist"
    private const val KEY_HAD_CUSTOM_BLACKLIST = "had_custom_blacklist"
    private const val KEY_SAVED_POLICY_CONTROL = "saved_policy_control"
    private const val KEY_SAVED_BATTERY_PERCENT = "saved_battery_percent"
    private const val KEY_BACKUP_PENDING = "status_bar_backup_pending"

    fun isSystemStatusBarIconsHidden(context: Context): Boolean? =
        observeStatusBarHidden { Settings.Secure.getString(context.contentResolver, "icon_blacklist") }

    fun setSystemStatusBarIconsHidden(
        context: Context,
        hidden: Boolean,
        keepClockVisible: Boolean = false,
        onResult: ((Boolean) -> Unit)? = null,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        executor.execute {
            if (!hasWriteSecureSettings(context) && !hasShizukuPermission()) {
                mainHandler.post { onResult?.invoke(false) }
                return@execute
            }
            val backupPending = prefs.getBoolean(KEY_BACKUP_PENDING, false)
            val directBlacklist = runCatching { Settings.Secure.getString(context.contentResolver, "icon_blacklist") }
            // Preserve the existing authorized shell snapshot fallback for a new hide.
            // A successful shell "null" is absence; a failed shell read is not.
            val shellBlacklist = if (hidden && !backupPending && directBlacklist.isFailure) {
                executeWithOutputSync(LiteralShellCommand.of("settings", "get", "secure", "icon_blacklist"))
            } else null
            val observed = when {
                directBlacklist.isSuccess -> statusBarBlacklistIndicatesHidden(directBlacklist.getOrNull())
                shellBlacklist != null -> statusBarBlacklistIndicatesHidden(shellBlacklist.takeUnless { it == "null" })
                else -> null
            }
            if (!statusBarWriteMayProceed(observed, backupPending)) {
                mainHandler.post { onResult?.invoke(false) }
                return@execute
            }
            val wasAlreadyHidden = observed == true || backupPending
            var directSuccess = false

            // Dynamically fetch any device-specific status bar icon slot names from SystemUI
            val dynamicSlots =
                if (hidden) {
                    val rawSlots = executeWithOutputSync(LiteralShellCommand.of("cmd", "statusbar", "get-status-icons")) ?: ""
                    val regex = Regex("\\(([^)]+)\\)")
                    regex
                        .findAll(rawSlots)
                        .map { it.groupValues[1].trim() }
                        .filter { it.isNotEmpty() }
                        .toList()
                } else {
                    emptyList()
                }

            val baseSlots =
                if (keepClockVisible) {
                    ICON_BLACKLIST_FULL.split(",").filterNot { it == "clock" || it == "time" }
                } else {
                    ICON_BLACKLIST_FULL.split(",")
                }
            val filteredDynamic =
                if (keepClockVisible) {
                    dynamicSlots.filterNot { it == "clock" || it == "time" }
                } else {
                    dynamicSlots
                }
            val fullBlacklistString =
                (baseSlots + filteredDynamic)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(",")

            if (hidden && !wasAlreadyHidden) {
                // Snapshot existing icon_blacklist, policy_control, and battery percent BEFORE overwriting
                // so we only restore the icons that were actually used before hiding
                val currentBl = if (directBlacklist.isSuccess) directBlacklist.getOrNull()
                    else shellBlacklist?.takeUnless { it == "null" }

                if (currentBl != fullBlacklistString && currentBl != ICON_BLACKLIST_FULL) {
                    val editor = prefs.edit()
                    if (!currentBl.isNullOrBlank()) {
                        editor.putBoolean(KEY_HAD_CUSTOM_BLACKLIST, true)
                        editor.putString(KEY_SAVED_ICON_BLACKLIST, currentBl)
                    } else {
                        editor.putBoolean(KEY_HAD_CUSTOM_BLACKLIST, false)
                        editor.remove(KEY_SAVED_ICON_BLACKLIST)
                    }
                    val currentPolicy =
                        try {
                            Settings.Global.getString(context.contentResolver, "policy_control")
                        } catch (_: Throwable) {
                            null
                        }
                    if (!currentPolicy.isNullOrBlank() && currentPolicy != "immersive.status=*") {
                        editor.putString(KEY_SAVED_POLICY_CONTROL, currentPolicy)
                    } else {
                        editor.remove(KEY_SAVED_POLICY_CONTROL)
                    }
                    val currentBatteryPct =
                        try {
                            Settings.System.getString(context.contentResolver, "status_bar_show_battery_percent")
                        } catch (_: Throwable) {
                            null
                        } ?: executeWithOutputSync(LiteralShellCommand.of("settings", "get", "system", "status_bar_show_battery_percent"))?.takeIf { it != "null" }
                    if (!currentBatteryPct.isNullOrBlank()) {
                        editor.putString(KEY_SAVED_BATTERY_PERCENT, currentBatteryPct)
                    } else {
                        editor.remove(KEY_SAVED_BATTERY_PERCENT)
                    }
                    // Keep the original snapshot even if a multi-setting write only partly succeeds.
                    editor.putBoolean(KEY_BACKUP_PENDING, true).apply()
                }
            }

            val hadCustomBlacklist = prefs.getBoolean(KEY_HAD_CUSTOM_BLACKLIST, false)
            val savedBlacklist = prefs.getString(KEY_SAVED_ICON_BLACKLIST, null)
            val savedPolicyControl = prefs.getString(KEY_SAVED_POLICY_CONTROL, null)
            val savedBatteryPercent = prefs.getString(KEY_SAVED_BATTERY_PERCENT, "1") ?: "1"

            val expectedBlacklist = if (hidden) fullBlacklistString else savedBlacklist?.takeIf { hadCustomBlacklist && it.isNotBlank() }
            val expectedPolicy = if (hidden && !keepClockVisible) "immersive.status=*" else savedPolicyControl?.takeIf { it.isNotBlank() }
            val expectedBattery = if (hidden) "0" else savedBatteryPercent
            val expectedNotification = if (hidden) "0" else "1"

            // NUL cannot be represented in shell argv. Do not write a partial restoration.
            if (listOfNotNull(expectedBlacklist, expectedPolicy, expectedBattery).any { '\u0000' in it }) {
                Log.w(TAG, "Status bar update rejected: invalid saved setting")
                mainHandler.post { onResult?.invoke(false) }
                return@execute
            }

            fun readBackMatches(): Boolean =
                runCatching {
                    val resolver = context.contentResolver
                    Settings.Secure.getString(resolver, "icon_blacklist") == expectedBlacklist &&
                        Settings.Global.getString(resolver, "policy_control") == expectedPolicy &&
                        Settings.System.getString(resolver, "status_bar_show_battery_percent") == expectedBattery &&
                        Settings.Secure.getString(resolver, "status_bar_show_notification_icon") == expectedNotification &&
                        Settings.Secure.getString(resolver, "show_notification_icon") == expectedNotification
                }.getOrDefault(false)

            // Try the same pre-existing direct writes; require platform results, not just absence of exceptions.
            if (hasWriteSecureSettings(context)) {
                directSuccess =
                    runCatching {
                        val resolver = context.contentResolver
                        val outcomes =
                            listOf(
                                Settings.Secure.putString(resolver, "icon_blacklist", expectedBlacklist),
                                Settings.Global.putString(resolver, "policy_control", expectedPolicy),
                                Settings.Secure.putString(resolver, "status_bar_show_notification_icon", expectedNotification),
                                Settings.Secure.putString(resolver, "show_notification_icon", expectedNotification),
                                Settings.System.putString(resolver, "status_bar_show_battery_percent", expectedBattery),
                            )
                        outcomes.all { it }
                    }.getOrDefault(false)
            }

            // Run Shizuku shell commands including `cmd statusbar send-disable-flag` which hides
            // the entire status bar system-icons area (including the battery icon & percentage),
            // clock, and notification icons at the StatusBarManagerService level
            fun settingCommand(namespace: String, key: String, value: String?): LiteralShellCommand =
                if (value == null) {
                    LiteralShellCommand.of("settings", "delete", namespace, key)
                } else {
                    LiteralShellCommand.of("settings", "put", namespace, key, value)
                }

            val disableCommand =
                if (!hidden) {
                    LiteralShellCommand.of("cmd", "statusbar", "send-disable-flag", "none")
                } else if (keepClockVisible) {
                    LiteralShellCommand.of("cmd", "statusbar", "send-disable-flag", "system-icons", "notification-icons")
                } else {
                    LiteralShellCommand.of("cmd", "statusbar", "send-disable-flag", "system-icons", "clock", "notification-icons")
                }
            val commands = listOf(
                disableCommand,
                settingCommand("secure", "icon_blacklist", expectedBlacklist),
                settingCommand("system", "status_bar_show_battery_percent", expectedBattery),
                settingCommand("global", "policy_control", expectedPolicy),
                settingCommand("secure", "status_bar_show_notification_icon", expectedNotification),
                settingCommand("secure", "show_notification_icon", expectedNotification),
            )

            val shellAvailable = isShizukuAvailable() && hasShizukuPermission()
            val shellSuccess =
                if (shellAvailable) {
                    commands.map(::runShellCommand).all { it }
                } else {
                    false
                }
            // When the existing statusbar shell route is in use, its command results also matter.
            val success = (if (shellAvailable) shellSuccess else directSuccess) && readBackMatches()
            if (success && !hidden) {
                prefs.edit().remove(KEY_BACKUP_PENDING).apply()
            }
            // A confirmed request is not a permanent observation. The legacy Boolean
            // preference is intentionally no longer read or updated.

            mainHandler.post { onResult?.invoke(success) }
        }
    }

    private fun runShellCommand(command: LiteralShellCommand): Boolean =
        try {
            val method =
                Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java,
                )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", command.script), null, null) as java.lang.Process
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                Log.e(TAG, "Shizuku command failed (exit $exitCode)")
            }
            exitCode == 0
        } catch (e: Throwable) {
            Log.e(TAG, "Shizuku command failed (${e.javaClass.simpleName})")
            false
        }

    fun getShizukuLaunchIntent(context: Context): Intent? {
        val pm = context.packageManager
        return pm.getLaunchIntentForPackage("moe.shizuku.privileged.api")
    }

    fun openShizukuOrStore(context: Context) {
        val launchIntent = getShizukuLaunchIntent(context)
        if (launchIntent != null) {
            context.startActivity(launchIntent)
        } else {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            } catch (_: Exception) {
            }
        }
    }
}
