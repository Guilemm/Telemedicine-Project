package server;

import server.network.PatientHandler;

import java.io.*;
import java.net.*;

public class HospitalServer {
    public static void main(String[] args) {

        int port = 8080;

        try (ServerSocket serverSocket = new ServerSocket(port)) {

            System.out.println("Server started on port " + port);

            while (true) {

                // STEP 1: Wait for a patient connection
                Socket patientSocket = serverSocket.accept();

                System.out.println("A patient has connected!");

                // STEP 2: Create a handler for this patient
                PatientHandler handler = new PatientHandler(patientSocket);

                // STEP 3: Run the handler in a separate thread
                new Thread(handler).start();
            }

        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        }
    }
}
