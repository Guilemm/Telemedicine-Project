# Project Goals - OSA Telemedicine System

## 1. Project Overview

The objective of this project is to develop a Java-based telemedicine system for the **home monitoring of patients with Obstructive Sleep Apnea (OSA)**.

The system combines patient-reported symptoms with physiological signals acquired using a BITalino device. The information is transmitted through a TCP connection to a Hospital Server, where it can be validated, organized and stored.

The system is designed as a **telemonitoring prototype** and is not intended to automatically diagnose OSA.

## 2. Main Goal

The main goal is to create a client-server telemedicine application that allows patients to report symptoms and transmit physiological ECG and EMG measurements from home to a hospital server.

The system must maintain a clear association between each patient, monitoring session and physiological acquisition.

## 3. Specific Goals

### Patient Registration and Authentication

Allow patients to create an account and authenticate before accessing the monitoring functionalities.

After a successful login, the Hospital Server creates a monitoring session associated with the authenticated patient.

### Symptom Reporting

Allow authenticated patients to report four symptoms related to the monitoring of OSA:

- Daytime sleepiness
- Morning headache
- Nighttime awakenings
- Non-restorative sleep

The Hospital Server validates the information before storing it.

### Physiological Signal Acquisition

Acquire two physiological signals using the BITalino device:

- ECG (Electrocardiography)
- EMG (Electromyography)

The current acquisition configuration uses a sampling frequency of **100 Hz** and blocks of **500 samples**.

### Physiological Data Transmission

Transmit ECG and EMG samples from the Patient Application to the Hospital Server through a TCP connection.

The Hospital Server validates the received physiological data and stores valid samples in recording files.

### Session and Acquisition Management

Associate patient information with a unique monitoring session.

Each physiological recording is also assigned an acquisition identifier and associated with the corresponding patient session.

The system distinguishes between acquisitions that are:

- `ACTIVE`
- `COMPLETED`
- `INTERRUPTED`

### Error Handling

Handle invalid protocol messages, malformed patient information, invalid physiological samples, communication errors and unexpected client disconnections without terminating the Hospital Server.

If an active physiological acquisition is interrupted, previously received information should be preserved and the acquisition should be identified as `INTERRUPTED`.

### Multiple Patient Support

Allow the Hospital Server to manage multiple patient connections.

Each connected patient is handled independently using a separate `PatientHandler` thread.

### Persistent Storage

Store patient, session, symptom and acquisition information using SQLite.

Physiological signal samples are stored in individual TXT recording files and associated with the corresponding monitoring session.

### Controlled Server Shutdown

Allow an administrator to safely stop the Hospital Server.

Administrator authentication is required before shutdown. The administrator password is obtained from an environment variable rather than being hardcoded in the Java source code.

If patients are connected when shutdown is requested, the server reports the number of active clients and asks the administrator to confirm or cancel the shutdown.

## 4. System Components

The system is organized into three main functional components:

### Patient Application

Responsible for:

- Patient registration and login
- Symptom reporting
- BITalino acquisition
- ECG and EMG transmission
- Patient disconnection

### Hospital Server

Responsible for:

- Managing patient connections
- Authentication and session management
- Protocol validation
- Symptom storage
- Physiological acquisition management
- Persistent storage
- Error handling
- Multiple simultaneous clients
- Administrator-controlled shutdown

### BITalino Device

Responsible for acquiring the ECG and EMG physiological measurements used during a monitoring session.

## 5. Project Scope

The project focuses on the acquisition, transmission, validation and storage of telemonitoring information.

The application does **not** automatically diagnose Obstructive Sleep Apnea or provide clinical decisions.

Its purpose is to demonstrate a telemedicine architecture capable of collecting patient-reported and physiological information remotely while maintaining patient/session identification, data persistence, communication error handling and multiple-client support.