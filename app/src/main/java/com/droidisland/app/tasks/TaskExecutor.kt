package com.droidisland.app.tasks

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.droidisland.app.R
import com.droidisland.app.island.IslandStateManager
import com.droidisland.app.model.NotificationInfo
import com.droidisland.app.permissions.PermissionHelper
import com.droidisland.app.service.AccessibilityCommand
import com.droidisland.app.service.AccessibilityDispatchResult
import com.droidisland.app.service.accessibilityActions
import com.droidisland.app.service.notificationListenerRequests
import com.droidisland.app.service.MediaCommand
import com.droidisland.app.service.MediaDispatchResult
import com.droidisland.app.service.MediaTransportGateway
import com.droidisland.app.util.TASK_PROGRESS_PUBLICATION_EXTRA
import com.droidisland.app.util.ordinaryTaskNotificationIdentity
import com.droidisland.app.util.taskProgressIdentity
import com.droidisland.app.util.taskProgressKeyFromNative
import com.droidisland.app.tools.BrightnessRequestOutcome
import com.droidisland.app.tools.DirectBrightnessRequest
import com.droidisland.app.tools.MediaVolumeRequestOutcome
import com.droidisland.app.tools.SystemToolsManager
import com.droidisland.app.util.NotificationRemovalScope
import com.droidisland.app.util.notificationRemovalScope
import com.droidisland.app.util.openMobileDataPanel
import com.droidisland.app.util.openWifiPanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal enum class TaskActionOutcome {
    CONFIRMED,
    UNVERIFIED,
    MANUAL_REQUIRED,
    FAILED,
}

/** A successful Settings launch is a handoff, never confirmation of a state change. */
internal fun settingsHandoffOutcome(launch: () -> Boolean): TaskActionOutcome =
    try {
        if (launch()) TaskActionOutcome.MANUAL_REQUIRED else TaskActionOutcome.FAILED
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        TaskActionOutcome.FAILED
    }

/** A platform acceptance alone is not evidence that the final setting changed. */
internal fun controlOutcome(
    accepted: Boolean,
    matchesRequestedState: Boolean?,
): TaskActionOutcome =
    when {
        !accepted -> TaskActionOutcome.FAILED
        matchesRequestedState == true -> TaskActionOutcome.CONFIRMED
        else -> TaskActionOutcome.UNVERIFIED
    }

/** A known rejection is a failure, even when accepted commands have no observable read-back. */
internal fun requestedTaskEffect(attempt: () -> Boolean): TaskActionOutcome =
    try {
        controlOutcome(attempt(), matchesRequestedState = null)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: GlobalVariableReadException) {
        throw failure
    } catch (_: Exception) {
        TaskActionOutcome.FAILED
    }

/** Match every independently tracked progress entry, never just the current front card. */
internal fun taskProgressRemovalPredicate(
    scope: NotificationRemovalScope,
    target: String,
): (NotificationInfo) -> Boolean {
    val query = target.trim().lowercase()
    return { progress ->
        when (scope) {
            NotificationRemovalScope.ALL -> true
            NotificationRemovalScope.INVALID_TARGET -> false
            NotificationRemovalScope.MATCHING ->
                query.isNotEmpty() && (
                    progress.key.lowercase().contains(query) ||
                        progress.title.lowercase().contains(query) ||
                        progress.text.lowercase().contains(query) ||
                        progress.appName.lowercase().contains(query)
                )
        }
    }
}

private val TaskAction.writesVariable: Boolean
    get() =
        when (this) {
            is TaskAction.SetVariable -> true
            is TaskAction.AddToVariable -> true
            is TaskAction.MathOperation -> true
            else -> false
        }

/** Retain the most important unresolved action across repeats and nested shortcuts. */
internal class TaskRunReport {
    var unresolved: Pair<TaskAction, TaskActionOutcome>? = null
        private set
    val canConfirm: Boolean get() = unresolved == null

    /** True when dependent actions cannot safely continue. */
    fun record(
        action: TaskAction,
        outcome: TaskActionOutcome,
    ): Boolean {
        val mustStop =
            outcome == TaskActionOutcome.MANUAL_REQUIRED ||
                ((action.requiresManualSettings || action.writesVariable) && outcome == TaskActionOutcome.FAILED)
        val previous = unresolved?.second
        if (mustStop || (
                outcome != TaskActionOutcome.CONFIRMED &&
                    (previous == null || (previous == TaskActionOutcome.UNVERIFIED && outcome == TaskActionOutcome.FAILED))
            )
        ) {
            unresolved = action to outcome
        }
        return mustStop
    }
}

