# PhoneProof

[![test](https://github.com/saifcs50-cs50/phoneproof/actions/workflows/test.yml/badge.svg)](https://github.com/saifcs50-cs50/phoneproof/actions/workflows/test.yml)

PhoneProof is an Android app I'm building. It runs hardware diagnostics on a second-hand
phone, grades the result, and writes a PDF report that a seller can hand to a buyer.

A used-phone listing can say "battery 90%, genuine, no repairs" and nobody can check it. PhoneProof measures what
the hardware reports (battery capacity, bootloader state, real RAM and storage, display refresh rate, charging power,
throttling, radios) and writes down the raw numbers behind every verdict, so a grade can be argued line by line.

<p>
<img src="docs/run-screen-running.png" width="270" alt="The Run screen during a run: finished checks with their results, the current one, and a Stop button">
<img src="docs/run-screen-done.png" width="270" alt="The Run screen after a run: grade C, 76 out of 100, what was not covered, Share PDF, and the result of each check">
</p>

Both screenshots are from an Android 15 emulator, which is why the firmware check fails.

It is still early. The app has one screen: it runs the automatic checks, shows each result as it arrives, grades the
phone and shares the PDF. Guided tests that need a person (touch, buttons, camera, audio) are not written.
123 JVM unit tests cover the result rules, test ordering, timeouts, device age, the spec catalogue, grading, the
signed payload, parts of the diagnostics' judgements and of the PDF, and the screen's state logic. Running the
diagnostics, PDF drawing and Keystore
signing need a device, so only the 2 instrumented tests exercise them end to end.

What was checked where, on 22 December 2026:

- **On a phone:** the 2 instrumented tests passed on an Android 17 phone. That was before the Run screen existed and
  before the device-age change below. The screen itself has not been run on a phone yet.
- **On an Android 15 emulator:** both instrumented tests passed on the current code, and the minified release build
  loaded the catalogue and started a run, which I stopped at its first permission question. I went through the Run
  screen by hand (light and dark, 200% font size, landscape, permissions allowed and refused) before the latest
  wording changes, not after them.

Since then (28 December 2026) a round of fixes to grading, the checks, the report and the screen has been covered
by JVM unit tests, lint and a release build only. None of it has been run on a phone or an emulator, and the
screenshots are from before it.

See [What works](#what-works).

I developed this privately from August 2026 and squashed the history when I published it, which is why the first
commit is so large.

## What works

| Area | State |
|---|---|
| 13 automatic tests in `core-diagnostics`, 11 of them in a quick run (identity, bootloader/root/ROM integrity, spec verification against a catalogue, battery health, charging power, storage speed, thermal throttling, display capability, sensor inventory, cellular, Wi-Fi/Bluetooth/NFC, GPS, device age) | Written. In the instrumented run on an Android 17 phone (22 December 2026) the quick report completed 10 of its 11 tests. One of those 10 was the old device-age estimate, which has since been replaced |
| Test framework: runner, dependency ordering, permission checks, timeouts | Written; 17 JVM unit tests cover ordering, result invariants and the timeout, whose clock stops while a permission question is open |
| Device age | Reported as bounds, not an estimate: the oldest app install gives a minimum and the model's launch year a maximum. Android hides most other apps' install dates, so "can't tell" is a common answer. It never affects the grade. 9 JVM unit tests |
| Grading engine with traceable deductions, coverage caps and per-measurement confidence | Written; 20 JVM unit tests |
| PDF renderer (A4, pagination, charts, touch heatmap, photos) | Written; exercised by the instrumented end-to-end test, which needs a device. Its text fitting, some wording and layout rules, text contrast and all-or-nothing file writing have 11 unit tests |
| Report signing (EC P-256 key in the Android Keystore) and a device fingerprint | Written; the instrumented test checks that a signed report verifies and an edited one doesn't, which needs a device; 11 JVM unit tests cover the text that gets signed, replacing a damaged key and the screen part of the fingerprint |
| Device spec catalogue (`device_specs.json`, 47 models) | Partial. Only one row is marked `verified`; the rest are compiled from published specifications and the counterfeit check softens its findings for them. 3 JVM unit tests check that it parses and has no duplicate models |
| Run screen in `app`: live results, permission questions, stop, grade, PDF sharing | Written; 29 JVM unit tests cover its state logic, and I checked the layout by hand on an emulator (before the 28 December changes) |
| `:feature-wizard`, `:feature-shop` | Placeholders (empty modules) |
| Guided tests, audio loopback, camera analysis | Not started (only the `GuidedTest` / `InteractionHost` contract exists) |
| Price matrix and shop mode | Only the data models exist; no price engine, no UI |
| Checking a PDF someone sends you, key attestation, IMEI entry/check, Play Integrity | Not started |

## Rules the code enforces

- A `Pass`, `Warn` or `Fail` result can't be constructed without at least one measurement, and a `Pass` can't
  carry a major or critical finding (`TestResult`).
- A test that throws, a denied permission and a timeout all become skipped results, so nothing turns into a pass
  by accident. A radio that is switched off, a phone with no SIM, charging at 80% or more and a heat or GPS check
  with the app off screen are skipped for the same reason.
- Each measurement carries a confidence level. A figure the test itself contradicted (for example a battery figure
  that disagrees with the cycle count) is reported but costs nothing in the grade. A low-confidence one costs a
  quarter.
- Skipped and unsupported tests lower the report's coverage and cap the best possible grade. They never count as
  passes. Coverage is counted check by check, weighted by category; battery health and bootloader/root count six
  times inside their category. Under 35% coverage the best grade is D, under 54% C, under 85% B.
- The letter follows the rounded score, so a printed 80 is a B.
- Where a healthy phone could be at fault, the finding is soft. A mismatch against a catalogue row that is not
  verified costs 3 points and is not called counterfeit. Slow charging is a warning, never a fail. A missing sensor
  costs points only if the catalogue row for that model lists it. No GPS fix in time is a small warning.

## Storage speed and the page cache

Apps can't drop Android's page cache, so a file the storage test has just written often reads back from RAM. The
test labels a read as an upper bound when it is over 1200 MB/s and more than twice the fsync'd write, and the
verdict comes from the writes. The bar used to be 2500 MB/s, until a budget phone read at 2242 MB/s against a
418 MB/s write and slipped under it.

## Build

You need a JDK 21 and the Android SDK (platform 36). Set `ANDROID_HOME`, or create a `local.properties` file with
`sdk.dir=/path/to/sdk`.

```bash
./gradlew test                   # JVM unit tests, no device needed
./gradlew :app:assembleDebug     # builds the app
```

`./build.sh <gradle args>` does the same with `JAVA_HOME` and `ANDROID_HOME` defaulted to common macOS locations if
you haven't set them.

The instrumented tests (`app/src/androidTest`) run the 11 quick tests, grade them, sign the result, render a PDF and
check the signature on whatever phone is connected. They write a text dump and a PDF into the app's external files directory
on that phone. Gradle normally uninstalls the app afterwards, which deletes them, so keep it installed if you want
the files:

```bash
./gradlew :app:connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
adb pull /sdcard/Android/data/com.phoneproof.app.debug/files/ .
```

Toolchain: Gradle 8.14.3 (wrapper), Android Gradle Plugin 8.13.2, Kotlin 2.2.21, Jetpack Compose (BOM 2026.06.01),
`minSdk` 26, `compileSdk`/`targetSdk` 36. Exact versions are in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Layout

| Module | What it holds |
|---|---|
| `core-diagnostics` | Test framework, the 13 automatic tests, the device spec catalogue |
| `core-report` | Grading engine, PDF renderer, signing and device fingerprint |
| `app` | The Run screen, permission questions, PDF sharing, the instrumented tests |
| `feature-wizard`, `feature-shop` | Empty placeholders for the guided-test wizard and shop mode |

## Permissions, and why

The manifest declares only what the current tests use. The runner asks for a permission through a gateway interface
when a test needs it. The app answers with a dialog that says what the check reads and why, then opens Android's own
question. Saying no skips that check and the run carries on; the app doesn't ask for the same thing twice in one run.

| Permission | Used by |
|---|---|
| `READ_PHONE_STATE` | Cellular test: SIM slot count and state, carrier name per slot. The app never reads your phone number or contacts |
| `ACCESS_FINE_LOCATION` | GPS test (satellite fix), and Android requires it to read cell bands and list Wi-Fi networks. Position is measured on the device and is not written into the report; only fix time, satellite counts and accuracy are |
| `BLUETOOTH_CONNECT` (`BLUETOOTH` on Android 8-11) | Wireless test: counts paired devices to show the radio works. Names are not recorded |
| `ACCESS_WIFI_STATE` | Wireless test: reads the number of visible networks |
| `NFC` | Wireless test: checks whether NFC is present and switched on |
| `ACCESS_COARSE_LOCATION` | Nothing directly. Android 12 and later ignore a request for precise location unless this is requested with it |

There is no `INTERNET` permission, so the app can't make a network call.

## What a report contains

A report holds the model and build information, the measured values and verdicts (including the carrier name for
each SIM slot and root/ROM evidence), a fingerprint, the signature and the public half of the signing key. The PDF
prints the results, a short code taken from the signature and the first 16 characters of the fingerprint. It
doesn't carry the signature or the key.

The fingerprint is a SHA-256 of attributes such as model, board, SoC, panel size and rounded RAM and storage, mixed with
the report time. It identifies a model and configuration, not one unit. The app adds no IMEI, serial number,
advertising ID, phone number or location. Shop and customer details appear only if they are passed in.

The app keeps the last finished run, carrier names included, so the results are still there if Android ends the app.
It is deleted by "New check", and the last PDF stays until the next one is written. Android's app backup and
phone-to-phone transfer are turned off for all of the app's files.

## Limits

- Android hides a lot from apps. Battery capacity, bootloader state and thermal data aren't available on every
  phone, and the tests then report "unsupported" or lower their confidence.
- Root detection is best effort, and a well-hidden root can pass. A clean result only means no evidence of root was
  found.
- The device age is a range at best, and often "can't tell". A factory reset removes the old installs that give the
  minimum.
- The signature only detects edits to the grade, verdicts and measurements (every raw value, chart sample, unit
  and confidence level) of a report the app still holds. Finding texts are not signed. Reports signed by builds from
  before 28 December 2026 no longer verify. A PDF
  can't be verified on its own yet, so treat one you are sent like any other PDF.
- The signing key is self-asserted. There is no key attestation, so the signature doesn't prove who made a report.
- Two phones of the same model, RAM and storage give the same hardware fingerprint, so a report can't be tied to one
  unit.

## Tech

Kotlin, Android SDK, Jetpack Compose, kotlinx.serialization, Android Keystore, `PdfDocument`,
[RootBeer](https://github.com/scottyab/rootbeer) (root heuristics). Tests use JUnit 4.

## Licence

MIT, see [LICENSE](LICENSE). `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar` are the unmodified
Gradle wrapper (Apache-2.0).
