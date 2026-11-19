## Physiological Signals – ECG and EMG: Selection and Justification

### 1. Purpose

The telemonitoring system uses two physiological signals acquired with the BITalino device: **Electrocardiography (ECG)** and **Electromyography (EMG)**.

These signals complement the symptoms reported by the patient and provide physiological information during a home monitoring session. The purpose of the developed system is **telemonitoring and physiological data collection**, rather than the automatic diagnosis of Obstructive Sleep Apnea (OSA).

### 2. ECG – Electrocardiography

ECG records the electrical activity of the heart.

Its inclusion provides information about the patient's cardiac activity during the monitoring period. In the context of sleep monitoring, this allows cardiac activity to be recorded together with the patient's reported symptoms and the second physiological signal.

The ECG is acquired using the BITalino device and transmitted to the Hospital Server as part of the patient's monitoring session.

### 3. EMG – Electromyography

EMG records electrical activity associated with muscle activation.

Its inclusion provides additional physiological information about muscular activity during the monitoring period. It therefore complements the ECG and the symptoms reported by the patient.

The EMG is acquired simultaneously with the ECG using the BITalino device and transmitted to the Hospital Server.

### 4. Acquisition Configuration

The current implementation uses the following BITalino acquisition configuration:

| Parameter | Configuration |
|---|---|
| Physiological signals | ECG and EMG |
| Acquired channels | Channels 0 and 1 |
| ECG | First acquired channel |
| EMG | Second acquired channel |
| Sampling frequency | 100 Hz |
| Block size | 500 samples |
| Approximate duration per block | 5 seconds |
| Data representation | `double[]` for each signal |
| Processing | Raw samples; no additional signal processing currently implemented |
| Test connection | BITalino through COM4 on Windows |

The application starts the BITalino acquisition using a sampling frequency of **100 Hz** and continuously reads blocks containing **500 samples**. Therefore, each block represents approximately **5 seconds of acquisition**.

After each block is acquired, the ECG and EMG arrays are transmitted to the Hospital Server.

### 5. Monitoring Procedure

When the patient selects the signal acquisition option, the application first sends a `SIGNAL_START` request to the Hospital Server.

If the server accepts the beginning of the recording, a separate acquisition thread starts communication with the BITalino device. ECG and EMG samples are continuously acquired in blocks and transmitted to the server.

The acquisition continues until the patient presses ENTER.

After stopping the acquisition:

- If the acquisition was completed normally, the application sends `SIGNAL_END`.
- If an acquisition or BITalino communication error occurred, the application sends `SIGNAL_END_ERROR`.

This allows the server to distinguish between a successfully completed recording and an interrupted acquisition.

### 6. Integration with Patient Information

The physiological measurements complement the symptoms reported through the Patient Application:

- Daytime sleepiness.
- Morning headache.
- Nighttime awakenings.
- Non-restorative sleep.

The system therefore combines patient-reported information with ECG and EMG measurements within the telemonitoring workflow.

### 7. Limitations

The application is a **telemonitoring prototype**. ECG and EMG are acquired and stored as physiological information, but the application does not automatically diagnose OSA from these recordings.

No additional digital signal processing or automatic clinical classification is currently applied to the acquired samples.

Before the final demonstration, the physical BITalino configuration should be verified to ensure that the ECG sensor corresponds to the first acquired channel and the EMG sensor to the second acquired channel.