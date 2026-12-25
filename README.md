# TDTFlow — Spanish Free-to-Air TV & Radio

[![CI](https://github.com/PedroGM80/TDTFlow/actions/workflows/ci.yml/badge.svg)](https://github.com/PedroGM80/TDTFlow/actions/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.20-7F52FF.svg?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![AGP](https://img.shields.io/badge/AGP-9.4.1-02303A.svg?style=flat&logo=gradle)](https://developer.android.com/build)
[![Media3](https://img.shields.io/badge/Media3-1.11.1-4285F4.svg?style=flat&logo=android&logoColor=white)](https://developer.android.com/media/media3)
[![License](https://img.shields.io/badge/License-MIT-22C55E.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Phone%20·%20Tablet%20·%20TV-3DDC84.svg?logo=android&logoColor=white)](https://www.android.com)

**TDTFlow** is a production-quality Android app for streaming Spanish free-to-air television and radio — no account, no subscription. Built with **Jetpack Compose**, **Clean Architecture**, and **MVI**, it delivers a native, fluid experience on every Android form factor: phone, tablet, and Android TV.

---

## Screenshots

| Android TV — All channels | Android TV — Categories | Android TV — Sports |
|:---:|:---:|:---:|
| ![TV All](screenshots/tv_play_store/1_all.png) | ![TV General](screenshots/tv_play_store/2_general.png) | ![TV Sports](screenshots/tv_play_store/4_sports.png) |

---

## Features

### Content & Streaming

- **400+ Spanish TDT channels** — national (La 1, La 2, 24h, Clan, Teledeporte, TRECE), regional (TV3, ETB, Canal Sur, Aragón TV, IB3…) and thematic.
- **900+ radio stations** — Cadena SER, COPE, RNE, Onda Cero, LOS40, Rock FM, Kiss FM, Europa FM, Cadena Dial, Radio Marca, regional Catalan and Andalusian stations and more.
- **International channels** — an opt-in "International" category surfaces 300+ additional TV channels and 50+ radio stations, kept out of the default Spain-focused browsing view.
- **HLS & MP3/AAC streaming** via AndroidX Media3 / ExoPlayer with custom HTTP timeouts and cross-protocol redirect support.
- **Background playback** — `PlaybackService` (Media3 `MediaSessionService`) keeps audio running when the app is minimised or the screen turns off, with a persistent notification and media controls.
- **Google Cast** — stream to Chromecast and Cast-compatible Smart TVs (Sony Bravia, etc.) via Media3 Cast + `TdtMediaItemConverter`: `STREAM_TYPE_LIVE`, correct MIME types for HLS / MP3 / AAC, `UNKNOWN_DURATION` for unbounded live streams, full channel-switch / seek / pause routing to the active Cast session, and seamless ExoPlayer resume on Cast disconnect.
- **Picture-in-Picture** — phone playback continues in a floating window when the user leaves the app.
- **Offline resilience** — 50+ hardcoded fallback channels (TV + radio) automatically used when the remote API is unreachable.

### Smart Functionality

- **9 category filters** — General, News, Sports, Kids, Entertainment, Regional, Music, International, Other.
- **Radio / TV visual separator** — channels are automatically classified as radio (by stream format, ambit name, or channel name) and displayed in a clearly separated section within each mixed-content category.
- **Real-time search** with 300 ms debounce to minimise recompositions.
- **Own channel list** — `lists/tv.json` and `lists/radio.json`, built by `scripts/build_channel_list.py` from the Apache-2.0 Markdown lists of [TDTChannels](https://github.com/LaQuay/TDTChannels) and served by GitHub Pages (see `lists/NOTICE.md`).
- **Broken channel detection** — automatic marking after an 8-second buffering timeout or a playback error; counter shown in the UI with options to retry individual channels or revalidate all.
- **Exit button** — dedicated power icon on the main screen for all platforms to fully terminate the app and remove it from recent tasks.
- **Persistent favourites** — stored in SharedPreferences, restored across sessions, accessible from a dedicated screen; supports **import / export to/from JSON files** (Android Storage Access Framework) for easy backup and sharing.
- **Persistent preferences** — theme (Light / Dark / System), app language (ES / EN / CA / System), and **player buffer mode** (Fast / Balanced / Stable) backed by DataStore Preferences.

### Multi-Platform UI

| Form factor | Layout |
|---|---|
| Phone portrait | TopAppBar · search · category chips · adaptive grid · player overlay · **Exit button** |
| Phone landscape (playing) | Fullscreen immersive player · Aspect Ratio Fit (no cropping) · Brightness/Volume gestures · Audio visualizer overlay for radio channels · PiP button in header |
| Phone landscape (browsing) | Fullscreen channel grid · Minimalist tap-to-reveal overlay with transparency · **Exit button** |
| Tablet | Scaled portrait / landscape layout identical to phone |
| Android TV | TV Material 3 · Adaptive grid with centered cards · Focus glow · Scale animations · **Exit button in header** |

- **Edge-to-edge** — `enableEdgeToEdge()` extends content behind system bars; Scaffold padding adjusts automatically via window insets.
- **Options panel** — accessible on every form factor: theme selector, language selector, broken channel toggle, revalidation action, and player buffer mode.

### Design & Accessibility

- **Material Design 3** with dynamic colour (Monet) on Android 12+.
- **Animated state transitions** — `AnimatedContent` with fade between Loading / Error / Empty / Grid states on all screens.
- **Press-scale animation** on every channel card for tactile feedback.
- **TalkBack support** — `ChannelCard` uses `semantics(mergeDescendants = true)` with an explicit `contentDescription` announcing channel name, live status, and favourite state.
- **Favourites badge** — circular background turns soft red when a channel is saved, ensuring the heart icon is always visible regardless of background colour.
- **Channel logos** via Coil 2; category icon fallback when no logo is available.
- **Multilingual** — Spanish (default), English, Catalan (+ System default); declared in `locales_config.xml` for Android 13+ system language picker.

---

## Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│  :app  (Presentation)                                            │
│  Jetpack Compose · ViewModels (MVI) · Hilt · PlaybackService     │
├──────────────────────────────────────────────────────────────────┤
│  :domain  (Business Logic — pure Kotlin/JVM, javax.inject)       │
│  UseCases · Domain Models · Repository interfaces · FilterLogic  │
├──────────────────────────────────────────────────────────────────┤
│  :data  (Data Layer)                                             │
│  Ktor · RepositoryImpl · ChannelMapper · Room · DataStore        │
└──────────────────────────────────────────────────────────────────┘
```

### MVI Pattern

Navigation uses a typed `Route` sealed class (Compose Navigation type-safety) instead of raw string routes, making destinations refactor-safe.

Every ViewModel exposes a single `StateFlow<UiState>` and processes actions through `onIntent()`:

```kotlin
viewModel.onIntent(TdtIntent.SelectChannel(channel))
viewModel.onIntent(TdtIntent.FilterByCategory(ChannelCategory.SPORTS))
viewModel.onIntent(TdtIntent.Search("cope"))
viewModel.onIntent(TdtIntent.ToggleShowBrokenChannels)
```

State is composed reactively from multiple source flows using `combine()`:

```kotlin
// Channels + category + search + brokenUrls + playerState → single TdtUiState
combine(filteredChannels, playerController.currentChannel, selectedCategory, ...) { ... }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TdtUiState())
```

### Radio Detection

Streams are classified at the data layer using a multi-layer heuristic:

```kotlin
// 1. Ambit name (e.g. "Musicales", "Populares")
val isRadioAmbit = ambitName.contains("Music", ignoreCase = true) || ...

// 2. Channel name patterns
val isRadioName = name.contains("Radio", ignoreCase = true) || name == "LOS40" || ...

// 3. Stream format
val isRadioFormat = format == "aac" || format == "mp3"

// 4. Manual override from repository (highest priority)
val finalIsRadio = isRadioManual ?: (isRadioAmbit || isRadioName || isRadioFormat)
```

### Background Playback

```
User selects channel
  → PlayerController.selectChannel(channel)
  → TdtPlayer.play(url, channelName, channelLogo, isRadio)   ← metadata + media type for notification
  → ExoPlayer.setMediaSource() + prepare()                   (skipped when Cast is active)
  → context.startService(PlaybackService)
  → MediaSession wraps the active player (ExoPlayer or CastPlayer)
  → System notification with channel name + controls
  → Audio continues when app is backgrounded
```

### Google Cast

```
User taps Cast button
  → CastPlayer created with TdtMediaItemConverter
  → onCastSessionAvailable → TdtPlayer.sessionPlayer = castPlayer
                           → PlaybackService.switchPlayer(castPlayer)
  → MediaSession.player switched to CastPlayer
  → TdtPlayer.isCastActive = true; CastPlayer listener attached for state tracking
  → ExoPlayer listener suppressed (isCastActive guard)

User selects channel (Cast active)
  → TdtPlayer.play() routes MediaItem to CastPlayer only
  → TdtMediaItemConverter.toMediaQueueItem():
       STREAM_TYPE_LIVE + UNKNOWN_DURATION (live edge, no DVR freeze)
       MIME type from mediaItem (HLS → application/x-mpegurl,
                                 MP3 → audio/mpeg, AAC → audio/aac)
       MEDIA_TYPE_MOVIE / MUSIC_TRACK metadata for correct TV UI

User seeks / pauses (Cast active)
  → TdtPlayer.activePlayer() returns CastPlayer → operation sent to TV

Cast session ends
  → TdtPlayer.sessionPlayer = null → isCastActive = false
  → PlaybackService.switchPlayer(exoPlayer) restores local playback
  → ExoPlayer.setMediaItem(lastCastItem) using custom dataSourceFactory
    (correct User-Agent, timeouts, cross-protocol redirects)
```

---

## Tech Stack

| Category | Technology | Version |
|---|---|---|
| Language | Kotlin (K2 compiler) | 2.4.20 |
| Build | Android Gradle Plugin | 9.4.1 |
| UI | Jetpack Compose + Material 3 | BOM 2026.09.00 |
| TV UI | TV Material 3 | 1.1.0 |
| DI | Hilt / javax.inject | 2.60.1 / 1 |
| Media | AndroidX Media3 / ExoPlayer | 1.11.1 |
| Cast | Media3 Cast + MediaRouter | 1.11.1 / 1.8.1 |
| Networking | Ktor (client + serialization) | 3.6.0 |
| Image loading | Coil | 2.7.0 |
| Serialization | Kotlinx Serialization JSON | 1.11.0 |
| Coroutines | Kotlinx Coroutines | 1.11.0 |
| Persistence | Room + SharedPreferences + DataStore Preferences | 2.8.5 / — / 1.2.1 |
| Icons | Lucide Icons | 1.1.0 |
| Crash reporting | Firebase Crashlytics | BOM 34.19.0 |
| Architecture | Clean Architecture · MVI | — |
| Testing | JUnit 4 · Turbine · Coroutines Test · Compose UI Test | — |
| Coverage | JaCoCo | 0.8.12 |
| CI | GitHub Actions | — |
| Min / Target SDK | API 24 / 37 | — |

---

## Getting Started

### Prerequisites

- **Android Studio** Ladybug or newer
- **JDK 21** (required by Gradle 9 / AGP 9)
- **Android device / emulator** API 24+

### Clone & run

```bash
git clone https://github.com/PedroGM80/TDTFlow.git
cd TDTFlow
./gradlew assembleDebug          # build APK
./gradlew installDebug           # install on connected device / emulator
```

### TV

Connect an Android TV device or start an Android TV emulator (API 24+). The app auto-launches `TvActivity` when `UI_MODE_TYPE_TELEVISION` is detected.

---

## Testing & CI

```bash
./gradlew :app:test              # ViewModel, filter logic, options
./gradlew :domain:test           # UseCases
./gradlew :data:test             # Repository, mapper, cache, merge
./gradlew :app:connectedAndroidTest   # Compose UI tests (device / emulator)
./gradlew jacocoTestReport       # Aggregate JaCoCo XML + HTML report
./gradlew lint                   # Android Lint + Codacy analysis
```

**What's covered:**

| Module | Test files | Highlights |
|---|---|---|
| :app (unit) | `TdtViewModelTest`, `ChannelFilterLogicTest`, `OptionsMenuViewModelTest`, `FavoritesViewModelTest` | MVI intent handling, reactive state, filter combinations |
| :app (UI) | `MobileScreenTest`, `FavoritesScreenTest`, `OptionsMenuScreenTest` | Compose integration tests with locale-safe `getString()` assertions |
| :domain | `GetChannelsUseCaseTest`, `AddFavoriteUseCaseTest`, `RemoveFavoriteUseCaseTest`, `ChannelTest` | Use case contracts |
| :data | `ChannelRepositoryImplTest`, `ChannelMapperTest`, `FavoritesRepositoryImplTest`, `ChannelCacheTest`, `ChannelMergeTest`, `FallbackChannelsTest` | Parallel fetch, radio classification, deduplication, fallback integrity |

Test fakes (`FakeChannelsRepository`, `FakeFavoritesRepository`, `FakeBrokenChannelTracker`) and reusable fixtures (`TestChannels`) live in a shared `testFixtures` source set, eliminating duplication between unit and instrumented tests.

**CI pipeline (GitHub Actions — `ci.yml`):**

```
push / PR  →  1. Lint (Codacy SARIF + Android Lint)
           →  2. Unit tests + JaCoCo coverage upload
           →  3. Build Release AAB + APK (keystore signing, master / develop / tags)
           →  4. Create version tag vX.Y.Z  ← master only, reads version.properties
           →  5. Publish GitHub Release     ← triggered by the new tag push
```

Release artifacts (AAB + APK) are automatically attached to the GitHub Release.

---

## Version Management

Version is tracked in `version.properties` at the repository root:

```properties
versionCode=4
versionName=1.2.0
```

**Automated bump via GitHub Actions:**

Go to **Actions → Trigger New Release** → choose `patch`, `minor`, or `major`. The workflow runs `scripts/bump_version.sh`, commits the updated `version.properties` to `master`, creates and pushes the corresponding `vX.Y.Z` tag, and the main CI pipeline then builds and publishes the release automatically.

**Manual bump:**

```bash
bash scripts/bump_version.sh patch   # 1.2.0 → 1.2.1
bash scripts/bump_version.sh minor   # 1.2.0 → 1.3.0
bash scripts/bump_version.sh major   # 1.2.0 → 2.0.0
```

---

## Project Structure

```
TDTFlow/
├── app/                        # Presentation layer
│   └── src/
│       ├── main/java/.../
│       │   ├── MainActivity.kt     # Phone entry point
│       │   ├── TvActivity.kt       # TV entry point (auto-launched)
│       │   ├── di/                 # Hilt AppModule
│       │   ├── navigation/         # Routes (typed), AppNavGraph
│       │   ├── player/             # TdtPlayer, PlayerController, PlayerState
│       │   ├── cast/               # TdtMediaItemConverter, CastOptionsProvider
│       │   ├── service/            # PlaybackService (MediaSessionService)
│       │   └── ui/
│       │       ├── components/     # Shared composables (ChannelCard, VideoPlayer,
│       │       │                   # TdtAppScaffold, VideoPlayerHeader, …)
│       │       ├── favorites/      # FavoritesScreen + ViewModel
│       │       ├── mobile/
│       │       │   ├── MobileScreen.kt          # Orientation router
│       │       │   └── components/              # PortraitLayout, LandscapeFullscreenPlayer,
│       │       │                                # LandscapeBrowserLayout, ChannelContent, …
│       │       ├── options/
│       │       │   ├── OptionsMenuScreen.kt
│       │       │   └── components/              # ThemeSection, LanguageSection,
│       │       │                                # BufferSection, BrokenChannelsSection, …
│       │       └── tv/
│       │           ├── TvScreen.kt
│       │           └── components/              # TvChannelBrowser, TvBrowserHeader,
│       │                                        # TvCategorySelector, TvChannelGrid, …
│       └── testFixtures/java/...   # Shared fakes for unit + instrumented tests
├── domain/                     # Pure Kotlin business logic
│   └── src/main/java/.../
│       ├── model/              # Channel, ChannelCategory
│       ├── repository/         # Repository interfaces
│       ├── usecase/            # GetChannels, AddFavorite …
│       ├── tracker/            # BrokenChannelTracker interface
│       └── ChannelFilterLogic  # Filter + search algorithm
├── data/                       # Data layer
│   └── src/main/java/.../
│       ├── di/                 # NetworkModule, DatabaseModule (Hilt)
│       ├── remote/             # Ktor client, TdtApi, ChannelMapper, MapperConstants
│       ├── local/              # Room database, ChannelDao, ChannelEntity
│       ├── repository/         # ChannelRepositoryImpl, FavoritesRepositoryImpl
│       ├── fallback/           # FallbackChannels (50+ hardcoded)
│       ├── BrokenChannelTrackerImpl
│       └── OptionsDataStore    # DataStore-backed preferences
├── lists/                      # Channel list served by GitHub Pages
├── scripts/
│   ├── build_channel_list.py   # Regenerates lists/*.json
│   └── bump_version.sh         # Semantic version bumping (major/minor/patch)
├── version.properties          # Source of truth for versionName + versionCode
└── .github/workflows/
    ├── ci.yml                  # Lint → Tests → Build → Tag → Release
    └── release_trigger.yml     # Manual version bump via workflow_dispatch
```

---

## License

MIT License — see [LICENSE](LICENSE) for details.
