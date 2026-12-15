# MedHelper (Med Help) — CSE489 Project

MedHelper ("Med Help") is a Kotlin / Jetpack Compose Android medication management application paired with a Node.js + Express + MongoDB Atlas backend deployed on Vercel.

---

## Key Features

* **Authentication:** Account registration, sign-in, and session lookup backed by JWT and `bcryptjs`.
* **Medication Dashboard & Multi-Dose Reminders:** Schedule exact medication alarms across customizable daily frequencies (**Once Daily**, **Twice Daily**, **Three Times**, **Weekly**) and per-slot timestamps (**Morning**, **Noon**, **Night** — e.g. `Twice Daily • Morning 8:00 AM, Night 9:00 PM`) with independent `AlarmManager` notifications per time slot (`SCHEDULE_EXACT_ALARM`). Includes a modern adherence hero card (animated ring, shimmer progress bar, and 3-stat strip), search & family profile filters, daily dose quota locking (`Log Taken` → `Take Again` → locked `Taken Today`), tap-to-edit medication sheet, dynamic light/dark system bars, and the `+ Add Med` FAB.
* **Family Profiles:** Manage family members and track medications per profile.
* **Low Stock & Refill Alerts:** Track remaining doses with visual stock progress bars, configurable low-stock thresholds, and customizable default refill amounts.
* **Doctor & Appointment Tracker:** Manage saved doctors (with direct dial) and upcoming appointments using a spring gliding sub-tab switcher (`Appointments` | `Doctors`) and `HorizontalPager`.
* **Prescription Storage:** Store and view prescription records and photos locally with Material 3 container transform transitions.
* **Generic vs. Brand Name Finder:** Fast, local-first MedEx-style lookup combining an indexed DGDA Bangladesh catalog (`bd_catalog.json.gz` streamed with Gson `JsonReader`), optional Cloud MongoDB catalog routes, and concurrent live OpenFDA + NIH RxNorm + NIH RxTerms enrichment. Tap any generic to view clinical monographs and all matching brands, or tap **Add to My Meds** to pre-fill the medication form.
* **Nearby Pharmacies (OpenStreetMap + External GPS Maps):** Interactive embedded OpenStreetMap Leaflet map bundled locally (`app/src/main/assets/leaflet/` with Carto tile fallback) showing your live GPS location, nearby pharmacy markers fetched in parallel from OpenStreetMap Nominatim & Photon (with Overpass JSON fallback), `Open 24/7` and radius (`1.5 km` / `3 km` / `5 km`) filters, synchronized card-to-pin selection (`Spot on Map`), and external Google Maps navigation options (`Nearest`, `24/7 Maps`, `Directions`).
* **Quick Log History:** Review chronological medication adherence (`All` | `Taken` | `Skipped`) with a gliding sub-tab switcher.
* **Emergency Medical Info:** Store critical emergency details (allergies, blood type, conditions, ICE contact, lock-screen pinning) with a live lock-screen card preview banner.
* **App Settings & Accessibility:** Comprehensive Settings screen with `System | Light | Dark` gliding appearance selector, **A+ Large Readable Text** (`15%` typography scale), **Scheduled Dose Alarms** + live **Exact Alarm Permission** check/grant & test notification, low-stock threshold & default refill increments, **Reduced Motion** & **0.5x Slow-Mo** toggles, manual cloud medication sync, clear logs confirmation, sign-out confirmation, and About/catalog metadata.

---

## Navigation & Wireframe Overview

The app uses a 4-tab bottom navigation bar alongside a side navigation drawer (`ModalNavigationDrawer`):