object TaskExecutor {
    private class StopShortcutSignal : Exception()

    // Unlike an explicit StopShortcut, these failures stop the entire invocation.
    private class AbortInvocationSignal : Exception()

    internal data class Simulation(
        val actions: List<TaskAction>,
        val truncated: Boolean,
        val malformedRepeat: Boolean = false,
        val failedAction: TaskAction? = null,
        val globalReadFailed: Boolean = false,
    )

    private class TraversalLimit : Exception()

    private class RunState(
        private val readGlobalVariable: (String) -> String,
        private val writeGlobalVariable: (String, () -> String) -> Boolean,
        val shortcuts: () -> List<TaskShortcut>,
        val preview: MutableList<TaskAction>? = null,
    ) {
        private var traversalSteps = 0
        val report = TaskRunReport()
        var malformedRepeat = false
            private set
        var globalReadFailed = false
            private set

        fun getGlobalVariable(name: String): String =
            try {
                readGlobalVariable(name)
            } catch (failure: GlobalVariableReadException) {
                globalReadFailed = true
                throw failure
            }

        fun mutateGlobalVariable(name: String, resolve: () -> String): Boolean =
            try {
                writeGlobalVariable(name, resolve)
            } catch (failure: GlobalVariableReadException) {
                globalReadFailed = true
                throw failure
            }

        fun invalidRepeatBoundary(action: TaskAction) {
            malformedRepeat = true
            report.record(action, TaskActionOutcome.FAILED)
        }

        // Count block entries too: even loops with empty bodies consume the shared budget.
        suspend fun traverse() {
            currentCoroutineContext().ensureActive()
            val limit = if (preview != null) 512 else 10_000
            if (++traversalSteps > limit) throw TraversalLimit()
        }

        fun recordPreviewAction(action: TaskAction) {
            preview?.let {
                if (it.size >= 100) throw TraversalLimit()
                it += action
            }
        }
    }

    /** The interpreter uses copies of global variables and skips every Android side effect. */
    internal suspend fun simulate(
        actions: List<TaskAction>,
        shortcuts: List<TaskShortcut>,
        globals: Map<String, String>,
    ): Simulation {
        val variables = globals.toMutableMap()
        return simulate(
            actions,
            shortcuts,
            readGlobalVariable = { variables[it] ?: "0" },
            mutateGlobalVariable = { key, resolve ->
                variables[key] = resolve()
                true
            },
        )
    }

    /** Preview uses the same interpreter; callers supply an isolated variable backend. */
    internal suspend fun simulate(
        actions: List<TaskAction>,
        shortcuts: List<TaskShortcut>,
        readGlobalVariable: (String) -> String,
        mutateGlobalVariable: (String, () -> String) -> Boolean,
    ): Simulation {
        val trace = mutableListOf<TaskAction>()
        val runState = RunState(readGlobalVariable, mutateGlobalVariable, { shortcuts }, trace)
        var truncated = false
        try {
            executeBlockRange(null, runState, mutableMapOf(), actions, 0, actions.size)
        } catch (_: StopShortcutSignal) {
        } catch (_: AbortInvocationSignal) {
        } catch (_: GlobalVariableReadException) {
        } catch (_: TraversalLimit) {
            truncated = true
        }
        return Simulation(
            trace,
            truncated,
            runState.malformedRepeat,
            runState.report.unresolved?.takeIf {
                it.second == TaskActionOutcome.FAILED &&
                    it.first !is TaskAction.RepeatStart && it.first !is TaskAction.RepeatEnd
            }?.first,
            runState.globalReadFailed,
        )
    }

    // A direct tap starts an application-owned shortcut, even if its UI is immediately closed.
    private val manualScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    internal fun execute(
        context: Context,
        shortcut: TaskShortcut,
    ): Deferred<TaskInvocationOutcome> = executeIn(manualScope, context, shortcut)

    /** Lifecycle-bound producers supply their own parent; no detached child scope is created. */
    internal fun executeIn(
        owner: CoroutineScope,
        context: Context,
        shortcut: TaskShortcut,
    ): Deferred<TaskInvocationOutcome> {
        val appContext = context.applicationContext
        return launchTaskInvocation(
            owner,
            run = { withContext(Dispatchers.Default) { runInvocation(appContext, shortcut) } },
            publish = { outcome -> withContext(Dispatchers.Main) { presentOutcome(appContext, shortcut, outcome) } },
        )
    }

