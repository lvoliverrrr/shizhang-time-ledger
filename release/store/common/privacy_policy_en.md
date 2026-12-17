# TIME LEDGER Privacy Policy

Effective date: 2026-12-16　Version: 1.0.0

## In one sentence
TIME LEDGER does not collect, upload, or sell any personal information. Everything stays on your device.

## 1. What we collect
**Nothing.** TIME LEDGER has no server, no accounts, no advertising SDK, no analytics SDK and no crash-reporting SDK.
The app does not request the INTERNET permission, so it cannot access the network at all.

## 2. Where your data lives
- Ledger data (start date, bedtime, tiers, entries, receipts and a local copy of your license code) is stored as a single JSON file in the app's private directory:
  - Android: `/data/data/com.shizhang.ledger/files/shizhang_state.json`
  - macOS: `~/Library/Application Support/ShiZhang/state.json`
  - Windows: `%APPDATA%\ShiZhang\state.json`
- When you tap "Save receipt", the PNG is written to your gallery (Android: `Pictures/时账`) or Pictures folder (`~/Pictures/时账`).
- Uninstalling the app (or deleting that file) deletes all data. We cannot recover it and never had access to it.

## 3. Permissions (Android)
| Permission | Purpose | Required |
|---|---|---|
| `POST_NOTIFICATIONS` | Local "today's receipt is printed" notification at bedtime | No; declining does not affect the app |
| `SCHEDULE_EXACT_ALARM` | Deliver the bedtime notification on time; falls back to an inexact alarm if not granted | No |
| `RECEIVE_BOOT_COMPLETED` | Re-schedule the bedtime alarm after reboot | No |
| `WRITE_EXTERNAL_STORAGE` (Android 8–9 only) | Save receipts to the gallery | No; falls back to app-private folder |

All notifications are generated locally; no push service is involved. The app requests no camera, microphone, location, contacts or storage (Android 10+) permissions.

## 4. License codes (TIME LEDGER Pro)
TIME LEDGER Pro is activated with an offline license code (`SZ1-...`). Verification happens entirely on-device with a built-in public key; nothing is sent anywhere. The code itself is kept locally in the data file.

## 5. Children's privacy
The app collects no information from anyone, including children under 13.

## 6. Security
Data stays in the app's private sandbox, protected by the operating system. Please keep your device and backups safe.

## 7. Changes
If a future version changes these practices, we will say so in-app and on this page, and update the effective date.

## 8. Contact
Email: support@example.com (TODO: replace with the real support email before publishing)
