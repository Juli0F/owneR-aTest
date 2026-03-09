
Android C2 (Command & Control) research tool. Consists of an Android client that polls a Node.js server for commands, executes them, and sends results back.


## Server Setup

```bash
cd pinki
npm install
node server.js
```

The server runs on port **8080**. Captured images are saved to `pinki/captures/`.

## Server API

| Method | Endpoint              | Description                          |
|--------|-----------------------|--------------------------------------|
| POST   | `/register`           | Register a new device                |
| GET    | `/devices`            | List all registered devices          |
| POST   | `/command`            | Queue a command for a device         |
| GET    | `/command/:device_id` | Poll & consume queued command        |
| POST   | `/result`             | Receive command result from device   |
| GET    | `/results/:device_id` | View all results for a device        |

### Sending a command

```bash
curl -X POST http://localhost:8080/command \
  -H "Content-Type: application/json" \
  -d '{"device_id": 0, "command": "device_info"}'
```

### Viewing results

```bash
curl http://localhost:8080/results/0
```

## Available Commands

| Command            | Description                                              | Returns              |
|--------------------|----------------------------------------------------------|----------------------|
| `ping`             | Connectivity check                                       | `"pong"`             |
| `device_info`      | Device model, manufacturer, Android version, SDK, etc.   | JSON string          |
| `list_apps`        | All installed applications (package, label, system flag) | JSON string          |
| `take_photo`       | Capture photo from rear camera (JPEG, max 1280px wide)   | Base64 (saved as .jpg) |
| `take_photo_front` | Capture photo from front camera                          | Base64 (saved as .jpg) |
| `screenshot`       | Capture screen via MediaProjection                       | Base64 (saved as .jpg) |
| `dump_contacts`    | Extract all contacts with phone numbers and emails       | JSON string          |

## Android Client

### Key Components

- **`CommandService`** -- Foreground service that polls the server every 10 seconds. Uses `START_STICKY` and a WakeLock to stay alive.
- **`CommandExecutor`** -- Routes command strings to the appropriate collector/capturer.
- **`CommandClient`** -- Synchronous HTTP client (OkHttp) for polling commands and sending results.
- **`HeartbeatWorker`** -- Periodic WorkManager task (every 15 min) that restarts the service if killed and performs a backup command poll.
- **`BootReceiver`** -- Starts the service and schedules HeartbeatWorker on device boot.
- **`MainActivity`** -- Requests all permissions, obtains MediaProjection token, starts the service, hides the launcher icon, then finishes.

### Persistence Mechanisms

1. Foreground service with `START_STICKY` + WakeLock
2. BootReceiver restarts service on device reboot
3. HeartbeatWorker (periodic, 15 min) as a backup restart mechanism

### Stealth

- Launcher icon is hidden via an `<activity-alias>` that gets disabled after first launch
- The app can still be launched via ADB: `adb shell am start -n com.security.AndroidResearchClient/.MainActivity`

### Permissions Required

- `INTERNET` -- network communication
- `CAMERA` -- photo capture
- `READ_CONTACTS` -- contact dumping
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `FOREGROUND_SERVICE_MEDIA_PROJECTION` -- service types
- `POST_NOTIFICATIONS` -- foreground service notification (API 33+)
- `WAKE_LOCK` -- prevent CPU sleep
- `RECEIVE_BOOT_COMPLETED` -- auto-start on boot

### Build & Run

1. Open `AndroidResearchClient/` in Android Studio
2. Set run configuration to launch **Specified Activity**: `com.security.AndroidResearchClient.MainActivity`
3. Build and run on emulator (API 36)
4. The emulator uses `10.0.2.2` to reach the host machine's localhost

## Notes

- Image commands (`take_photo`, `take_photo_front`, `screenshot`) return base64-encoded JPEG. The server automatically decodes and saves them to `pinki/captures/`.
- On API 34+, the MediaProjection token can only be used once per user consent. The `screenshot` command may only work once per app launch.
- The notification channel uses `IMPORTANCE_LOW` to keep the notification quiet while preventing Android from killing the service.
