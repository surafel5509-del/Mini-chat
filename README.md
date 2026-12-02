# MINI CHAT

A production-shaped, native Android messenger: Kotlin + Jetpack Compose (Material 3), MVVM with
Hilt, Supabase (Postgres + Auth + Realtime + Storage) as the backend, Coil for images and FCM for
push notifications.

Yellow `#FFD43B` on white in light mode, charcoal `#101114` on `#191B20` in dark mode — the brand
lives in `design/theme`.

---

## Feature tour

| Area | What you get |
| --- | --- |
| **Auth** | Welcome → sign up (display name, email, password), sign in, email verification notice, password reset by emailed link, in-app password update after the deep link returns. |
| **Home** | Conversation list ordered by last activity, unread badges, online dots, typing indicator, pin/mute, pull-to-refresh style shimmer, local search over names and message previews, long-press action sheet. |
| **Chat** | Realtime 1:1 messaging, optimistic send with `Sending → Sent → Read` ticks and tap-to-retry, reply previews, edit, delete-for-everyone, emoji reactions, day dividers, "is typing" bubble, forward to another chat, copy, message info, paging older history. |
| **Contacts** | Search people by display name or `@username`, recent peers, start a conversation in one tap, block and report from the same screen. |
| **Profile** | My profile, other people's profiles (last seen, bio, block/report/unblock), edit profile with avatar upload to the `avatars` storage bucket. |
| **Settings** | Theme (light / dark / follow system), notification master switch + sound + vibration + previews, read receipts, typing indicators, blocked users, about, sign out. |
| **Groups** | Create a group with a name, an optional photo and any number of people, then chat in it with the same features as 1:1 — sender names and avatars on bubbles, a shared wallpaper, accent and bubble colours, group "seen by" with mini profiles, and typing bubbles that name who is typing. |
| **Group appearance** | Per-group editor (background wallpaper, name colour, your own message bubble colour) with eight ready-made presets plus a live preview; the theme is stored on the conversation so every member sees the same thing. |
| **Status notes** | Pin a note to your profile for 1 hour up to 7 days; the home screen shows an edit bar and friends see the note on your profile. Expired notes disappear on their own. |
| **Group calls** | Multi-party **voice and video rooms** (up to 16 people) over LiveKit: pick people from a roster, name the room, then join a grid of live tiles with per-tile mute indicators, mute/speaker/camera/flip controls, host "end for all", leave, and a live roster that survives people joining late. Invites arrive as full-screen call notifications; everything is logged in **Calls → Group calls**. |
| **Game arena** | Premium group gaming: **Chess** (full rules — check, checkmate, stalemate, castling, en passant, promotion, clocks, draw offers, resignation, rematch) and **Ludo** (2–4 players, dice, safe squares, capture, home lane, win detection), all validated server-side. Creator hosts a lobby, invites group members in realtime, everyone else spectates and queues FIFO for the next seat while winners keep theirs. Per-game chat, LiveKit voice room (`game_<id>`), spectator/queue panel, match history and personal record. |
| **Calls** | One-to-one **voice and video calls** over LiveKit: outgoing ringing, incoming full-screen notification with Accept/Decline, mute, speaker, camera on/off, front/back switch, live duration timer, reconnect handling, call log with redial, and every call (caller, callee, type, status, duration, timestamp) stored in Supabase. |
| **Push** | `FirebaseMessagingService` renders grouped notifications that deep-link into the conversation; device tokens are registered per user in `device_tokens`. Disabled safely when no Firebase project is configured. |
| **Security** | Session tokens in `EncryptedSharedPreferences`, no secrets in the APK besides the Supabase *publishable* key, Postgres row level security on every table. |

Minimum SDK 26 (Android 8.0), target SDK 36, compile SDK 37.

## Download the built APK

Every push to `arena/8de85148-mini-chat` is built by GitHub Actions. When the build is green the
workflow publishes:

