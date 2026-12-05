# Contextual Droidbar
Open **Droidbar → Contextual Droidbar**. Enable it and save. This is separate
from the Droidbar master switch; both need to be on. The existing accessibility
service supplies the current package name. App content and foreground history
are not collected; only options explicitly set in this screen are persisted.

- In a matching app, the fixed favorites (up to two) precede up to three
  chosen tools. Duplicate tools are omitted.
- Maps/Waze, supported media apps and some browsers have automatic suggestions.
  Turn suggestions off for manual assignments only. Assign several apps to
  the same toolset if they need identical buttons.
- An app rule can override suggestions with another toolset, the ordinary bar,
  or no edge window. **Normal bar** in the expanded overlay temporarily
  shows the usual controls for the current app until the next app switch.
- Without the existing accessibility permission or without an app match,
  the normal bar is used. When contextual mode is on, the edge window is hidden
  on the lock screen. No new permission is requested by this feature.
- Timer, calculator, downloads and note open compatible Android tools; media,
  volume, screenshot and torch use device controls. Brightness opens Android’s
  display settings. These are explicit taps, not background actions.

## Device checks
1. Enable the master switch and accessibility; opt in and save. Open Maps and
   Waze. Check both show the same tools with favorites first.
2. Tap Normal bar, then Contextual tools, and switch apps. Check it follows the
   active app and unassigned apps still show the normal bar.
3. Assign Hide the bar to one app. Ensure its screen edge remains touchable,
   then switch away and check the handle returns.
4. Disable accessibility. Confirm the normal bar returns. Open tools that need
   a separate app on a device with and without a compatible handler.

## Preview without opening an app

Choose **Preview in an app** and select an installed app. The preview displays
the draft rules, showing the same tool order as the overlay, the normal bar,
or a hidden handle. Previewing never opens the app or runs an action. Save the
main configuration separately if you want to apply draft changes.

## Favorite route

Enter an address in **Contextual Droidbar → Favorite address** and save.
The route tile becomes available in the Maps group and tool picker. Clearing
the field and saving removes the address and hides the tile. The value lives
in the Android app's no-backup directory; it is not included in the visual
settings export, application logs, or automatic cloud backup. There is no
location lookup by DroidIsland. Once tapped, the tile asks installed Waze
or Google Maps to navigate (preferring Waze when it is on screen). If those
intents are unavailable, Android can open a compatible map search instead.

See the official [Maps intents](https://developers.google.com/maps/documentation/android-sdk/intents)
and [Waze deep links](https://developers.google.com/waze/deeplinks) contracts.
