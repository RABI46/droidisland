# DroidIsland Alpha 3.1 — private evaluation build
Base: exact reconstructed Alpha 3 source tree e08b92cd23253727828519b87f200f850da1f912; stable tag/release unchanged.

## Functional changes
- A dedicated callback-driven, configurable system alert row does not consume any of the four compact activity slots. Preview and duration controls; nearby-device authorization on Android 12+.
- Quick tools rendered as responsive tiles, with the original reorder/hide/active-label policy preserved.
- Offline QR decoding and selected document photo -> one-page PDF/JPEG, using an explicit Android capture or import. No continuous camera feed, OCR or automatic perspective correction.
- App-local, bounded storage (no-backup directory); drawings, scans, selected documents, text/pins, links and trash, explicit import/export only.
- Dated countdown is an absolute local deadline; no exact-alarm/background wake-up promise. Real media volume and manually authorized display brightness with OS readback.
- Separate UI theme preference: system, light/slate, AMOLED and legacy porcelain/indigo with blue/lagoon accents. All floating island styles, dimensions and independent bubbles retained.

## Evidence and privacy
Mohnish Island 4.2.40 (MIT), publicly documented reference: https://github.com/mohnish-ydv/mohnish-island and https://mohnish-ydv.github.io/mohnish-island/. Its official APK was analyzed statically using REA 7.2.0 with JADX Headless MCP 0.8.0. The comparison informed behavior and visual roles; no brand assets or original screenshots are included in this project. ZXing Core 3.5.3 (Apache 2.0) is used for offline QR decoding. Existing DroidIsland sources and dependencies retain their respective licenses.
No SMS permission, payment success inference, or new external service. CAMERA only for explicitly triggered scanning; documents remain local unless the user exports. Bluetooth name/battery only when Android reports them. On devices that withhold hotspot or other signals, no fabricated event is shown.

## Phone checks still required
On Samsung Galaxy A14 5G, disable the older overlay first (keep the stable app installed). Enable overlay and notification access as needed. In Alerts, grant Nearby devices. Connect/disconnect headset, adjust volume, toggle airplane, Wi-Fi and sound mode, test the per-alert preview and duration, and check simultaneous activity cards. Test real camera and local export; switch app theme/overlay style and confirm dimensions. Unit tests and signature verification do not substitute for this physical check.
