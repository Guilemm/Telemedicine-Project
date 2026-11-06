package server.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import server.database.DatabaseManager;
import java.sql.SQLException;
import server.HospitalServer;

//This is for managing the communication with a patient connected to the server
//Runnable is a Java interface which allows defining a task that can be executed in a thread. This way each patient has his own thread
//the method run() has the instructions we want the thread to execute
//This way if patient A is sending physiological signals, patient B can do it at the same time
public class PatientHandler implements Runnable {

    private final Socket patientSocket;
    private String patientUsername = "Unkwon"; //add variable to identify patient in this thread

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
                // Process symptoms
                else if (message.startsWith("SYMPTOMS|")) {
                    System.out.println("[" + threadName + "] Preparing data storage of signals for: " + this.patientUsername);
                    try {
                        // Save the received message, the synchronized() is to prevent two threads (patients) from writing at the same time, patient A comes, blocks it and when it is finished, patient B can write
                        //Cuando pongamos la base de datos en vez del .txt no hara falta el synchronized, SQLite se encarga de los bloqueos
                        synchronized (PatientHandler.class) {
                            try (FileWriter fileWriter = new FileWriter("patient_records.txt", true)) {
                                fileWriter.write("Patient" +this.patientUsername+ " | Data:" + message + System.lineSeparator());
                            }
                        }
                        //Para integrar la base de datos quitar lo de synchronized() y todo lo que hay dentro y configurar la base de datos
                        //Lo suyo seria en la base de datos meter fecha y hora de cada subida de sintomas y un  record_id alomejor

                        System.out.println("[" + threadName + "]Symptoms saved successfully.");
                        // Confirm successful storage
                        output.println("SYMPTOMS_OK");
                    } catch (IOException e) {
                        System.err.println("[" + threadName + "]Error saving symptoms: " + e.getMessage());
                        output.println("SYMPTOMS_ERROR");
                    }

                } else if (message.startsWith("SIGNALS|")){
                    System.out.println("[" + threadName + "] Preparing data storage of signals for: " + this.patientUsername);
                    try {
                        // Split the message into its 3 blocks: [0]=SIGNALS, [1]=ECG, [2]=EMG
                        String[] parts = message.split("\\|");

                        if (parts.length == 3) {

                            // RECONSTRUCT ECG SIGNAL
                            String[] ecgStrings = parts[1].split(",");
                            double[] reconstructedEcg = new double[ecgStrings.length];
                            for (int i = 0; i < ecgStrings.length; i++) {
                                reconstructedEcg[i] = Double.parseDouble(ecgStrings[i]);
                            }

                            // RECONSTRUCT EMG SIGNAL
                            String[] emgStrings = parts[2].split(",");
                            double[] reconstructedEmg = new double[emgStrings.length];
                            for (int i = 0; i < emgStrings.length; i++) {
                                reconstructedEmg[i] = Double.parseDouble(emgStrings[i]);
                            }

                            System.out.println("[" + threadName + "] Signals reconstructed in memory: "
                                    + reconstructedEcg.length + " ECG samples and "
                                    + reconstructedEmg.length + " EMG samples received.");

                            // Create date and time format for the file (e.g., 20261104_160530)
                            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
                            String fileName = this.patientUsername + "_" + timestamp + ".txt";

                            // Save to a unique file without using synchronized
                            try (FileWriter fileWriter = new FileWriter(fileName)) {
                                fileWriter.write("Patient: " + this.patientUsername + System.lineSeparator());
                                fileWriter.write("Record Date: " + timestamp + System.lineSeparator());
                                fileWriter.write("Sensor Data (ECG/EMG): " + System.lineSeparator());
                                fileWriter.write(message + System.lineSeparator());
                            }

                            System.out.println("[" + threadName + "] Signals saved successfully in file: " + fileName);
                            output.println("SIGNALS_OK");

                        } else {
                            System.err.println("[" + threadName + "] Error: Incorrect signals format.");
                            output.println("SIGNALS_ERROR");
                        }

                    } catch (Exception e) {
                        // Use general Exception to catch any error when converting text to numbers
                        System.err.println("[" + threadName + "] Error processing signals: " + e.getMessage());
                        output.println("SIGNALS_ERROR");
                    }
                } else {
                    // Unknown command
                    output.println("ERROR_UNKNOWN_COMMAND");
                }
            }
            System.out.println("[" + threadName + "] Patient disconnected successfully.");
            HospitalServer.activeClients.decrementAndGet();

        } catch (SocketException e) {
            // Captures "Connection reset" when client closes program abruptly
            System.out.println("[" + threadName + "] Patient disconnected abruptly (restarted connection).");
        } catch (IOException e) {
            System.err.println("[" + threadName + "]Patient connection error: " + e.getMessage());
        }
        System.out.println("[" + threadName + "]Patient disconnected.");
    }
}
