# MedHelper (Med Help) — CSE489 Project

MedHelper ("Med Help") is a Kotlin / Jetpack Compose Android medication management application paired with a Node.js + Express + MongoDB Atlas backend deployed on Vercel.

---

## Key Features

* **Authentication:** Account registration, sign-in, and session lookup backed by JWT and `bcryptjs`.
* **Medication Dashboard & Reminders:** Schedule medication alarms and notifications, log taken/skipped doses, and quickly add medications via the floating action button.
* **Family Profiles:** Manage family members and track medications per profile.
* **Low Stock & Refill Alerts:** Track remaining doses with visual stock progress bars, configurable low-stock thresholds, and customizable default refill amounts.
* **Doctor & Appointment Tracker:** Manage saved doctors and upcoming appointments on-device.
* **Prescription Storage:** Store and view prescription records and photos locally.
* **Generic vs. Brand Name Finder:** Look up and compare brand and generic medication names.
* **Nearby Pharmacies:** Locate pharmacies from the app's More menu.
* **Quick Log History:** Review historical medication adherence (`taken` / `skipped` logs).
* **Emergency Medical Info:** Store critical emergency details (allergies, blood type, emergency contacts, etc.) in local preferences.
* **App Settings & Accessibility:** Configure Appearance (Light/Dark theme), Reminders & Alarms (toggle & test notification), Stock & Refill Alerts (threshold & default refill count), Reduced Motion, Data & Sync, and About info.

---

## Navigation & Wireframe Overview

The app uses a 4-tab bottom navigation bar alongside a side navigation drawer (`ModalNavigationDrawer`):

* **Authentication Routes:** `login`, `register`
* **Bottom Navigation (4 Tabs):**
  * **Dashboard (`dashboard`):** Upcoming medication reminders, dose logging, and `Add Med` (`add_medication`) action.
  * **Family (`family`):** Manage family profiles and add members.
  * **Doctors (`doctors`):** Track doctors and appointments.
  * **More (`more`):** Hub for additional tools:
    * **Generic Finder (`generic_finder`)**
    * **Low Stock Reminders (`low_stock_reminder`)**
    * **Nearby Pharmacies (`nearby_pharmacies`)**
    * **My Prescriptions (`prescriptions`)**
    * **Log History (`log_history`)**
    * **Emergency Info (`emergency_info`)**
* **Side Navigation Drawer:** `Profile` (`profile`), `Settings` (`settings`), `Emergency Info` (`emergency_info`), and `Logout`.

---

## Architecture & Tech Stack

### Android App (`app/`)
* **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose (`2.7.7`)
* **Dependency Injection:** Hilt (`2.57.1`)
* **Local Persistence:** Room (`2.7.0`, `MedHelperDatabase` v3) + Jetpack DataStore Preferences (`1.0.0`)
* **Networking:** Retrofit (`2.9.0`) targeting `https://medhelper-virid.vercel.app/`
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
* **On-Device Persistence:**
  * **Room (`MedHelperDatabase` v3):** Cached `medications` and `family_members`, plus local `dose_logs`, `doctors`, `appointments`, and `prescriptions`
  * **DataStore (`user_prefs`):** JWT token, theme preference, reduced motion toggle, reminders enabled flag, low-stock threshold, default refill amount, and emergency card data (`EmergencyCardData`)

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
├── app/                     # Kotlin + Jetpack Compose Android application
├── backend/                 # Express + Mongoose REST API (Vercel-ready)
│   ├── routes/              # auth, family, and medication routes
│   ├── server.js            # Express entrypoint & MongoDB connection
│   └── .env.example         # Required environment variable keys
├── preview/                 # Static HTML interactive UI preview (index.html)
├── Project Features.txt     # Original project feature specification
└── README.md                # Project documentation
```
