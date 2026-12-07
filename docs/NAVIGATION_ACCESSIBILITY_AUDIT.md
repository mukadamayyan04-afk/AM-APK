# Stage A — Navigation and control audit

Audit baseline: `main` at `1a84f76c471b1658a8a4e139f84f6e8a78d4a6af` (2026-12-07).

## Scope and preservation

This audit intentionally preserves the current HAIRA dashboard and branding in `RaphaelInterfaceScreens.kt`. No screen, route, feature flag, provider, or stored user data is removed or renamed.

## Navigation inventory

The app exposes four primary bottom-navigation destinations: Home, Chat, Voice, and Tasks. Secondary destinations are in the top-left navigation drawer:

| Destination | Drawer label | Purpose |
|---|---|---|
| agents | AI Agents | Specialist agent selection |
| automation | Automation | Background AI tasks and reminders |
| memory | Memory Center | Saved memory and conversation-history controls |
| providers | Model Manager & API Control Center | Provider selection, credentials, usage |
| permissions | Privacy & Security | Android actions and permission guidance |
| activity | Task History & Activity | Activity and execution reports |
| features | Feature Configuration | Feature availability |
| prompts | Custom Prompt Center | Custom prompt create/edit/activate/delete |
| settings | Settings | Settings hub |
| guide | Help & Support | Offline quick-start guide |

The drawer applies feature-availability filtering. Navigation selection closes the drawer and routes through the existing NavHost. The bottom bar is restricted to the four primary destinations.

## Icon-only controls

| Screen | Control | Accessible label / behavior |
|---|---|---|
| App shell | Top-left menu icon | `Open navigation menu`; opens the secondary-destination drawer |
| Quick Start | Section illustrations | Non-interactive images with section-specific content descriptions |
| Quick Start | Decorative check icon | Decorative; content description is null |

No other icon-only action was found in the inspected screen source files. Text buttons, cards, chips, switches, dropdown items, and dialog actions have visible text labels. This is a source-level inventory, not a claim of automated accessibility certification.

## Action inventory by screen

- Home dashboard: quick access cards for Chat, Voice, Memory, Agents, Tasks, and Settings; provider settings and activity links.
- Chat: agent selector, file attachment (when enabled), chat/history actions, and send action.
- Voice: voice start/stop, permission request, review-in-chat, voice selection, speak, and stop-speech actions.
- Tasks/operator: create project/task/reminder, open Android actions, edit/delete project, complete/delete task, cancel reminder, load-more controls, and dialog confirm/cancel.
- AI Agents: select an agent.
- Automation: choose agent, enqueue background task, refresh jobs, retry failed task, load more, and open task management.
- Memory: enable/disable history, clear history, save/update/delete memory, search, edit, and load more.
- Provider center: select/save provider settings, save/remove credentials, refresh/load usage history.
- Android actions: refresh supported apps, select app, submit research request, and confirm/cancel supported action.
- Custom Prompt Center: create, reset, save/update, activate, edit, delete, and load more prompts; replacement confirmation.
- Activity: refresh, load more activity, and load more execution reports.
- Settings hub: open feature, prompt, provider, and permission settings.
- Quick Start: informational content only.

## Findings and follow-up

1. The current navigation structure already meets the 4-primary-actions plus secondary-drawer pattern; do not restructure it without a usability regression.
2. The app shell's menu icon has an explicit accessibility description. Bottom-navigation icons have destination-specific descriptions. Drawer icons are decorative because each item also has a visible text label.
3. The main remaining reliability concerns are not navigation defects: optimistic mutation concurrency/rollback, pagination reset and sorting consistency, and durable background-job state. These are handled in Stages B, C, and E.
4. A manual screen-reader and touch-target pass is still required on a physical Android device. Source inspection alone cannot certify TalkBack behavior, contrast, or touch-target sizing.

## Stage A verification

- [x] Source-level route and control inventory completed.
- [x] Confirmed four primary bottom-navigation destinations and secondary drawer destinations.
- [x] Confirmed current HAIRA dashboard is preserved.
- [ ] Physical-device TalkBack and touch-target verification remains a manual QA item for Stage G.
