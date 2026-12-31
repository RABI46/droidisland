package com.droidisland.app.tasks

import org.json.JSONArray
import org.json.JSONObject

internal object TaskShortcutCodec {
    fun encode(shortcuts: List<TaskShortcut>): String {
        val array = JSONArray()
        for (s in shortcuts) {
            if (s.invalidSourceJson != null) {
                array.put(JSONObject(s.invalidSourceJson))
                continue
            }
            val obj = JSONObject()
            obj.put("id", s.id)
            obj.put("name", s.name)
            obj.put("iconName", s.iconName)
            obj.put("showInBubble", s.showInBubble)
            obj.put("showInDroidbar", s.showInDroidbar)
            obj.put("automationEnabled", s.automationEnabled)

            val triggersArray = JSONArray()
            for (trigger in s.triggers) {
                val tObj = JSONObject()
                tObj.put("id", trigger.id)
                when (trigger) {
                    is TaskTrigger.TimeSchedule -> {
                        tObj.put("type", "time_schedule")
                        tObj.put("hour", trigger.hour)
                        tObj.put("minute", trigger.minute)
                        val daysArr = JSONArray()
                        trigger.daysOfWeek.sorted().forEach { daysArr.put(it) }
                        tObj.put("daysOfWeek", daysArr)
                    }

                    is TaskTrigger.SpecificDate -> {
                        tObj.put("type", "specific_date")
                        tObj.put("year", trigger.year)
                        tObj.put("month", trigger.month)
                        tObj.put("dayOfMonth", trigger.dayOfMonth)
                        tObj.put("hour", trigger.hour)
                        tObj.put("minute", trigger.minute)
                    }

                    is TaskTrigger.DeviceEvent -> {
                        tObj.put("type", "device_event")
                        tObj.put("eventType", trigger.eventType.name)
                        tObj.put("batteryThreshold", trigger.batteryThreshold)
                    }
                }
                triggersArray.put(tObj)
            }
            obj.put("triggers", triggersArray)

            val actionsArray = JSONArray()
            for (action in s.actions) {
                val aObj = JSONObject()
                when (action) {
                    is TaskAction.OpenApp -> {
                        aObj.put("type", "open_app")
                        aObj.put("packageName", action.packageName)
                        aObj.put("appLabel", action.appLabel)
                    }

                    is TaskAction.Wifi -> {
                        aObj.put("type", "wifi")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.MobileData -> {
                        aObj.put("type", "mobile_data")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.Flashlight -> {
                        aObj.put("type", "flashlight")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.LowPower -> {
                        aObj.put("type", "low_power")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.AirplaneMode -> {
                        aObj.put("type", "airplane_mode")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.Bluetooth -> {
                        aObj.put("type", "bluetooth")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.RingerMode -> {
                        aObj.put("type", "ringer_mode")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.SetBrightness -> {
                        aObj.put("type", "brightness")
                        aObj.put("level", action.level)
                    }

                    is TaskAction.SetVolume -> {
                        aObj.put("type", "volume")
                        aObj.put("level", action.level)
                    }

                    is TaskAction.TakeScreenshot -> {
                        aObj.put("type", "screenshot")
                    }

                    is TaskAction.GoHome -> {
                        aObj.put("type", "go_home")
                    }

                    is TaskAction.MediaControls -> {
                        aObj.put("type", "media_controls")
                        aObj.put("op", action.type.name)
                    }

                    is TaskAction.SendNotification -> {
                        aObj.put("type", "notification")
                        aObj.put("title", action.title)
                        aObj.put("text", action.text)
                    }

                    is TaskAction.SetVariable -> {
                        aObj.put("type", "set_variable")
                        aObj.put("name", action.name)
                        aObj.put("value", action.value)
                        aObj.put("scope", action.scope.name)
                    }

                    is TaskAction.AddToVariable -> {
                        aObj.put("type", "add_to_variable")
                        aObj.put("name", action.name)
                        aObj.put("amount", action.amount)
                        aObj.put("scope", action.scope.name)
                    }

                    is TaskAction.MathOperation -> {
                        aObj.put("type", "math_operation")
                        aObj.put("targetVar", action.targetVar)
                        aObj.put("targetScope", action.targetScope.name)
                        aObj.put("leftOperand", action.leftOperand)
                        aObj.put("operator", action.operator.name)
                        aObj.put("rightOperand", action.rightOperand)
                    }

                    is TaskAction.RepeatStart -> {
                        aObj.put("type", "repeat_start")
                        aObj.put("countExpression", action.countExpression)
                        aObj.put("blockId", action.blockId)
                    }

                    is TaskAction.RepeatEnd -> {
                        aObj.put("type", "repeat_end")
                        aObj.put("blockId", action.blockId)
                    }

                    is TaskAction.LiveProgressNotification -> {
                        aObj.put("type", "live_progress_notification")
                        aObj.put("notificationId", action.notificationId)
                        aObj.put("title", action.title)
                        aObj.put("text", action.text)
                        aObj.put("currentValue", action.currentValue)
                        aObj.put("maxValue", action.maxValue)
                        aObj.put("dismissWhenComplete", action.dismissWhenComplete)
                    }

                    is TaskAction.RemoveNotification -> {
                        aObj.put("type", "remove_notification")
                        aObj.put("targetTagOrTitle", action.targetTagOrTitle)
                        aObj.put("removeAll", action.removeAll)
                    }

                    is TaskAction.WaitBlock -> {
                        aObj.put("type", "wait_block")
                        aObj.put("durationValue", action.durationValue)
                        aObj.put("isMilliseconds", action.isMilliseconds)
                    }

                    is TaskAction.RunShortcut -> {
                        aObj.put("type", "run_shortcut")
                        aObj.put("shortcutId", action.shortcutId)
                        aObj.put("shortcutName", action.shortcutName)
                    }

                    is TaskAction.StopShortcut -> {
                        aObj.put("type", "stop_shortcut")
                    }

                    is TaskAction.Vibrate -> {
                        aObj.put("type", "vibrate")
                        aObj.put("durationMs", action.durationMs)
                        aObj.put("intensity", action.intensity)
                    }

                    is TaskAction.OpenLink -> {
                        aObj.put("type", "open_link")
                        aObj.put("url", action.url)
                    }

                    is TaskAction.LockDevice -> {
                        aObj.put("type", "lock_device")
                    }
                }
                actionsArray.put(aObj)
            }
            obj.put("actions", actionsArray)
            array.put(obj)
        }
        return array.toString()
    }

    data class DecodedTasks(
        val shortcuts: List<TaskShortcut>,
        val readOnly: Boolean,
    )

    fun decode(json: String): List<TaskShortcut> = read(json).shortcuts

    fun read(json: String): DecodedTasks {
        val array = runCatching { JSONArray(json) }.getOrElse { return DecodedTasks(emptyList(), true) }
        val objects =
            (0 until array.length()).map { index ->
                array.optJSONObject(index) ?: return DecodedTasks(emptyList(), true)
            }
        val idCounts = objects.groupingBy { it.optString("id") }.eachCount()
        val reserved = idCounts.keys.toMutableSet()
        val shortcuts =
            objects.mapIndexed { index, obj ->
                val originalId = obj.optString("id")
                val parsed =
                    if (originalId.isNotBlank() && idCounts[originalId] == 1) {
                        runCatching { decodeRecord(obj) }.getOrNull()
                    } else {
                        null
                    }
                parsed ?: run {
                    var quarantineId = "quarantined:$index"
                    while (!reserved.add(quarantineId)) quarantineId += ":"
                    TaskShortcut(
                        id = quarantineId,
                        name = obj.optString("name", "Untitled"),
                        iconName = obj.optString("iconName", "Bolt"),
                        showInBubble = false,
                        showInDroidbar = false,
                        automationEnabled = false,
                        invalidSourceJson = obj.toString(),
                    )
                }
            }
        return DecodedTasks(shortcuts, false)
    }

    private fun JSONObject.readBoolean(
        key: String,
        legacyDefault: Boolean,
    ): Boolean {
        if (!has(key)) return legacyDefault
        return get(key) as? Boolean ?: error("Invalid boolean")
    }

    private fun strictInt(
        value: Any,
        range: IntRange,
    ): Int {
        val number = value as? Number ?: error("Invalid numeric value")
        val asDouble = number.toDouble()
        val narrowed = number.toInt()
        require(asDouble == narrowed.toDouble() && narrowed in range) { "Invalid numeric value" }
        return narrowed
    }

    private fun JSONObject.readInt(
        key: String,
        legacyDefault: Int,
        range: IntRange,
    ): Int = if (has(key)) strictInt(get(key), range) else legacyDefault

    private fun decodeRecord(obj: JSONObject): TaskShortcut {
        val id =
            obj.optString(
                "id",
                java.util.UUID
                    .randomUUID()
                    .toString(),
            )
        val name = obj.optString("name", "Untitled")
        val iconName = obj.optString("iconName", "Bolt")
        val showInBubble = obj.readBoolean("showInBubble", true)
        val showInDroidbar = obj.readBoolean("showInDroidbar", false)
        val automationEnabled = obj.readBoolean("automationEnabled", true)

        val triggersList = mutableListOf<TaskTrigger>()
        val triggersArray = if (obj.has("triggers")) obj.getJSONArray("triggers") else null
        if (triggersArray != null) {
            for (t in 0 until triggersArray.length()) {
                val tObj = triggersArray.getJSONObject(t)
                val tId =
                    tObj.optString(
                        "id",
                        java.util.UUID
                            .randomUUID()
                            .toString(),
                    )
                val trigger =
                    when (tObj.optString("type")) {
                        "time_schedule" -> {
                            val daysArr = if (tObj.has("daysOfWeek")) tObj.getJSONArray("daysOfWeek") else null
                            val daysSet = mutableSetOf<Int>()
                            if (daysArr != null) {
                                for (d in 0 until daysArr.length()) {
                                    daysSet.add(strictInt(daysArr.get(d), 1..7))
                                }
                            } else {
                                daysSet.addAll(1..7)
                            }
                            TaskTrigger.TimeSchedule(
                                id = tId,
                                hour = tObj.readInt("hour", 8, 0..23),
                                minute = tObj.readInt("minute", 0, 0..59),
                                daysOfWeek = daysSet.also { require(it.isNotEmpty()) },
                            )
                        }

                        "specific_date" -> {
                            val date =
                                TaskTrigger.SpecificDate(
                                    id = tId,
                                    year = tObj.readInt("year", 2026, 1900..9999),
                                    month = tObj.readInt("month", 1, 1..12),
                                    dayOfMonth = tObj.readInt("dayOfMonth", 1, 1..31),
                                    hour = tObj.readInt("hour", 9, 0..23),
                                    minute = tObj.readInt("minute", 0, 0..59),
                                )
                            java.time.LocalDate.of(date.year, date.month, date.dayOfMonth)
                            date
                        }

                        "device_event" -> {
                            val evType =
                                DeviceEventType.valueOf(tObj.getString("eventType"))
                            TaskTrigger.DeviceEvent(
                                id = tId,
                                eventType = evType,
                                batteryThreshold = tObj.readInt("batteryThreshold", 20, 0..100),
                            )
                        }

                        else -> {
                            error("Unsupported trigger or action")
                        }
                    }
                triggersList.add(trigger)
            }
        }

        val actionsList = mutableListOf<TaskAction>()
        val actionsArray = if (obj.has("actions")) obj.getJSONArray("actions") else null
        if (actionsArray != null) {
            for (j in 0 until actionsArray.length()) {
                val aObj = actionsArray.getJSONObject(j)
                val type = aObj.optString("type")
                val op = aObj.optString("op")
                val action =
                    when (type) {
                        "open_app" -> {
                            TaskAction.OpenApp(
                                packageName = aObj.optString("packageName"),
                                appLabel = aObj.optString("appLabel"),
                            )
                        }

                        "wifi" -> {
                            TaskAction.Wifi(ToggleActionType.valueOf(op))
                        }

                        "mobile_data" -> {
                            TaskAction.MobileData(
                                ToggleActionType.valueOf(op),
                            )
                        }

                        "flashlight" -> {
                            TaskAction.Flashlight(
                                ToggleActionType.valueOf(op),
                            )
                        }

                        "low_power" -> {
                            TaskAction.LowPower(ToggleActionType.valueOf(op))
                        }

                        "airplane_mode" -> {
                            TaskAction.AirplaneMode(
                                ToggleActionType.valueOf(op),
                            )
                        }

                        "bluetooth" -> {
                            TaskAction.Bluetooth(ToggleActionType.valueOf(op))
                        }

                        "ringer_mode" -> {
                            TaskAction.RingerMode(
                                RingerActionType.valueOf(op),
                            )
                        }

                        "brightness" -> {
                            TaskAction.SetBrightness(aObj.readInt("level", 50, 0..100))
                        }

                        "volume" -> {
                            TaskAction.SetVolume(aObj.readInt("level", 50, 0..100))
                        }

                        "screenshot" -> {
                            TaskAction.TakeScreenshot
                        }

                        "go_home" -> {
                            TaskAction.GoHome
                        }

                        "media_controls" -> {
                            TaskAction.MediaControls(
                                MediaActionType.valueOf(op),
                            )
                        }

                        "notification" -> {
                            TaskAction.SendNotification(
                                title = aObj.optString("title", "Task Notification"),
                                text = aObj.optString("text", "Shortcut executed"),
                            )
                        }

                        "set_variable" -> {
                            TaskAction.SetVariable(
                                name = aObj.optString("name", "count"),
                                value = aObj.optString("value", "0"),
                                scope =
                                    VariableScope.valueOf(aObj.getString("scope")),
                            )
                        }

                        "add_to_variable" -> {
                            TaskAction.AddToVariable(
                                name = aObj.optString("name", "count"),
                                amount = aObj.optString("amount", "1"),
                                scope =
                                    VariableScope.valueOf(aObj.getString("scope")),
                            )
                        }

                        "math_operation" -> {
                            TaskAction.MathOperation(
                                targetVar = aObj.optString("targetVar", "result"),
                                targetScope =
                                    VariableScope.valueOf(aObj.getString("targetScope")),
                                leftOperand = aObj.optString("leftOperand", "0"),
                                operator =
                                    MathOperator.valueOf(aObj.getString("operator")),
                                rightOperand = aObj.optString("rightOperand", "1"),
                            )
                        }

                        "repeat_start" -> {
                            TaskAction.RepeatStart(
                                countExpression = aObj.optString("countExpression", "5"),
                                blockId =
                                    aObj.optString(
                                        "blockId",
                                        java.util.UUID
                                            .randomUUID()
                                            .toString(),
                                    ),
                            )
                        }

                        "repeat_end" -> {
                            TaskAction.RepeatEnd(
                                blockId = aObj.optString("blockId", ""),
                            )
                        }

                        "live_progress_notification" -> {
                            TaskAction.LiveProgressNotification(
                                notificationId = aObj.optString("notificationId", "progress_1"),
                                title = aObj.optString("title", "Progress"),
                                text = aObj.optString("text", "{count}%"),
                                currentValue = aObj.optString("currentValue", "{count}"),
                                maxValue = aObj.optString("maxValue", "100"),
                                dismissWhenComplete = aObj.readBoolean("dismissWhenComplete", false),
                            )
                        }

                        "remove_notification" -> {
                            TaskAction.RemoveNotification(
                                targetTagOrTitle = aObj.optString("targetTagOrTitle", "progress_1"),
                                removeAll = aObj.readBoolean("removeAll", false),
                            )
                        }

                        "wait_block" -> {
                            TaskAction.WaitBlock(
                                durationValue = aObj.optString("durationValue", "1"),
                                isMilliseconds = aObj.readBoolean("isMilliseconds", false),
                            )
                        }

                        "run_shortcut" -> {
                            TaskAction.RunShortcut(
                                shortcutId = aObj.optString("shortcutId", ""),
                                shortcutName = aObj.optString("shortcutName", ""),
                            )
                        }

                        "stop_shortcut" -> {
                            TaskAction.StopShortcut
                        }

                        "vibrate" -> {
                            TaskAction.Vibrate(
                                durationMs = aObj.readInt("durationMs", 200, 0..300_000),
                                intensity = aObj.readInt("intensity", 180, 1..255),
                            )
                        }

                        "open_link" -> {
                            TaskAction.OpenLink(
                                url = aObj.optString("url", "https://"),
                            )
                        }

                        "lock_device" -> {
                            TaskAction.LockDevice
                        }

                        else -> {
                            error("Unsupported trigger or action")
                        }
                    }
                actionsList.add(action)
            }
        }
        return TaskShortcut(
            id = id,
            name = name,
            iconName = iconName,
            showInBubble = showInBubble,
            showInDroidbar = showInDroidbar,
            automationEnabled = automationEnabled,
            triggers = triggersList,
            actions = actionsList,
        )
    }
}
