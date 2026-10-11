package server;

import java.io.*;
import java.net.*;

public class HospitalServer {
    public static void main(String[] args) {
        int port = 8080; // This is the port where the server will listen

        try {
            // STEP 1: Start the server (ServerSocket)
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("Server started. Waiting for patients on port " + port + "...");

            // Infinite loop to keep the server running for multiple patients
            while (true) {
                // STEP 2: Wait for and accept a patient's connection
                // The program will pause here until a Client connects
                Socket patientSocket = serverSocket.accept();
                System.out.println("A patient has connected!");

                // STEP 3: Read the "Hello" message from the client
                BufferedReader input = new BufferedReader(new InputStreamReader(patientSocket.getInputStream()));
                String message = input.readLine();
                System.out.println("Patient sent: " + message);

                // STEP 4: Save the received message to a file
                // The "true" parameter appends text without overwriting previous data
                FileWriter fileWriter = new FileWriter("patient_records.txt", true);
                fileWriter.write("Received message: " + message + "\n");
                fileWriter.close();
                System.out.println("Message successfully saved to file.");

                // STEP 5: Send a response back to the client
                PrintWriter output = new PrintWriter(patientSocket.getOutputStream(), true);
                output.println("Hello Patient! Message saved on the server.");

                // STEP 6: Disconnect this specific patient
                patientSocket.close();
                System.out.println("Patient disconnected. Waiting for the next one...\n");
            }

        } catch (IOException e) {
            System.out.println("Oops! There was a server error: " + e.getMessage());
        }
    }
}
