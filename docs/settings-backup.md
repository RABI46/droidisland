# Settings backup

Open **Settings backup** in the DroidIsland home tab, select **Save to a file**,
then choose a location in Android's document picker. Select **Open a backup**
to read a file. The next screen previews the bubble dimensions/style and bar
edge/layout. Nothing is changed until you select **Restore**.

The UTF-8 v1 file contains 28 explicitly allowlisted appearance and layout
options. It excludes activation and privacy switches, Android permissions,
notification contents and history, app/package selections, weather location,
and automations. On a different device, check the bubble and bar positioning
after restoring because display sizes and camera cutouts can differ.

## Android smoke check

1. Change the bubble width, the bar edge and a setting outside the backups,
   such as whether the overlays are currently enabled.
2. Save the backup. Change the width and edge again.
3. Open the backup and dismiss its preview. Check that the changes remain.
4. Open it again and restore it. Check the previewed width and edge are back
   and the overlay activation is unchanged.
5. Try opening a plain text file that is not a DroidIsland backup. Check that
   the app shows an error and does not change settings.
