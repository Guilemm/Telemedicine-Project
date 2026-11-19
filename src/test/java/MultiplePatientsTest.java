import org.junit.jupiter.api.Test;

import java.io.*;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

public class MultiplePatientsTest {

    @Test
    void testMultiplePatientsConnection() throws Exception {

        int numberOfPatients = 10;
        String serverAddress = "localhost";
        int port = 8080;

        // STEP 1: Create a pool of 10 threads
        ExecutorService executor = Executors.newFixedThreadPool(numberOfPatients);

        // Synchronize the start of all patients
        CountDownLatch startSignal = new CountDownLatch(1);

        List<Future<Boolean>> results = new ArrayList<>();

        try {
            // STEP 2: Create 10 simulated patients
            for (int i = 1; i <= numberOfPatients; i++) {

                final int patientId = i;

                Future<Boolean> result = executor.submit(() -> {

                    startSignal.await();

                    try (Socket socket = new Socket(serverAddress, port)) {

                        socket.setSoTimeout(10000);

                        PrintWriter output = new PrintWriter(
                                socket.getOutputStream(), true
                        );

                        BufferedReader input = new BufferedReader(
                                new InputStreamReader(socket.getInputStream())
                        );


                        // Send a valid protocol message
                        output.println("LOGIN|test|test123");

                        System.out.println("Patient " + patientId
                                + " connected using port "
                                + socket.getLocalPort());


                        String response = input.readLine();

                        System.out.println("Patient " + patientId
                                + " received: " + response);


                        output.println("DISCONNECT|test");

                        return "LOGIN_OK".equals(response);
                    }
                });

                results.add(result);
            }

            // STEP 3: Allow all patients to start
            startSignal.countDown();

            // STEP 4: Verify that all patients received a response
            for (Future<Boolean> result : results) {
                assertTrue(result.get(15, TimeUnit.SECONDS),
                        "A patient did not receive a valid response");
            }

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void testGradualPatientConnections() throws Exception {

        int numberOfPatients = 5;
        String serverAddress = "localhost";
        int port = 8080;

        // Connect patients one by one, every 2 seconds
        for (int i = 1; i <= numberOfPatients; i++) {

            final int patientId = i;

            try (Socket socket = new Socket(serverAddress, port)) {

                socket.setSoTimeout(5000);

                PrintWriter output = new PrintWriter(
                        socket.getOutputStream(), true
                );

                BufferedReader input = new BufferedReader(
                        new InputStreamReader(socket.getInputStream())
                );

                // Send patient message
                // Send a valid LOGIN message
                output.println("LOGIN|test|test123");

                System.out.println("Patient " + patientId
                        + " connected using local port "
                        + socket.getLocalPort());

// Receive server response
                String response = input.readLine();

                System.out.println("Patient " + patientId
                        + " received: " + response);

// Verify the current protocol response
                assertEquals("LOGIN_OK", response);

// Disconnect correctly
                output.println("DISCONNECT|test");
            }

            // Wait 2 seconds before connecting the next patient
            if (i < numberOfPatients) {
                Thread.sleep(2000);
            }
        }
    }
}
