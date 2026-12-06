# Stage 4 — Personal Operator and Voice

## Operator core
- Projects, tasks, reminders, execution reports and Raphael-owned activity records are stored in an encrypted Android Keystore-backed local vault.
- Projects can be created, edited and deleted when no tasks remain linked. Tasks can be linked to a project, given a due time (minutes from now), marked complete or deleted. Saving a task with a due time also creates a linked due reminder.
- Reminders are the currently supported scheduled automation: the user explicitly saves each reminder, then Raphael schedules it through Android WorkManager and restores enabled reminders on app launch. No arbitrary background macros, unattended app launches or unrestricted automation rules are implemented. WorkManager is deferrable: Android battery policies, Doze, OEM restrictions and scheduler load can delay delivery. This is not an exact-alarm guarantee.
- Notification delivery requires Android notification permission and the app's notification channel to remain enabled. A report records whether the notification was submitted or blocked.

## Work workflows
- Coding assistance uses the existing cloud Coding agent profile. It can explain, draft and review code supplied in chat; it does not run arbitrary code on the device or claim repository write access.
- Research handoff opens a browser search for a user-entered query. This is an external browser workflow, not an in-app crawler, source verifier or automatic citation collector.
- File analysis uses Android's Storage Access Framework so the user explicitly selects a document. The current reader accepts text, source, Markdown and JSON MIME types, up to 80 KB. A tested validation policy rejects unsupported MIME types, oversized/empty content, likely credentials and composer overflow. PDF/Office parsing and unrestricted filesystem access are not implemented.
- Likely credentials and sensitive identifiers are blocked before file text is inserted into the chat composer. The file text is sent to the selected cloud provider only after the user presses Send.
- The last assistant response can be exported as Markdown through Android's Create Document picker.
- A document is never silently uploaded to a third party.

## Android action engine
- The app lists launcher activities visible through a narrow Android package-visibility query. It does not request QUERY_ALL_PACKAGES.
- Every app launch requires a confirmation dialog. Raphael logs its own app-launch request and outcome.
- The app does not read other apps' private data, control their UI, run arbitrary shell commands, or claim universal Android control.
- The voice page exposes microphone and notification permission requests. On Android 13+, notification permission is requested before microphone standby starts so the user has a visible stop control. Android's own permission manager remains authoritative.
- Activity monitoring is limited to actions performed by Raphael and its own execution reports; it is not system-wide surveillance.

## Voice
- One-shot dictation uses Android's installed speech recognition activity.
- Wake phrases: "Hey Raphael" and "Raphael, wake up".
- Wake standby is user-started, requires RECORD_AUDIO, runs as a microphone foreground service with a persistent notification and a Stop listening action. It is not hidden background listening.
- The foreground service relies on the Android speech recognition service. EXTRA_PREFER_OFFLINE is only a preference; offline recognition is not guaranteed, and the installed recognition provider may process audio remotely.
- A wake phrase can include a command in the same recognised utterance. The phrase itself is removed and the remaining text is sent to the app's Voice screen for review; it is not executed automatically.
- Text-to-speech supports interrupt/stop and lets the user choose from installed system voices. Android does not expose reliable gender metadata; the feminine-sounding preference is a best-effort name heuristic, not a guarantee. Users should preview and select their preferred voice.
- Speech recognition and TTS quality, language availability, microphone routing, foreground-service policy and OEM battery behavior require physical-device verification.

## Verification boundary
- Automated unit tests cover task/project/reminder validation, state transitions, codec round-trip, privacy sanitization and wake phrase parsing.
- GitHub Actions can validate compilation, unit tests and APK assembly.
- No physical Android device is attached to this CI environment. The microphone foreground service, actual installed speech recognizer, notification behavior, app launch visibility and TTS voices must be tested on a real device before Stage 4 can be marked fully device-verified.

## Stage 4 automated coverage added
- Operator model: project/task/reminder validation, status transitions, deletion constraints, bounded/sanitized activity and report logs, JSON codec round-trip.
- File analysis: MIME allowlist, size limit, empty content, likely secret rejection and composer limit.
- Voice: supported wake phrase matching, extraction of text after the phrase and unrelated speech rejection.
