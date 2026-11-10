# Home Telemonitoring System for Patients with Obstructive Sleep Apnea

## Telemedicine Project

### Team
- Sofía Locci
- Laura Marín
- Guillermo Lozano
- Manuela Torres

## Project Description

This project is a Java-based telemedicine prototype for the remote monitoring of patients with Obstructive Sleep Apnea (OSA).

The system currently consists of two independent applications:

- Patient Application
- Hospital Server

The applications communicate through TCP sockets.

## Current Functionalities

The current prototype includes:

- Patient registration.
- Patient login and logout.
- Input validation for patient credentials.
- Collection of OSA-related symptoms:
    - Daytime sleepiness
    - Morning headache
    - Nighttime awakenings
    - Non-restorative sleep
- Transmission of symptoms from the Patient Application to the Hospital Server.
- Storage of patient symptoms in an SQLite database.
- Patient-specific symptom records with date and time.
- TCP communication between Patient and Server.
- Multithreaded Hospital Server for multiple client connections.
- Physiological signal transmission using simulated samples.
- Server-side storage of physiological signal data in files.
- BITalino connection and acquisition structure.
- Basic handling of client disconnections and server connection errors.
- Unit and integration tests for several Patient and communication functions.

## BITalino

BITalino support has been incorporated into the project through the `BitalinoManager` class.

The current implementation provides methods for:

- Device discovery.
- Device connection.
- Starting acquisition.
- Reading samples.
- Extracting channel data.
- Stopping acquisition.
- Closing the BITalino connection.

Physical BITalino acquisition is currently being integrated into the final Patient Application.

## Current Signal Testing

The Patient Application currently uses simulated physiological samples to test the complete communication and storage flow:

Patient Application → Patient Client → TCP → Hospital Server → Signal Storage

This allows the network and storage components to be tested independently of the physical BITalino device.

## Current Persistence

SQLite is currently used to store:

- Registered patients.
- Patient-reported symptoms.
- Date and time associated with symptom submissions.

Physiological signal samples are currently stored in separate files through `PhysiologicalFileManager`.

## Work in Progress

The following functionality is still under development for the final submission:

- Real BITalino acquisition integrated into the Patient Application.
- Final selection and validation of two instructor-approved physiological signals or measurements.
- Monitoring-session identifiers.
- Session start and end timestamps.
- Complete physiological signal metadata.
- BITalino disconnection handling.
- Final administrator shutdown procedure.
- Secure administrator credential storage.
- Complete input and communication error handling.
- Final acceptance testing.
- Final technical documentation and manuals.

## Running the Current Prototype

1. Open the Maven project.
2. Run `HospitalServer`.
3. Run `PatientApp`.
4. Register a new patient or log in with an existing account.
5. Send symptoms or simulated physiological signals from the Patient menu.

The Hospital Server must be running before starting the Patient Application.

## Preliminary Submission

This version represents the functional prototype available for the preliminary submission on November 10, 2026.

The project is still under active development. Remaining mandatory requirements will be implemented and tested before the final submission on December 1, 2026.