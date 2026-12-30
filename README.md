# Weather Plan

Search a city and the app ranks skiing, surfing, outdoor sightseeing and indoor sightseeing for the next 7 days, using the Open-Meteo forecast.

<p>
  <img src="docs/screenshots/home.png" width="260" alt="Home: Near you card and recent places with their best activity">
  <img src="docs/screenshots/results.png" width="260" alt="Mumbai this week: today's weather, 7-day strip, indoor sightseeing as the best pick because of poor air quality">
  <img src="docs/screenshots/day.png" width="260" alt="Mumbai with Saturday picked: surfing becomes the best pick for that day">
</p>

Home, a city's week, and the same city with one day picked. Live data, captured on an Android emulator.

Sections follow the order in the brief: [overview](#a-overview), [platform](#b-platform-and-tooling), [architecture](#c-architecture), [build and run](#d-build-and-run), [tests](#e-tests), [API notes](#f-api-notes), [scoring](#g-scoring), [assumptions](#h-assumptions), [trade-offs](#i-trade-offs-and-omissions), [production readiness](#j-production-readiness), [cross-platform](#k-cross-platform), [AI usage](#l-ai-usage).

## a. Overview

Search a city, pick it from the results, and you get:

- today's weather (high/low, rain, wind, air quality, plus snow or waves where relevant)
- a 7-day strip. Tap a day to see the weather and ranking for just that day; tap it again, use "Whole week", or press back to return.
- the best activity with a score out of 100, its best day and a short reason
- the other three activities ranked below

The home screen lists the last 5 cities with their current best activity, and an optional "Near you" card if location is allowed. On a fresh install it suggests a few cities so the screen isn't empty.

Pull to refresh, dark theme, and offline mode: the last forecast for each place is kept for up to 48 hours and shown with how old it is.

## b. Platform and tooling

Android, Kotlin 2.2.10, Jetpack Compose with Material 3.

- Retrofit 2.11, OkHttp 4.12, kotlinx.serialization
- Coroutines and StateFlow
- Manual DI (`di/AppContainer.kt`)
- AGP 9.5.3, version catalog, minSdk 24, targetSdk 37
- JUnit 4, coroutines-test, Compose UI tests, Compose Preview screenshot tests, Maestro
- GitHub Actions for CI

No Hilt: the graph is about ten objects and `AppContainer` is 100 lines. Everything takes its dependencies through the constructor, so moving to Hilt later doesn't change the classes. Same for MockK/Turbine: the hand-written fakes are small and `StateFlow.value` was enough for these tests.

## c. Architecture

`ui` and `data` depend on `domain`; `domain` has no Android dependencies (only Kotlin and coroutines).

```
domain/   models, ActivityRanker (scoring), repository interfaces, GetPlaceOutlooks
data/     Retrofit APIs + DTOs, mappers, JSON cache, recent cities, location, WeatherRepositoryImpl
ui/plan/  WeatherPlanViewModel, UI state, Compose screen
di/       AppContainer
```

Because `domain` has no Android dependencies, scoring is tested on the JVM and could be shared later (see k).

UI state is explicit: `WeatherPlanUiState` (Idle, Loading, CityResults, Rankings, Error) and `NearbyState` for the location card are sealed types, and `HomeState` is a data class holding the recent places and the Near you state. The screen just draws what it gets.

Some decisions:

- Search and forecast loads share one job; a new request cancels the old one, so a slow reply for the previous city can't replace the one just opened. Search is debounced by 400 ms.
- The repository maps exceptions to `DataError` (NoConnection, Server, Unknown). Nothing above it sees Retrofit or IO exceptions.
- Forecast, marine and air quality are called in parallel. Only the forecast is required. Waves and AQI get 3 seconds and are dropped if they fail or are slow.
- A reply with no usable days is never saved, so it can't overwrite a good offline copy.
- Home scores for all recent cities are fetched in parallel, at most 4 cities at a time to go easy on the free API (each city is up to three requests: forecast, marine, air quality). They refresh after 30 minutes, after a failure, or when the last one came from the offline cache. If a city is opened or refreshed while a home batch is running, the batch result is ignored for that city, since it's older.

## d. Build and run

- Android Studio with Android SDK 37 installed (compileSdk and targetSdk are 37, AGP 9.5.3, Gradle 9.9.3)
- JDK 25 for the Gradle daemon. It's set in `gradle/gradle-daemon-jvm.properties`, and Gradle downloads it if it's missing.
- A device or emulator on Android 7.0+

No API key needed.

```bash
git clone https://github.com/yashjariwala/Weather-Plan.git
cd Weather-Plan/Android
./gradlew installDebug
```

`./gradlew assembleRelease` builds an R8-optimised release APK. It isn't signed (there's no signing config in the repo), so `scripts/release-launch-check.sh` signs it with the local debug key just to install and launch it (see j).

