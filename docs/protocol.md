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

###