# OpenRaphael local data performance

## Current architecture findings

The Android app has no hosted application backend, no SQL database, no ORM, and no app-owned server record-list endpoints. Projects, tasks, reminders, activity, execution reports, memory, prompts, and chat history are stored on-device (encrypted JSON vaults or local preferences). Provider usage records are metadata-only local preferences. The cloud AI provider HTTP calls are request/response APIs, not OpenRaphael-owned list endpoints.

## Pagination

Local list screens use a configurable page size of 26 and cumulative "Load more" presentation. Lists are sorted by stable timestamp plus record ID where the model has one; installed apps use package name. Search changes reset the visible page. There is no OFFSET/keyset server pagination to implement until a backend/database exists. Current local stores are bounded (for example tasks 500, memory 500, activity 300, reports 100, prompts 100, usage 200), so local pagination improves rendering and screen navigation rather than reducing database load.

## N+1 audit

Database query count for local-only screens is zero because there is no database connection or ORM. There is therefore no SQL N+1 pattern to count, no eager-loading relationship to add, and no SQL index to create. Adding a database solely to add indexes would make this app more complex without solving an existing problem. If a backend/database is introduced later, instrument representative screen requests and query counts first, then batch related records and add indexes based on measured query plans.

## Optimistic UI

Reversible local edits and status changes can update Compose state immediately while encrypted persistence runs on Dispatchers.IO. On persistence failure, the previous UI state is restored and an error is shown. Permanent deletes, clearing history, removing credentials, and other destructive actions remain non-optimistic and must use an explicit action/loading flow.

## Background work

WorkManager is the selected queue because it is already a project dependency and is used for reminders. It is free as an Android library and requires no separate hosting, Redis, or queue service. A background AI task stores its prompt and result in the encrypted local vault; WorkManager receives only an opaque task ID, requires network connectivity, and retries transient failures with exponential backoff. Interactive chat streaming remains foreground for responsiveness. WorkManager is an on-device queue, not a server queue; jobs can be delayed by Android Doze and OEM battery policies. No fire-and-forget coroutine is used for durable work.
