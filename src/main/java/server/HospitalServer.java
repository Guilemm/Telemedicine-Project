package server;

import server.database.DatabaseManager;
import server.network.PatientHandler;

import java.io.*;
import java.net.*;
import java.sql.SQLException;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

public class HospitalServer {

    // Administrator password stored as an environment variable
    private static final String ADMIN_PASSWORD =
            System.getenv("TELEMEDICINE_ADMIN_PASSWORD");

    // Counter for connected patients
    public static AtomicInteger activeClients = new AtomicInteger(0);

    // Controls whether the server is running
    private static volatile boolean running = true;

    private static ServerSocket serverSocket;
    /**
     * Main method of the hospital server. It initializes the database, starts a thread that lets
     * the administrator shut down the server from the console, and accepts the connections of the
     * patients, attending each of them in a separate thread.
     *
     * Steps followed by the method:
     * 1. Sets the port of the server.
     * 2. Creates the tables of the database. If it fails, the server does not start.
     * 3. Checks that the administrator password is configured. If not, the server does not start.
     * 4. Starts the administrator thread, which waits for the command "shutdown" in the console.
     * 5. When the command is entered, asks for the administrator password and, if patients are
     *    connected, asks for confirmation before closing the server.
     * 6. Creates the server socket and waits for patients to connect.
     * 7. For each patient that connects, counts it as an active client and starts a new
     *    PatientHandler in a separate thread.
     * 8. If the server socket is closed, it shows that the server has been turned off. Other
     *    network errors are shown on the console.
     *
     * @param args command line arguments (not used)
     */
    public static void main(String[] args) {

        int port = 8080;

        // Create database tables if they do not exist
        try {
            DatabaseManager.createTables();
            System.out.println("Database initialized successfully.");
        } catch (SQLException e) {
            System.err.println("Error initializing database: " + e.getMessage());
            return;
        }

        // Check that the administrator password has been configured
        if (ADMIN_PASSWORD == null || ADMIN_PASSWORD.isBlank()) {
            System.err.println(
                    "ERROR: TELEMEDICINE_ADMIN_PASSWORD environment variable is not configured."
            );
            return;
        }

        // Admin thread
        Thread adminThread = new Thread(new Runnable() {

            @Override
            public void run() {

                Scanner scanner = new Scanner(System.in);

                while (running) {

                    String input = scanner.nextLine();

                    if ("shutdown".equalsIgnoreCase(input)) {

                        System.out.print("Enter admin password: ");
                        String password = scanner.nextLine();

                        // Check administrator password
                        if (ADMIN_PASSWORD.equals(password)) {

                            // If patients are connected, ask for confirmation
                            if (activeClients.get() > 0) {

                                System.out.println(
                                        "There are " + activeClients.get()
                                                + " connected patient(s)."
                                );

                                System.out.print(
                                        "Do you want to shut down the server anyway? (y/n): "
                                );

                                String confirmation = scanner.nextLine();

                                if (!confirmation.equalsIgnoreCase("y")) {
                                    System.out.println("Shutdown cancelled.");
                                    continue;
                                }
                            }

                            // Shut down server
                            System.out.println("Closing server safely...");
                            running = false;

                            try {

                                if (serverSocket != null) {
                                    serverSocket.close();
                                }

                            } catch (IOException e) {

                                System.out.println(
                                        "Error closing socket: " + e.getMessage()
                                );
                            }

                            System.exit(0);

                        } else {

                            System.out.println(
                                    "Incorrect password. Access denied."
                            );
                        }
                    }
                }

                scanner.close();
            }
        });

        // Start administrator thread
        adminThread.start();

        // Main server
        try {

            serverSocket = new ServerSocket(port);

            System.out.println("Server started on port " + port);
            System.out.println(
                    "Type 'shutdown' in console at any moment to close server."
            );

            while (running) {

                Socket patientSocket = serverSocket.accept();

                activeClients.incrementAndGet();

                System.out.println(
                        "A patient has connected from "
                                + patientSocket.getInetAddress() + "!"
                );

                // Each patient is handled in a separate thread
                PatientHandler handler = new PatientHandler(patientSocket);

                Thread clientThread = new Thread(handler);
                clientThread.start();
            }

        } catch (SocketException e) {

            if (!running) {
                System.out.println("Server has been turned off.");
            } else {
                System.out.println(
                        "Error in server network: " + e.getMessage()
                );
            }

        } catch (IOException e) {

            System.out.println(
                    "Server error: " + e.getMessage()
            );
        }
    }
}