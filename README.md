# University Student Registration System (Mwangaza University)

[![Android Platform](https://img.shields.io/badge/Platform-Android%20%7C%20Java%2021-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-API%2037-blue?style=for-the-badge&logo=android)](https://developer.android.com/about/versions/15)
[![Firebase](https://img.shields.io/badge/Backend-Firebase%20Realtime%20Database-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com/)
[![M-Pesa Gateway](https://img.shields.io/badge/Payments-Safaricom%20Daraja%20M--PESA-00A651?style=for-the-badge&logo=cashapp&logoColor=white)](https://developer.safaricom.co.ke/)
[![Gradle](https://img.shields.io/badge/Build%20System-Gradle%209-02303A?style=for-the-badge&logo=gradle&logoColor=white)](https://gradle.org/)

---

## 📌 About the Project

The **University Student Registration System** is an enterprise-grade native Android mobile application developed for **Mwangaza University** as part of the **CCS 3211 Mobile Systems Programming** coursework at **Dedan Kimathi University of Technology (DeKUT)**.

The system empowers first-year undergraduate students to remotely complete full university intake procedures—including student profile creation, real-time tuition fee payment via Safaricom M-PESA, library book reservation, and hostel room booking—with an **offline-first architecture** that functions reliably even in remote areas with unstable connectivity.

---

## 🏛️ System Architecture

```text
┌────────────────────────────────────────────────────────────────────────┐
│                        Android Client Application                      │
│                                                                        │
│   ┌─────────────────────┐   ┌───────────────────┐   ┌──────────────┐   │
│   │ MainActivity        │   │ FeesPayment       │   │ Dashboard    │   │
│   │ (Register / Login)  │   │ (M-PESA / Rec.)   │   │ (Nav Drawer) │   │
│   └──────────┬──────────┘   └─────────┬─────────┘   └──────────────┘   │
│              │                        │                                │
│              ▼                        ▼                                │
│   ┌─────────────────────────────────────────────┐                      │
│   │    SharedPrefManager (Offline Cache)        │                      │
│   │    ConnectivityManager (Network Monitor)   │                      │
│   └──────────────────────┬──────────────────────┘                      │
└──────────────────────────┼─────────────────────────────────────────────┘
                           │
             ┌─────────────┴─────────────┐
             │                           │ (HTTP POST STK Push)
             ▼                           ▼
   ┌───────────────────┐       ┌─────────────────────────────────────────┐
   │ Firebase Realtime │       │       Cloud Run Go M-Pesa Gateway       │
   │ Database          │       │  (mpesa-dev-488979326359.us-central1)   │
   │                   │       └────────────────────┬────────────────────┘
   │ /students         │                            │
   │ /payments         │◄─────────┐                 │ (Daraja STK API)
   │ /bookRequests     │  Webhook │                 ▼
   │ /hostelInfos      │  Update  │       ┌───────────────────┐
   └───────────────────┘          └───────┤  Safaricom Daraja │
                                          │      M-PESA       │
                                          └─────────┬─────────┘
                                                    │ (Prompt PIN)
                                                    ▼
                                          ┌───────────────────┐
                                          │   Student Phone   │
                                          └───────────────────┘
```

---

## 🚀 Core Modules & Key Features

### 1. 🎓 Student Registration & Authentication
* **Strict Academic Profile Validation**:
  * **Full Names**: Enforces exactly three valid alphabetical names (e.g., `Maxwell Chege Njane`).
  * **National ID**: Requires 8 or 9 digits.
  * **Registration Number**: Enforces DeKUT format matching regex `^[A-Za-z]\d{3}-\d{2}-\d{4}/\d{4}$` (e.g., `C026-01-0734/2024`).
  * **Dynamic Academic Dropdowns**: Course lists dynamically update based on selected department (Technology, Engineering, Commerce, Nursing, Food Science).
* **Duplicate Prevention**: Queries Firebase Realtime Database before creating records to ensure National ID uniqueness.
* **Dual Mode (Register & Login)**: Allows returning students to log in and automatically restore all past records (book loans, hostel bookings, payment receipts) from the remote database.

### 2. 💳 Fees Payment via Safaricom M-PESA STK Push
* **Live Cloud Run Gateway Integration**: Calls the deployed Go M-PESA microservice with secure API Key authorization (`X-API-Key`).
* **Instant STK Push Prompt**: Prompts the student's Safaricom phone to enter their M-PESA PIN directly on their handset.
* **Real-time Dual Confirmation**:
  * Primary: Real-time Firebase `ValueEventListener` attached to `/payments/{externalReference}`.
  * Fallback: REST background polling against `GET /api/v1/mpesa/status/{externalReference}`.
* **Installment / Additional Payments**: Supports paying fees in installments (`"Pay Additional Fees"`) with cumulative total calculations and unique timestamped reference keys (`{studentIdNo}-{timestamp}`).
* **Service Access Gating**: Enforces university policy by locking access to Hostel and Library services until fees payment is confirmed.

### 3. 📚 Library Book Borrowing
* Interactive book loan requests capturing ISBN, Book Title, and Author.
* Native `DatePickerDialog` for Borrow Date and Return Date.
* Built-in business constraint validation ensuring Return Date is chronologically after Borrow Date.

### 4. 🏠 Hostel Room Allocation
* Campus room allocation covering **Main Campus (Blocks A, B, C)**, **Town Campus**, and **Off-Campus Private Hostels**.
* Configurable room types: Bedsitter, 1-Bedroom, 2-Bedroom, Shared Rooms (2 or 4 persons).
* Sharability preference toggles (Yes / No).

### 5. 📶 Offline-First Engine & Auto-Sync
* All activities save locally to encrypted `SharedPreferences` first.
* Android `ConnectivityManager.NetworkCallback` monitors Wi-Fi and cellular status in real time.
* When connectivity is restored, `FirebaseHelper.syncOfflineData()` automatically uploads queued offline students, book requests, hostel info, and payments.
* Manual "Sync Data" trigger accessible from the Dashboard and Navigation Drawer.

### 6. 📊 Summary & Document Reporting
* Comprehensive tabular view displaying student profile, library loans, hostel allocation, and itemized M-Pesa transactions.
* Highlights calculated `TOTAL PAID` in bold green.
* **Export to Storage**: Exports the full registration report to a timestamped `.txt` document under `Documents/RegistrationSummaries/`.
* **Android Sharesheet**: Shares reports directly via WhatsApp, Gmail, or system print services.

---

## 🛠️ Technology Stack & Libraries

| Layer | Technologies / Libraries |
|---|---|
| **Language & SDK** | Java 21, Android SDK 24 to 37 |
| **UI Framework** | Material Design Components, Edge-to-Edge Navigation, XML Layouts |
| **Networking & HTTP** | [Retrofit 2.11.0](https://square.github.io/retrofit/), [OkHttp 4.12.0](https://square.github.io/okhttp/) with Logging Interceptor |
| **Serialization** | [Google Gson 2.11.0](https://github.com/google/gson) |
| **Backend & Cloud** | [Firebase Realtime Database](https://firebase.google.com/docs/database) (Offline Persistence Enabled) |
| **Payment Gateway** | Deployed Go M-Pesa Gateway on **Google Cloud Run** connected to **Safaricom Daraja API** |
| **Local Storage** | Android `SharedPreferences` with Type-Token JSON serialization |

---

## 📂 Project Directory Structure

```text
StudentRegistrationSystem/
├── MOBILE_INTEGRATION_GUIDE.md        # Technical spec for M-Pesa Cloud Run gateway
├── README.md                          # Comprehensive project documentation
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml        # App declarations, permissions, activities
│   │   ├── java/com/example/universitystudentregistration/
│   │   │   ├── MainActivity.java             # Registration, Login, Toggle Mode
│   │   │   ├── DashboardActivity.java        # Main Hub, feature gating, nav drawer
│   │   │   ├── FeesPaymentActivity.java      # M-Pesa STK Push & dual confirmation
│   │   │   ├── BookRequestActivity.java      # Library book borrowing & date picker
│   │   │   ├── HostelInfoActivity.java       # Hostel room selection & preferences
│   │   │   ├── SummaryActivity.java          # Tabular report, file export & sharing
│   │   │   ├── PendingRequestsActivity.java  # Offline request status viewer
│   │   │   ├── UniversityApplication.java    # App bootstrap, Firebase & Network monitor
│   │   │   ├── model/
│   │   │   │   ├── Student.java              # Student data entity
│   │   │   │   ├── Payment.java              # Payment & M-Pesa transaction model
│   │   │   │   ├── BookRequest.java          # Library request entity
│   │   │   │   └── HostelInfo.java           # Hostel room allocation entity
│   │   │   ├── network/
│   │   │   │   ├── MpesaApiClient.java       # Retrofit HTTP client (Cloud Run)
│   │   │   │   ├── MpesaGatewayService.java  # STK Push & Status endpoints
│   │   │   │   ├── MpesaPushRequest.java     # Gateway request DTO
│   │   │   │   ├── MpesaPushResponse.java    # Gateway 202 response DTO
│   │   │   │   └── MpesaStatusResponse.java  # Gateway transaction status DTO
│   │   │   └── util/
│   │   │       ├── FirebaseHelper.java       # Remote DB operations & offline sync
│   │   │       ├── SharedPrefManager.java    # Local offline queue & cache
│   │   │       ├── NetworkUtil.java          # Network status detection
│   │   │       └── SummaryHelper.java        # Text report generator & file writer
│   │   └── res/
│   │       ├── layout/                       # UI XML layout files
│   │       ├── values/strings.xml            # Academic departments, courses, hostels
│   │       └── values/colors.xml             # University color palette
└── gradle/
    └── libs.versions.toml                    # Version catalog dependencies
```

---

## 🗄️ Firebase Realtime Database Schema

```json
{
  "students": {
    "-P6nG3cSW00VZYfF0iAY": {
      "fullNames": "Maxwell Chege Njane",
      "idNo": "625587036",
      "registrationNumber": "C026-01-0734/2024",
      "gender": "Male",
      "department": "Technology",
      "course": "Computer Science",
      "status": "registered",
      "timestamp": "1795082701474"
    }
  },
  "payments": {
    "625587036-1732700000": {
      "studentIdNo": "625587036",
      "phoneNumber": "254701234567",
      "amount": 15000.0,
      "transactionCode": "MPSRMFD7JDCQS",
      "status": "completed",
      "timestamp": "1795771777572"
    }
  },
  "bookRequests": {
    "-P76GeSfnSE7WC3xCdUF": {
      "bookIsbn": "978-0-13-468599-1",
      "author": "Joshua Bloch",
      "title": "Effective Java",
      "dateBorrowed": "2026-11-27",
      "dateOfReturn": "2026-12-11",
      "studentIdNo": "625587036",
      "status": "pending",
      "timestamp": "1795772000000"
    }
  },
  "hostelInfos": {
    "-P6LhVF8nEFXFY31YWE6": {
      "hostelLocation": "Main Campus - Block A",
      "roomType": "Shared Room (2 persons)",
      "isSharable": "Yes",
      "studentIdNo": "625587036",
      "status": "pending",
      "timestamp": "1795772500000"
    }
  }
}
```

---

## ⚡ Setup & Installation

### Prerequisites
* **Android Studio**: Iguana (2023.2.1) / Ladybug or newer.
* **Java Development Kit**: JDK 21 (configured in Android Studio).
* **Android SDK**: Compile SDK `37`, Minimum SDK `24` (Android 7.0+).
* **Device / Emulator**: Android device with Google Play Services enabled.

### 1. Clone the Repository
```bash
git clone https://github.com/maxxgie/StudentRegistrationSystem.git
cd StudentRegistrationSystem
```

### 2. Configure Google Services
Ensure `google-services.json` is located at `app/google-services.json` targeting the live Firebase project (`https://universitystudentregistr-6fc81-default-rtdb.firebaseio.com/`).

### 3. Build & Install via CLI
```bash
# Grant execution permissions
chmod +x gradlew

# Compile Java sources
./gradlew compileDebugJavaWithJavac

# Assemble Debug APK
./gradlew assembleDebug

# Install on connected device or emulator via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 🧪 Presentation & Demo Test Data

To demonstrate the application without validation errors, use the following tested inputs:

| Field | Sample Presentation Input | Validation Requirement |
|---|---|---|
| **Full Names** | `Maxwell Chege Njane` | Exactly 3 names separated by spaces |
| **National ID Number** | `36925814` | 8 or 9 digits |
| **Registration Number** | `C026-01-0734/2024` | Format `[A-Za-z]\d{3}-\d{2}-\d{4}/\d{4}` |
| **Gender** | `Male` or `Female` | Radio button selection |
| **Department / Course** | `Technology` $\rightarrow$ `Computer Science` | Dynamic linked dropdown |
| **M-PESA Phone Number** | `0701234567` or `0712345678` | Valid Safaricom format (07... or 01...) |
| **Fees Amount** | `10` or `15000` | Minimum Kshs 1 |
| **Book Loan Dates** | Today $\rightarrow$ Future date | Return date must be after Borrow date |

---

## 👥 Contributors & Acknowledgments

* **Institution**: Dedan Kimathi University of Technology (DeKUT)
* **Department**: Department of Computer Science & Information Technology
* **Unit**: CCS 3211 Mobile Systems Programming
* **Collaborative Development Team**:
  * [maxxgie](https://github.com/maxxgie)
  * [Ruth-Ndua](https://github.com/Ruth-Ndua)

---

## 📄 License
This project is developed for educational and academic coursework purposes under Dedan Kimathi University of Technology. All rights reserved.