    private suspend fun runInvocation(context: Context, shortcut: TaskShortcut): TaskInvocationOutcome {
        if (shortcut.invalidSourceJson != null) return TaskInvocationOutcome.InvalidShortcut
        val repository = TasksRepository.getInstance(context)
        delay(100L)
        val runState = RunState(repository::getGlobalVariable, repository::mutateGlobalVariable, { repository.shortcuts.value })
        var end = TaskInvocationEnd.COMPLETED
        try {
            executeBlockRange(
                context = context,
                runState = runState,
                localVars = mutableMapOf(),
                actions = shortcut.actions,
                startIndex = 0,
                endIndex = shortcut.actions.size,
            )
        } catch (_: StopShortcutSignal) {
            end = TaskInvocationEnd.STOP_REQUESTED
        } catch (_: AbortInvocationSignal) {
            end = TaskInvocationEnd.ABORTED
        } catch (_: GlobalVariableReadException) {
            // Storage read failure: no subsequent action may consume a default value.
            return TaskInvocationOutcome.GlobalReadFailed
        } catch (_: TraversalLimit) {
            return TaskInvocationOutcome.TraversalLimitReached
        }
        if (runState.globalReadFailed) return TaskInvocationOutcome.GlobalReadFailed
        return TaskInvocationOutcome.Finished(end, runState.report.unresolved, runState.malformedRepeat)
    }