* **Authentication Routes:** `login`, `register`
* **Bottom Navigation (4 Tabs, Material You Gliding Pill):**
  * **Dashboard (`dashboard`):** Adherence hero card, search/profile filters, active medication schedule with per-dose quota states (`Log Taken` / `Take Again` / `Taken Today`), tap-to-edit sheet, and `+ Add Med` (`add_medication?name=...&dosage=...`) action.
  * **Family (`family`):** Manage family profiles and add members.
  * **Doctors (`doctors`):** Track appointments and doctors with gliding sub-tabs.
  * **More (`more`):** Hub for additional tools:
    * **Generic Finder (`generic_finder`)**
    * **Low Stock Reminders (`low_stock_reminder`)**
    * **Nearby Pharmacies (`nearby_pharmacies`)**
    * **Prescriptions (`prescriptions`)**
    * **Log History (`log_history`)**
    * **Emergency Info (`emergency_info`)**
* **Side Navigation Drawer:** `Profile` (`profile`), `Settings` (`settings`), `Emergency Info` (`emergency_info`), and `Logout`.

---

## Architecture & Tech Stack

### Android App (`app/`)
* **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose (`2.7.7`), M3 motion transitions
* **Dependency Injection:** Hilt (`2.57.1`)
* **Local Persistence:** Room (`2.7.0`, `MedHelperDatabase` v3) + Jetpack DataStore Preferences (`1.0.0`)
* **Catalog & Maps Assets:** Local `bd_catalog.json.gz` (automatically decompressed to `bd_catalog.json` in APK assets) + bundled Leaflet (`app/src/main/assets/leaflet/`) for embedded OpenStreetMap rendering
* **Networking:** Retrofit (`2.9.0`) / OkHttp targeting `https://medhelper-virid.vercel.app/`, plus OpenFDA, NIH RxNorm, NIH RxTerms, and OpenStreetMap APIs (Nominatim, Photon, Overpass)
* **SDK Configuration:** `applicationId = "com.example.medhelper"`, `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, JVM `17`

### Backend (`backend/`)
* **Runtime & Framework:** Node.js (`24.x`), Express (`^5.1.0`)
* **Database:** MongoDB Atlas via Mongoose (`^8.18.0`) with serverless-cached connection handling (`VERCEL` environment check in `backend/server.js`)
* **Security:** `jsonwebtoken` (`^9.0.2`), `bcryptjs` (`^3.0.2`), `dotenv` (`^17.2.1`)

### Cloud vs. On-Device Persistence
* **Cloud-Synced (Express + MongoDB Atlas):**
  * User authentication (`/api/auth`)
  * Medications (`/api/medications`, including `stockCount` updates)
  * Family members (`/api/family`)
  * Medicine Catalog (`/api/catalog`, merging bundled `bd_catalog.json.gz` with dynamically updated `CatalogMedicine` MongoDB records)
* **On-Device Persistence:**
  * **Room (`MedHelperDatabase` v3):** Cached `medications` and `family_members`, plus local `dose_logs`, `doctors`, `appointments`, and `prescriptions`
  * **DataStore (`user_prefs`):** JWT token, dark/light theme preference, `largeTextEnabled` readability toggle, `reducedMotion` and `slowMoMotion` toggles, reminders enabled flag, low-stock threshold, default refill amount, and emergency card data (`EmergencyCardData`)

---

## Backend API Endpoints

Base URL (production): `https://medhelper-virid.vercel.app/`

* **Health Check:** `GET /` — returns `MedHelper Backend API`
* **Auth (`/api/auth`):**
  * `POST /api/auth/register` — Register a new user account
  * `POST /api/auth/login` — Authenticate and receive a JWT
  * `GET /api/auth/me` — Get the authenticated user's profile
* **Medications (`/api/medications`):**
  * `POST /api/medications` — Create a medication
  * `GET /api/medications` — List user medications
  * `PUT /api/medications/:id` — Update medication details / `stockCount`
  * `DELETE /api/medications/:id` — Delete a medication
* **Family (`/api/family`):**
  * `POST /api/family` — Add a family member profile
  * `GET /api/family` — List family members
  * `DELETE /api/family/:id` — Remove a family member
