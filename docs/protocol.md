# Communication Protocol - OSA Telemedicine Project

This document defines the exact format of the messages exchanged between the Patient (Client) and the Server. Both sides must respect this structure.

## General Structure
All messages are text strings encoded in UTF-8 and terminated with a newline character (`\n`). Fields within the message are separated by the `|` character.

---

### 1. REGISTER
* **Purpose:** Register a new patient in the system.
* **Sender:** Patient
* **Format:** `REGISTER|<username>|<password>`
* **Example:** `REGISTER|manuela123|mySecretPassword`
* **Server Response:** `REGISTER_OK` or `REGISTER_ERROR|<reason>`

### 2. LOGIN
* **Purpose:** Authenticate a registered patient.
* **Sender:** Patient
* **Format:** `LOGIN|<username>|<password>`
* **Example:** `LOGIN|manuela123|mySecretPassword`
* **Server Response:** `LOGIN_OK` or `LOGIN_ERROR`

### 3. SYMPTOMS
* **Purpose:** Send the 4 main symptoms of obstructive sleep apnea (OSA).
* **Sender:** Patient
* **Format:** `SYMPTOMS|<patientName>|daytimeSleepiness=<true/false>|morningHeadache=<true/false>|nighttimeAwakenings=<true/false>|nonRestorativeSleep=<true/false>`
* **Example:** `SYMPTOMS|manuela|daytimeSleepiness=true|morningHeadache=false|nighttimeAwakenings=true|nonRestorativeSleep=false`
* **Server Response:** `SYMPTOMS_OK` or `SYMPTOMS_ERROR`

### 4. SIGNAL_START
* **Purpose:** Notify the server that the transmission of a physiological signal in blocks is about to start.
* **Sender:** Patient
* **Format:** `SIGNAL_START|<patientName>|<signal_types>`
* **Example:** `SIGNAL_START|manuela|ECG,EMG`
* **Server Response:** `SIGNAL_START_OK or SIGNAL_START_ERROR`
* **Description:** If the request is valid, the server creates a new recording file and initializes the acquisition session.

### 5. SIGNAL_DATA
* **Purpose:** Send a block of physiological signal samples to the server during an active acquisition.
* **Sender:** Patient
* **Format:** `SIGNAL_DATA|<patientName>|<signal_type>|<value1>,<value2>,<value3>...`
* **Example:** `SIGNAL_DATA|manuela|ECG|512,515,518` or `SIGNAL_DATA|manuela|EMG|512,515,518`
* **Server Response:** No response is sent for individual blocks to avoid unnecessary network traffic.
* **Description:** Each message contains samples from one signal type (ECG or EMG). The server validates the samples and appends them to the recording file. If an error occurs, it is recorded internally and reported when the acquisition ends.

### 6. SIGNAL_END
* **Purpose:** Notify the server that the transmission of the signal has finished and obtain the final acquisition status.
* **Sender:** Patient
* **Format:** `SIGNAL_END|<patientName>|<signal_types>`
* **Example:** `SIGNAL_END|manuela|ECG,EMG`
* **Server Response:** `SIGNAL_END_OK` or `SIGNAL_END_ERROR`
* **Description:** The server ends the recording session and checks whether any errors occurred during the transmission or processing of the received blocks. SIGNAL_END_OK indicates that no processing errors were detected. SIGNAL_END_ERROR indicates that an error occurred.

### 7. DISCONNECT
* **Purpose:** Notify the server that the client is closing the application or disconnecting, whether authenticated or not.
* **Sender:** Patient
* **Format:** 
    Authenticated patient: `DISCONNECT|<patientName>`
    Unauthenticated client: `DISCONNECT`
* **Examples:**
    `DISCONNECT|manuela` (authenticated patient)
    `DISCONNECT|` (unauthenticated client)
* **Server Response:** Closes the socket on the server side gracefully without sending a response message.
* **Notes:** If the patient is authenticated, the provided patient name must match the username associated with the connection. If the client has not logged in, no patient name is required.

### 8. ERROR
* **Purpose:** The server notifies the client that it has received an unknown command.
* **Sender:** Server
* **Format:** `ERROR_UNKNOWN_COMMAND`