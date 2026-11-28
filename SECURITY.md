# SECURITY & PRIVACY SPECIFICATION – PRIVATECALL

## 1. Zero-Knowledge Cryptographic Model
PrivateCall operates on a **Zero-Knowledge Architecture**. The server operator, cloud administrator, and database administrators have zero mathematical ability to decrypt user recordings or eavesdrop on call contents.

### 1.1 Local Key Management & Android Keystore
1. **Master Key**:
   - Generated within the hardware-backed Android KeyStore (`AndroidKeyStore`).
   - Key algorithm: `KeyProperties.KEY_ALGORITHM_AES`, 256 bits.
   - Block mode: `KeyProperties.BLOCK_MODE_GCM`.
   - Padding: `KeyProperties.ENCRYPTION_PADDING_NONE`.
   - Hardware backed (StrongBox Keymaster if present, otherwise TEE).
   - Never exportable or extractable outside the device security module.

2. **Per-Session File Encryption**:
   - For every recording, a cryptographically secure random 256-bit session key ($K_{session}$) is generated using `SecureRandom`.
   - Audio payload is encrypted with AES-256-GCM using $K_{session}$ and a unique 96-bit Initialization Vector ($IV$).
   - An authentication tag of 128 bits ensures ciphertext integrity and tamper-evidence.
   - The session key $K_{session}$ is encrypted (wrapped) using the Android Keystore Master Key ($K_{master}$).
   - The encrypted payload file format:
     ```
     [Magic Header: "PCALL" 5 bytes]
     [Version: 1 byte (0x01)]
     [Wrapped Session Key: 256/512 bytes]
     [IV: 12 bytes]
     [Auth Tag: 16 bytes]
     [Ciphertext Audio Payload: N bytes]
     ```

### 1.2 Multi-Device Access & Recovery Architecture
- **Device-Bound Key Isolation**: By default, keys are device-bound. If the user uninstalls the app or loses the device, un-synced or local-only ciphertext cannot be decrypted.
- **Passphrase-Derived Key Recovery (Zero-Knowledge)**:
  - If multi-device synchronization is enabled, an Argon2id / PBKDF2-HMAC-SHA256 key derivation function derives an export key from the user's secret master passphrase + unique salt (100,000+ iterations).
  - The derived key encrypts the device key bundle before upload.
  - The server only ever sees the encrypted blob; the master passphrase is never sent over the wire.

---

## 2. Privacy & Data Handling Protections
- **Local Contact Queries**: Contacts are queried exclusively via Android's local `ContentResolver` on `ContactsContract.PhoneLookup`.
- **Zero Contact Upload**: No contact list, names, or addresses are ever transmitted to the backend.
- **Caller Identity Anonymization**: Caller phone numbers stored on the backend are stored as salted cryptographic hashes (or client-side encrypted references) rather than plaintext telephone numbers.
- **Memory Protection**: Audio byte buffers and sensitive key material are explicitly zeroed out (`Arrays.fill(bytes, 0.toByte())`) immediately after encryption/decryption operations.
- **No Third-Party Analytics on Audio**: Zero audio telemetry, zero external AI processing without explicit opt-in.

---

## 3. Google Play Policy & Regulatory Compliance
- **Accessibility API Policy**: PrivateCall strictly forbids utilizing Accessibility Services (`AccessibilityService`) to intercept telecom streams.
- **Disclosure & Bilateral Consent**: In compliance with wiretapping legislation (such as two-party consent laws), any authorized recording implementation triggers visual indicators and audio disclosure chimes where applicable.
- **Data Safety Section Declarations**:
  - Personal Info: Account email (for authentication).
  - Audio: Encrypted user files (never linked to ad tracking).
  - Contacts: Processed strictly ephemerally on-device; NOT collected or shared.
  - Security practices: Data encrypted in transit (TLS 1.3) and at rest (AES-256-GCM); account and data deletion supported on demand.
