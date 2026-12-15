# Changelog

## Unreleased

### Added

- Swipe the Weekly Rhythm chart or the hourly chart to browse dates. Charts
  follow your finger, snap into place, and fill their bars after the slide.
  At the latest day or week, the chart stretches and springs back.

## 0.2.0 — 2026-12-13

### Added

- Tap a day in Weekly Rhythm to see its hourly steps. CSV backups now include
  available hourly data, and existing daily-only backups still restore.
  [#148](https://github.com/sjaramillo10/Nemi/pull/148)
- The Today ring animates increases in goal progress and celebrates reaching the
  daily goal once per day. [#152](https://github.com/sjaramillo10/Nemi/pull/152)

### Changed

- Nemi’s F-Droid description makes it easier to find as a step counter and
  explains how step tracking, history, and backups work.
- New F-Droid screenshots show goal progress, weekly history, and hourly steps
  in light and dark themes, plus where to connect Health Connect and manage CSV
  backups.
- Browse hourly steps across dates in a full-screen view, with a total for the
  hours recorded. Back returns to your place in the weekly chart.
  [#153](https://github.com/sjaramillo10/Nemi/pull/153)
- The Close button in dialogs now sits at the trailing edge.
  [#153](https://github.com/sjaramillo10/Nemi/pull/153)
- Settings slides over Home and follows predictive Back gestures. Returning
  preserves the selected week and scroll position.
  [#152](https://github.com/sjaramillo10/Nemi/pull/152)
- New CSV backups use calendar dates inside the file and suggest a filename
  like `Nemi_2026-11-27.csv`.
  [#147](https://github.com/sjaramillo10/Nemi/pull/147)
- Settings explains which phone steps Nemi reads and why Health Connect may
  show a different total. [#145](https://github.com/sjaramillo10/Nemi/pull/145)

### Fixed

- Home no longer briefly shows the Health Connect status card during routine
  startup sync. [#152](https://github.com/sjaramillo10/Nemi/pull/152)

## [0.1.0](https://github.com/sjaramillo10/Nemi/releases/tag/0.1.0) — 2026-11-27

- First release. Track daily steps from Health Connect, set a step goal,
  browse weekly history, and back up or restore daily step totals with CSV.
