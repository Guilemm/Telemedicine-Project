package server;

import server.database.DatabaseManager;
import server.network.PatientHandler;

import java.io.*;
import java.net.*;
import java.sql.SQLException;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

public class HospitalServer {
    // Default administrator password
    private static final String ADMIN_PASSWORD = "admin";
    // Counter for multiple threads of the connected clients
    public static AtomicInteger activeClients = new AtomicInteger(0);
    // Variable to controle the server loop
    private static volatile boolean running = true;
    private static ServerSocket serverSocket;

    public static void main(String[] args) {
        int port = 8080;

        //Esto hace se creen las tablas de la base de datos si no existen
        try {
            DatabaseManager.createTables();
            System.out.println("Database initialized successfully.");
        } catch (SQLException e) {
            System.err.println("Error initializing database: " + e.getMessage());
            return;
        }

        // Thread 1: Admin (Hears keyboard simultaneously)
        Thread adminThread = new Thread(new Runnable() {
            @Override
            public void run() {
                Scanner scanner = new Scanner(System.in);

                // Mientras el servidor esté encendido, nos quedamos esperando comandos de teclado
                while (running) {
                    String input = scanner.nextLine();

                    // Si el administrador escribe "shutdown"
                    if ("shutdown".equalsIgnoreCase(input)) {
                        System.out.print("Enter admin password: ");
                        String password = scanner.nextLine();

                        // Verificamos si la contraseña es correcta
                        if (ADMIN_PASSWORD.equals(password)) {

                            // Revisamos nuestro contador. Si es mayor a 0, hay pacientes. ¡No podemos cerrar!
                            if (activeClients.get() > 0) {
                                System.out.println("ERROR: Could not close. There is " + activeClients.get() + " connected patient(s).");
                            } else {
                                // Si no hay pacientes (contador en 0), procedemos a apagar
                                System.out.println("Closing server safely...");
                                running = false; // Esto rompe los bucles "while"

                                try {
                                    // El servidor principal está "congelado" en el accept().
                                    // Al cerrar el serverSocket a la fuerza, lo destrabamos.
                                    if (serverSocket != null) {
                                        serverSocket.close();
                                    }
                                } catch (IOException e) {
                                    System.out.println("Error al cerrar socket: " + e.getMessage());
                                }

                                System.exit(0); // Cierra la aplicación de Java por completo
                            }
                        } else {
                            System.out.println("Contraseña incorrecta. Acceso denegado.");
                        }
                    }
                }
                scanner.close();
            } // Fin del método run()
        }); // Fin de la creación del hilo

        // ¡Muy importante! Le damos inicio al hilo del administrador para que empiece a escuchar
        adminThread.start();


//hilo 2
        try {
            serverSocket = new ServerSocket(port);
            System.out.println("Server started on port " + port);
            System.out.println("Type 'shutdown' in console at any moment to close server.");

            // El bucle principal. Gira infinitamente mientras "running" sea verdadero
            while (running) {
                // El código se detiene aquí hasta que un paciente nuevo llega
                Socket patientSocket = serverSocket.accept();

                // ¡Llegó un paciente! Sumamos 1 a nuestro contador
                activeClients.incrementAndGet();
                System.out.println("A patient has connected from " + patientSocket.getInetAddress() + "!");

                // Le creamos su propio manejador y lo mandamos a su propio hilo independiente
                PatientHandler handler = new PatientHandler(patientSocket);
                Thread clientThread = new Thread(handler);
                clientThread.start();
            }

        } catch (SocketException e) {
            // Cuando el hilo administrador cierra el serverSocket, la línea del .accept() explota
            // porque le cortaron la comunicación. Capturamos ese error aquí de forma controlada.
            if (!running) {
                System.out.println("Server has been turned off.");
            } else {
                System.out.println("Error in server network: " + e.getMessage());
            }
        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        }
    }
}