* a **GitHub Release** named `build-<short-sha>` with `app-debug.apk` and `app-release.aab`
  attached — open <https://github.com/surafel5509-del/Mini-chat/releases> and download
  `app-debug.apk`;
* the same files as the **`minichat-apk` workflow artifact** on the run page;
* the raw Gradle log as a comment on issue **#1** and in `ci-logs/`.

Install it on a device or emulator:

```bash
adb install -r app-debug.apk
```

The debug APK is signed with the standard Android debug key (`applicationId com.minichat.app.debug`),
so it installs without any extra setup. The release APK produced by CI is **unsigned** until you add a
keystore — see below.

---

## Project layout

```
app/src/main/java/com/minichat/app
├── MainActivity.kt              edge-to-edge host, splash gate, deep links (minichat://chat/<id>)
├── MiniChatApplication.kt       Hilt app, Coil loader, notification channels
├── RootViewModel.kt             session + theme + push token wiring
├── core/                        datastore, encrypted session, presence, utils, DI modules
├── data/                        DTOs, repositories, Supabase realtime service
├── domain/                      models + repository contracts (UI never sees Supabase types)
├── design/                      theme (colour, type, shape) and reusable components
├── feature/
│   ├── auth/       welcome, login, register, password recovery
│   ├── home/       conversation list
│   ├── chat/       chat screen, bubbles, composer, emoji picker
│   ├── contacts/   people discovery
│   ├── profile/    my profile, user profile, edit profile
│   └── settings/   settings hub and sub-screens
├── navigation/                  Routes + NavHost
└── notifications/               channels, helper, FCM service, token manager
```

Architecture in one sentence: Compose screens observe immutable `UiState` from Hilt view models,
view models talk to repository interfaces, and the only place that knows Supabase exists is
`data/`.

---

## Backend

The Supabase project is configured in `app/build.gradle.kts` and can be overridden without touching
source:

```properties
# local.properties or environment
SUPABASE_URL=https://<project>.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_xxx
PUSH_NOTIFICATIONS_ENABLED=true|false
```

Schema, RLS policies, views and RPCs live in [`supabase/migrations`](supabase/migrations) and
[`supabase/README.md`](supabase/README.md) explains how to apply them, how to seed test users and how
to deploy the push notification Edge Function.

### Tables

`profiles`, `conversations`, `conversation_members`, `messages`, `message_reactions`, `user_blocks`,
`user_reports`, `device_tokens`, `calls` + the `conversation_overview` view and the RPCs
(`get_or_create_direct_conversation`, `mark_conversation_read`, `heartbeat`, `register_device_token`,
`start_call`, `answer_call`, `decline_call`, `end_call`, `active_call`, `call_history`,
`expire_stale_calls`, `start_group_call`, `join_group_call`, `decline_group_call`, `leave_group_call`,
`end_group_call`, `active_group_call`, `group_call_participants`, `group_call_history`).
Group appearance adds `conversations.wallpaper|bubble_color|accent_color` plus the
`conversation_theme`, `update_conversation_theme` and `conversation_receipts` RPCs (see
`supabase/migrations/20261108000001_group_themes.sql`). Status notes use the existing
`notes` table with `set_my_note` / `delete_my_note`.

### Game arena

Every group profile has a **Games** entry. The arena is deliberately server-authoritative: the Android
client never writes a `game_*` table and never decides a move, a result or a seat.

* Tables: `game_sessions`, `game_participants`, `game_invitations`, `game_queue`, `game_moves`,
  `game_events`, `game_chat_messages`, `game_match_results` — all with RLS **read-only** policies
  (group members can read, only the SECURITY DEFINER RPCs can write).
* RPCs: `game_create`, `game_invite`, `game_invite_cancel`, `game_respond`, `game_join`, `game_ready`,
  `game_start`, `game_cancel`, `game_leave`, `game_rematch`, `game_chat_send`, `game_detail`,
  `game_list`, `game_invitations_for_me`, `game_stats`, `game_tick`, plus the engines
  `chess_move` / `chess_resign` / `chess_offer_draw` / `chess_respond_draw` and
  `ludo_roll` / `ludo_move` / `ludo_pass`.
