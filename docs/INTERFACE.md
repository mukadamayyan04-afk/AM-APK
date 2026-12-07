# Stage 5 — Raphael Interface

## Visual system
- Dark navy dashboard with blue/cyan accents.
- Lightweight Compose pulse animation for the circular Raphael core.
- Animated voice activity bars; no animated character or 3D avatar.
- Rounded system cards, readable labels and scrollable secondary screens.

## Navigation
Primary navigation: Home, Chat, Voice and Tasks.

A labeled navigation drawer exposes the secondary destinations:
1. Agent Center — seven role-based assistant profiles; opens the existing cloud chat.
2. Automation Center — reads the real local WorkManager reminder records and links to task management.
3. Memory Center — existing encrypted, user-controlled memory screen.
4. AI Provider Center — existing Gemini/OpenAI/OpenRouter provider configuration.
5. Permissions Center — live microphone/notification status, Android app-settings handoff and explicitly confirmed app launching.
6. Activity Logs — reads local operator activity and execution reports.
7. Settings — links to provider, feature, prompt and permission centers.
8. Feature Configuration — persistent feature switches and implementation-status descriptions.
9. Custom Prompt Center — local saved prompt library.

The Task Manager is the existing Operator screen, and Voice and Chat retain their existing functional screens. The task/project/reminder lists use one vertically scrollable lazy list with stable item keys; destructive deletes and reminder cancellation require confirmation and run persistence off the main thread.

## Feature configuration
Feature flags are stored in app-private SharedPreferences. Disabling a feature hides its corresponding dashboard shortcut, primary navigation item, or Explore destination. Agent selection and file attachment are also gated in chat. Provider and settings controls remain available so the user can re-enable modules.

Implementation status labels intentionally distinguish implemented capabilities from limited ones. For example, agent profiles are prompt presets, reminders are deferrable WorkManager jobs, and Android actions are limited to supported visible app launches.

## Custom prompts
- Prompt name and body are saved locally.
- Multiple prompts can be retained.
- One prompt can be active at a time; only its body is appended to the cloud chat context.
- Duplicate names trigger an explicit replacement confirmation.
- Editing a selected prompt updates only after the user presses Save changes.
- Deleting the active prompt clears activation.
- Deactivate and Restore defaults clear the active custom prompt without deleting the saved prompt library or modifying built-in agent instructions.

## Privacy and safety
- Custom prompt text is local until the user sends a chat message while that prompt is active.
- Active prompt content is then included in the request to the configured cloud provider.
- Feature flags and saved prompt text are not API credentials.
- Provider credentials remain in the existing Android Keystore-backed store.
- Android permissions continue to be granted/revoked by Android Settings; a feature toggle cannot grant a system permission.

## Validation
CI runs the Android unit-test task and assembles a debug APK, then uploads the openraphael-debug-apk artifact.
A successful CI build verifies compilation, unit tests and APK packaging. It does not replace physical-device layout, accessibility, voice or lifecycle testing.
