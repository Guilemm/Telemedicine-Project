# User Manual - OSA Telemedicine System

## 1. Purpose

This manual explains how a patient can use the OSA Telemedicine System to connect to the Hospital Server, register or log in, report symptoms, acquire ECG and EMG signals using BITalino, and safely disconnect from the system.

The application is a telemonitoring prototype and does not provide an automatic medical diagnosis.

## 2. Requirements

Before starting the Patient Application, the following components are required:

- Java installed on the computer.
- Hospital Server running and accessible.
- Patient Application.
- BITalino device for physiological signal acquisition.
- ECG and EMG sensors correctly connected to the BITalino device.
- Bluetooth connection available when required by the BITalino device.

## 3. Starting the Application

The Hospital Server must be running before the patient attempts to connect.

Run the Patient Application.

The application establishes a TCP connection with the Hospital Server. If the server is unavailable, the application reports a connection error.

## 4. Patient Registration

A new patient must register before logging in.

The patient enters:

- Username
- Password

The Patient Application sends a registration request to the Hospital Server.

If registration is successful, the server returns:

`REGISTER_OK`

If registration cannot be completed, the server returns:

`REGISTER_ERROR`

After successful registration, the patient can log in using the registered credentials.

## 5. Patient Login

The patient enters the registered username and password.

The Patient Application sends the credentials to the Hospital Server.

If authentication is successful:

`LOGIN_OK`

is received.

The Hospital Server creates a monitoring session associated with the authenticated patient.

If authentication fails:

`LOGIN_ERROR`

is received.

The patient must be successfully authenticated before sending symptoms or starting a physiological signal acquisition.

## 6. Reporting Symptoms

After login, the patient can report the symptoms considered by the application:

- Daytime sleepiness
- Morning headache
- Nighttime awakenings
- Non-restorative sleep

Each symptom is represented as a `true` or `false` value.

The information is sent to the Hospital Server, where the message is validated and stored.

If the information is accepted:

`SYMPTOMS_OK`

is returned.

If the information is invalid:

`SYMPTOMS_ERROR`

is returned.

## 7. ECG and EMG Monitoring

The patient can start a physiological monitoring session using the BITalino device.

The current system acquires:

- ECG
- EMG

The current acquisition configuration is:

- Sampling frequency: 100 Hz
- Block size: 500 samples
- Approximate duration of each block: 5 seconds
- Data type: raw physiological samples

Before acquisition, the BITalino device and the ECG and EMG sensors must be correctly connected.

## 8. Starting an Acquisition

When the patient starts physiological monitoring, the Patient Application requests a new acquisition from the Hospital Server.

The server verifies that:

- The patient is authenticated.
- A valid monitoring session exists.
- No incompatible acquisition is already active.
- The requested physiological signals are supported.

If the acquisition can begin:

`SIGNAL_START_OK`

is returned.

If it cannot begin:

`SIGNAL_START_ERROR`

is returned.

After successful initialization, the Patient Application starts reading ECG and EMG samples from the BITalino device.

## 9. Signal Transmission

During acquisition, ECG and EMG samples are transmitted to the Hospital Server in blocks.

The Hospital Server validates the received information and stores the physiological samples in the corresponding recording.

The physiological acquisition remains associated with the current patient and monitoring session.

## 10. Finishing an Acquisition

When the patient finishes the recording normally, the Patient Application sends a signal-end request.

If the acquisition is finalized correctly:

`SIGNAL_END_OK`

is returned.

The recording is then marked as:

`COMPLETED`

## 11. Acquisition Errors

If a BITalino or acquisition error occurs, the Patient Application attempts to safely stop the acquisition and close the BITalino connection.

The Hospital Server can mark the affected acquisition as:

`INTERRUPTED`

Previously received information is preserved.

An acquisition error should not terminate the Hospital Server or affect other connected patients.

## 12. Patient Disconnection

When the patient finishes using the application, the Patient Application sends a disconnection message to the Hospital Server and closes the connection.

The Hospital Server closes the corresponding patient session.

Disconnecting one patient does not stop the Hospital Server or disconnect other patients.

If the patient unexpectedly disconnects while an acquisition is active, the server attempts to finalize that acquisition as `INTERRUPTED`.

## 13. Common Errors

### Server unavailable

If the Patient Application cannot connect to the Hospital Server, verify that:

- The Hospital Server is running.
- The correct server address and port are being used.
- The network connection is available.

### Login rejected

Verify that the username and password correspond to a registered patient.

### Symptoms rejected

Verify that the patient is logged in and that all required symptom information has been provided.

### Acquisition cannot start

Verify that:

- The patient is logged in.
- A monitoring session exists.
- The BITalino device is available.
- ECG and EMG are correctly connected.

### BITalino communication error

If communication with the BITalino device is interrupted, stop the acquisition and reconnect the device before starting a new recording.

## 14. Recommended Patient Workflow

The normal workflow is:

**Start Patient Application → Connect to Hospital Server → Register (first use only) → Login → Report symptoms → Connect BITalino → Start ECG/EMG acquisition → Acquire and transmit signals → Finish acquisition → Disconnect**

## 15. Important Notes

- Do not use this prototype for clinical diagnosis or medical decision-making.
- Always verify the BITalino and sensor connections before starting an acquisition.
- Do not close the application intentionally during an active acquisition.
- If communication is unexpectedly interrupted, reconnect before beginning a new monitoring session.