* Chess state lives in `game_sessions.state` (`board`, `turn`, `castling`, `ep`, `clocks`, `last_move`,
  `draw_offer`) and is only mutated by `chess_move`; Ludo keeps `seats`, `tokens` (steps: `-1` base,
  `0..50` ring, `51..55` home lane, `56` home), `turn` and `dice`.
* Rotation is atomic: when a match ends, the loser leaves the seat, the winner keeps it, the first
  person in `game_queue` becomes the challenger and the next match starts in the same session
  (`match_no + 1`).
* Realtime: the six mutable game tables are in the `supabase_realtime` publication, so the app
  refreshes on every change and resyncs via `game_detail` when it reconnects.
* Group chat gets a system message when a game is created, starts and finishes.
* Game voice rooms reuse the same `livekit-token` function: the body `{ "game_id": "<uuid>" }` returns
  a token for room `game_<uuid>` after checking group membership and game access. No new secrets, no
  second LiveKit backend.

### Calling setup (LiveKit)

Calls are signalled through Supabase and carried by [LiveKit](https://livekit.io). The Android app
never holds a LiveKit secret: it asks the `livekit-token` Edge Function for a short-lived token, and
that function re-checks that the caller is a party to the call before minting it.

1. Create a free LiveKit Cloud project and copy the **WebSocket URL**, **API key** and **API secret**.
2. Add them to the Supabase project as Edge Function secrets:

   ```bash
   supabase secrets set LIVEKIT_URL=wss://<project>.livekit.cloud \
                        LIVEKIT_API_KEY=<key> \
                        LIVEKIT_API_SECRET=<secret>
   ```

3. Deploy the function (already versioned in this repo):

   ```bash
   supabase functions deploy livekit-token
   ```

4. Nothing else to configure — the app probes `{"action":"health"}` on the function and, if the
   secrets are missing, tells the user that calling is not configured instead of failing silently.

The function serves both call styles: send `{"call_id": "<uuid>"}` for a one-to-one call or
`{"group_call_id": "<uuid>"}` for a group room. Either way it re-checks membership server side before
minting a token, so a client can never join a room it was not invited to.

Without the LiveKit secrets the rest of the app keeps working: call buttons show a clear error and
no call rows are created.

Storage bucket `avatars` (public read, 5 MB limit, owner-only writes).

---

## Build

```bash
# debug APK
./gradlew :app:assembleDebug
# release APK + App Bundle (requires a keystore, see below)
./gradlew :app:assembleRelease :app:bundleRelease
```

Outputs land in `app/build/outputs/apk/…` and `app/build/outputs/bundle/…`.

### Signing a release build

Create a keystore and put the four values in `local.properties` (never commit them):

```properties
MINICHAT_KEYSTORE_PATH=/absolute/path/minichat-release.jks
MINICHAT_KEYSTORE_PASSWORD=…
MINICHAT_KEY_ALIAS=minichat
MINICHAT_KEY_PASSWORD=…
```

Without those values the release variant is built **unsigned** — it compiles and can be inspected,
but Android will refuse to install it. Debug builds are signed with the standard debug key and
install normally.

### Continuous integration

`.github/workflows/android.yml` builds the debug APK, the release APK and the AAB on every push,
publishes a readable build log to issue **#1**, and commits build outputs to `ci-logs/`.

---

## Push notifications (optional)

1. Create a Firebase project, add an Android app with package `com.minichat.app`.
2. Drop `google-services.json` into `app/`. The Google Services plugin applies itself only when that
   file exists, so the project builds fine without it.
3. Set `PUSH_NOTIFICATIONS_ENABLED=true`.
4. Deploy the `notify-message` Edge Function described in `supabase/README.md` so inserts into
   `messages` fan out through FCM.

Without these steps the app is fully functional; only background push is missing.

---

## Testing

```bash
./gradlew :app:testDebugUnitTest
```

Unit tests cover validators, time formatting and repository mapping helpers.
