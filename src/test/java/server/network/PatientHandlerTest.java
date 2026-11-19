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

    @Test
    public void signalStartWithoutLoginShouldReturnError() throws Exception {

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

        // Try to start signal acquisition without login
        output.println("SIGNAL_START|test|ECG,EMG");

        String response = input.readLine();

        assertEquals("SIGNAL_START_ERROR", response);

        output.println("DISCONNECT");

        clientSocket.close();
        serverSocket.close();
    }
    @Test
    public void signalStartAfterLoginShouldReturnOk() throws Exception {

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

        // 2. Start ECG + EMG acquisition
        output.println("SIGNAL_START|test|ECG,EMG");

        String startResponse = input.readLine();

        assertEquals("SIGNAL_START_OK", startResponse);

        // 3. Finish the acquisition correctly
        output.println("SIGNAL_END|test|ECG,EMG");

        String endResponse = input.readLine();

        assertEquals("SIGNAL_END_OK", endResponse);

        // 4. Disconnect
        output.println("DISCONNECT|test");

        clientSocket.close();
        serverSocket.close();
    }

    @Test
    public void invalidSignalDataShouldEndAcquisitionWithError() throws Exception {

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

        // 2. Start acquisition
        output.println("SIGNAL_START|test|ECG,EMG");

        String startResponse = input.readLine();

        assertEquals("SIGNAL_START_OK", startResponse);

        // 3. Send invalid ECG data
        output.println("SIGNAL_DATA|test|ECG|512.0,INVALID,518.0");

        // SIGNAL_DATA does not receive an immediate response

        // 4. End acquisition
        output.println("SIGNAL_END|test|ECG,EMG");

        String endResponse = input.readLine();

        // Because invalid data was received, the acquisition must be interrupted
        assertEquals("SIGNAL_END_ERROR", endResponse);

        // 5. Disconnect
        output.println("DISCONNECT|test");

        clientSocket.close();
        serverSocket.close();
    }

    @Test
    public void disconnectDuringAcquisitionShouldBeHandled() throws Exception {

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

        // 2. Start acquisition
        output.println("SIGNAL_START|test|ECG,EMG");

        String startResponse = input.readLine();

        assertEquals("SIGNAL_START_OK", startResponse);

        // 3. Simulate an unexpected disconnection
        // No SIGNAL_END and no DISCONNECT message are sent
        clientSocket.close();

        // Wait for PatientHandler to execute its finally block
        serverThread.join(2000);

        // The handler should finish without crashing
        assertEquals(false, serverThread.isAlive());

        serverSocket.close();
    }
}