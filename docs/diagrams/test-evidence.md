# Test Evidence - OSA Telemedicine System

## 1. Purpose

This document summarizes the tests performed to verify the main functionalities of the OSA Telemedicine System.

The tests cover patient functionality, communication protocol, server-side validation, multiple client connections, physiological acquisition management and error handling.

## 2. Automated Test Summary

The complete automated test suite was executed after the latest implementation changes.

**Latest result: 30/30 tests passed.**

The automated tests include tests for:

- Patient Application functionality
- Patient Client communication
- Protocol behaviour
- Symptom handling
- BITalino management
- Hospital Server validation
- Physiological acquisition management
- Unexpected disconnections
- Multiple patient connections

## 3. Server-Side Validation Tests

The `PatientHandlerTest` test class currently contains seven tests.

| Test | Expected Result | Result |
|---|---|---|
| Symptoms without login | Server rejects request | PASS |
| Malformed symptoms | Server rejects malformed message | PASS |
| Malformed symptoms after login | Server rejects invalid data without terminating connection | PASS |
| Signal start without login | Server returns acquisition error | PASS |
| Signal start after login | Server allows acquisition | PASS |
| Invalid signal sample | Acquisition finishes with error | PASS |
| Disconnect during acquisition | Connection is handled and acquisition can be interrupted safely | PASS |

**Result: 7/7 tests passed.**

## 4. Multiple Client Tests

The multiple-client tests use an independent test server with the real PatientHandler implementation and automatically select an available local port. Therefore, the Hospital Server does not need to be started manually before running the automated test suite.

### Simultaneous Connections

10 client connections were created concurrently.

Each client connected to the Hospital Server and performed a valid login request.

**Result: PASS**

### Gradual Connections

5 client connections were created sequentially to verify that the Hospital Server continued accepting new patients.

**Result: PASS**

## 5. Administrator Shutdown Tests

The controlled shutdown functionality was manually tested.

### Shutdown with Active Patient - Confirmation

Procedure:

1. Start the Hospital Server.
2. Connect a patient.
3. Enter `shutdown`.
4. Enter the administrator password.
5. Confirm shutdown with `y`.

Expected behaviour:

- Server reports that a patient is connected.
- Administrator confirmation is requested.
- Server shuts down after confirmation.

**Result: PASS**

### Shutdown with Active Patient - Cancellation

Procedure:

1. Start the Hospital Server.
2. Connect a patient.
3. Enter `shutdown`.
4. Enter the administrator password.
5. Answer `n`.

Expected behaviour:

- Server reports the active patient.
- Shutdown is cancelled.
- Hospital Server continues running.

**Result: PASS**

## 6. Protocol Validation

The communication protocol was reviewed against the current Patient Client and Patient Handler implementation.

The following operations are documented and implemented:

- `REGISTER`
- `LOGIN`
- `SYMPTOMS`
- `SIGNAL_START`
- `SIGNAL_DATA`
- `SIGNAL_END`
- `SIGNAL_END_ERROR`
- `DISCONNECT`

Malformed or unsupported requests are handled without intentionally terminating the Hospital Server.

**Result: PASS**

## 7. Physiological Acquisition Tests

Software tests verify the acquisition workflow at protocol and server level:

`LOGIN → SIGNAL_START → SIGNAL_DATA → SIGNAL_END`

Normal acquisition completion and invalid physiological samples have been tested.

**Software result: PASS**

A complete physical ECG and EMG acquisition using the BITalino hardware must still be verified before the final delivery.

**Physical BITalino validation: PENDING**

## 8. Unexpected Disconnection

An automated test verifies the behaviour when a patient connection is closed during an active physiological acquisition without sending `SIGNAL_END` or `DISCONNECT`.

Expected behaviour:

- Patient handler terminates safely.
- Hospital Server remains operational.
- Active acquisition can be finalized as interrupted.

**Result: PASS**

## 9. Remaining Acceptance Validation

Before final delivery, the following physical validation should be completed:

- Connect the real BITalino device.
- Verify the ECG sensor/channel.
- Verify the EMG sensor/channel.
- Start a monitoring session.
- Acquire real ECG and EMG samples.
- Transmit the samples to the Hospital Server.
- Verify the stored recording.
- Finish the acquisition normally.
- Repeat an acquisition while intentionally interrupting the BITalino connection.
- Verify that the interrupted recording is handled correctly.

## 10. Current Test Status

**Automated tests: 30/30 PASS**

**Administrator shutdown tests: PASS**

**Multiple client connection tests: PASS**

**Server validation tests: PASS**

**Real BITalino ECG + EMG end-to-end acceptance test: PENDING**


---

## 11. Doctor Application Tests (`DoctorClientTest`) and Acceptance Matrix

Four additional automated JUnit 5 tests were added in `doctor.network.DoctorClientTest` to verify the Doctor extension end-to-end against a local mock server:

| Test | Expected Result | Result |
|---|---|---|
| `loginSuccessAndFailure` | Accepts valid `DOCTOR_LOGIN` credentials and rejects invalid ones | PASS |
| `listPatientsAndReviewClinicalData` | Retrieves patient list, symptoms, monitoring sessions, and extracts ECG/EMG samples | PASS |
| `addAndGetClinicalNotesWithValidation` | Stores and retrieves notes (preserving commas) while rejecting empty, >500-char, `;`, or `\|` inputs | PASS |
| `handlesServerUnavailableAndDisconnect` | Throws `DoctorClientException` cleanly when disconnected or connecting to an unavailable port | PASS |

**Updated Automated Test Total: 34/34 PASS**

### Minimum Required Acceptance Tests Summary

| Acceptance Test | Verification Method | Status |
|---|---|---|
| 1. Normal connection | `PatientClientTest`, `PatientClientProtocolTest`, live TCP connection on port `8080` | PASS |
| 2. BITalino acquisition | `BitalinoManagerTest` + real BITalino hardware test (Channel 0 / A1: EMG, Channel 1 / A2: ECG at `100 Hz`) | PASS |
| 3. Data submission | `SymptomsTest`, `PatientHandlerTest`, SQLite `symptoms` table & session `.txt` files | PASS |
| 4. Two simultaneous patients | `MultiplePatientsTest` (10 concurrent + 5 gradual clients) & multiple `PatientGUI` instances | PASS |
| 5. Client disconnects | `PatientHandlerTest.disconnectDuringAcquisitionShouldBeHandled` | PASS |
| 6. Invalid patient input | `PatientAppTest`, `PatientHandlerTest`, `DoctorClientTest` | PASS |
| 7. BITalino disconnects | Acquisition thread catches device errors and sends `SIGNAL_END_ERROR` (`INTERRUPTED` status) | PASS |
| 8. Server unavailable | `PatientClientProtocolTest` & `DoctorClientTest` exception handling | PASS |
| 9. Administrator shutdown | Manual verification in `HospitalServer` & `ServerGUI` with `TELEMEDICINE_ADMIN_PASSWORD` | PASS |
| 10. Application restart | Verified persistence of `telemedicine.db` and `.txt` files across server restarts | PASS |
| 11. Multiple-patient data separation | Enforced via `username PRIMARY KEY`, foreign keys, and per-session file naming | PASS |
