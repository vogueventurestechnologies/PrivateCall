# TESTING STRATEGY & COMPATIBILITY MATRIX – PRIVATECALL

## 1. Testing Strategy Overview
PrivateCall enforces a multi-tier testing regimen across both Android client and FastAPI backend:
1. **Unit Tests**:
   - Phone number parsing and E.164 normalization (Google `libphonenumber`).
   - Contact lookup classification logic.
   - AES-256-GCM cryptographic operations (wrapping, streaming cipher, auth tag verification, corrupted ciphertext rejection).
   - State transition logic for `CallRecordingProvider`.
2. **Integration Tests**:
   - WorkManager background upload scheduling, retry backoff, and Wi-Fi constraint evaluation.
   - FastAPI endpoints: Auth, Device registration, Presigned S3 generation, Metadata CRUD.
3. **Device Compatibility Test Matrix**:
   - Evaluating OS version variations (API 29 through API 35).
   - OEM-specific call screening behavior and background execution limitations.

---

## 2. Test Cases Specification

| ID | Test Case | Target Component | Expected Result |
|---|---|---|---|
| TC-01 | Saved contact incoming call | `ContactMatcher` | Classified as `SAVED_CONTACT`; No recording initiated. |
| TC-02 | Unknown number incoming call | `ContactMatcher` | Classified as `UNKNOWN_NUMBER`; Capability checked. |
| TC-03 | Private / Withheld caller ID | `CallScreeningService` | Classified as `PRIVATE_OR_UNKNOWN_ID`; Policy applied. |
| TC-04 | International number formatting | `libphonenumber` | Correctly normalized to E.164 across regions. |
| TC-05 | Dual-SIM incoming call | `CallScreeningService` | Correct SIM subscription ID identified; logic persists. |
| TC-06 | Missed call handling | Lifecycle / Room | Call logged as missed; no orphan recording created. |
| TC-07 | Process termination during call | Audio Lifecycle | Temporary files safely closed or cleared; no corrupt files. |
| TC-08 | Device reboot persistence | WorkManager | Pending encrypted uploads reschedule automatically. |
| TC-09 | Missing runtime permissions | Permission Gate | Capability reports `PERMISSION_REQUIRED`; graceful UI. |
| TC-10 | Unsupported recording hardware | Capability Matrix | Capability reports `UNAVAILABLE`; informative notice shown. |
| TC-11 | User declines recording consent | Consent Gate | Capability reports `CONSENT_REQUIRED`; recording aborted. |
| TC-12 | Network drop during upload | WorkManager | Upload pauses and retries with exponential backoff. |
| TC-13 | Wi-Fi only constraint toggle | Network Policy | Upload queued until unmetered Wi-Fi is active. |
| TC-14 | Storage full condition | Storage Manager | File creation aborted safely; user alerted to disk limit. |
| TC-15 | Corrupted audio verification | Crypto/Audio Validator | Corrupt/0-byte audio rejected before encryption/upload. |
| TC-16 | End-to-end AES-256-GCM | `CryptoManager` | Encrypt -> Decrypt produces bitwise identical audio. |
| TC-17 | Tampered ciphertext verification | `CryptoManager` | GCM Tag validation fails; `AEADBadTagException` caught. |
| TC-18 | Unauthorized backend access | FastAPI Auth | Invalid JWT / cross-user request returns 401/403. |
| TC-19 | Recording deletion | Backend & Client | Ciphertext removed from S3, metadata from DB, file from disk. |
| TC-20 | Account deletion | Account Service | Cascade delete of user, devices, metadata, and S3 objects. |

---

## 3. OEM Device Compatibility Tracking

| Manufacturer | OS Versions Tested | Call Screening Support | Contact Matching | Recording Audio Access | Status |
|---|---|---|---|---|---|
| Google Pixel | Android 10 - 15 | Native / Supported | Native / Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| Samsung | OneUI (Android 10 - 15) | Native / Supported | Native / Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| OnePlus | OxygenOS (Android 10 - 14) | Supported | Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| Xiaomi / Redmi | MIUI / HyperOS | Supported | Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| Realme / Oppo | ColorOS / Realme UI | Supported | Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| Vivo | FuntouchOS / OriginOS | Supported | Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
| Motorola | My UX / Hello UI | Supported | Supported | Restricted by OS kernel | Detected / Flagged Unsupported |