## e. Tests

```bash
./gradlew testDebugUnitTest            # 134 unit tests, no network
./gradlew lintDebug
./gradlew validateDebugScreenshotTest  # 11 screenshots
scripts/ui-tests.sh                    # 17 UI tests + 3 Maestro flows on an emulator
scripts/release-launch-check.sh        # R8 release build: installs it on a running emulator, checks it opens
```

`ui-tests.sh` starts an emulator if none is running (it never runs on a physical phone), runs the instrumented tests, then the Maestro flows. It asks before installing Maestro if it's missing.

- `ActivityRankerTest` has the most tests: single rules and whole weeks (snowy, dry and cool, wet and windy).
- Data layer: mappers, the cache (48 h limit, past days dropped, bad replies not saved), repository fallbacks and timeouts, and `ApiContractTest`, which runs the real Retrofit interfaces against responses recorded from the live APIs. It checks the request URLs and parameters we send and that the responses decode. It can't spot a later change on Open-Meteo's side by itself; that needs the fixtures re-recorded.
- `WeatherPlanViewModelTest` uses fakes and a fake clock: search, errors, retry, refresh, day selection, Near you states, home score refresh and the race conditions above.
- Compose UI tests use fixed data and cover: search, clear and retry, typed text surviving rotation, opening a city from results, ideas and recent places, the Near you states (ask, denied, unavailable, loaded), tapping a day and going back to the week, refresh and back buttons, system back, the offline notice, and offline age on home rows. Screenshot tests cover light, dark, first launch, a selected day and a 320dp screen at 150% font.
- Maestro flows (`.maestro/`) drive the real app with live data, including the system location permission dialog. They check that things work, not which activity wins, since the weather changes.

For the important rules I broke the code on purpose and checked a test failed before putting it back.

CI runs unit tests, lint and both builds, and runs `release-launch-check.sh` on an emulator, so an R8 crash at launch fails the build. UI, screenshot and Maestro tests run locally (see i).

## f. API notes

The forecast, marine and air quality calls use `timezone=auto`, so dates are local to the city. Geocoding doesn't need it.

- Geocoding `/v1/search`: 10 results, in the device language.
- Forecast `/v1/forecast`: daily weather code, max/min temperature, precipitation, snowfall, max wind, snow depth, 7 days.
- Marine `/v1/marine`: daily max wave height. Inland places return nulls.
- Air quality `/v1/air-quality`: hourly US AQI; I take the worst hour per day. It only covers about 5 days.

Just after midnight (city time) the forecast still starts with yesterday, so anything before today is dropped, for fresh and cached data.

Open-Meteo supports several locations per request. I didn't use it for the home screen (up to three calls per city, four cities concurrently); it's the next step if the list grows. There's no retry/backoff yet: errors show a Retry button and the cache covers short outages.

## g. Scoring

Each activity gets 0–100 per day. The week score is the average over days with complete data (temperature, rain, wind). Best day is the highest; if all are 0 there's none.

Snow depth comes from the API in metres; the thresholds below are written in cm for readability (5 cm = 0.05 m in the code).

**Skiing**: under 5 cm of snow on the ground is 0. If snow depth is missing it just adds no depth points, and the rest still counts. Otherwise depth (50 cm+ 40, 20 cm+ 25, else 10), fresh snow 4 per cm up to 20, max temp ≤0° 20 or ≤5° 10, wind under 30 km/h 20.

**Surfing**: a day with no wave data, or waves under 0.5 m or over 4 m, scores 0. Waves 1–2.5 m 50, 0.5–1 or 2.5–4 m 25, then wind under 20 km/h +20, rain under 2 mm +15, 18°+ +15.

**Outdoor sightseeing**: temperature 18–26° 40, 12–30° 25, 6–34° 10. Rain under 1 mm +30, under 5 mm +15. Wind under 25 km/h +20. Weather code 0–3 +10. AQI over 50 −10, over 100 −25, over 150 −40.

