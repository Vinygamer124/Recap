# Personal Year Recap (Android)

Stages 1–5 of the build: foundation, database, data collection, main app UI, and home-screen widgets. (Stage 6, the extra test pass, was skipped on request.)

## Build on GitHub (no Android Studio needed)
Push the repo to GitHub: `.github/workflows/android.yml` builds the debug APK and runs the unit tests on every push / pull request (or run it by hand from the Actions tab). Download the APK from the run's **Artifacts**. Compile errors, if any, are in the job log. After the first successful run, commit the `room-schemas` artifact into `app/schemas/`.

## Open & run
1. Open this folder in Android Studio (Ladybug or newer). It will generate `gradlew` / `gradle-wrapper.jar` and sync.
2. If a version in `gradle/libs.versions.toml` is rejected, bump to the newest stable one.
3. Run on a device/emulator (minSdk 26). Room exports its schema to `app/schemas/` on first build — commit it.

## What exists
- Material 3 theme (dynamic color + fallback palettes), Be Vietnam Pro (7 weights in `res/font`).
- EN / VI resources, per-app language (AppCompat + `locales_config.xml`), persisted in DataStore.
- Room v1: app_usage, usage_sessions, hourly_usage, daily_stats, monthly_stats, yearly_stats,
  notification_stats, battery_stats, milestones, collection_metadata.
- Settings screen: language, theme, dynamic color, privacy text, per-source data status, clear all data.
- Tests (JVM): `TimeUtilsTest`, `UsageEventParserTest`, `DayAggregatorTest`, `ChargingTrackerTest`, `DomainTest` (periods, overview, ranking, habits, milestones, charts). Instrumented: `DaoTest`.

## Stage 3: collection (what it does and its honest limits)
- **App usage**: `UsageStatsManager.queryEvents` -> foreground sessions -> per-day / per-app / per-hour aggregates -> monthly & yearly roll-ups. Idempotent (unique session key), incremental (checkpoint in `collection_metadata.cursorMs`), DST-safe.
- **History**: Android keeps only roughly a week of detailed events, so the first sync imports whatever exists (max 14 days requested). Days before the oldest returned event are *not written* (unknown, not zero). After a gap > 5 days the unverifiable days are also left unwritten.
- **Screen-on / unlock estimate**: screen-interactive and keyguard-hidden events, **API 28+ only**; shown as an *estimate*, `null` before coverage starts or on API < 28.
- **Notifications**: counts per app per day via a listener the user must enable. Skips ongoing notifications, group summaries, own app, and repeated updates. Never reads title/text. Counting starts the day access is enabled.
- **Battery**: level + charging state need no permission. Plug/unplug is exact while the process is alive (dynamic receiver; manifest registration is not allowed on API 26+), otherwise approximated at the next sync. The first observation is only a baseline.
- **Scheduling**: unique periodic work (~3 h, battery-not-low) + unique one-shot on app open/resume; an in-process mutex prevents overlapping syncs.
- Sessions > 12 h are discarded as likely missing a "paused" event (counted in `ParsedUsage.discardedSessions`).
- Known gap: notification access disabled then re-enabled leaves the disabled period as 0 rather than unknown.
- DB schema v1 was edited in place (new `screen_events` table, `unlockEstimate`, `cursorMs`). If you already installed stage 1–2, uninstall the app and delete `app/schemas/*` before building.

## Stage 4: screens
- **Onboarding** (5 steps): intro, privacy, Usage Access (with explanation *before* opening system settings), optional Notification access, live data-collection status. Never requests anything silently.
- **Home**: greeting, Week / Month / Year chips, total + daily average + change vs the previous period of the same length, tappable bar chart, most-used app (icon + name), recap shortcuts, highlights. Distinct states for *no permission*, *collecting*, *permission revoked* and *partial coverage*.
- **Statistics**: Apps (sort by duration / sessions / days used, rank change vs previous period, NEW badge, categories when Android reports them), Habits (7x24 tappable heatmap, time-of-day, peak hours, weekday vs weekend, unlock *estimate* with chart), Notifications, Battery.
- **Recap stories**: full-screen pager (swipe or tap edges), progress segments, animated count-up, gradients, milestone page, and a **share card** rendered as a PNG (Be Vietnam Pro) and shared through a FileProvider. Unavailable metrics say so instead of showing 0.
- **Milestones** are recomputed after each sync from recorded rows only: first tracked day, longest complete day, most active month, most-used app, longest streak of consecutive active days.
- Averages and "highest/lowest day" ignore today and the partial first day. Weekend = Saturday/Sunday.
- Periods: Week = last 7 days, Month = this month so far, Year = this year so far (compared with the same span of the previous month/year).
- Domain code uses Room entities directly as models (pragmatic shortcut, noted for a later refactor).

## Stage 5: widgets (Jetpack Glance)
- Six widgets: **2×2** compact screen time, **4×2** screen time + most-used app, **4×4** dashboard (bar chart, top 3 apps, unlock estimate), **weekly recap**, **yearly recap**, **usage trend chart**.
- All data comes from the local database through the same use cases as the app. No data yet / no permission => the widget says so instead of showing zeros. Any failure while loading degrades to that same message.
- A tap opens the matching screen (home, statistics, weekly/yearly story) via a validated deep link (`DeepLinks`, `singleTop` activity).
- **Updates**: `UsageSyncWorker` refreshes all placed widgets after every sync (~3 h) and the Widgets screen refreshes them when a setting changes. `updatePeriodMillis` is 0 on purpose (no extra system wake-ups). The 7-day window rolls forward at the next sync, not exactly at midnight.
- **Widgets tab**: color style (Dynamic / Violet / Teal / Sunset), widget theme (system / light / dark), period for the flexible widgets, live previews built from the same formatted model as the real widgets, sizes, and "Add to home screen" (pin request).
- **Language**: widgets render with the in-app language (en / vi) by wrapping the context with the stored language.
- Limits: Glance/RemoteViews cannot use custom fonts, so widgets use the system font (Be Vietnam Pro is used everywhere inside the app and on the share card). Rounded widget corners need Android 12+. Settings are global per widget type, not per placed instance.

## Not yet implemented
Instrumented UI / localization / widget tests (stage 6 skipped), final polish pass.