    private fun presentOutcome(context: Context, shortcut: TaskShortcut, outcome: TaskInvocationOutcome) {
        when (outcome) {
            TaskInvocationOutcome.InvalidShortcut -> Unit
            TaskInvocationOutcome.GlobalReadFailed ->
                Toast.makeText(context, R.string.task_global_read_failed, Toast.LENGTH_LONG).show()
            TaskInvocationOutcome.TraversalLimitReached ->
                Toast.makeText(context, R.string.task_execution_limit, Toast.LENGTH_LONG).show()
            TaskInvocationOutcome.UnexpectedFailure ->
                Toast.makeText(
                    context,
                    context.getString(R.string.task_control_failed, shortcut.name),
                    Toast.LENGTH_LONG,
                ).show()
            is TaskInvocationOutcome.Finished -> {
                if (outcome.malformedRepeat) {
                    Toast.makeText(context, R.string.task_repeat_skipped, Toast.LENGTH_LONG).show()
                }
                if (outcome.canConfirm) {
                    if (shortcut.showInBubble) IslandStateManager.triggerTaskConfirmation(shortcut.iconName, shortcut.name)
                    return
                }
                val (action, actionOutcome) = outcome.unresolved ?: return
                if (action !is TaskAction.RepeatStart && action !is TaskAction.RepeatEnd &&
                    (shortcut.showInBubble || actionOutcome == TaskActionOutcome.MANUAL_REQUIRED ||
                        action.requiresManualSettings || action.writesVariable)
                ) {
                    val message = when (actionOutcome) {
                        TaskActionOutcome.MANUAL_REQUIRED -> R.string.task_control_manual_required
                        TaskActionOutcome.FAILED -> R.string.task_control_failed
                        TaskActionOutcome.UNVERIFIED -> R.string.task_control_requested
                        TaskActionOutcome.CONFIRMED -> error("Confirmed action cannot be unresolved")
                    }
                    Toast.makeText(
                        context,
                        context.getString(message, action.getRequestedDisplayName(context)),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    private suspend fun executeBlockRange(
        context: Context?,
        runState: RunState,
        localVars: MutableMap<String, String>,
        actions: List<TaskAction>,
        startIndex: Int,
        endIndex: Int,
        depth: Int = 0,
        structure: RepeatStructure = RepeatStructure.analyze(actions),
        nesting: Int = 0,
    ) {
        if (nesting >= 64) throw TraversalLimit()
        runState.traverse()
        var i = startIndex
        while (i < endIndex) {
            runState.traverse()
            if (runState.globalReadFailed) throw AbortInvocationSignal()
            val action = actions[i]
            when (action) {
                is TaskAction.RepeatStart -> {
                    val matchEnd = structure.endForStart(i)?.takeIf { it < endIndex }
                    if (matchEnd == null) {
                        runState.invalidRepeatBoundary(action)
                        i++
                        continue
                    }
                    val repeatCount =
                        resolveNumber(action.countExpression, localVars, runState)
                            .roundToInt()
                            .coerceIn(0, 1000)
                    // Loop index variables belong to this repeat, not its enclosing block.
                    val previousIndex = localVars["index"]
                    val previousIteration = localVars["iteration"]
                    try {
                        for (iteration in 0 until repeatCount) {
                            localVars["index"] = iteration.toString()
                            localVars["iteration"] = (iteration + 1).toString()
                            executeBlockRange(
                                context = context,
                                runState = runState,
                                localVars = localVars,
                                actions = actions,
                                startIndex = i + 1,
                                endIndex = matchEnd,
                                depth = depth,
                                structure = structure,
                                nesting = nesting + 1,
                            )
                        }
                    } finally {
                        if (previousIndex == null) localVars.remove("index") else localVars["index"] = previousIndex
                        if (previousIteration == null) localVars.remove("iteration") else localVars["iteration"] = previousIteration
                    }
                    i = matchEnd + 1
                }

                is TaskAction.RepeatEnd -> {
                    // Matched ends are consumed by their start, not separately executed.
                    runState.invalidRepeatBoundary(action)
                    i++
                }

                else -> {
                    runState.recordPreviewAction(action)
                    executeSingleAction(context, runState, localVars, action, depth)
                    currentCoroutineContext().ensureActive()
                    if (runState.globalReadFailed) throw AbortInvocationSignal()
                    if (runState.preview == null && action !is TaskAction.WaitBlock &&
                        action !is TaskAction.SetVariable &&
                        action !is TaskAction.AddToVariable &&
                        action !is TaskAction.MathOperation
                    ) {
                        delay(80L)
                    }
                    i++
                }
            }
        }
    }

    private fun getVariableValue(
        name: String,
        localVars: Map<String, String>,
        runState: RunState,
    ): String {
        val key =
            name
                .trim()
                .removePrefix("{")
                .removeSuffix("}")
                .removePrefix("$")
                .trim()
        if (localVars.containsKey(key)) {
            return localVars[key] ?: "0"
        }
        return runState.getGlobalVariable(key)
    }

    private fun mutateVariable(
        name: String,
        scope: VariableScope,
        localVars: MutableMap<String, String>,
        runState: RunState,
        resolve: (String) -> String,
    ): Boolean {
        val key =
            name
                .trim()
                .removePrefix("{")
                .removeSuffix("}")
                .removePrefix("$")
                .trim()
        if (key.isEmpty()) return false
        return try {
            when (scope) {
                VariableScope.LOCAL -> {
                    localVars[key] = resolve(key)
                    true
                }

                VariableScope.GLOBAL -> runState.mutateGlobalVariable(key) { resolve(key) }
            }
        } catch (_: GlobalVariableReadException) {
            // RunState records the read failure; the action also records a failed write.
            false
        }
    }

    private fun recordVariableWrite(
        action: TaskAction,
        runState: RunState,
        success: Boolean,
    ) {
        val outcome = if (success) TaskActionOutcome.CONFIRMED else TaskActionOutcome.FAILED
        if (runState.report.record(action, outcome)) throw AbortInvocationSignal()
    }

    private fun interpolateText(
        text: String,
        localVars: Map<String, String>,
        runState: RunState,
    ): String {
        var result = text
        val braceRegex = Regex("\\{([A-Za-z0-9_]+)\\}")
        result =
            braceRegex.replace(result) { match ->
                val varName = match.groupValues[1]
                getVariableValue(varName, localVars, runState)
            }
        val dollarRegex = Regex("\\$([A-Za-z0-9_]+)")
        result =
            dollarRegex.replace(result) { match ->
                val varName = match.groupValues[1]
                getVariableValue(varName, localVars, runState)
            }
        return result
    }

    private fun resolveNumber(
        expr: String,
        localVars: Map<String, String>,
        runState: RunState,
    ): Double {
        val trimmed = expr.trim()
        if (trimmed.isEmpty()) return 0.0
        val number =
            trimmed.toDoubleOrNull()
                ?: interpolateText(trimmed, localVars, runState).trim().toDoubleOrNull()
                ?: getVariableValue(trimmed, localVars, runState).toDoubleOrNull()
        return number?.takeIf { it.isFinite() } ?: 0.0
    }

    private fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = value.roundToLong()
        return if (abs(value - rounded.toDouble()) < 1e-6) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    private suspend fun executeSingleAction(
        context: Context?,
        runState: RunState,
        localVars: MutableMap<String, String>,
        action: TaskAction,
        depth: Int = 0,
    ) {
        when (action) {
            is TaskAction.SetVariable -> {
                val success =
                    mutateVariable(action.name, action.scope, localVars, runState) {
                        if (action.value.trim().toDoubleOrNull() != null) {
                            action.value.trim()
                        } else {
                            interpolateText(action.value, localVars, runState)
                        }
                    }
                recordVariableWrite(action, runState, success)
            }

            is TaskAction.AddToVariable -> {
                val success =
                    mutateVariable(action.name, action.scope, localVars, runState) { key ->
                        val currentValue =
                            when (action.scope) {
                                VariableScope.LOCAL -> localVars[key] ?: runState.getGlobalVariable(key)
                                VariableScope.GLOBAL -> runState.getGlobalVariable(key)
                            }
                        val currentNum = currentValue.toDoubleOrNull() ?: 0.0
                        val delta = resolveNumber(action.amount, localVars, runState)
                        formatNumber(currentNum + delta)
                    }
                recordVariableWrite(action, runState, success)
            }

            is TaskAction.MathOperation -> {
                val success =
                    mutateVariable(action.targetVar, action.targetScope, localVars, runState) {
                        val left = resolveNumber(action.leftOperand, localVars, runState)
                        val right = resolveNumber(action.rightOperand, localVars, runState)
                        val result =
                            when (action.operator) {
                                MathOperator.ADD -> left + right
                                MathOperator.SUBTRACT -> left - right
                                MathOperator.MULTIPLY -> left * right
                                MathOperator.DIVIDE -> if (abs(right) < 1e-9) 0.0 else left / right
                                MathOperator.MODULO -> if (abs(right) < 1e-9) 0.0 else left % right
                            }
                        formatNumber(result)
                    }
                recordVariableWrite(action, runState, success)
            }

            is TaskAction.RunShortcut -> {
                if (depth < 8) {
                    val target =
                        runState.shortcuts().firstOrNull {
                            if (action.shortcutId.isNotBlank()) {
                                it.id == action.shortcutId
                            } else {
                                action.shortcutName.isNotBlank() && it.name == action.shortcutName
                            }
                        }
                    if (target != null && target.invalidSourceJson == null) {
                        try {
                            executeBlockRange(
                                context = context,
                                runState = runState,
                                localVars = mutableMapOf(),
                                actions = target.actions,
                                startIndex = 0,
                                endIndex = target.actions.size,
                                depth = depth + 1,
                            )
                        } catch (_: StopShortcutSignal) {
                        }
                    } else if (context != null) {
                        runState.report.record(action, TaskActionOutcome.FAILED)
                    }
                } else if (context != null) {
                    runState.report.record(action, TaskActionOutcome.FAILED)
                }
            }

            is TaskAction.StopShortcut -> {
                throw StopShortcutSignal()
            }

            else -> {
                if (context != null) {
                    val outcome = executeDeviceAction(context, runState, localVars, action)
                    if (runState.report.record(action, outcome)) {
                        throw AbortInvocationSignal()
                    }
                }
            }
        }
    }

    private suspend fun executeDeviceAction(
        context: Context,
        runState: RunState,
        localVars: MutableMap<String, String>,
        action: TaskAction,
    ): TaskActionOutcome {
        if (action.requiresManualSettings) {
            return settingsHandoffOutcome {
                when (action) {
                    is TaskAction.Wifi -> openWifiPanel(context)
                    is TaskAction.MobileData -> openMobileDataPanel(context)
                    is TaskAction.LowPower -> openSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
                    is TaskAction.AirplaneMode -> openSettings(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                    else -> false
                }
            }
        }
        when (action) {
            is TaskAction.WaitBlock -> {
                val rawDuration = resolveNumber(action.durationValue, localVars, runState).coerceAtLeast(0.0)
                val delayMs =
                    if (action.isMilliseconds) {
                        rawDuration.roundToLong()
                    } else {
                        (rawDuration * 1000.0).roundToLong()
                    }
                delay(delayMs.coerceIn(0L, 300_000L))
                return TaskActionOutcome.CONFIRMED
            }

            is TaskAction.LiveProgressNotification -> {
                return runCatching {
                    val nm =
                        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return TaskActionOutcome.FAILED
                    val currentProgress = resolveNumber(action.currentValue, localVars, runState).roundToInt().coerceAtLeast(0)
                    val maxProgress = resolveNumber(action.maxValue, localVars, runState).roundToInt().coerceAtLeast(1)
                    val clampedProgress = currentProgress.coerceIn(0, maxProgress)

                    val resolvedTitle = interpolateText(action.title.ifBlank { "Progress" }, localVars, runState)
                    val resolvedText =
                        interpolateText(
                            action.text.ifBlank { "$clampedProgress / $maxProgress" },
                            localVars,
                            runState,
                        )

                    val identity = taskProgressIdentity(action.notificationId)
                    val notifKey = identity.tag

                    if (action.dismissWhenComplete && clampedProgress >= maxProgress) {
                        synchronized(IslandStateManager) {
                            nm.cancel(identity.tag, identity.id)
                            IslandStateManager.removeNotification(notifKey)
                        }
                        return TaskActionOutcome.UNVERIFIED
                    }

                    val channelId = TASK_LIVE_PROGRESS_CHANNEL
                    if (!PermissionHelper.canPostNotifications(context, channelId)) return TaskActionOutcome.FAILED
                    val channel =
                        NotificationChannel(
                            channelId,
                            "Tasks Live Progress",
                            NotificationManager.IMPORTANCE_LOW,
                        ).apply {
                            description = "Live progress notifications triggered and updated by Tasks"
                            setSound(null, null)
                            enableVibration(false)
                        }
                    nm.createNotificationChannel(channel)

                    if (!PermissionHelper.canPostNotifications(context, channelId)) return TaskActionOutcome.FAILED
                    val isOngoing = clampedProgress < maxProgress
                    val publication = java.util.UUID.randomUUID().toString()
                    val notif =
                        NotificationCompat
                            .Builder(context, channelId)
                            .setSmallIcon(R.drawable.ic_notification_island)
                            .setContentTitle(resolvedTitle)
                            .setContentText(resolvedText)
                            .setProgress(maxProgress, clampedProgress, false)
                            .addExtras(android.os.Bundle().apply { putString(TASK_PROGRESS_PUBLICATION_EXTRA, publication) })
                            .setOngoing(isOngoing)
                            .setOnlyAlertOnce(true)
                            .setPriority(NotificationCompat.PRIORITY_LOW)
                            .setAutoCancel(!isOngoing)
                            .build()

                    // Serialize native publication and its in-memory mirror against a removal callback.
                    synchronized(IslandStateManager) {
                        nm.notify(identity.tag, identity.id, notif)
                        IslandStateManager.updateProgress(
                            NotificationInfo(
                                key = notifKey,
                                packageName = context.packageName,
                                appName = "Droidisland",
                                title = resolvedTitle,
                                text = resolvedText,
                                progress = clampedProgress,
                                maxProgress = maxProgress,
                                isIndeterminate = false,
                                isOngoing = isOngoing,
                                taskProgressPublication = publication,
                            ),
                        )
                    }
                    TaskActionOutcome.UNVERIFIED
                }.getOrDefault(TaskActionOutcome.FAILED)
            }

            is TaskAction.OpenApp -> {
                return requestedTaskEffect {
                    val intent =
                        context.packageManager.getLaunchIntentForPackage(action.packageName)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        } ?: return@requestedTaskEffect false
                    context.startActivity(intent)
                    true
                }
            }

            is TaskAction.Flashlight -> {
                return try {
                    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return TaskActionOutcome.FAILED
                    val id =
                        cm.cameraIdList.firstOrNull { camId ->
                            cm.getCameraCharacteristics(camId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                        } ?: return TaskActionOutcome.FAILED
                    val currentOn = IslandStateManager.isFlashlightOn.value
                    val targetOn =
                        when (action.type) {
                            ToggleActionType.TOGGLE -> !currentOn
                            ToggleActionType.TURN_ON -> true
                            ToggleActionType.TURN_OFF -> false
                        }
                    cm.setTorchMode(id, targetOn)
                    // Camera callbacks report the eventual state asynchronously.
                    controlOutcome(accepted = true, matchesRequestedState = null)
                } catch (_: Exception) {
                    TaskActionOutcome.FAILED
                }
            }

            is TaskAction.Bluetooth -> {
                val target =
                    when (action.type) {
                        ToggleActionType.TOGGLE -> null
                        ToggleActionType.TURN_ON -> true
                        ToggleActionType.TURN_OFF -> false
                    }
                val requested =
                    com.droidisland.app.util.BluetoothControl
                        .trySet(context, target)
                // The platform may accept a request before the adapter has actually changed state.
                return if (requested != null) {
                    controlOutcome(accepted = true, matchesRequestedState = null)
                } else {
                    settingsHandoffOutcome { openSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }
                }
            }

            is TaskAction.RingerMode -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return TaskActionOutcome.FAILED
                return try {
                    val current = am.ringerMode
                    val target =
                        when (action.type) {
                            RingerActionType.SET_RING -> {
                                AudioManager.RINGER_MODE_NORMAL
                            }

                            RingerActionType.SET_VIBRATE -> {
                                AudioManager.RINGER_MODE_VIBRATE
                            }

                            RingerActionType.TOGGLE -> {
                                if (current == AudioManager.RINGER_MODE_VIBRATE) {
                                    AudioManager.RINGER_MODE_NORMAL
                                } else {
                                    AudioManager.RINGER_MODE_VIBRATE
                                }
                            }
                        }
                    am.ringerMode = target
                    controlOutcome(accepted = true, matchesRequestedState = am.ringerMode == target)
                } catch (_: Exception) {
                    settingsHandoffOutcome { openSettings(context, Settings.ACTION_SOUND_SETTINGS) }
                }
            }

            is TaskAction.SetBrightness -> {
                return try {
                    if (!Settings.System.canWrite(context)) {
                        settingsHandoffOutcome {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                            true
                        }
                    } else {
                        val outcome = withContext(Dispatchers.Main) {
                            SystemToolsManager.getInstance(context).requestDirectBrightness(DirectBrightnessRequest.TaskPercent(action.level))
                        }
                        when (outcome) {
                            BrightnessRequestOutcome.CONFIRMED -> TaskActionOutcome.CONFIRMED
                            BrightnessRequestOutcome.UNVERIFIED -> TaskActionOutcome.UNVERIFIED
                            BrightnessRequestOutcome.REJECTED -> TaskActionOutcome.FAILED
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    TaskActionOutcome.FAILED
                }
            }

            is TaskAction.SetVolume -> {
                return try {
                    when (SystemToolsManager.getInstance(context).requestMediaVolumePercent(action.level)) {
                        MediaVolumeRequestOutcome.CONFIRMED -> TaskActionOutcome.CONFIRMED
                        MediaVolumeRequestOutcome.UNVERIFIED -> TaskActionOutcome.UNVERIFIED
                        MediaVolumeRequestOutcome.REJECTED -> TaskActionOutcome.FAILED
                    }
                } catch (_: Exception) {
                    TaskActionOutcome.FAILED
                }
            }

            is TaskAction.TakeScreenshot -> {
                return requestedTaskEffect {
                    accessibilityActions.request(AccessibilityCommand.SCREENSHOT) == AccessibilityDispatchResult.REQUESTED
                }
            }

            is TaskAction.GoHome -> {
                return requestedTaskEffect {
                    val handled = accessibilityActions.request(AccessibilityCommand.HOME) == AccessibilityDispatchResult.REQUESTED
                    if (!handled) {
                        val homeIntent =
                            Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        context.startActivity(homeIntent)
                    }
                    true
                }
            }

            is TaskAction.MediaControls -> {
                return withContext(Dispatchers.Main) {
                    requestedTaskEffect {
                        val command = when (action.type) {
                            MediaActionType.PLAY -> MediaCommand.PLAY
                            MediaActionType.PAUSE -> MediaCommand.PAUSE
                            MediaActionType.TOGGLE_PLAYBACK -> MediaCommand.PLAY_PAUSE
                            MediaActionType.SKIP -> MediaCommand.NEXT
                        }
                        MediaTransportGateway.request(context, command) == MediaDispatchResult.REQUESTED
                    }
                }
            }

            is TaskAction.SendNotification -> {
                return runCatching {
                    val nm =
                        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return TaskActionOutcome.FAILED
                    val channelId = TASK_NOTIFICATION_CHANNEL
                    if (!PermissionHelper.canPostNotifications(context, channelId)) return TaskActionOutcome.FAILED
                    val channel =
                        NotificationChannel(
                            channelId,
                            "Tasks Notifications",
                            NotificationManager.IMPORTANCE_HIGH,
                        ).apply {
                            description = "Notifications triggered by Tasks"
                        }
                    nm.createNotificationChannel(channel)
                    if (!PermissionHelper.canPostNotifications(context, channelId)) return TaskActionOutcome.FAILED
                    val resolvedTitle = interpolateText(action.title.ifBlank { "Task Notification" }, localVars, runState)
                    val resolvedText = interpolateText(action.text.ifBlank { "Task executed" }, localVars, runState)
                    val notif =
                        NotificationCompat
                            .Builder(context, channelId)
                            .setSmallIcon(R.drawable.ic_notification_island)
                            .setContentTitle(resolvedTitle)
                            .setContentText(resolvedText)
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setAutoCancel(true)
                            .build()
                    val identity = ordinaryTaskNotificationIdentity(java.util.UUID.randomUUID().toString())
                    nm.notify(identity.tag, identity.id, notif)
                    TaskActionOutcome.UNVERIFIED
                }.getOrDefault(TaskActionOutcome.FAILED)
            }

            is TaskAction.RemoveNotification -> {
                return requestedTaskEffect {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    val resolvedTarget = interpolateText(action.targetTagOrTitle, localVars, runState).trim()
                    val queryLower = resolvedTarget.lowercase()

                    val scope = notificationRemovalScope(resolvedTarget, action.removeAll)
                    if (scope == NotificationRemovalScope.INVALID_TARGET) return@requestedTaskEffect false
                    synchronized(IslandStateManager) {
                        if (scope == NotificationRemovalScope.ALL) {
                            if (nm != null) {
                                nm.activeNotifications?.forEach { sbn ->
                                    if (sbn.id != 1001) nm.cancel(sbn.tag, sbn.id)
                                }
                            }
                            IslandStateManager.removeProgressItems(taskProgressRemovalPredicate(scope, resolvedTarget))
                            IslandStateManager.dismissCurrentNotification()
                        } else {
                            val identity = taskProgressIdentity(resolvedTarget)
                            nm?.cancel(identity.tag, identity.id)
                            IslandStateManager.removeNotification(identity.tag)

                            // Match explicit title/text searches as before, and the full new task tag.
                            // Old untagged progress notices cannot safely be mapped from a hash.
                            if (nm != null) {
                                nm.activeNotifications?.forEach { sbn ->
                                    if (sbn.id != 1001) {
                                        val extras = sbn.notification?.extras
                                        val title = extras?.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()?.lowercase() ?: ""
                                        val text = extras?.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString()?.lowercase() ?: ""
                                        val progressKey = taskProgressKeyFromNative(
                                            sbn.tag, sbn.id, sbn.notification?.channelId, true, TASK_LIVE_PROGRESS_CHANNEL,
                                        )
                                        if (title.contains(queryLower) || text.contains(queryLower) ||
                                            progressKey?.lowercase()?.contains(queryLower) == true
                                        ) {
                                            nm.cancel(sbn.tag, sbn.id)
                                        }
                                    }
                                }
                            }
                            IslandStateManager.removeProgressItems(taskProgressRemovalPredicate(scope, resolvedTarget))
                            IslandStateManager.activeNotification.value?.let { notif ->
                                if (notif.key.lowercase().contains(queryLower) ||
                                    notif.title.lowercase().contains(queryLower) ||
                                    notif.text.lowercase().contains(queryLower) ||
                                    notif.appName.lowercase().contains(queryLower)
                                ) {
                                    IslandStateManager.removeNotification(notif.key)
                                }
                            }
                        }
                    }
                    notificationListenerRequests.remove(resolvedTarget, scope)
                    // Removal is idempotent; acceptance does not prove that the platform removed a notification.
                    true
                }
            }

            is TaskAction.Vibrate -> {
                return requestedTaskEffect {
                    val vibrator =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                            vm?.defaultVibrator
                        } else {
                            @Suppress("DEPRECATION")
                            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                        }
                    if (vibrator == null || !vibrator.hasVibrator()) return@requestedTaskEffect false
                    val dur = action.durationMs.toLong().coerceIn(10L, 5000L)
                    val amp =
                        if (vibrator.hasAmplitudeControl()) {
                            action.intensity.coerceIn(1, 255)
                        } else {
                            VibrationEffect.DEFAULT_AMPLITUDE
                        }
                    vibrator.vibrate(VibrationEffect.createOneShot(dur, amp))
                    true
                }
            }

            is TaskAction.OpenLink -> {
                return requestedTaskEffect {
                    val raw = interpolateText(action.url, localVars, runState).trim()
                    if (raw.isBlank()) return@requestedTaskEffect false
                    val finalUrl = if (raw.contains("://")) raw else "https://$raw"
                    val intent =
                        Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    context.startActivity(intent)
                    true
                }
            }

            is TaskAction.LockDevice -> {
                return requestedTaskEffect {
                    accessibilityActions.request(AccessibilityCommand.LOCK_SCREEN) == AccessibilityDispatchResult.REQUESTED
                }
            }

            else -> {
                error("Interpreter action reached the device executor")
            }
        }
    }

    private fun openSettings(
        context: Context,
        vararg actions: String,
    ): Boolean =
        actions.any { action ->
            runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
}
