# Communication Protocol - OSA Telemedicine Project

This document defines the communication protocol used between the Patient Application (client) and the Hospital Server.

## General Structure

All messages are text strings encoded in UTF-8 and terminated with a newline character (`\n`).

Fields are separated using the `|` character.

The authenticated patient's username is used to identify patient-specific messages.

---

## 1. REGISTER

**Purpose:** Register a new patient in the system.

**Sender:** Patient Application

**Format:**

`REGISTER|<username>|<password>`

**Example:**

`REGISTER|patient01|myPassword`

**Server Response:**

- `REGISTER_OK`
- `REGISTER_ERROR`

`REGISTER_OK` indicates that the patient was successfully registered.

`REGISTER_ERROR` indicates that the registration could not be completed, for example because the username already exists or the database operation failed.

---

## 2. LOGIN

**Purpose:** Authenticate a registered patient and start a new monitoring session.

**Sender:** Patient Application

**Format:**

`LOGIN|<username>|<password>`

**Example:**

`LOGIN|patient01|myPassword`

**Server Response:**

- `LOGIN_OK`
- `LOGIN_ERROR`

After a successful login, the Hospital Server creates a new session in the SQLite database and associates it with the authenticated username.

Only one active login session is maintained by each connected `PatientHandler`.

---

## 3. SYMPTOMS

**Purpose:** Send the four patient-reported symptoms associated with the OSA telemonitoring application.

**Sender:** Patient Application

**Format:**

`SYMPTOMS|<username>|daytimeSleepiness=<true/false>|morningHeadache=<true/false>|nighttimeAwakenings=<true/false>|nonRestorativeSleep=<true/false>`

**Example:**

`SYMPTOMS|patient01|daytimeSleepiness=true|morningHeadache=false|nighttimeAwakenings=true|nonRestorativeSleep=false`

**Server Response:**

- `SYMPTOMS_OK`
- `SYMPTOMS_ERROR`

The server verifies that:

- The patient is authenticated.
- The message contains exactly the expected fields.
- The username corresponds to the authenticated patient.
- Every symptom has the expected field name.
- Every symptom value is exactly `true` or `false`.

If any validation fails, the information is not stored and the server returns `SYMPTOMS_ERROR`.

---

## 4. SIGNAL_START

**Purpose:** Notify the Hospital Server that a new ECG and EMG acquisition is about to begin.

**Sender:** Patient Application

**Format:**

`SIGNAL_START|<username>|ECG,EMG`

**Example:**

`SIGNAL_START|patient01|ECG,EMG`

**Server Response:**

- `SIGNAL_START_OK`
- `SIGNAL_START_ERROR`

The server verifies that:

- The patient has an active authenticated session.
- The username matches the authenticated patient.
- The signal types are exactly `ECG,EMG`.
- There is no acquisition already active for this connection.

If the request is valid, the server:

1. Creates a new physiological recording TXT file.
2. Creates a new acquisition entry in SQLite.
3. Associates the acquisition with the current session.
4. Assigns an acquisition ID.
5. Records the acquisition start.
6. Sets the acquisition as active.

The server then returns `SIGNAL_START_OK`.

---

## 5. SIGNAL_DATA

**Purpose:** Send physiological samples during an active acquisition.

**Sender:** Patient Application

ECG and EMG are transmitted in separate protocol messages.

**ECG format:**

`SIGNAL_DATA|<username>|ECG|<value1>,<value2>,<value3>,...`

**EMG format:**

`SIGNAL_DATA|<username>|EMG|<value1>,<value2>,<value3>,...`

**Examples:**

`SIGNAL_DATA|patient01|ECG|512.0,515.0,518.0`

`SIGNAL_DATA|patient01|EMG|340.0,352.0,361.0`

**Server Response:**

No response is sent for each individual `SIGNAL_DATA` message to avoid unnecessary network traffic during continuous acquisition.

The server verifies that:

- An acquisition is currently active.
- The username corresponds to the authenticated patient.
- The signal type is either `ECG` or `EMG`.
- The signal block is not empty.
- Every received sample can be interpreted as a numerical value.

