# HomeHub

A daily planner and dashboard for Android, built with Kotlin and Jetpack Compose. The first piece is the supplement planner. Nothing leaves your phone.

## Supplement planner

- **Today**: what to take, grouped by morning, midday, evening and bedtime. Tick them one at a time or take a whole group at once. The week strip shows how each day went, and past days can be filled in.
- **Reminders**: one notification for each time of day, only if something is still untaken, with buttons to mark it taken or snooze it for 30 minutes. You set the times.
- **Schedules**: any mix of times and weekdays, the amount each time, and whether to take it with food. Changing a schedule doesn't alter past days.
- **Pill counts**: optional. The count goes down as you take them, with a warning when a week or less is left.

## Install

Every push to `main` builds a signed APK and publishes it on the [Releases](../../releases) page. Open it on your phone to install it. Updates install over the old version and keep your data, because every build uses the key in `keystore/`. That key is public, so it's only for sideloading.

## Build

You need JDK 17 and the Android SDK.

```sh
./gradlew testDebugUnitTest assembleRelease
```

Screenshots of each screen are written to `app/build/screenshots` by the tests.

## Font

Nunito, under the SIL Open Font License (`third_party/nunito`).
