# ournotes ♥

[![Android CI](https://github.com/hammedrz/ournotes/actions/workflows/android.yml/badge.svg)](https://github.com/hammedrz/ournotes/actions/workflows/android.yml)

A small, quiet notes app for two people — with a home-screen widget that keeps your latest note in view.

<p align="center">
  <img src="app/src/test/screenshots/note_list_light.png" width="240" alt="Notes list in light mode" />
  <img src="app/src/test/screenshots/note_detail_light.png" width="240" alt="Writing a note" />
  <img src="app/src/test/screenshots/note_list_dark.png" width="240" alt="Notes list in dark mode" />
</p>

## Features

- **Notes with a mood** — six soft colors (Paper, Rose, Peach, Lilac, Linen, Cherry Blossom) that adapt to light and dark mode.
- **Favorites** — tap the heart to keep a note at the top.
- **Home-screen widget** — flip through notes, open one, or start a new one without opening the app.
- **Grid or list** — a masonry grid by default, or a single column.
- **Search** across titles and content.
- **Optional sync** with your own server, so two phones can share the same notes.
- **Backup** — copy all notes as JSON, and restore them by pasting it back.

Everything is stored on the device. Nothing leaves it unless you set up sync.

## Building

Requirements: Android Studio (or JDK 17+) and the Android SDK. The app targets Android 16 (API 36) and runs on Android 7.0 (API 24) and up.

```bash
./gradlew assembleDebug
```

Install on a connected device or emulator:

```bash
./gradlew installDebug
```

### Release builds

Signing keys never live in this repository. To produce a signed release locally, point the build at your upload key through the environment:

| Variable        | Meaning                                                        |
| --------------- | -------------------------------------------------------------- |
| `KEYSTORE_PATH` | Path to your keystore (defaults to `my-upload-key.jks` in the project root) |
| `STORE_PASSWORD`| Keystore password                                              |
| `KEY_PASSWORD`  | Password for the key alias                                     |
| `KEY_ALIAS`     | Key alias in the keystore (defaults to `upload`)               |

Without them, `./gradlew assembleRelease` still works and produces an unsigned APK.

#### Automated releases (GitHub Actions)

Pushing a tag like `v1.0.0` (or triggering **Release APK** manually via `workflow_dispatch`) runs `.github/workflows/release.yml`, signs the APK, verifies tests and screenshots, and publishes a GitHub Release with `ournotes-<version>.apk` and its `.sha256` checksum.

Configure these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret            | Meaning                                               |
| ----------------- | ----------------------------------------------------- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.keystore` file (`base64 -w0 my-upload-key.jks`) |
| `STORE_PASSWORD`  | Keystore password                                     |
| `KEY_PASSWORD`    | Key password                                          |
| `KEY_ALIAS`       | Optional key alias (defaults to `upload`)             |

## Tests

```bash
./gradlew testDebugUnitTest
```

The screens are covered by [Roborazzi](https://github.com/takahirom/roborazzi) screenshot tests, which render on the JVM through Robolectric — no emulator needed. The images in `app/src/test/screenshots/` are the reference shots; refresh them after a visual change with:

```bash
./gradlew recordRoborazziDebug
```

## Sync (optional)

Sync is **off** until you add a server and a shared key under **Share → Write together**. Both phones use the same key; notes are merged by ID, and the newer edit wins.

The server only needs two endpoints, relative to the base URL you enter:

```
GET  {baseUrl}/sync/{key}   → { "notes": [ ... ] }
POST {baseUrl}/sync/{key}   ← { "notes": [ ... ] }   → { "notes": [ ... ] }
```

Each note looks like:

```json
{
  "id": 1,
  "uuid": "6f1c…",
  "title": "Our first date",
  "content": "The little café on the corner…",
  "timestamp": 1792140604115,
  "colorHex": "theme_primary",
  "isPinned": true,
  "isDeleted": false
}
```

An optional username and password are sent as HTTP Basic auth. Notes travel as plain JSON, so use an HTTPS server you trust. Sync credentials stay on the device and are excluded from Android backups.

### Quick-pair QR code

You can also tap **Scan QR code to pair** under **Share → Write together** (or open an `ournotes://pair` link) to fill in the server and sync immediately. The QR code encodes:

```
ournotes://pair?v=1&url=<baseUrl>&key=<sharedKey>&username=<optional>&password=<optional>
```

Each parameter value is standard URL-encoded (`UTF-8`). A JSON object with `{ "type": "ournotes-pair", "v": 1, "url": "...", "key": "...", "username": "...", "password": "..." }` is also accepted.

## Project layout

```
app/src/main/java/com/ournotes/
├── data/          Room database, repository, sync client
├── ui/screens/    Notes list and editor (Jetpack Compose)
├── ui/theme/      Colors, typography, shapes
├── ui/viewmodel/  NoteViewModel
└── widget/        Home-screen widget
```

## License

[MIT](LICENSE)
