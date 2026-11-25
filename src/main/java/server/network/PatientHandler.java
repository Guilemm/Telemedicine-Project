
package server.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

import server.database.DatabaseManager;
import server.HospitalServer;
import server.storage.PhysiologicalFileManager;

/**
 * Manages communication with an individual patient.
 * Each patient connection is handled by an independent thread.
 */
public class PatientHandler implements Runnable {

    private final Socket patientSocket;
    private String patientUsername = "Unknown";

    private int sessionId = -1;
    private int acquisitionId = -1;

    private boolean receivingSignals = false;
    private boolean signalError = false;
    private String signalFileName = null;

    public PatientHandler(Socket patientSocket) {
        this.patientSocket = patientSocket;
    }

    /**
     * Processes patient messages according to the application protocol.
     * Handles registration, login, symptoms, physiological signals
     * and disconnection.
     */
    @Override
    public void run() {

        String threadName = Thread.currentThread().getName();

        System.out.println("[" + threadName + "] Patient Handler initiated.");

        try (Socket socket = patientSocket;
             BufferedReader input = new BufferedReader(
                     new InputStreamReader(
                             socket.getInputStream(),
                             StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(
                     new OutputStreamWriter(
                             socket.getOutputStream(),
                             StandardCharsets.UTF_8), true)) {

            String message;

            // Keep reading messages until the patient disconnects
            while ((message = input.readLine()) != null) {

                // REGISTER
                if (message.startsWith("REGISTER|")) {

                    String[] parts = message.split("\\|");

                    if (parts.length == 3) {

                        String username = parts[1];
                        String password = parts[2];

                        if (!validCredentials(username, password)) {
                            output.println("REGISTER_ERROR");
                            continue;
                        }

                        try {
                            DatabaseManager.registerPatient(username, password);
                            output.println("REGISTER_OK");

                        } catch (SQLException e) {
                            output.println("REGISTER_ERROR");
                        }

                    } else {
                        output.println("REGISTER_ERROR");
                    }
                }

                // LOGIN
                else if (message.startsWith("LOGIN|")) {

                    String[] parts = message.split("\\|");

                    if (parts.length == 3 && sessionId == -1) {

                        String username = parts[1];
                        String password = parts[2];

                        if (!validCredentials(username, password)) {
                            output.println("LOGIN_ERROR");
                            continue;
                        }

                        try {

                            boolean valid = DatabaseManager.validateLogin(
                                    username, password);

                            if (valid) {

                                sessionId = DatabaseManager.createSession(username);
                                this.patientUsername = username;

                                System.out.println("The patient " + patientUsername
                                        + " has logged in. Session ID: " + sessionId);

                                output.println("LOGIN_OK");

                            } else {
                                output.println("LOGIN_ERROR");
                            }

                        } catch (SQLException e) {
                            System.err.println("Error during login: "
                                    + e.getMessage());

                            output.println("LOGIN_ERROR");
                        }

                    } else {
                        output.println("LOGIN_ERROR");
                    }
                }

                // DISCONNECT
                else if (message.startsWith("DISCONNECT|")
                        || message.equals("DISCONNECT")) {

                    if (message.equals("DISCONNECT")) {

                        System.out.println(
                                "Unauthenticated client requested disconnection.");

                    } else {

                        System.out.println("Patient " + patientUsername
                                + " requested disconnection.");
                    }

                    break;
                }

                // SYMPTOMS
                else if (message.startsWith("SYMPTOMS|")) {

                    if (sessionId == -1) {

                        output.println("SYMPTOMS_ERROR");

                    } else {

                        System.out.println("[" + threadName
                                + "] Preparing symptoms storage for: "
                                + this.patientUsername);

                        try {

                            String[] parts = message.split("\\|");

                            if (parts.length != 6
                                    || !parts[1].equals(patientUsername)) {

                                output.println("SYMPTOMS_ERROR");

                            } else {

                                boolean sleepiness = parseBooleanField(
                                        parts[2], "daytimeSleepiness");

                                boolean headache = parseBooleanField(
                                        parts[3], "morningHeadache");

                                boolean awakenings = parseBooleanField(
                                        parts[4], "nighttimeAwakenings");

                                boolean nonRestorative = parseBooleanField(
                                        parts[5], "nonRestorativeSleep");

                                DatabaseManager.saveSymptoms(
                                        this.patientUsername,
                                        sessionId,
                                        sleepiness,
                                        headache,
                                        awakenings,
                                        nonRestorative
                                );

                                System.out.println("[" + threadName
                                        + "] Symptoms saved successfully.");

                                output.println("SYMPTOMS_OK");
                            }

                        } catch (SQLException | RuntimeException e) {

                            System.err.println("[" + threadName
                                    + "] Error saving symptoms: "
                                    + e.getMessage());

                            output.println("SYMPTOMS_ERROR");
                        }
                    }
                }

                // SIGNAL_START
                else if (message.startsWith("SIGNAL_START|")) {

                    String[] parts = message.split("\\|");

                    if (parts.length == 3
                            && sessionId != -1
                            && parts[1].equals(patientUsername)
                            && parts[2].equals("ECG,EMG")
                            && !receivingSignals) {

                        try {

                            // Create a new file for this acquisition
                            signalFileName =
                                    PhysiologicalFileManager.startSignalRecording(
                                            patientUsername, sessionId);

                            // Register the acquisition in SQLite
                            acquisitionId = DatabaseManager.createAcquisition(
                                    sessionId, signalFileName);

                            receivingSignals = true;
                            signalError = false;

                            System.out.println("[" + threadName
                                    + "] Signal acquisition started for: "
                                    + patientUsername
                                    + ". Acquisition ID: " + acquisitionId);

                            output.println("SIGNAL_START_OK");

                        } catch (IOException | SQLException e) {

                            System.err.println("Error starting signal recording: "
                                    + e.getMessage());

                            // Delete incomplete recording if SQLite failed
                            if (signalFileName != null && acquisitionId == -1) {

                                try {

                                    Files.deleteIfExists(
                                            Path.of(signalFileName));

                                } catch (IOException ex) {

                                    System.err.println(
                                            "Error deleting incomplete recording: "
                                                    + ex.getMessage());
                                }
                            }

                            signalFileName = null;
                            acquisitionId = -1;
                            receivingSignals = false;

                            output.println("SIGNAL_START_ERROR");
                        }

                    } else {
                        output.println("SIGNAL_START_ERROR");
                    }
                }

                // SIGNAL_DATA
                else if (message.startsWith("SIGNAL_DATA|")) {

                    String[] parts = message.split("\\|", -1);

                    if (parts.length == 4
                            && receivingSignals
                            && parts[1].equals(patientUsername)
                            && (parts[2].equals("ECG")
                            || parts[2].equals("EMG"))) {

                        try {

                            String[] samples = parts[3].split(",");

                            if (parts[3].isEmpty()) {
                                throw new IllegalArgumentException(
                                        "Empty signal block");
                            }

                            // Check that samples are numeric
                            for (String sample : samples) {
                                Double.parseDouble(sample);
                            }

                            // Append samples to the recording file
                            PhysiologicalFileManager.appendSignalData(
                                    signalFileName,
                                    parts[2],
                                    parts[3]);

                            System.out.println("[" + threadName
                                    + "] Received "
                                    + samples.length
                                    + " samples of " + parts[2]);

                        } catch (Exception e) {

                            signalError = true;

                            System.err.println("Error processing signal data: "
                                    + e.getMessage());
                        }

                    } else {

                        signalError = true;
                        System.err.println("Invalid SIGNAL_DATA message.");
                    }
                }

                // SIGNAL_END or SIGNAL_END_ERROR
                else if (message.startsWith("SIGNAL_END|")
                        || message.startsWith("SIGNAL_END_ERROR|")) {

                    String[] parts = message.split("\\|", -1);

                    if (parts.length == 3
                            && receivingSignals
                            && parts[1].equals(patientUsername)
                            && parts[2].equals("ECG,EMG")) {

                        boolean clientError =
                                message.startsWith("SIGNAL_END_ERROR|");

                        String status = (signalError || clientError)
                                ? "INTERRUPTED"
                                : "COMPLETED";

                        boolean txtSaved = false;
                        boolean dbSaved = false;

                        // Finish recording in TXT
                        try {

                            PhysiologicalFileManager.endSignalRecording(
                                    signalFileName, status);

                            txtSaved = true;

                        } catch (IOException e) {

                            System.err.println("Error finishing TXT: "
                                    + e.getMessage());
                        }

                        // Finish acquisition in SQLite
                        try {

                            DatabaseManager.endAcquisition(
                                    acquisitionId, status);

                            dbSaved = true;

                        } catch (SQLException e) {

                            System.err.println(
                                    "Error finishing SQLite acquisition: "
                                            + e.getMessage());
                        }

                        // Check that both operations succeeded
                        if (txtSaved && dbSaved) {

                            receivingSignals = false;

                            if (signalError || clientError) {

                                output.println("SIGNAL_END_ERROR");

                                System.err.println("[" + threadName
                                        + "] Signal acquisition interrupted.");

                            } else {

                                output.println("SIGNAL_END_OK");

                                System.out.println("[" + threadName
                                        + "] Signal acquisition finished successfully.");
                            }

                            System.out.println("[" + threadName
                                    + "] Signals saved in: " + signalFileName);

                            // Reset recording variables
                            signalFileName = null;
                            signalError = false;
                            acquisitionId = -1;

                        } else {

                            output.println("SIGNAL_END_ERROR");

                            System.err.println("[" + threadName
                                    + "] Error finishing signal acquisition.");
                        }

                    } else {

                        output.println("SIGNAL_END_ERROR");

                        System.err.println("[" + threadName
                                + "] Invalid SIGNAL_END message.");
                    }
                }

                // Unknown command
                else {
                    output.println("ERROR_UNKNOWN_COMMAND");
                }
            }

        } catch (SocketException e) {

            System.out.println("[" + threadName
                    + "] Patient disconnected abruptly.");

        } catch (IOException e) {

            System.err.println("[" + threadName
                    + "] Patient connection error: " + e.getMessage());

        } finally {

            // Close any acquisition that is still active
            if (acquisitionId != -1) {

                try {

                    PhysiologicalFileManager.endSignalRecording(
                            signalFileName, "INTERRUPTED");

                } catch (IOException e) {

                    System.err.println("Error closing TXT: "
                            + e.getMessage());
                }

                try {

                    DatabaseManager.endAcquisition(
                            acquisitionId, "INTERRUPTED");

                } catch (SQLException e) {

                    System.err.println("Error closing acquisition in SQLite: "
                            + e.getMessage());
                }
            }

            // Close the patient's login session
            if (sessionId != -1) {

                try {

                    DatabaseManager.endSession(sessionId);

                } catch (SQLException e) {

                    System.err.println("Error closing session: "
                            + e.getMessage());
                }
            }

            HospitalServer.activeClients.decrementAndGet();

            System.out.println("[" + threadName
                    + "] Patient disconnected. Active clients: "
                    + HospitalServer.activeClients.get());
        }
    }

    /**
     * Validates and extracts a Boolean symptom from a protocol field.
     *
     * @param field field with the format name=value
     * @param expectedName expected symptom name
     * @return Boolean value of the symptom
     */
    private boolean parseBooleanField(String field, String expectedName) {

        String[] parts = field.split("=", -1);

        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid field format");
        }

        if (!parts[0].equals(expectedName)) {
            throw new IllegalArgumentException(
                    "Unexpected field: " + parts[0]);
        }

        if (!parts[1].equals("true") && !parts[1].equals("false")) {
            throw new IllegalArgumentException("Invalid boolean value");
        }

        return Boolean.parseBoolean(parts[1]);
    }

    /**
     * Validates credentials received from the patient client.
     * Prevents invalid identifiers and control characters
     * from being stored in the database.
     */
    private boolean validCredentials(String username, String password) {

        return !username.isBlank()
                && !password.isEmpty()
                && username.equals(username.strip())
                && !username.contains("|")
                && !password.contains("|")
                && username.chars().noneMatch(Character::isISOControl)
                && password.chars().noneMatch(Character::isISOControl);
    }
}
