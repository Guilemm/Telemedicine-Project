# Administrator Manual - OSA Telemedicine System

## 1. Purpose

This manual explains how to configure, start, monitor and safely stop the Hospital Server of the OSA Telemedicine System.

The Hospital Server is responsible for accepting patient connections, managing monitoring sessions, validating received information, storing patient data and physiological recordings, and supporting multiple connected patients.

## 2. Requirements

Before starting the Hospital Server, verify that:

- Java is installed.
- The project dependencies are available.
- The database can be accessed.
- Port `8080` is available.
- The administrator password environment variable is configured.

## 3. Administrator Password Configuration

The administrator password is not stored directly in the Java source code.

The Hospital Server obtains it from the following environment variable:

`TELEMEDICINE_ADMIN_PASSWORD`

This variable must be configured before starting the server.

### IntelliJ IDEA Configuration

When running the project from IntelliJ IDEA:

1. Open the Hospital Server Run Configuration.
2. Locate **Environment variables**.
3. Add:

`TELEMEDICINE_ADMIN_PASSWORD=<administrator_password>`

4. Save the configuration.

The actual administrator password should not be committed to the Git repository or included directly in the Java source code.

If `TELEMEDICINE_ADMIN_PASSWORD` is missing or empty, the Hospital Server reports an error and does not start normally.

## 4. Starting the Hospital Server

Run:

`HospitalServer.java`

The server initializes the database and then opens the server socket on port:

`8080`

A successful startup displays messages indicating that the database has been initialized and that the server is listening for patient connections.

The server console can also be used to request an administrator shutdown.

## 5. Database Initialization

When the Hospital Server starts, it initializes the required database tables using `DatabaseManager`.

If database initialization fails, an error is displayed and the Hospital Server does not continue with normal operation.

The database is used to maintain structured information related to patients, monitoring sessions, symptoms and physiological acquisitions.

## 6. Patient Connections

The Hospital Server continuously waits for incoming patient connections.

Each connected patient is handled independently by a `PatientHandler` running in a separate thread.

The server maintains a counter of currently connected clients.

A patient disconnection does not terminate the Hospital Server and does not disconnect other patients.

## 7. Monitoring Server Activity

The Hospital Server console displays relevant events, including:

- Server startup.
- New patient connections.
- Patient login.
- Monitoring session creation.
- Physiological acquisition start.
- Physiological acquisition completion or interruption.
- Patient disconnection.
- Communication or protocol errors.
- Administrator shutdown operations.

These messages can be used during testing and demonstrations to verify the behaviour of the system.

## 8. Controlled Server Shutdown

To request a controlled shutdown, type the following command in the Hospital Server console:

`shutdown`

The server then requests the administrator password.

Enter the password configured through `TELEMEDICINE_ADMIN_PASSWORD`.

If the password is incorrect, the server displays:

`Incorrect password. Access denied.`

and continues running.

## 9. Shutdown Without Connected Patients

If the administrator password is correct and there are no active patient connections, the server proceeds with the shutdown.

The server closes its server socket and terminates the Hospital Server process.

## 10. Shutdown With Active Patients

If one or more patients are connected when shutdown is requested, the Hospital Server reports the number of active patients.

For example:

`There are 2 connected patient(s).`

The administrator is then asked:

`Do you want to shut down the server anyway? (y/n):`

### If the administrator enters `n`

The shutdown is cancelled.

The server displays:

`Shutdown cancelled.`

The Hospital Server continues running and the connected patients can continue using the system.

### If the administrator enters `y`

The Hospital Server proceeds with the controlled shutdown.

The server displays:

`Closing server safely...`

and closes the server process.

## 11. Invalid Administrator Password

If an incorrect administrator password is entered, shutdown is denied.

The server continues operating normally.

This prevents an unauthenticated console user from using the normal administrator shutdown procedure.

## 12. Unexpected Patient Disconnection

If a patient unexpectedly loses the network connection, the corresponding `PatientHandler` terminates independently.

If a physiological acquisition was active when the disconnection occurred, the server attempts to finalize the acquisition with:

`INTERRUPTED`

status.

Other connected patients and the Hospital Server remain operational.

## 13. Physiological Recording Storage

During an active acquisition, ECG and EMG information received from the Patient Application is stored by the server.

Each acquisition is associated with the corresponding patient monitoring session.

Recordings can have the following statuses:

- `ACTIVE`
- `COMPLETED`
- `INTERRUPTED`

Physiological samples are stored in individual TXT recording files.

## 14. Server-Side Validation

The Hospital Server validates client requests before processing them.

Examples of invalid situations include:

- Symptoms submitted without authentication.
- Malformed symptom messages.
- Invalid boolean symptom values.
- Physiological acquisition requested without login.
- Invalid physiological sample values.
- Unsupported or unknown protocol commands.

Invalid client input should not terminate the Hospital Server.

## 15. Multiple Patient Support

The server architecture allows multiple patient connections simultaneously.

Each connection is handled using an independent thread.

Automated testing has been performed with multiple simultaneous client connections to verify this behaviour.

## 16. Recommended Administrator Workflow

The normal administrator workflow is:

**Configure environment variable → Start Hospital Server → Verify database initialization → Monitor patient connections → Monitor sessions/acquisitions → Enter `shutdown` when required → Authenticate → Check active clients → Confirm or cancel shutdown**

## 17. Troubleshooting

### Server does not start

Verify:

- `TELEMEDICINE_ADMIN_PASSWORD` is configured.
- Port `8080` is available.
- Java is correctly configured.
- The database can be initialized.

### Patient cannot connect

Verify:

- The Hospital Server is running.
- Port `8080` is accessible.
- The Patient Application is using the correct server address and port.

### Administrator password is rejected

Verify that the password entered in the console matches the value configured in the `TELEMEDICINE_ADMIN_PASSWORD` environment variable.

Restart the Hospital Server after changing its environment configuration.

### Physiological acquisition is interrupted

Check the Hospital Server console and the stored acquisition status.

An unexpected patient or BITalino communication failure may result in the acquisition being marked as `INTERRUPTED`.

## 18. Security Considerations

- Do not hardcode the administrator password in Java source code.
- Do not commit administrator credentials to Git.
- Configure `TELEMEDICINE_ADMIN_PASSWORD` separately on each computer running the Hospital Server.
- Do not share administrator credentials with patient users.

## 19. Important Note

The system is an academic telemedicine prototype.

It is designed to demonstrate client-server communication, physiological data acquisition, session management, persistent storage, concurrency and error handling. It is not intended for production clinical use.

## 20. Graphical Server Interface (`ServerGUI`) and Doctor Account Management

### Graphical Server Interface (`ServerGUI`)
Administrators can alternatively launch `server.ServerGUI` (requires `TELEMEDICINE_ADMIN_PASSWORD` configured in the environment):
- Click **Start Server** to open port `8080` for patients and port `8081` for doctors.
- Monitor the live connection status, active client count, and real-time activity log directly in the window.
- Click **Shutdown Server**, enter the administrator password, and confirm if clients are still connected to shut down safely.

### Creating Doctor Accounts (`createdoctor`)
Doctors cannot self-register. In the `HospitalServer` console:
1. Type `createdoctor` and press `ENTER`.
2. Enter the administrator password (`TELEMEDICINE_ADMIN_PASSWORD`).
3. Enter the new doctor's username and password (neither may be empty or contain `|`). Passwords are stored as **SHA-256** hashes in SQLite.
