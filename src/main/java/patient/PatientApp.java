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
    /**
     * Main method of the patient console application. It allows the patient
     * to connect or reconnect manually to the hospital server, register,
     * log in, report symptoms and acquire physiological signals using BITalino.
     *
     * If the connection fails or is interrupted, the application returns to
     * the connection menu without closing, allowing the patient to reconnect
     * and authenticate again.
     *
     * Steps followed by the method:
     * 1. Creates the Scanner and PatientClient, and initializes the connection
     *    and authentication states.
     * 2. Displays the connection menu, allowing the patient to connect to
     *    the hospital server or exit the application.
     * 3. If the connection fails, displays an error and returns to the
     *    connection menu.
     * 4. Once connected, displays the authentication menu, allowing the
     *    patient to register, log in or exit.
     * 5. After successful authentication, displays the patient menu to
     *    send symptoms, acquire signals or disconnect.
     * 6. To send symptoms, asks the patient about each symptom and sends
     *    the information to the server.
     * 7. To send signals, notifies the server that acquisition is starting
     *    and launches a separate thread to acquire and transmit blocks
     *    of 500 samples from BITalino.
     * 8. When the patient presses ENTER, stops the acquisition thread and
     *    notifies the server that acquisition has finished, indicating
     *    whether an acquisition error occurred.
     * 9. If a communication error occurs during authentication or a patient
     *    operation, attempts to disconnect, resets the session state and
     *    returns to the connection menu for manual reconnection.
     * 10. When the application terminates, attempts to disconnect from
     *     the server and closes the Scanner.
     *
     * @param args command line arguments (not used)
     */
    public static void main(String[] args) {

        //System.out.println("Character encoding: " + java.nio.charset.Charset.defaultCharset()); This was used to confirm it is using UTF-8 fo the character encoding

        Scanner scanner = new Scanner(System.in);
        PatientClient client = new PatientClient();

        String currentUsername = null;
        boolean connected = false;

        boolean running = true;
        boolean loggedIn = false;

        try {

            while (running) {

                if(!connected){

                    System.out.println("\n===== CONNECTION MENU =====");
                    System.out.println("1. Connect");
                    System.out.println("0. Exit");
                    System.out.print("Select an option: ");

                    String connectionOption = scanner.nextLine();

                    if (connectionOption.equals("0")) {
                        running = false;
                        continue;
                    }

                    if (!connectionOption.equals("1")) {
                        System.out.println("Invalid option. Try again.");
                        continue;
                    }

                    try {
                        client.connect("localhost", 8080);
                        connected = true;
                        loggedIn = false;
                        currentUsername = null;

                        System.out.println("Connected to hospital server.");

                    } catch (PatientClientException ex) {
                        System.err.println(
                                "Connection failed: hospital server unavailable."
                        );
                    }

                    continue;
                }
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
                                String username = scanner.nextLine().strip();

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
                                String username = scanner.nextLine().strip();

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
                        System.err.println(
                                "Connection interrupted: hospital server unavailable."
                        );

                        try {
                            client.disconnect(null);
                        } catch (PatientClientException e) {
                            System.err.println(
                                    "Error closing connection: " + e.getMessage()
                            );
                        }

                        connected = false;
                        loggedIn = false;
                        currentUsername = null;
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
                        System.err.println(
                                "Connection interrupted: hospital server unavailable."
                        );

                        try {
                            client.disconnect(null);
                        } catch (PatientClientException e) {
                            System.err.println(
                                    "Error closing connection: " + e.getMessage()
                            );
                        }

                        connected = false;
                        loggedIn = false;
                        currentUsername = null;

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        running = false;
                    }
                }
            }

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
    /**
     * Asks a yes/no question on the console and keeps asking until the user answers y or n.
     *
     * Steps followed by the method:
     * 1. Prints the question.
     * 2. Reads the answer of the user.
     * 3. Returns true if the answer is y and false if the answer is n (upper or lower case).
     * 4. If the answer is not valid, prints a message and asks again.
     *
     * @param scanner  scanner used to read the answer of the user
     * @param question question to show to the user
     * @return true if the user answers y, false if the user answers n
     */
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
    /**
     * Checks that the username and the password are valid before sending them to the server.
     * Neither can be empty and they cannot contain the character "|", because it is the
     * separator used in the protocol messages.
     *
     * Steps followed by the method:
     * 1. Checks that the username is not empty.
     * 2. Checks that the password is not empty.
     * 3. Checks that neither of them contains the character "|".
     * 4. Returns null if everything is correct.
     *
     * @param username username to check
     * @param password password to check
     * @return an error message if the credentials are not valid, or null if they are valid
     */
    static String validateCredentials(String username, String password) {
        if (username.isBlank()) {
            return "Username cannot be empty";
        }

        if (password.isEmpty()) {
            return "Password cannot be empty";
        }

        if (username.contains("|") || password.contains("|")) {
            return "Username and password cannot contain the character: |";
        }

        if (username.chars().anyMatch(Character::isISOControl)
                || password.chars().anyMatch(Character::isISOControl)) {
            return "Credentials cannot contain control characters";
        }

        return null;
    }

}