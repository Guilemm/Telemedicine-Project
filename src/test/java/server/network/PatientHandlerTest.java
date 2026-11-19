package server.network;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class PatientHandlerTest {

    @Test
    public void symptomsWithoutLoginShouldReturnError() throws Exception {

        ServerSocket serverSocket = new ServerSocket(0);
        int port = serverSocket.getLocalPort();

        Thread serverThread = new Thread(() -> {
            try {
                Socket socket = serverSocket.accept();

                PatientHandler handler = new PatientHandler(socket);
                handler.run();

            } catch (IOException e) {
                e.printStackTrace();
            }
        });

        serverThread.start();

        Socket clientSocket = new Socket("localhost", port);

        PrintWriter output = new PrintWriter(
                clientSocket.getOutputStream(), true);

        BufferedReader input = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream()));

        output.println(
                "SYMPTOMS|test|daytimeSleepiness=true|morningHeadache=false|" +
                        "nighttimeAwakenings=true|nonRestorativeSleep=false"
        );

        String response = input.readLine();

        assertEquals("SYMPTOMS_ERROR", response);

        output.println("DISCONNECT");

        clientSocket.close();
        serverSocket.close();
    }
    @Test
    public void malformedSymptomsShouldReturnError() throws Exception {

        ServerSocket serverSocket = new ServerSocket(0);
        int port = serverSocket.getLocalPort();

        Thread serverThread = new Thread(() -> {
            try {
                Socket socket = serverSocket.accept();

                PatientHandler handler = new PatientHandler(socket);
                handler.run();

            } catch (IOException e) {
                e.printStackTrace();
            }
        });

        serverThread.start();

        Socket clientSocket = new Socket("localhost", port);

        PrintWriter output = new PrintWriter(
                clientSocket.getOutputStream(), true);

        BufferedReader input = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream()));

        // Malformed SYMPTOMS message
        output.println("SYMPTOMS|test|daytimeSleepiness=true");

        String response = input.readLine();

        assertEquals("SYMPTOMS_ERROR", response);

        output.println("DISCONNECT");

        clientSocket.close();
        serverSocket.close();
    }
    @Test
    public void malformedSymptomsAfterLoginShouldReturnError() throws Exception {

        ServerSocket serverSocket = new ServerSocket(0);
        int port = serverSocket.getLocalPort();

        Thread serverThread = new Thread(() -> {
            try {
                Socket socket = serverSocket.accept();

                PatientHandler handler = new PatientHandler(socket);
                handler.run();

            } catch (IOException e) {
                e.printStackTrace();
            }
        });

        serverThread.start();

        Socket clientSocket = new Socket("localhost", port);

        PrintWriter output = new PrintWriter(
                clientSocket.getOutputStream(), true);

        BufferedReader input = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream()));

        // 1. Login correctly
        output.println("LOGIN|test|test123");

        String loginResponse = input.readLine();

        assertEquals("LOGIN_OK", loginResponse);

        // 2. Send malformed symptoms
        output.println(
                "SYMPTOMS|test|daytimeSleepiness=maybe|" +
                        "morningHeadache=false|" +
                        "nighttimeAwakenings=true|" +
                        "nonRestorativeSleep=false"
        );

        String symptomsResponse = input.readLine();

        assertEquals("SYMPTOMS_ERROR", symptomsResponse);

        // 3. Disconnect
        output.println("DISCONNECT|test");

        clientSocket.close();
        serverSocket.close();
    }
}