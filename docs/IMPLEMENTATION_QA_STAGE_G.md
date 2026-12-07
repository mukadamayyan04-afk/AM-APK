# OpenRaphael implementation QA — Stage G

## Automated verification

Run the repository workflow on the final commit. Required gates:

- `gradle :app:testDebugUnitTest`
- `gradle :app:assembleDebug`
- `gradle :app:connectedDebugAndroidTest`
- Confirm the debug APK artifact is uploaded and downloadable.

A passing compile or unit-test job alone is not a complete verification; the emulator instrumentation job must also pass.

## Manual Android checklist

Record device model, Android version, app version/commit, and result for every check.

### Navigation and accessibility

- [ ] Home, Chat, Voice, and Tasks remain the four primary bottom-navigation destinations.
- [ ] Top-left menu opens and closes; each enabled secondary destination opens the correct screen.
- [ ] Disabled feature destinations are not shown in the drawer.
- [ ] TalkBack announces the menu icon as “Open navigation menu”.
- [ ] TalkBack announces each bottom-navigation destination and its selected state.
- [ ] All visible text buttons/cards have understandable spoken labels; decorative icons are skipped.
- [ ] Touch targets are usable and no controls overlap at the device's font/display scaling.

### Optimistic updates and persistence

- [ ] Complete a task and verify the list updates immediately and remains correct after leaving/reopening the screen.
- [ ] Save/edit a project and task; verify one record is created/updated, not duplicated.
- [ ] Save/edit a memory; verify the saved list updates and survives process restart.
- [ ] While a memory save is pending, verify the Save button and conflicting edit/delete actions are disabled.
- [ ] Verify validation errors do not leave the UI stuck in a busy state.
- [ ] If storage failure can be safely simulated in a test build, verify optimistic state rolls back and an actionable error is shown.

### Pagination and search

- [ ] With more than 26 records, Load more reveals the next cumulative set without duplicates.
- [ ] Search memory, change the query, and verify the visible page resets to the first page.
- [ ] Verify stable ordering across refresh/reopen for records with equal timestamps.
- [ ] Verify the Load more action disappears when all matching records are visible.
- [ ] Test an empty result and a list smaller than one page.

### Local data and privacy

- [ ] Verify memory and chat history behavior matches the user's explicit history setting (OFF by default).
- [ ] Clear conversation history and verify it remains empty after reopening.
- [ ] Delete a memory and verify it is absent after reopening.
- [ ] Confirm API credentials are not displayed in logs, usage history, or activity reports.
- [ ] Confirm local vault reads/searches do not cause visible typing or scrolling stalls.

### Background work and reminders

- [ ] Queue a background AI task while online and verify it progresses to a terminal status.
- [ ] Queue a task while offline; verify it waits for connectivity and does not lose its encrypted task payload.
- [ ] Verify a terminal background task is not executed again by a duplicate worker invocation.
- [ ] Retry a failed task intentionally and verify it creates a new task entry.
- [ ] Create, reschedule, and cancel a reminder; verify only the latest schedule can notify.
- [ ] Disable notification permission and verify the app records a non-delivery status without crashing.
- [ ] Record actual reminder delivery delay; WorkManager is not an exact alarm and Android/OEM battery policy may defer execution.

## Known verification boundaries

- The app has no app-owned backend, SQL database, ORM, or server-side record-list endpoint. SQL N+1 query counts, database indexes, and server cursor pagination are not applicable to the current architecture.
- WorkManager provides durable on-device scheduling, not exactly-once remote AI execution. A process interruption after a provider accepted a request but before the result is persisted can lead to a retry; provider-side idempotency is not currently available.
- Physical-device TalkBack, OEM battery behavior, microphone, TTS engine, and notification delivery cannot be certified by emulator CI.
- Do not describe the APK as production-certified until the physical-device checklist is completed and recorded.
