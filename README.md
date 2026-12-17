# ASTRA — Adaptive Situational Tracking & Rescue Assistance

**Tagline:** *Every Signal Matters. Every Life Counts.*

**ASTRA** is a native Android (**Kotlin + Jetpack Compose**) disaster-response, emergency coordination, and satellite situational-awareness platform. It connects **Citizens in distress**, **Rescue Teams**, and **Government Authorities** through real-time Cloud Firestore synchronization, bandwidth-adaptive UI, offline regional maps & Room SOS queuing, multilingual support (**6 languages**), **Gemini AI** multimodal assistance, and **Copernicus Sentinel-1 SAR + Sentinel-2 Optical** satellite fusion.

---

## Table of Contents

1. [Portals & Core Features](#1-portals--core-features)
   - [Landing Gateway & Role Access](#landing-gateway--role-access)
   - [Citizen Portal](#citizen-portal)
   - [Rescue Team Portal](#rescue-team-portal)
   - [Government Authority Portal (Open Judge / Command Access)](#government-authority-portal-open-judge--command-access)
   - [ASTRA Earth Intelligence (Optical + SAR AI Fusion)](#astra-earth-intelligence-optical--sar-ai-fusion)
   - [Operational PDF Reports & Exports](#operational-pdf-reports--exports)
2. [Bandwidth-Adaptive & Offline Architecture](#2-bandwidth-adaptive--offline-architecture)
3. [Multilingual Support (6 Languages)](#3-multilingual-support-6-languages)
4. [Complete Tech Stack & Exact Dependency Versions](#4-complete-tech-stack--exact-dependency-versions)
5. [APIs, Endpoints & Cloud Services](#5-apis-endpoints--cloud-services)
6. [Cloud Firestore Data Model & Security Rules](#6-cloud-firestore-data-model--security-rules)
7. [Local Storage (Room & DataStore)](#7-local-storage-room--datastore)
8. [Android Permissions & Hardware Integration](#8-android-permissions--hardware-integration)
9. [Project Directory Structure](#9-project-directory-structure)
10. [Configuration, Optional Secrets & Quick Test Workflow](#10-configuration-optional-secrets--quick-test-workflow)

---

## 1. Portals & Core Features

### Landing Gateway & Role Access

<img width="636" height="1295" alt="front page" src="https://github.com/user-attachments/assets/ea069ec1-34af-42b5-a8fb-cbed27e6c798" />

- **Authentication:** Google Sign-In powered by Jetpack `CredentialManager` (`GetSignInWithGoogleOption` for explicit sign-in and `GetGoogleIdOption` for silent startup session restoration) backed by Firebase Authentication.
- **Role-Based Portal Gateway:**
  - **Citizen Portal:** Accessible with any Google account (plus offline SOS drafting & local Room queue when disconnected).
  - **Rescue Team Portal:** Protected by `GovernmentAuthPolicy` to prevent ordinary consumer emails (`@gmail.com`, `@yahoo.com`, `@outlook.com`, `@icloud.com`, `@proton.me`, etc.) from entering Rescue Command directly, while accepting custom agency emails and domains (e.g., `name@rescue1.com`, `name.rescue1.com`, `.gov.in`).
  - **Government Authority Portal:** Designed for effortless **1-tap Command / Judge access** — automatically activates the signed-in user's `/admins/{uid}` governance record via `SosRepository.activateGovernmentAuthority()` with no separate government login required.

---

### Citizen Portal

<img width="636" height="1292" alt="citizen portal" src="https://github.com/user-attachments/assets/91fa15c1-537f-4250-bc4f-397aa5da36d0" />

1. **7-Step Guided SOS Wizard (A–G)** — dynamically adapts complexity based on live network bandwidth:
   - **Step A:** Disaster Type (`Flood`, `Cyclone`, `Earthquake`, `Fire`, `Landslide`, `Building collapse`, `Tsunami`, `Other`).
   - **Step B:** Needed Assistance (`Rescue / evacuation`, `Medical assistance`, `Food / water`, `Shelter`).
   - **Step C:** People Count & Headcount stepper.
   - **Step D:** Injury Status (`YES` / `NO` / `UNSURE`), Injured Count, and Urgent Injury Notes.
   - **Step E:** Vulnerable Groups (`Children`, `Elderly`, `Pregnant`, `Disabled / Medical dependency`).
   - **Step F (High-Bandwidth / Rich Mode > 64 kbps):** Typed notes, **on-device Speech-to-Text** (`ACTION_RECOGNIZE_SPEECH`), **AAC Voice Recording** (up to 45s via `MediaRecorder`) with **Gemini AI Audio Transcription & Translation**, and **Zero-Permission Photo Picker** (`PickVisualMedia`) with **Gemini Multimodal Hazard Photo Analysis**.
   - **Step G:** Live GPS capture (`FusedLocationProviderClient` with `±m` accuracy), voluntary continuous live-location sharing toggle, interactive pin selection on map, and manual landmark/address input.
2. **Automated Deterministic Priority Triage (`PriorityAssessmentEngine`):**
   - Scores every SOS (`0–100`) into `CRITICAL`, `HIGH`, `MEDIUM`, or `LOW` with transparent evidence strings, injury weight, vulnerable-group weight, and GPS confidence (`HIGH / MEDIUM / LOW`).
3. **12-Stage Live SOS Lifecycle Tracker (`SosTimelineStepper`):**
   - Real-time tracking across `DRAFT`, `QUEUED`, `SUBMITTED`, `RECEIVED`, `ACKNOWLEDGED`, `TEAM_ASSIGNED`, `DISPATCHED`, `EN_ROUTE`, `ARRIVED`, `ASSISTANCE_IN_PROGRESS`, `RESOLVED`, `CLOSED`, and `CANCELLED`.
4. **Two-Way Live Citizen ↔ Rescue Tracking & Case Chat:**
   - Citizens can view their assigned Rescue Team's live GPS coordinates (`RescueTeam.teamLat / teamLng`) when the team enables Duty GPS sharing, along with live Haversine distance calculations.
   - Built-in **Case Chat** (`CaseChatDialog`) supports both text messages and recorded AAC voice notes with in-app playback.
5. **Missing Person Reporting:**
   - Submit missing person cases (name, approximate age, description, clothing details, last seen location/GPS, and optional voice note) and track rescue sighting updates.
6. **Verified Safe Zones & Shelters Map:**
   - Displays **Green Safe Zones** (verified shelters, relief camps, hospitals, medical centers, food points) and **Red Alert Zones** (active/critical hazards) with capacity/occupancy details and `geo:` turn-by-turn navigation intents.
7. **Compact Emergency SMS Fallback:**
   - One-tap `smsto:` intent composer generating a compact SMS payload (`ASTRA SOS | Disaster | People | Lat,Lng | Notes`) when mobile data is unavailable.

---

### Rescue Team Portal

<img width="800" height="1600" alt="rescue portal" src="https://github.com/user-attachments/assets/96ed2105-8de6-44a2-8e14-f5cc54215c01" />

1. **Team Registration & Approval Gate:**
   - Unapproved rescue leaders submit unit details (`teamName`, village/ward/town/district, phone, agency email/domain) into `rescueTeams` (`PENDING`).
   - Pending screen provides a 1-tap **"Open Government Authority to Approve"** shortcut (`open_admin_to_approve_btn`) for single-device demonstrations.
2. **Real-Time Operational Inbox Dashboard:**
   - Live summary KPI chips: **Total SOS**, **Ongoing**, **Resolved**, and **Critical**.
   - **Missing Person Requests** alert card showing open vs. total missing-person cases.
   - Filterable by Priority (`ALL`, `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`) and Status (`ACTIVE`, `RESOLVED`, `ALL`).
   - Displays full citizen requirements, injury flags, coordinates, citizen voice note playback, Gemini AI voice transcription button, tactical AI summary generator, and current assignment badge.
3. **Dispatch & Lifecycle Management (`RescueSosDetailDialog`):**
   - Accept unassigned SOS alerts, dispatch personnel/vehicles/allocated inventory (`rescueDispatches`), advance stages (`EN_ROUTE` → `ARRIVED` → `ASSISTANCE_IN_PROGRESS`), manually override AI priority with audit reason, and resolve/close cases with confirmation + `assistanceProvided`, `resourcesConsumed`, and `remainingNeeds`.
4. **Live Operational Map & Duty Team GPS:**
   - Toggle **Voluntary Duty Team GPS** to broadcast live unit coordinates to assigned citizens.
   - Color-coded pins and halos: **Red Alert Zones** (Critical/Active SOS), **Green Safe Zones** (verified + offline regional shelters), **Blue Rescue Unit GPS**, **Missing Person Last-Seen**, and dashed **Jurisdiction Bounding Boxes**.
   - Tap any SOS pin to jump directly to **Optical + SAR Satellite Fusion** centered on that emergency.
5. **Assets, Shelters & Missing Persons Tab:**
   - Manage inventory (`RescueResource`: Food, Water, Medical Kits, Boats, Generators, Ambulances) and allocate stock to specific SOS cases.
   - Create and update verified **Safe Shelters** (`capacity`, `occupancy`, `OPEN / LIMITED_CAPACITY / FULL`).
   - Update Missing Person statuses (`UNDER_INVESTIGATION`, `SIGHTING_RECORDED`, `FOUND_SAFE`, `CLOSED`) and field sighting notes.
6. **USB Rescue Hardware / Satellite Modem Pairing (`UsbHardwareDialog`):**
   - Queries Android `UsbManager` over USB OTG to inspect attached external satellite communicators, GPS receivers, or radio beacons (`deviceName`, `vendorId`, `productId`).

---

### Government Authority Portal (Open Judge / Command Access)
- **Zero-Barrier Command Activation:** Signed-in users/judges enter in 1 tap (`MainActivity` + `AstraSessionViewModel.activateGovernmentAuthority()` creates `/admins/{uid}` if not already an admin).
- **Quick Create & Approve Rescue Team:** Instantly create and auto-approve a rescue unit (defaulting to *Alpha Rapid Rescue* / *Guindy - Anna Univ 20km*) that is simultaneously promoted for Rescue Team portal testing and SOS assignment.
- **Rescue Team Approvals:** Approve or reject pending rescue team requests and promote member user roles in Firestore.
- **Assign Rescue Team to SOS Reports:** Filter **All Active** or **Unassigned** SOS reports and assign/reassign any approved team in 1 tap, automatically updating `authorizedUids`, status (`TEAM_ASSIGNED`), notifications, and governance audit logs.
- **Jurisdiction Bounding Boxes:** Create regional coverage polygons (`VILLAGE`, `WARD`, `TOWN`, `DISTRICT`) using quick presets (e.g., *Guindy / Anna Univ (20km)*, *Guntur–Vijayawada–Amaravati*) and escalation acknowledgment timeouts.
- **Governance Audit Trail:** Immutable ledger (`auditLogs`) tracking approvals, overrides, assignments, and jurisdiction creation.

---

### ASTRA Earth Intelligence (Optical + SAR AI Fusion)

<img width="1080" height="610" alt="optical sar" src="https://github.com/user-attachments/assets/1d6c6422-0a72-4e25-b40d-fb787f8b561c" />

- **Live Copernicus STAC v1 Search:** Queries both `sentinel-2-l2a` (Optical multispectral) and `sentinel-1-grd` (C-band SAR — penetrates clouds, rain, and darkness) independently so dense optical scenes never starve SAR acquisitions.
- **Three Analysis Modes:**
  - `MODE A — Optical Only (Sentinel-2 L2A)`
  - `MODE B — SAR Only (Sentinel-1 GRD)`
  - `MODE C — Optical + SAR Fusion`
- **Interactive Optical ↔ SAR Weighting Slider:**
  - Adjust Optical vs. SAR contribution (`0%–100%`) manually or toggle **Auto Cloud-Adaptive Weighting** (shifts weighting automatically toward SAR when optical cloud cover exceeds 25%–50%).
- **AOI Targeting:** Select from active SOS coordinates, Device GPS sector, configured Jurisdictions, or Regional Jump Presets (1–150 km radius).
- **Gemini Optical + SAR Fusion Brief:** Generates a 3-point tactical reconnaissance brief grounded strictly in retrieved Copernicus scene metadata, cloud cover %, and active SOS locations.
- **Honest Scientific Guardrails & Offline Fallback:** Calculates temporal offset between Optical & SAR passes, flags high cloud cover (`> 25%`), avoids fabricating flooded depths/impassable roads, saves analyses to Firestore (`satelliteAnalyses`) with commander severity overrides, and falls back gracefully to offline regional hydrology/highway baseline intelligence when STAC is unreachable.

---

### Operational PDF Reports & Exports
Powered by Android `PdfDocument` (`PdfReportGenerator`) with area/keyword filtering and dual export (**Share via `FileProvider`** OR **Download directly to `Downloads/ASTRA/` via `MediaStore.Downloads`**):
0. `OVERALL_OPERATIONAL` — Complete Live Operational Report (All Ongoing & Resolved SOS, Missing Persons, Resource Inventory, and Satellite Runs)
1. `INDIVIDUAL_SOS` — Individual SOS Case Report
2. `DAILY_EMERGENCY` — Daily Emergency Report
3. `AREA_SITUATION` — Village / Ward Situation Report
4. `DISASTER_SEVERITY` — Disaster Severity Report
5. `RESOURCE_ALLOCATION` — Resource Allocation Report
6. `MISSING_PERSON` — Missing-Person Report
7. `COMPLETED_RESCUE` — Completed Rescue Report
8. `UNRESOLVED_EMERGENCY` — Unresolved Emergency Report
9. `SATELLITE_ANALYSIS` — Satellite Analysis Report

---

## 2. Bandwidth-Adaptive & Offline Architecture

`NetworkMonitor` monitors Android `ConnectivityManager.NetworkCallback` (`linkDownstreamBandwidthKbps` & `NET_CAPABILITY_INTERNET`) in real time and classifies the device into four operational tiers:

| Tier | Condition | UI & Data Behavior |
|---|---|---|
| **OFFLINE** | No active internet capability | Vector-only offline maps, cached tiles, pre-loaded regional shelters, local Room SOS queue (`OFFLINE / QUEUED`), and `smsto:` SMS fallback |
| **LOW_BANDWIDTH** | `1–64 kbps` (or Data Saver ON) | Compact SOS workflow (Disaster Type + Live GPS/Timestamp + Map), suppresses raster network tile fetches to preserve signal, compact SMS fallback |
| **MEDIUM_BANDWIDTH** | `65–1000 kbps` | Unlocks rich citizen SOS inputs (voice recording, AI voice-to-text, photo upload/AI inspection) and raster street tiles |
| **HIGH_BANDWIDTH** | `> 1000 kbps` | Full OpenStreetMap / ArcGIS World Imagery raster tiles, Copernicus STAC satellite discovery & quicklook thumbnails, and streaming Gemini multimodal AI |

### Offline Map Regions Included (`OfflineMapData`)
The custom Jetpack Compose `Canvas` map (`AstraInteractiveMap`) renders **offline vector geometry** (highways, arterial roads, railways, rivers, canals, cities, towns, villages, hospitals, shelters, **Red Alert Zones**, and **Green Safe Zones**) plus disk-cached raster tiles (`filesDir/astra_map_tiles/`) covering:
- **Chennai Metro & Guindy / Anna University (20 km Radius):** Guindy, Anna University, Little Mount, Saidapet, Adyar, Velachery, T. Nagar, OMR, Tambaram, hospitals, and verified relief camps.
- **Andhra Pradesh Capital Corridor (Guntur – Vijayawada – Amaravati):** Krishna River, Prakasam Barrage, NH-16, Kanaka Durga Varadhi, Mangalagiri, Tadepalli, Tenali, village points, and regional shelters.

---

## 3. Multilingual Support (6 Languages)
Instant runtime UI & speech-locale switching persisted in DataStore & Firestore without losing SOS wizard progress (`AstraLocalization` / `AppLanguage`):
- `en` — **English** (`en-IN`)
- `te` — **తెలుగు (Telugu)** (`te-IN`)
- `hi` — **हिन्दी (Hindi)** (`hi-IN`)
- `ta` — **தமிழ் (Tamil)** (`ta-IN`)
- `ml` — **മലയാളം (Malayalam)** (`ml-IN`)
- `kn` — **ಕನ್ನಡ (Kannada)** (`kn-IN`)

---

## 4. Complete Tech Stack & Exact Dependency Versions

### Core Platform & Build System
- **Language:** Kotlin `2.4.21` (`org.jetbrains.kotlin.plugin.compose`)
- **Build Tooling:** Android Gradle Plugin `9.1.1`, Gradle Kotlin DSL (`.gradle.kts`)
- **SDK Levels:** `compileSdk = 36` (minor API 1), `targetSdk = 36`, `minSdk = 24` (Java 11 bytecode target)
- **Code Generation:** KSP (`com.google.devtools.ksp` `2.3.14`)
- **Gradle Plugins:**
  - `com.android.application` (`9.1.1`)
  - `org.jetbrains.kotlin.plugin.compose` (`2.4.21`)
  - `com.google.devtools.ksp` (`2.3.14`)
  - `com.google.android.libraries.mapsplatform.secrets-gradle-plugin` (`2.0.1`)
  - `com.google.gms.google-services` (`4.5.0`)

### UI, Design & Architecture
- **UI Framework:** Jetpack Compose (Compose BOM `2024.09.00`) — UI, Graphics, Tooling Preview, Material 3 (`material3`), Material Icons Core & Extended (`material-icons-core`, `material-icons-extended`), Edge-to-Edge (`enableEdgeToEdge()`)
- **Activity & Lifecycle:** `androidx.activity:activity-compose` (`1.10.1`), `androidx.lifecycle:lifecycle-runtime-ktx` (`2.8.7`), `lifecycle-runtime-compose` (`2.8.7`), `lifecycle-viewmodel-compose` (`2.8.7`), `androidx.core:core-ktx` (`1.18.0`)
- **Architecture Pattern:** MVVM (`StateFlow`, `collectAsStateWithLifecycle`, unidirectional data flow, key-scoped UID subtrees via `key(uid)`)
- **Image Loading:** Coil Compose (`io.coil-kt:coil-compose` `2.7.0`)
- **Concurrency:** `kotlinx-coroutines-core` & `kotlinx-coroutines-android` (`1.10.2`)

### Cloud, AI, Networking & Persistence Libraries
- **Firebase BoM (`35.1.0`):**
  - `firebase-auth` (Firebase Authentication)
  - `firebase-firestore` (Cloud Firestore real-time database)
  - `firebase-ai` (Firebase AI Logic — Gemini API)
  - `firebase-appcheck-debug` & `firebase-appcheck-recaptcha` (Firebase App Check)
- **Identity & Google Sign-In:**
  - `androidx.credentials:credentials` (`1.5.0`)
  - `androidx.credentials:credentials-play-services-auth` (`1.5.0`)
  - `com.google.android.libraries.identity.googleid:googleid` (`1.1.1`)
- **HTTP Client:** OkHttp (`com.squareup.okhttp3:okhttp` `4.10.0`)
- **Location Services:** Google Play Services Location (`com.google.android.gms:play-services-location` `21.3.0`)
- **Local Persistence:**
  - Room (`androidx.room:room-runtime`, `room-ktx`, `room-compiler` `2.7.0`)
  - Jetpack DataStore Preferences (`androidx.datastore:datastore-preferences` `1.1.7`)

### Testing & Verification Stack
- **Firestore Rules Unit Testing:** Node.js (`node:test`) + `@firebase/rules-unit-testing` against local Firestore Emulator (`127.0.0.1:8085`) (`firestore.test.js`)
- **JVM / Compose Testing:** JUnit (`4.13.2`), AndroidX Test Core (`1.6.1`), AndroidX JUnit (`1.3.0`), Runner (`1.6.2`), Robolectric (`4.16.1`), `kotlinx-coroutines-test` (`1.10.2`), `androidx.compose.ui:ui-test-junit4`, Espresso Core (`3.7.0`)

---

## 5. APIs, Endpoints & Cloud Services

| Service / API | Usage in ASTRA | Endpoint / SDK Call | Auth / Keys |
|---|---|---|---|
| **Firebase AI Logic (Gemini API)** | Tactical SOS JSON summary, hazard photo analysis, AAC audio transcription & translation, Optical+SAR fusion brief | `Firebase.ai.generativeModel("gemini-4-hydrogen")` with automatic failover to `"gemini-3.5-flash-lite"` | Firebase App Check (`configureAppCheck`); **no `GEMINI_API_KEY` required** |
| **Copernicus Data Space Ecosystem (CDSE) STAC v1** | Search Sentinel-2 L2A (Optical) & Sentinel-1 GRD (SAR) scenes, bbox intersection, cloud %, orbit, polarization, thumbnails | `POST https://stac.dataspace.copernicus.eu/v1/search` (via OkHttp) | Public STAC catalog (no credentials required for search; optional OAuth in `.env`) |
| **Cloud Firestore** | Multi-user real-time sync of SOS alerts, dispatch, shelters, resources, missing persons, chats, audits, admins | `FirebaseFirestore.getInstance(R.string.firestore_database_id)` (`ai-studio-android-astra-...`) | Firebase Auth + Zero-Trust `firestore.rules` |
| **Google Sign-In / Credential Manager** | Verified user identity & session isolation | `CredentialManager` + `GetSignInWithGoogleOption` / `GetGoogleIdOption` | OAuth Web Client ID via `google-services.json` (`R.string.default_web_client_id`) |
| **OpenStreetMap & CartoDB Raster Tiles** | Street map layer with automatic local disk cache | `https://tile.openstreetmap.org/{z}/{x}/{y}.png`<br>`https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png` | Public tile servers (suppressed when Offline / Low Bandwidth) |
| **Esri ArcGIS World Imagery** | High-bandwidth satellite basemap layer | `https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}` | Public tile server (cached to `filesDir/astra_map_tiles`) |
| **Google Play Services Location** | High-accuracy GPS fixes & continuous live sharing | `FusedLocationProviderClient` | Runtime Location permission |
| **Android System APIs** | Voice capture/playback, dictation, Photo Picker, USB OTG, PDF export, Downloads, SMS, Maps | `MediaRecorder`, `MediaPlayer`, `RecognizerIntent`, `PickVisualMedia`, `UsbManager`, `PdfDocument`, `MediaStore.Downloads`, `ConnectivityManager` | System intents & scoped permissions |

---

## 6. Cloud Firestore Data Model & Security Rules

All **13 Firestore collections** deny unauthenticated reads/writes by default (`allow read, write: if false;` catch-all) and enforce strict field schemas, type checks, string/array bounds, server-time monotonicity (`ts <= request.time`), and `email_verified == true` anti-spoofing in `firestore.rules` + `firebase-blueprint.json`:

| Collection | Purpose | Access Control Highlights |
|---|---|---|
| `admins/{userId}` | Active command administrators | Read own or admin; verified signed-in users/judges (`email_verified == true`) can create their own `{uid}` command doc |
| `users/{userId}` | User profiles, active role, team ID, language (`en/te/hi/ta/ml/kn`) | Owner or Admin read; owner cannot self-escalate `role` to `RESCUE_TEAM` |
| `rescueTeams/{teamId}` | Rescue units, leader, members, duty GPS, approval status | Non-consumer domain enforced on self-registration (`PENDING`); Admin approves/creates |
| `jurisdictions/{id}` | Geographic bounding boxes & assigned teams | Active jurisdictions readable by signed-in users; create/update/delete by Admin |
| `sosReports/{sosId}` | Citizen SOS payloads, AI summary, priority, voice base64, live GPS, stage status | Owner citizen, assigned `authorizedUids` / approved team, or verified responder for `UNASSIGNED` + Admin |
| `missingPersons/{caseId}` | Missing person details & responder sighting updates | Reporter, authorized team, verified responder for `UNASSIGNED`, or Admin |
| `rescueDispatches/{id}` | Vehicle, personnel, equipment, and timestamps per SOS | Citizen owner, authorized team members, or Admin |
| `resources/{resourceId}` | Team inventory quantities & availability states | Authorized team members or Admin |
| `shelters/{shelterId}` | Safe zones, capacity, occupancy, operational status | Verified shelters listable (`verified == true`); created/updated by Approved Team or Admin |
| `satelliteAnalyses/{id}` | Saved Copernicus Optical/SAR runs & severity overrides | Creator, authorized team members, or Admin |
| `notifications/{id}` | Real-time citizen/responder alerts | Recipient (`read` update only) or Admin |
| `caseMessages/{id}` | Per-SOS chat & voice message thread | Participants listed in `participantUids` or Admin |
| `auditLogs/{logId}` | Immutable governance & operational audit trail | Actor or Admin |

---

## 7. Local Storage (Room & DataStore)

- **Room SQLite (`AstraLocalDatabase`, `astra_offline_queue.db`, schema v2 with `MIGRATION_1_2`):**
  - Entity `queued_sos` (`QueuedSosEntity`) persists citizen offline drafts/queued SOS submissions—including disaster metadata, coordinates, encoded `voiceAudioBase64`, and `voiceDurationSec`—so queued emergencies survive app restarts and transmit reliably once connectivity & authentication return.
- **Jetpack DataStore (`AstraPreferences`):**
  - Stores `preferredLanguage` (`en`, `te`, `hi`, `ta`, `ml`, `kn`), `dataSaverEnabled`, `activePortalRole` (`LANDING`, `CITIZEN`, `RESCUE_TEAM`, `ADMIN`), and `rescueAgencyEmail`.

---

## 8. Android Permissions & Hardware Integration

Declared cleanly in `app/src/main/AndroidManifest.xml` (no broad media-storage permissions; Photo Picker is zero-permission):
- **Install-Time Permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`
- **Runtime Permissions (Requested contextually in Compose):**
  - `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION` (Live GPS & continuous tracking)
  - `RECORD_AUDIO` (Emergency voice message recording)
  - `POST_NOTIFICATIONS` (Emergency dispatch & status notifications)
- **Declared `<queries>` & Providers:** Speech Recognition (`RECOGNIZE_SPEECH`), Map routing (`geo:`), SMS fallback (`smsto:`), and `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`).

---

## 9. Project Directory Structure

```text
.
├── .env.example                          # Optional third-party credentials template
├── firebase-blueprint.json               # Firestore schema blueprint
├── firebase.json                         # Single-database Firestore emulator config
├── firestore.rules                       # Zero-trust Firestore security rules (13 collections)
├── firestore.indexes.json                # Composite indexes for Firestore queries
├── firestore.test.js                     # Node.js @firebase/rules-unit-testing security suite
├── gradle/libs.versions.toml             # Centralized version catalog
└── app/
    ├── build.gradle.kts                  # App Gradle build config (AGP 9.1.1, Secrets plugin, KSP)
    └── src/main/
        ├── AndroidManifest.xml           # Permissions, Intents, FileProvider
        ├── res/                          # Vector launcher icons, hero art, drawables, strings, XML paths
        └── java/com/example/
            ├── MainActivity.kt           # Entry point, Edge-to-Edge, App Check, UID-keyed portal router
            ├── core/
            │   ├── audio/                # VoiceMessageRecorder (AAC MediaRecorder) & VoiceAudioPlayer
            │   ├── firebase/             # AppCheckConfig, AuthHelper, FirestoreErrorHandler, GovernmentAuthPolicy
            │   ├── i18n/                 # AppLanguage & AstraStrings (EN, TE, HI, TA, ML, KN)
            │   ├── location/             # LocationService (Fused + GeoMath) & OfflineMapData (Chennai/AP)
            │   ├── network/              # NetworkMonitor (4 bandwidth tiers)
            │   └── theme/                # Material 3 AstraTheme, colors, typography
            ├── data/
            │   ├── local/                # Room QueuedSosDatabase (v2) & DataStore AstraPreferences
            │   ├── model/                # 13 Firestore models & PriorityAssessmentEngine
            │   ├── remote/               # CopernicusStacService, GeminiAiService, PdfReportGenerator, NotificationHelper
            │   └── repository/           # SosRepository & OperationsRepository
            └── ui/
                ├── components/           # AstraInteractiveMap (Canvas + Tiles), CaseChatDialog, UsbHardwareDialog, Voice components
                ├── screens/              # LandingScreen, CitizenPortalScreen, RescuePortalScreen, AdminPortalScreen, EarthIntelligenceSection, ReportsSection
                └── viewmodel/            # AstraSessionViewModel, CitizenViewModel, RescueOpsViewModel
```

---

## 10. Configuration, Optional Secrets & Quick Test Workflow

### Secrets & Environment Variables
- **Firebase Auth, Firestore, App Check, and Gemini AI** work immediately via `app/google-services.json` and `firebase_applet_config.xml` — **no `GEMINI_API_KEY` is needed**.
- Optional integrations in `.env.example` (loaded via Secrets Gradle Plugin into `BuildConfig` or AI Studio Secrets):
  - `COPERNICUS_CLIENT_ID` / `COPERNICUS_CLIENT_SECRET` (only for protected GeoTIFF pixel downloads; public Copernicus STAC v1 catalog search works out of the box)
  - `MAPS_API_KEY` (optional; OpenStreetMap + bundled offline vector maps work out of the box)
  - `SMS_GATEWAY_URL` (optional; native `smsto:` intent works out of the box)

### Quick Demo / Judge Walkthrough
1. **Sign In & Open Government Authority (1-Tap):** Open **ASTRA** → sign in with any Google account → tap **Government Authority** (no separate gov login required). Use **Quick Create & Approve Rescue Team** to spin up an approved rescue unit immediately.
2. **Submit Citizen SOS:** Switch to **Citizen** → tap **SEND EMERGENCY SOS** → pick disaster, people/injuries, record/speak/photo details (on >64 kbps) or compact form (on 1–64 kbps), capture GPS → **Transmit**.
3. **Rescue Response & Satellite Fusion:** Switch to **Rescue Team** (enter any non-Gmail email/domain such as `unit1@rescue1.com` or use the unit auto-approved from Government Authority) → view prioritized alert in **Inbox**, track citizen & Green Safe Zones on **Map**, blend Optical & SAR weights under **Optical+SAR**, chat live, and export/download any of the **10 PDF Reports**.

### Security Rules Unit Tests (Local Emulator)
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
