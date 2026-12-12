package com.droidisland.app.island.quicktools

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droidisland.app.R
import com.droidisland.app.theme.DroidislandTheme
import kotlinx.coroutines.delay

class QuickToolsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandToolModes.initialize(this)
        enableEdgeToEdge()
        setContent { DroidislandTheme { QuickToolsSheet(onClose = ::finish) } }
    }

    override fun onStart() {
        super.onStart()
        IslandToolModes.setToolsVisible(true)
    }

    override fun onStop() {
        IslandToolModes.setToolsVisible(false)
        super.onStop()
    }

    companion object {
        internal fun launchIntent(context: Context): Intent =
            Intent(context, QuickToolsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        internal fun open(context: Context): Boolean = runCatching { context.startActivity(launchIntent(context)) }.isSuccess
    }
}

private enum class QuickTool(val title: Int) {
    PAUSE(R.string.quick_tools_pause),
    CHARGE(R.string.quick_tools_charge),
    PARKING(R.string.quick_tools_parking),
    SLEEP(R.string.quick_tools_sleep),
    DISCREET(R.string.quick_tools_discreet),
    TICKET(R.string.quick_tools_ticket),
    CALCULATOR(R.string.quick_tools_calculator),
    CHECKLIST(R.string.quick_tools_checklist)
}

@Composable
internal fun QuickToolsSheet(onClose: () -> Unit) {
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = QuickTool.entries.firstOrNull { it.name == selectedName }
    val modes by IslandToolModes.state.collectAsState()
    BackHandler(enabled = selected != null) { selectedName = null }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.42f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                .widthIn(max = 540.dp).fillMaxWidth().heightIn(max = maxHeight),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (selected != null) {
                        TextButton(onClick = { selectedName = null }) { Text(stringResource(R.string.quick_tools_back)) }
                    }
                    Text(
                        stringResource(selected?.title ?: R.string.quick_tools_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClose) { Text(stringResource(R.string.quick_tools_close)) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp)
                ) {
                    if (selected == null) {
                        items(QuickTool.entries, key = { it.name }) { tool ->
                            OutlinedButton(onClick = { selectedName = tool.name }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(tool.title), Modifier.weight(1f))
                                if (tool == QuickTool.PAUSE && modes.remaining() > 0L || tool == QuickTool.DISCREET && modes.discreet) {
                                    Text(stringResource(R.string.quick_tools_active))
                                }
                            }
                        }
                    } else {
                        item(key = selected.name) {
                            when (selected) {
                                QuickTool.PAUSE -> QuickPauseIslandCard(modes)
                                QuickTool.CHARGE -> QuickPowerAlertCard()
                                QuickTool.PARKING -> QuickParkingCard()
                                QuickTool.SLEEP -> QuickSleepTimerCard()
                                QuickTool.DISCREET -> QuickDiscreetCard(modes)
                                QuickTool.TICKET -> QuickTicketCard()
                                QuickTool.CALCULATOR -> QuickCalculatorCard()
                                QuickTool.CHECKLIST -> QuickChecklistCard()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPauseIslandCard(modes: IslandToolModeState) {
    val deadline = modes.pauseDeadlineElapsed
    val now by produceState(SystemClock.elapsedRealtime(), deadline) {
        value = SystemClock.elapsedRealtime()
        while (islandPauseRemaining(value, deadline) > 0L) {
            delay(minOf(1_000L, islandPauseRemaining(value, deadline)))
            value = SystemClock.elapsedRealtime()
        }
        if (deadline > 0L) IslandToolModes.expirePause(deadline)
    }
    val remaining = modes.remaining(now)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.quick_tools_pause_help))
        if (remaining > 0L) {
            Text(stringResource(R.string.quick_tools_remaining, ((remaining + 59_999L) / 60_000L).toInt()))
            Button(onClick = IslandToolModes::resume) { Text(stringResource(R.string.quick_tools_resume)) }
        }
        islandPausePresets.forEach { minutes ->
            OutlinedButton(onClick = { IslandToolModes.pause(minutes) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.quick_tools_pause_minutes, minutes))
            }
        }
    }
}

@Composable
private fun QuickDiscreetCard(modes: IslandToolModeState) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.quick_tools_discreet)) },
        supportingContent = { Text(stringResource(R.string.quick_tools_discreet_help)) },
        trailingContent = { Switch(checked = modes.discreet, onCheckedChange = IslandToolModes::setDiscreet) }
    )
}
