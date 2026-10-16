package server.network;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

//This is for managing the communication with a patient connected to the server
//Runnable is a Java interface which allows defining a task that can be executed in a thread. This way each patient has his own thread
//the method run() has the instructions we want the thread to execute
//This way if patient A is sending physiological signals, patient B can do it at the same time
public class PatientHandler implements Runnable{

    private final Socket patientSocket;

    public PatientHandler(Socket patientSocket) {
        this.patientSocket = patientSocket;
    }

    @Override
    public void run() {
        try (Socket socket = patientSocket; BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

            String message;

            // Keep reading messages until the patient disconnects
            while ((message = input.readLine()) != null) {

                System.out.println("Patient sent: " + message);

                // Process symptoms
                if (message.startsWith("SYMPTOMS|")) {

                    try {
                        // Save the received message, the synchronized() is to prevent two threads (patients) from writing at the same time, patient A comes, blocks it and when it is finished, patient B can write
                        //Cuando pongamos la base de datos en vez del .txt no hara falta el synchronized, SQLite se encarga de los bloqueos
                        synchronized (PatientHandler.class) {

                            try (FileWriter fileWriter = new FileWriter("patient_records.txt", true)) {

                                fileWriter.write("Received message: " + message + System.lineSeparator());
                            }
                        }
                        //Para integrar la base de datos quitar lo de synchronized() y todo lo que hay dentro y configurar la base de datos
                        //Lo suyo seria en la base de datos meter fecha y hora de cada subida de sintomas y un  record_id alomejor

                        System.out.println("Symptoms saved successfully.");

                        // Confirm successful storage
                        output.println("SYMPTOMS_OK");

                    } catch (IOException e) {

                        System.err.println("Error saving symptoms: " + e.getMessage());

                        output.println("SYMPTOMS_ERROR");
                    }

                } else {
                    // Unknown command
                    output.println("ERROR_UNKNOWN_COMMAND");
                }
            }

        } catch (IOException e) {

            System.err.println("Patient connection error: " + e.getMessage());
        }

        System.out.println("Patient disconnected.");
    }
}