**Indoor sightseeing**: `20 + 0.6 × (100 − outdoor)`, so 20 to 80. It scores higher than outdoor when outdoor drops below 50 (skiing or surfing can still win overall), and it's capped at 80 because a museum is rarely the best use of a good day.

The reasons on screen come from the same rules, up to three, so the text never says something the score didn't count. On screen, missing data is labelled differently from bad weather: if a place has no wave data for the whole week, surfing shows "Wave data unavailable" instead of "No good day this week". The score itself is still 0.

The first version had a hard 15° cut-off for outdoor and `indoor = 100 − outdoor`. Most cool cities (London, Biarritz in December) ended up as indoor sightseeing, so I graded temperature and made indoor the fallback.

## h. Assumptions

- Next 7 days = today plus 6, in the city's time zone.
- The brief's ranked list could be per week or per day, so the week is the default and any day can be tapped.
- Open-Meteo default units: °C, mm, km/h, snowfall cm, snow depth m, US AQI.
- Daily maximums are good enough. Max wind and waves make it a bit pessimistic, which is fine for planning.
- The thresholds in (g) are my own judgement. They're all in `ActivityRanker.kt` with tests.
- A day missing temperature, rain or wind is skipped instead of scored 0.
- Coarse location is enough for "Near you". If a fresh fix doesn't come in 10 seconds, an older one is used only if it's under 2 hours old.

## i. Trade-offs and omissions

- Manual DI and fakes instead of Hilt / MockK / Turbine (see b).
- JSON files instead of Room: one small file per city plus 5 recent cities, no queries. Room if offline grows.
- UI, screenshot and Maestro tests aren't in CI yet. They need an emulator, and screenshots can render slightly differently between machines.
- The Maestro "Use current location" flow taps through the real permission dialog. Automatic re-taps are off for it, because the row turns into the Near you card in the same spot and a repeated tap would open the city. The flow also checks that granting location doesn't open a city by itself. It passed 25 runs in a row.
- English only for now. All text is in string resources, so adding languages doesn't need code changes, and dates already follow the device locale.
- No Baseline Profile yet. Measured on the release build on a Galaxy S23 FE (120 Hz): median frame 7 ms, about 5% janky frames, mostly the first frame of the results screen.

## j. Production readiness

In place:

- R8 is on for release. Restricting R8's optimisation to androidx/kotlin packages once made the release build crash at launch even though it compiled. I removed the restriction, and CI now installs the release build on an emulator and checks it opens (`scripts/release-launch-check.sh`). Putting the old setting back makes that check fail with the same crash.
- HTTP logging only in debug builds.
- All API URLs are HTTPS.
- Coarse location only, requested only when "Use current location" is tapped. If it was denied, the app opens Settings.
- Backup rules keep only the recent cities list; the forecast cache is never backed up.
- Typed errors with a retry button, a 48 h limit on cached data, the age of offline data shown on screen, and past days never shown as upcoming.

Before a real release:

- crash reporting and analytics
- signing config and Play release setup
- Baseline Profile
- UI, screenshot and Maestro tests in CI
- proper translations and a full TalkBack pass
- backoff on API errors
- check Open-Meteo's licensing (free tier is non-commercial)

## k. Cross-platform

`domain/` is plain Kotlin, so Kotlin Multiplatform is the natural route for iOS: models, `ActivityRanker` and `GetPlaceOutlooks` in a shared module, Ktor instead of Retrofit, and native UI on each side (SwiftUI and Compose). The scoring rules and their tests then exist once, so both apps always agree.

If iOS stays pure Swift, section (g) plus `ActivityRankerTest` works as the spec: port the tests first.

## l. AI usage

I used Claude Code and Codex as tools during development, for writing and reviewing code and tests, and for debugging. The design, the scoring rules and the trade-offs in this README are my decisions, and nothing went in unchecked:

- every change was run on an emulator and on a physical phone (Galaxy S23 FE), release builds included
- the unit, UI, screenshot and Maestro suites pass before each commit
- for the key rules I broke the code on purpose and confirmed a test failed
- each feature went through code review, and every finding was fixed with a test or is explained in this README

That process is what caught the issues mentioned above: the R8 release crash, yesterday's forecast showing after midnight, the scoring that sent every cool city indoors, the race conditions on refresh and home scores, and an empty API reply overwriting the offline cache.
