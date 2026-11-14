package patient;

import ceu.biolab.BITalinoException;
import ceu.biolab.Frame;
import patient.bitalino.BitalinoManager;
import patient.network.PatientClient;
import patient.network.PatientClientException;
import patient.symptoms.Symptoms;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

//Este es el main del patient
public class PatientApp {

    public static void main(String[] args) {

        //System.out.println("Character encoding: " + java.nio.charset.Charset.defaultCharset()); This was used to confirm it is using UTF-8 fo the character encoding

        Scanner scanner = new Scanner(System.in);
        PatientClient client = new PatientClient();

        String currentUsername = null;

        try {
            client.connect("localhost", 8080);

            boolean running = true;
            boolean loggedIn = false;

            while (running) {

                if (!loggedIn) {

                    // AUTHENTICATION MENU
                    System.out.println("\n===== TELEMEDICINE SYSTEM =====");
                    System.out.println("1. Register");
                    System.out.println("2. Login");
                    System.out.println("0. Exit");
                    System.out.print("Select an option: ");

                    String option = scanner.nextLine();

                    try {
                        switch (option) {

                            case "1": {
                                System.out.print("Username: ");
                                String username = scanner.nextLine();

                                System.out.print("Password: ");
                                String password = scanner.nextLine();

                                String error = validateCredentials(username, password);
                                if (error != null) {
                                    System.out.println(error);
                                    break;
                                }

                                boolean registered = client.register(username, password);
                                System.out.println(registered ? "Registration successful" : "Registration failed");

                                if (registered) {
                                    loggedIn = client.login(username, password);

                                    if (loggedIn) {
                                        currentUsername = username;
                                        System.out.println("Login successful");
                                    } else {
                                        System.out.println("Automatic login failed");
                                    }
                                }

                                break;
                            }

                            case "2": {
                                System.out.print("Username: ");
                                String username = scanner.nextLine();

                                System.out.print("Password: ");
                                String password = scanner.nextLine();

                                String error = validateCredentials(username, password);
                                if (error != null) {
                                    System.out.println(error);
                                    break;
                                }

                                loggedIn = client.login(username, password);

                                if (loggedIn) {
                                    currentUsername = username;
                                }

                                System.out.println(loggedIn ? "Login successful" : "Invalid credentials");
                                break;
                            }

                            case "0": {
                                running = false;
                                break;
                            }

                            default:
                                System.out.println("Invalid option. Try again.");
                        }

                    } catch (PatientClientException ex) {
                        System.err.println("Operation failed: " + ex.getMessage());
                    }

                } else {

                    // AUTHENTICATED PATIENT MENU
                    System.out.println("\n===== PATIENT MENU =====");
                    System.out.println("Welcome, " + currentUsername);
                    System.out.println("1. Send symptoms");
                    System.out.println("2. Send signals");
                    System.out.println("0. Disconnect");
                    System.out.print("Select an option: ");

                    String option = scanner.nextLine();

                    try {
                        switch (option) {

                            case "1": {

                                System.out.println("\nEnter your symptoms:");

                                boolean sleepiness = askYesNo(
                                        scanner, "Daytime sleepiness");
                                boolean headache = askYesNo(
                                        scanner, "Morning headache");
                                boolean awakenings = askYesNo(
                                        scanner, "Nighttime awakenings");
                                boolean nonRestorative = askYesNo(
                                        scanner, "Non-restorative sleep");

                                Symptoms symptoms = new Symptoms(sleepiness, headache, awakenings, nonRestorative);
                                boolean response = client.sendSymptoms(symptoms, currentUsername);

                                if (response) {
                                    System.out.println("Symptoms successfully stored on the server.");
                                } else {
                                    System.out.println("Failed to store symptoms on the server.");
                                }

                                break;
                            }

                            case "2": {

                                BitalinoManager manager = new BitalinoManager();
                                AtomicBoolean running2 = new AtomicBoolean(true);
                                AtomicBoolean acquisitionError = new AtomicBoolean(false);

                                // Avisamos al servidor de que empieza la transmisión
                                String response = client.sendSignalStart(currentUsername);

                                if (response.equals("SIGNAL_START_OK")) {

                                    String usernameToUseInThread = currentUsername;

                                    // Thread responsible for acquiring and sending signals
                                    Thread acquisitionThread = new Thread(() -> {

                                        try {
                                            manager.startStreaming("COM4", 100); //En windows poner el nombre del puerto, pero al tener este metodo sobrecargado, en Mac funciona tambien si no se pone el nombre del puerto

                                            // Continuously acquire and send blocks of 500 samples
                                            while (running2.get()) {

                                                double[][] signals = manager.streamSignals(500);

                                                client.sendSignals(usernameToUseInThread, signals[0], signals[1]);
                                            }

                                        } catch (Throwable e) {
                                            acquisitionError.set(true);
                                            System.err.println("Acquisition error: " + e.getMessage());

                                        } finally {
                                            try {
                                                manager.stopStreaming();
                                            } catch (Exception e) {
                                                System.err.println("Error stopping BITalino: " + e.getMessage());
                                            }
                                        }
                                    });

                                    acquisitionThread.start();

                                    // Main thread waits for the patient to stop acquisition
                                    System.out.println("Acquiring signals... Press ENTER to stop or to continue in case no Bluetooth device is found");
                                    scanner.nextLine();

                                    running2.set(false);
                                    acquisitionThread.join(); //De esta manera el hilo principal espera a que el hilo de la adquisicion termine ya de adquirir muestras para enviar SIGNAL_END

                                    if (acquisitionError.get()) {
                                        response = client.sendSignalEndError(currentUsername);
                                    } else {
                                        response = client.sendSignalEnd(currentUsername);
                                    }
                                }

                                System.out.println("Server: " + response);
                                break;
                            }

                            case "0": {
                                loggedIn = false;
                                running = false;

                                System.out.println("Disconnecting from hospital server...");
                                break;
                            }

                            default:
                                System.out.println("Invalid option. Try again.");
                        }

                    } catch (PatientClientException ex) {
                        System.err.println("Operation failed: " + ex.getMessage());
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                }
            }

        } catch (PatientClientException ex) {
            System.err.println("Connection error: " + ex.getMessage());

        } finally {
            try {
                client.disconnect(currentUsername);
            } catch (PatientClientException ex) {
                System.err.println("Disconnect error: " + ex.getMessage());
            }
            scanner.close();
        }

        System.out.println("Application closed");
    }

    private static boolean askYesNo(Scanner scanner, String question) {

        while (true) {
            System.out.print(question + " (y/n): ");
            String answer = scanner.nextLine().trim();

            if (answer.equalsIgnoreCase("y")) {
                return true;
            }

            if (answer.equalsIgnoreCase("n")) {
                return false;
            }

            System.out.println("Please enter y or n.");
        }
    }
    static String validateCredentials(String username,String password) {
        if (username.trim().isEmpty()) {
            return "Username cannot be empty";
        }
        if (password.isEmpty()) {
            return "Password cannot be empty";
        }
        if (username.contains("|")||password.contains("|")) {
            return "Username and password cannot contain the character: |";
        }
        return null;
    }

}