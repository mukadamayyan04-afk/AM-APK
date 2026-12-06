# Stage 4 — Physical Android verification checklist

CI validates Kotlin compilation, unit tests and APK packaging, but it cannot verify microphone hardware, OEM battery policy or installed system speech engines. Perform these checks on a real device after installing the debug APK.

1. Open Voice. Confirm microphone and notification permission status.
2. Grant microphone permission. Start voice standby from the visible Voice screen.
3. Confirm Android shows the foreground-service notification and microphone privacy indicator.
4. Say "Hey Raphael, [a short harmless command]" and then "Raphael, wake up, [a short harmless command]". Confirm the recognised text appears for review and is not executed automatically.
5. Stop listening using the notification action. Confirm the service notification and microphone indicator disappear.
6. Use one-shot dictation and verify the transcript can be reviewed in Chat before sending.
7. Choose an installed TTS voice, preview speech, press Stop speech during playback, and verify it interrupts promptly.
8. Create a reminder for 1–2 minutes in the future. Confirm notification permission and channel are enabled. Record actual delivery delay; WorkManager is not an exact alarm.
9. Launch an installed app from Android Actions. Confirm the app opens only after the confirmation dialog.
10. Select a small text/Markdown/code file through the system picker, verify the preview is added to the composer, then confirm no provider request occurs until Send is tapped.
11. Export an assistant response as Markdown through the system document picker.

Record device model, Android version, speech-recognition provider, TTS engine/voice name, battery optimisation setting, test result and any OEM-specific failures. Do not mark voice or Android integration as device-verified until these checks have been performed.
