package server.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import server.database.DatabaseManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import server.HospitalServer;
import server.storage.PhysiologicalFileManager;

//This is for managing the communication with a patient connected to the server
//Runnable is a Java interface which allows defining a task that can be executed in a thread. This way each patient has his own thread
//the method run() has the instructions we want the thread to execute
//This way if patient A is sending physiological signals, patient B can do it at the same time
public class PatientHandler implements Runnable {

    private final Socket patientSocket;
    private String patientUsername = "Unkwon"; //add variable to identify patient in this thread

    private int sessionId = -1;
    private int acquisitionId = -1;

    private boolean receivingSignals = false;
    private boolean signalError = false;
    private String signalFileName = null;

    public PatientHandler(Socket patientSocket) {
        this.patientSocket = patientSocket;
    }

    @Override
    public void run() {
        String threadName = Thread.currentThread().getName();
        System.out.println("[" + threadName + "] Patient Hanlder initiated.");
        try (Socket socket = patientSocket; BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String message;

            // Keep reading messages until the patient disconnects
            while ((message = input.readLine()) != null) {
                if (message.startsWith("REGISTER|")) {

                    String[] parts = message.split("\\|");

                    if (parts.length == 3) {

                        String username = parts[1];
                        String password = parts[2];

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
                //identify type of message: LOGIN
                else if (message.startsWith("LOGIN|")) {

                        String[] parts = message.split("\\|");

                        if (parts.length == 3 && sessionId == -1) {

                            String username = parts[1];
                            String password = parts[2];

                            try {
                                boolean valid = DatabaseManager.validateLogin(username, password);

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
                                System.err.println("Error during login: " + e.getMessage());
                                output.println("LOGIN_ERROR");
                            }

                        } else {
                            output.println("LOGIN_ERROR");
                        }
                    }
                //Disconnects
                else if(message.startsWith("DISCONNECT|") || message.equals("DISCONNECT")){

                    if (message.equals("DISCONNECT")) {
                        System.out.println("Unauthenticated client requested disconnection.");
                    } else {
                        System.out.println("Patient " + patientUsername + " requested disconnection.");
                    }

                    break;
                }
                // Process symptoms
                else if (message.startsWith("SYMPTOMS|")) {

                    if (sessionId == -1) {
                        output.println("SYMPTOMS_ERROR");
                    } else {

                        System.out.println("[" + threadName + "] Preparing symptoms storage for: "
                                + this.patientUsername);

                        try {

                            String[] parts = message.split("\\|");

                            if (parts.length != 6 || !parts[1].equals(patientUsername)) {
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

                                System.out.println("[" + threadName + "] Symptoms saved successfully.");
                                output.println("SYMPTOMS_OK");
                            }

                        } catch (SQLException | RuntimeException e) {

                            System.err.println("[" + threadName + "] Error saving symptoms: "
                                    + e.getMessage());

                            output.println("SYMPTOMS_ERROR");
                        }
                    }
                }
                else if(message.startsWith("SIGNAL_START|")){

                    String[] parts = message.split("\\|");

                    if(parts.length == 3 && sessionId != -1 && parts[1].equals(patientUsername) && parts[2].equals("ECG,EMG") && !receivingSignals){
                        try{
                            // Create a new file for this acquisition
                            signalFileName = PhysiologicalFileManager.startSignalRecording(patientUsername, sessionId);

                            // Register the acquisition in SQLite
                            acquisitionId = DatabaseManager.createAcquisition(sessionId, signalFileName);

                            receivingSignals = true;
                            signalError = false;

                            System.out.println("[" + threadName + "] Signal acquisition started for: "
                                    + patientUsername + ". Acquisition ID: " + acquisitionId);

                            output.println("SIGNAL_START_OK");
                        }
                        catch(IOException | SQLException e){
                            System.err.println("Error starting signal recording: " + e.getMessage());

                            // If the TXT was created but SQLite failed, delete the TXT
                            if (signalFileName != null && acquisitionId == -1) {
                                try {
                                    Files.deleteIfExists(Path.of(signalFileName));
                                } catch (IOException ex) {
                                    System.err.println("Error deleting incomplete recording: " + ex.getMessage());
                                }
                            }

                            signalFileName = null;
                            acquisitionId = -1;
                            receivingSignals = false;

                            output.println("SIGNAL_START_ERROR");
                        }
                    }
                    else{
                        output.println("SIGNAL_START_ERROR");
                    }

                }
                else if(message.startsWith("SIGNAL_DATA|")){

                    String[] parts = message.split("\\|", -1);

                    if(parts.length == 4 && receivingSignals && parts[1].equals(patientUsername) && (parts[2].equals("ECG") || parts[2].equals("EMG"))){

                        try {
                            // Reconstruct samples to check they are numeric
                            String[] samples = parts[3].split(",");

                            if (parts[3].isEmpty()) {
                                throw new IllegalArgumentException("Empty signal block");
                            }

                            for (String sample : samples) {
                                Double.parseDouble(sample); //Este bucle comprueba que sean numeros las muestras, viendo si se pueden convertir a double
                            }

                            // Append samples to the recording file
                            PhysiologicalFileManager.appendSignalData(signalFileName, parts[2], parts[3]);

                            System.out.println("[" + threadName + "] Received "
                                    + samples.length + " samples of " + parts[2]);

                        } catch (Exception e) {
                            signalError = true;
                            System.err.println("Error processing signal data: " + e.getMessage());
                        }
                    }
                    else{
                        signalError = true;
                        System.err.println("Invalid SIGNAL_DATA message.");
                    }

                }
                else if(message.startsWith("SIGNAL_END|") || message.startsWith("SIGNAL_END_ERROR|")){

                    String[] parts = message.split("\\|", -1);

                    if(parts.length == 3 && receivingSignals && parts[1].equals(patientUsername) && parts[2].equals("ECG,EMG")){

                        boolean clientError = message.startsWith("SIGNAL_END_ERROR|");

                        String status = (signalError || clientError)
                                ? "INTERRUPTED"
                                : "COMPLETED";

                        boolean txtSaved = false;
                        boolean dbSaved = false;

                        // Finish recording in TXT
                        try {
                            PhysiologicalFileManager.endSignalRecording(signalFileName, status);
                            txtSaved = true;
                        } catch (IOException e) {
                            System.err.println("Error finishing TXT: " + e.getMessage());
                        }

                        // Finish acquisition in SQLite
                        try {
                            DatabaseManager.endAcquisition(acquisitionId, status);
                            dbSaved = true;
                        } catch (SQLException e) {
                            System.err.println("Error finishing SQLite acquisition: " + e.getMessage());
                        }

                        // Check if both operations succeeded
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
                    }
                    else {
                        output.println("SIGNAL_END_ERROR");
                        System.err.println("[" + threadName + "] Invalid SIGNAL_END message.");
                    }

                }
                else {
                    // Unknown command
                    output.println("ERROR_UNKNOWN_COMMAND");
                }
            }

        } catch (SocketException e) {
            // Captures "Connection reset" when client closes program abruptly
            System.out.println("[" + threadName + "] Patient disconnected abruptly (restarted connection).");
        } catch (IOException e) {
            System.err.println("[" + threadName + "]Patient connection error: " + e.getMessage());
        }
        finally {
            // Close any acquisition that was still active
            if (acquisitionId != -1) {
                // Finish the TXT recording
                try {
                    PhysiologicalFileManager.endSignalRecording(signalFileName, "INTERRUPTED");
                } catch (IOException e) {
                    System.err.println("Error closing TXT: " + e.getMessage());
                }
                // Finish the acquisition in SQLite
                try {
                    DatabaseManager.endAcquisition(acquisitionId, "INTERRUPTED");
                } catch (SQLException e) {
                    System.err.println("Error closing acquisition in SQLite: " + e.getMessage());
                }
            }

            // Close the patient's login session
            if (sessionId != -1) {
                try {
                    DatabaseManager.endSession(sessionId);
                } catch (SQLException e) {
                    System.err.println("Error closing session: " + e.getMessage());
                }
            }

            HospitalServer.activeClients.decrementAndGet();

            System.out.println("[" + threadName
                    + "] Patient disconnected. Active clients: "
                    + HospitalServer.activeClients.get());
        }
    }
    private boolean parseBooleanField(String field, String expectedName) {

        String[] parts = field.split("=", -1);

        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid field format");
        }

        if (!parts[0].equals(expectedName)) {
            throw new IllegalArgumentException("Unexpected field: " + parts[0]);
        }

        if (!parts[1].equals("true") && !parts[1].equals("false")) {
            throw new IllegalArgumentException("Invalid boolean value");
        }

        return Boolean.parseBoolean(parts[1]);
    }
}
