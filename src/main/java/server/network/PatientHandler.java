package server.network;

import java.io.*;
import java.net.*;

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
        try (Socket socket = patientSocket;
             BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter output = new PrintWriter(socket.getOutputStream(), true))
        {

            // STEP 1: Read the patient's message
            String message = input.readLine();

            System.out.println("Patient sent: " + message);

            // STEP 2: Save the message to a file
            if (message != null) {

                synchronized (PatientHandler.class) {
                    try (FileWriter fileWriter =
                                 new FileWriter("patient_records.txt", true)) {

                        fileWriter.write("Received message: " + message + "\n");
                    }
                }

                System.out.println("Message successfully saved to file.");

                // STEP 3: Send confirmation to the patient
                output.println("Hello Patient! Message saved on the server.");
            }

        } catch (IOException e) {
            System.out.println("Patient connection error: " + e.getMessage());
        }

        System.out.println("Patient disconnected.");
    }
}
