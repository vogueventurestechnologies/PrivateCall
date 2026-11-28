# TECHNICAL ARCHITECTURE – PRIVATECALL

## 1. System Overview & Core Philosophy
**PrivateCall** is a privacy-first Android call management and recording application designed with strict adherence to Android Platform APIs, Google Play Store Policies, and Zero-Knowledge cryptographic principles.

The primary mission is to detect incoming phone calls, perform **100% local on-device contact matching** to identify unknown callers, evaluate device-specific recording capabilities under legal and platform constraints, and securely orchestrate encrypted audio storage and metadata synchronization.

```
                    ┌────────────────────────────────────────────────────────┐
                    │                   Android Device                       │
                    │                                                        │
                    │  [Incoming Call] ──► CallScreeningService              │
                    │                             │                          │
                    │                             ▼                          │
                    │                     ContactMatcher                     │
                    │                (Local ContactsProvider)                │
                    │                        /         \                     │
                    │          (Saved Contact)         (Unknown Caller)      │
                    │                 │                        │             │
                    │         [No Action Taken]                ▼             │
                    │                               CallRecordingProvider    │
                    │                                 Capability Matrix      │
                    │                                     /        \         │
                    │                        (Supported)        (Unsupported)│
                    │                             │                     │    │
                    │                     Consent & Audio        Show Warning│
                    │                     Capture Engine         Notification│
                    │                             │                          │
                    │                             ▼                          │
                    │                   Client-Side Encryption               │
                    │                     (AES-256-GCM Keystore)             │
                    │                             │                          │
                    │                             ▼                          │
                    │                     Local Room Database                │
                    │                             │                          │
                    │                             ▼                          │
                    │                  WorkManager Background Upload         │
                    └─────────────────────────────┼──────────────────────────┘
                                                  │ (Ciphertext + TLS 1.3)
                                                  ▼
                    ┌────────────────────────────────────────────────────────┐
                    │               PrivateCall Cloud Backend                │
                    │                                                        │
                    │         FastAPI Gateway & Auth (JWT/Sessions)          │
                    │                             │                          │
                    │                             ▼                          │
                    │             PostgreSQL (Metadata & Audit Logs)         │
                    │                             │                          │
                    │                             ▼                          │
                    │            Private S3 Object Storage (Ciphertext Only) │
                    └────────────────────────────────────────────────────────┘
```

---

## 2. Platform Realities & Android Call Recording Analysis

### 2.1 The Android Audio Architecture Evolution
Android's security architecture has progressively restricted call recording to protect user privacy:
1. **Android 6.0 – 8.1 (API 23–27)**: Apps could use `MediaRecorder.AudioSource.VOICE_CALL`. However, audio quality varied wildly by OEM hardware.
2. **Android 9.0 (Pie, API 28)**: Google officially removed third-party app access to `AudioSource.VOICE_CALL` and `VOICE_COMMUNICATION` during cellular telephone calls.
3. **Android 10.0 (API 29)**: Introduced runtime permission barriers and strictly blocked raw telecom audio streams from background and non-system apps.
4. **Google Play Policy Updates (May 2022 & Nov 2023)**:
   - **Accessibility API Prohibition**: Using `AccessibilityService` to capture call audio is an explicit policy violation resulting in immediate app suspension.
   - **Silent Recording Prohibition**: Audio recording without clear disclosure and user consent is strictly forbidden.
   - **Restricted Permissions**: `PROCESS_OUTGOING_CALLS` is deprecated and disallowed; `READ_CALL_LOG` is subject to strict Play Console declaration and scrutiny.

### 2.2 Legitimate Capability Architecture
PrivateCall implements an extensible `CallRecordingProvider` abstraction that never claims universal recording capability:
- **Role Detection**: The app requests `android.app.role.RoleManager.ROLE_CALL_SCREENING`.
- **Capability State Matrix**:
  - `AVAILABLE`: Device/OEM provides a verified, compliant recording integration or audio bridge with explicit participant notification.
  - `UNAVAILABLE`: Standard cellular call audio is restricted by the OS/OEM kernel. App displays: *"Call recording is not supported on this device. Unknown-number detection is still available."*
  - `CONSENT_REQUIRED`: Recording hardware is present, but bilateral disclosure or user consent dialog has not been acknowledged.
  - `PERMISSION_REQUIRED`: Necessary runtime permissions (`RECORD_AUDIO`, `READ_CONTACTS`, etc.) are ungranted.
  - `ERROR`: Audio pipeline initialization failed or file descriptor was rejected.

---

## 3. Component Architecture

### 3.1 Android App (Clean Architecture + MVVM)
- **Domain Layer**:
  - Pure Kotlin models: `CallerInfo`, `CallClassification`, `RecordingCapability`, `RecordingSession`.
  - Use Cases: `ScreenIncomingCallUseCase`, `CheckRecordingCapabilityUseCase`, `EncryptRecordingUseCase`, `SyncRecordingsUseCase`.
- **Core Layer**:
  - `CallScreeningService`: Entry point for incoming telecom events. Non-blocking evaluation.
  - `ContactMatcher`: Local query over `ContactsContract.PhoneLookup` utilizing `libphonenumber` (E.164 normalization).
  - `CallRecordingProvider`: Hardware & OS capability probing and audio lifecycle hooks.
  - `CryptoManager`: AES-256-GCM symmetric encryption backed by Android KeyStore master keys.
- **Data Layer**:
  - Room DB (`RecordingEntity`, `CallEventEntity`).
  - Network Client (`Retrofit` / `OkHttp` with TLS 1.3 certificate pinning).
  - Repository Implementations.
- **Presentation Layer**:
  - Jetpack Compose, Material 3, Single Activity architecture.
  - Unidirectional Data Flow (StateFlow / SharedFlow).
  - Screens: Onboarding, Dashboard, Recordings list, Audio Player, Storage, Settings.

### 3.2 Backend Architecture (FastAPI + PostgreSQL + S3)
- **API Gateway**: FastAPI async endpoints for Auth, Device Registration, Recording Metadata, and Presigned Storage access.
- **Zero-Knowledge Principle**: The backend **never receives or stores encryption keys**. Only encrypted blobs (ciphertext) and metadata headers are handled.
- **Database**: PostgreSQL with strict foreign keys, indexing on `user_id`, `device_id`, and `recording_date`.
- **Storage**: S3-compatible private bucket (e.g. AWS S3 / MinIO). Strict bucket policies prevent public reads. Presigned PUT/GET URLs are time-limited (15 minutes).

---

## 4. Phone Number Classification Rules
1. Call arrives via `CallScreeningService.onScreenCall(Call.Details)`.
2. Extract telephone handle (`details.handle?.schemeSpecificPart`).
3. If handle is null or empty:
   - Classify as `PRIVATE_OR_UNKNOWN_ID`.
   - Apply user policy: Log event or alert user without recording.
4. If handle is present:
   - Normalize to E.164 format using Google `libphonenumber`.
   - Query Android `ContactsContract.PhoneLookup` locally.
   - If contact match exists:
     - Classify as `SAVED_CONTACT`.
     - Do NOT initiate recording.
   - If contact match does NOT exist:
     - Classify as `UNKNOWN_NUMBER`.
     - Check `CallRecordingProvider.getCapabilityState()`.
     - If `AVAILABLE` and consent verified: proceed with recording workflow.
     - If `UNAVAILABLE`: trigger unsupported device notice.
