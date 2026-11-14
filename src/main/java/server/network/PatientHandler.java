package server.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import server.database.DatabaseManager;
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

                        if (parts.length == 3) {

                            String username = parts[1];
                            String password = parts[2];

                            try {
                                boolean valid = DatabaseManager.validateLogin(username, password);

                                if (valid) {
                                    this.patientUsername = username;
                                    System.out.println("The patient " + patientUsername + " has logged in.");
                                    output.println("LOGIN_OK");
                                } else {
                                    output.println("LOGIN_ERROR");
                                }

                            } catch (SQLException e) {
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

                    System.out.println("[" + threadName + "] Preparing symptoms storage for: "
                            + this.patientUsername);

                    try {

                        String[] parts = message.split("\\|");

                        boolean sleepiness = Boolean.parseBoolean(parts[2].split("=")[1]);
                        boolean headache = Boolean.parseBoolean(parts[3].split("=")[1]);
                        boolean awakenings = Boolean.parseBoolean(parts[4].split("=")[1]);
                        boolean nonRestorative = Boolean.parseBoolean(parts[5].split("=")[1]);

                        DatabaseManager.saveSymptoms(
                                this.patientUsername,
                                sleepiness,
                                headache,
                                awakenings,
                                nonRestorative
                        );

                        System.out.println("[" + threadName + "] Symptoms saved successfully.");
                        output.println("SYMPTOMS_OK");

                    } catch (SQLException e) {

                        System.err.println("[" + threadName + "] Error saving symptoms: "
                                + e.getMessage());

                        output.println("SYMPTOMS_ERROR");
                    }
                }
                else if(message.startsWith("SIGNAL_START|")){

                    String[] parts = message.split("\\|");

                    if(parts.length == 3 && parts[1].equals(patientUsername) && parts[2].equals("ECG,EMG") && !receivingSignals){
                        try{
                            // Create a new file for this acquisition
                            signalFileName = PhysiologicalFileManager.startSignalRecording(patientUsername);

                            receivingSignals = true;

                            System.out.println("[" + threadName + "] Signal acquisition started for: "
                                    + patientUsername);

                            output.println("SIGNAL_START_OK");
                        }
                        catch(IOException e){
                            System.err.println("Error starting signal recording: " + e.getMessage());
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
                else if(message.startsWith("SIGNAL_END|")){

                    String[] parts = message.split("\\|", -1);

                    if(parts.length == 3 && receivingSignals && parts[1].equals(patientUsername) && parts[2].equals("ECG,EMG")){

                        // Finish the recording
                        receivingSignals = false;

                        if (signalError) {
                            output.println("SIGNAL_END_ERROR");
                            System.err.println("[" + threadName + "] Signal acquisition finished with errors.");
                        } else {
                            output.println("SIGNAL_END_OK");
                            System.out.println("[" + threadName + "] Signal acquisition finished successfully.");
                        }

                        System.out.println("[" + threadName + "] Signals saved in: " + signalFileName);

                        // Reset recording variables
                        signalFileName = null;
                        signalError = false;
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
            HospitalServer.activeClients.decrementAndGet();

            System.out.println("[" + threadName
                    + "] Patient disconnected. Active clients: "
                    + HospitalServer.activeClients.get());
        }
    }
}