Valid samples are appended to the physiological recording TXT file.

If invalid signal data is received, the server marks an internal signal error. The acquisition can continue, but its final status will be `INTERRUPTED`.

---

## 6. SIGNAL_END

**Purpose:** Notify the Hospital Server that an active ECG and EMG acquisition has finished normally.

**Sender:** Patient Application

**Format:**

`SIGNAL_END|<username>|ECG,EMG`

**Example:**

`SIGNAL_END|patient01|ECG,EMG`

**Server Response:**

- `SIGNAL_END_OK`
- `SIGNAL_END_ERROR`

If the request is valid and no signal errors occurred during transmission, the server records the end timestamp, sets the acquisition status to `COMPLETED` in SQLite and in the recording TXT file, and returns `SIGNAL_END_OK`.

---

## 7. SIGNAL_END_ERROR

**Purpose:** Notify the Hospital Server that an active acquisition was interrupted due to a BITalino or acquisition failure.

**Sender:** Patient Application

**Format:**

`SIGNAL_END_ERROR|<username>|ECG,EMG`

**Example:**

`SIGNAL_END_ERROR|patient01|ECG,EMG`

**Server Response:**

- `SIGNAL_END_ERROR`

The server finalizes the recording TXT file and updates the acquisition status to `INTERRUPTED` in SQLite while preserving all previously stored samples.

---

## 8. DISCONNECT

**Purpose:** Close the client connection cleanly.

**Sender:** Patient Application or Doctor Application

**Formats:**

- Authenticated patient: `DISCONNECT|<username>`
- Unauthenticated patient or doctor: `DISCONNECT`

**Server Response:**

No response is sent. The server closes the client socket and decrements the active client counter. If a patient disconnects abruptly without sending `DISCONNECT` while an acquisition is active, the server finalizes the acquisition as `INTERRUPTED`.

---

## 9. General Error Responses and Malformed Messages

- `ERROR_UNKNOWN_COMMAND`: Returned when the server receives a line that does not match any supported command.
- `ERROR_NOT_AUTHENTICATED`: Returned when a doctor sends any command (other than `DOCTOR_LOGIN` or `DISCONNECT`) before authenticating.
- Field delimiter protection: The `|` character is forbidden in usernames, passwords, and clinical notes (and `;` is forbidden in clinical notes) to prevent message boundary corruption.

---

## 10. Doctor Application Protocol (Port 8081)

The Doctor Application connects to a dedicated server port (`8081`) using the same UTF-8 newline-delimited format (`|`, `;`, and `,` delimiters):

| Command | Sender Format | Server Response |
|---|---|---|
| **Login** | `DOCTOR_LOGIN\|<username>\|<password>` | `DOCTOR_LOGIN_OK` or `DOCTOR_LOGIN_ERROR` |
| **List patients** | `LIST_PATIENTS` | `PATIENTS\|<p1>;<p2>;...` or `LIST_PATIENTS_ERROR` |
| **Get symptoms** | `GET_SYMPTOMS\|<patient>` | `SYMPTOMS_LIST\|<date>,<s1>,<s2>,<s3>,<s4>;...` or `GET_SYMPTOMS_ERROR` |
| **Get sessions** | `GET_ACQUISITIONS\|<patient>` | `ACQUISITIONS_LIST\|<id>,<start>,<end>,<status>;...` or `GET_ACQUISITIONS_ERROR` |
| **Get signal file** | `GET_SIGNAL\|<patient>\|<acquisitionId>` | `SIGNAL_FILE\|<N>` followed by `<N>` lines, or `GET_SIGNAL_ERROR` |
| **Add clinical note** | `ADD_NOTE\|<patient>\|<text>` | `ADD_NOTE_OK` or `ADD_NOTE_ERROR` |
| **Get clinical notes** | `GET_NOTES\|<patient>` | `NOTES_LIST\|<date>,<doctor>,<text>;...` or `GET_NOTES_ERROR` |

Clinical notes are stored in an independent `notes` table; no protocol command modifies or deletes previously stored patient symptoms, sessions, or signal files.