* **Medicine Catalog (`/api/catalog`):**
  * `GET /api/catalog/search?q=...` — Search brands and generics across MongoDB and `bd_catalog.json.gz`
  * `GET /api/catalog/generics?q=...` — Browse or filter generics index
  * `GET /api/catalog/generic?name=...` — Fetch generic monograph and list all brands under that generic
  * `POST /api/catalog/custom` — Authenticated endpoint to add or update newly released medicines in MongoDB

---

## Database Schema (Conceptual Design)

The database schema outlines the core entities modeled across the application:

* **User:** Central user record (name, email, password).
* **FamilyMember:** Manages medications for family members, linked to `User`.
* **Doctor:** Stores doctor details (name, specialization, phone number).
* **Medication:** Tracks medications per family member (dosage, stock count, notes), linked to `FamilyMember` and `MedicineInfo`.
* **MedicineInfo:** Reference data for brand and generic medication names.
* **Alarm:** Defines medication reminders with time and frequency, linked to `Medication`.
* **LogHistory:** Records when a medication was taken or skipped, linked to `Medication`.
* **Appointment:** Tracks doctor appointments.
* **Prescription:** Stores prescription images and descriptions.
* **Pharmacy:** Stores pharmacy details, location, and operating hours.
* **EmergencyInfo:** Stores critical medical details (allergies, emergency contacts).

---

## Getting Started

### Download Pre-Built APK (Free via GitHub Releases)
Every push to `main` (or `v*` tag) triggers [.github/workflows/android-release.yml](.github/workflows/android-release.yml) to build and publish `MedHelper.apk` automatically:

* **Latest APK:** `https://github.com/JrUchsas/CSE489_Project_MedHelper/releases/latest/download/MedHelper.apk`
* **Optional Release Signing Secrets:** Add `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in GitHub Repository **Settings → Secrets and variables → Actions** to publish signed release builds (`assembleRelease`); without those secrets, the workflow publishes an installable debug build (`assembleDebug`).

### 1. Build & Run the Android App
Prerequisites: JDK 17, Android SDK (`compileSdk 36`), and a connected Android device or emulator (`minSdk 24`).

```powershell
# Build debug APK
.\gradlew.bat assembleDebug

# Install onto a connected device via ADB
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The Android app is configured in `app/src/main/java/com/example/medhelper/di/AppModule.kt` to connect to the hosted Vercel backend (`https://medhelper-virid.vercel.app/`).

### 2. Run the Backend Locally
Prerequisites: Node.js `24.x` and a MongoDB Atlas connection string.

```powershell
cd backend
npm install
```

Create `backend/.env` based on `backend/.env.example`:

```env
MONGO_URI=your_mongodb_connection_string
JWT_SECRET=your_jwt_secret
```

Start the Express server:

```powershell
npm start
```

### 3. Deploy the Backend on Vercel
1. Import the repository into Vercel and set the Root Directory to `backend`.
2. Add the `MONGO_URI` and `JWT_SECRET` environment variables in Vercel Project Settings.
3. Deploy — `backend/server.js` detects `process.env.VERCEL` and exports the Express `app` directly for serverless execution.

---

## Repository Structure

```text
.
├── .github/
│   └── workflows/           # Automated Android APK build & GitHub Release CI
├── app/                     # Kotlin + Jetpack Compose Android application
│   └── src/main/assets/     # Bundled bd_catalog.json.gz & local Leaflet map assets
├── backend/                 # Express + Mongoose REST API (Vercel-ready)
│   ├── controllers/         # auth, catalog, family, and medication controllers
│   ├── data/                # bd_catalog.json.gz server catalog bundle
│   ├── models/              # User, Medication, FamilyMember, and CatalogMedicine schemas
│   ├── routes/              # auth, catalog, family, and medication routes
│   ├── server.js            # Express entrypoint & MongoDB connection
│   └── .env.example         # Required environment variable keys
├── Project Features.txt     # Original project feature specification
└── README.md                # Project documentation
```
