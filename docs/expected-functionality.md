# Expected Functionality and Implementation Status

This document describes the expected behaviour of the OSA Telemedicine System and indicates the current implementation and testing status of each functionality.

## 1. Patient Registration

**Expected functionality:**  
A new patient can create an account using a username and password.

**Implementation:**  
The Patient Application sends a `REGISTER` request to the Hospital Server. The server validates the request and stores the patient information in the database.

**Expected response:**  
`REGISTER_OK` or `REGISTER_ERROR`

**Status:** Implemented and tested.

---

## 2. Patient Login and Session Creation

**Expected functionality:**  
A registered patient can authenticate before sending clinical information.

**Implementation:**  
The Patient Application sends the patient's username and password using the `LOGIN` command. After successful authentication, the Hospital Server creates a unique monitoring session associated with that patient.

**Expected response:**  
`LOGIN_OK` or `LOGIN_ERROR`

**Status:** Implemented and tested.

---

## 3. Patient-Reported Symptoms

**Expected functionality:**  
An authenticated patient can report the four symptoms considered by the application:

- Daytime sleepiness
- Morning headache
- Nighttime awakenings
- Non-restorative sleep

**Implementation:**  
The symptoms are transmitted using the `SYMPTOMS` protocol message and associated with the authenticated patient.

The Hospital Server validates the message structure, username, field names and boolean values before storing the information.

**Expected response:**  
`SYMPTOMS_OK` or `SYMPTOMS_ERROR`

**Status:** Implemented and tested, including malformed and invalid inputs.

---

## 4. Physiological Signal Acquisition

**Expected functionality:**  
The Patient Application can acquire ECG and EMG signals using a BITalino device.

**Current acquisition configuration:**

- Signals: ECG and EMG
- Sampling frequency: 100 Hz
- Block size: 500 samples
- Approximate duration per block: 5 seconds
- Data: raw physiological samples

**Implementation:**  
`BitalinoManager` manages the connection, acquisition, sample reading and disconnection from the BITalino device.

**Status:** Implemented in software. Final physical ECG + EMG acquisition must be verified with the BITalino hardware before final delivery.

---

## 5. Start of Physiological Acquisition

**Expected functionality:**  
A physiological acquisition can only begin for an authenticated patient with an active monitoring session.

**Implementation:**  
The Patient Application sends:

`SIGNAL_START|<username>|ECG,EMG`

The Hospital Server validates the patient and session and creates a new acquisition associated with the current session.

**Expected response:**  
`SIGNAL_START_OK` or `SIGNAL_START_ERROR`

**Status:** Implemented and tested both with and without authentication.

---

## 6. Physiological Data Transmission

**Expected functionality:**  
ECG and EMG samples are continuously transmitted from the Patient Application to the Hospital Server during an active acquisition.

**Implementation:**  
ECG and EMG blocks are transmitted separately using `SIGNAL_DATA`.

The server validates the username, signal type and numerical sample values before storing the data.

No response is required for every individual signal block to avoid unnecessary network traffic.

**Status:** Implemented and tested with invalid physiological data.

---

## 7. End of Physiological Acquisition

**Expected functionality:**  
The system distinguishes between a successfully completed acquisition and an interrupted acquisition.

**Implementation:**  
For a normal acquisition, the Patient Application sends `SIGNAL_END`.

If an acquisition error is detected by the Patient Application, it sends `SIGNAL_END_ERROR`.

The Hospital Server finalizes the recording and updates its status.

Possible statuses are:

- `ACTIVE`
- `COMPLETED`
- `INTERRUPTED`

**Status:** Implemented and tested.

---

## 8. BITalino or Acquisition Error

**Expected functionality:**  
A BITalino communication or acquisition failure must not corrupt previously acquired information or terminate the Hospital Server.

**Implementation:**  
The Patient Application detects acquisition errors and attempts to stop and close the BITalino connection safely.

The server can finalize an affected acquisition with `INTERRUPTED` status while preserving previously received samples.

**Status:** Software error handling implemented. Physical BITalino disconnection should be included in the final hardware acceptance test.

---

## 9. Patient Disconnection

**Expected functionality:**  
A patient can disconnect without terminating the Hospital Server.

**Implementation:**  
Authenticated patients send:

`DISCONNECT|<username>`

Unauthenticated clients send:

`DISCONNECT`

The corresponding patient connection is closed independently.

If the connection terminates while an acquisition is active, the server finalizes the acquisition as `INTERRUPTED`.

**Status:** Implemented and tested, including unexpected disconnection during an active acquisition.

---

## 10. Multiple Patient Connections

**Expected functionality:**  
The Hospital Server must support multiple patient connections independently.

**Implementation:**  
Each connected patient is managed by an independent `PatientHandler` running in its own thread.

Concurrency tests simulate simultaneous and gradual patient connections.

**Test evidence:**

- 10 simultaneous client connections tested.
- 5 gradual client connections tested.

**Status:** Implemented and tested.

---

## 11. Persistent Storage

**Expected functionality:**  
Patient information, sessions, symptoms and physiological acquisitions must remain associated with the correct patient.

**Implementation:**  
SQLite is used for structured information related to patients, sessions and acquisitions.

Physiological samples are stored in individual TXT recording files.

Acquisitions are linked to their corresponding monitoring sessions.

**Status:** Implemented.

---

## 12. Server-Side Input Validation

**Expected functionality:**  
Malformed or unsupported client messages must not crash the Hospital Server.

**Implementation:**  
The Hospital Server validates protocol structure and relevant values before processing requests.

Examples tested include:

- Symptoms sent without authentication.
- Incomplete symptom messages.
- Invalid boolean values.
- Signal acquisition requested without authentication.
- Invalid physiological sample values.

**Status:** Implemented and tested.

---

## 13. Administrator Shutdown

**Expected functionality:**  
The Hospital Server can be stopped in a controlled way by an administrator.

**Implementation:**  
The administrator enters the `shutdown` command in the server console and must provide the administrator password.

The password is obtained from the `TELEMEDICINE_ADMIN_PASSWORD` environment variable rather than being stored directly in the Java source code.

If patients are connected, the server reports the number of active clients and asks the administrator whether shutdown should continue.

The administrator can confirm or cancel the operation.

**Status:** Implemented and manually tested with and without active patients.

---

## 14. Communication Protocol

**Expected functionality:**  
Patient and server applications communicate through a defined text-based protocol.

**Implementation:**  
Messages use UTF-8 text, newline termination and `|` as the field separator.

The supported commands and their expected responses are documented in `docs/protocol.md`.

**Status:** Implemented and documentation reviewed against the current Patient Client and Patient Handler implementation.

---

## 15. Automated Testing

**Expected functionality:**  
Core functionality and error conditions should be reproducible through automated tests.

**Implementation:**  
JUnit tests are provided for the Patient Application, Patient Client, symptoms, BITalino management, server-side validation and multiple patient connections.

At the latest complete test execution:

**30 of 30 tests passed.**

**Status:** Implemented and passing.

---

# Remaining Validation Before Final Delivery

The principal remaining validation requiring the physical hardware is the complete BITalino acquisition workflow:

**BITalino connection → ECG + EMG acquisition → transmission → server storage → normal acquisition end**

The final hardware test should also verify the behaviour when the BITalino connection is interrupted during acquisition.

All software functionality should be retested after any subsequent changes to the project.