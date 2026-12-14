# ![](media/nemi-icon.png) Nemi

Nemi is a ridiculously small Android step tracker powered by Health Connect.
Set a daily goal, see how much you walked this week, and keep your step history
on your phone.

[<img src="https://f-droid.org/badge/get-it-on.png" alt="Get Nemi on F-Droid" height="80">](https://f-droid.org/packages/dev.sjaramillo.nemi/)

Nemi is a personal app with three priorities, in this order.

1. Be useful for daily step tracking.
2. Look beautiful.
3. Be as lightweight as possible.

Everyday interactions should feel thoughtfully designed, and step history should
be easy to take with you. The app is kept small by making careful choices about
what ships.

<p>
  <img src="media/home-light.png" alt="Nemi Home in light mode with synthetic step data" width="300">
  <img src="media/home-dark.png" alt="Nemi Home in dark mode with synthetic step data" width="300">
</p>

## What you can do

- Check today’s steps and your progress toward your daily goal.
- Browse past weeks and see your daily totals, weekly average, best day, and
  lifetime steps.
- Save a dated CSV backup or restore one from Settings.

## APK size

CI caps the unsigned release APK at **0.5 MB (500,000 bytes)**.

Nemi uses Java, Android framework Views, custom-drawn charts, and Android’s
built-in SQLite. The app ships without Kotlin, Jetpack Compose, AndroidX, or
other third-party runtime libraries. That saves space and means maintaining
the charts, activity lifecycle and result handling, and database access with
framework APIs.

## Device requirements

Nemi installs on Android 14 or later. Live phone steps require the system
Health Connect service, Android 14 (U) SDK Extension 20 or later, and a step
counter sensor. On GrapheneOS and other Android distributions, support depends
on the features shipped by the installed OS build. Nemi works independently of
Google Play Services and can display imported CSV history on devices without
native step tracking.

## How Nemi uses your data

In Settings, open Health Connect and tap **Allow steps access** to let Nemi read
steps recorded by your phone. Nemi stores daily totals and available hourly steps on your device, leaves
Health Connect data untouched, and never transmits your health data. Imported
CSV totals fill in dates when Health Connect has no total.

## Why Nemi?

The name comes from classical Nahuatl.
[*Nemi*](https://nahuatl.wired-humanities.org/content/nemi) means “to live,
exist, or dwell,” and
[*nenemi*](https://nahuatl.wired-humanities.org/content/nenemi) means “to walk
or wander.”

## Build from source

Install a JDK that meets the minimum in [settings.gradle.kts](settings.gradle.kts)
and the Android platform set by `compileSdk` in [app/build.gradle.kts](app/build.gradle.kts).
Set `sdk.dir` in the repository’s `local.properties` to the path of your Android
SDK installation. Run this from the repository root:

```sh
./gradlew :app:assembleDebug
```

See [AGENTS.md](AGENTS.md) for verification and device deployment.
See the [release guide](docs/releasing.md) for release signing and publication.

## Acknowledgements

Nemi began as a fork of [Pedometer](https://github.com/j4velin/Pedometer),
originally created by Thomas Hoffmann.

### CSV compatibility

Settings exports one row per available daily total and one per available hourly interval.
Filter to `period=day` when adding daily totals. Hourly detail can be incomplete.
The interval timestamps preserve both offsets, including when clocks go back.

Nemi restores mixed files, day-only or hour-only files, and headerless 0.1.0 backups.
The reader introduced in #140 restores daily rows from mixed files and warns that
hourly detail was skipped. The original 0.1.0 reader requires its headerless format.

Restoring an exact interval again updates its count. If a different backup interval
overlaps one already accepted, Nemi skips it and reports the conflict. Within a
file, the first distinct interval takes precedence and its last valid duplicate
sets the count. Adjacent intervals can both be restored.
