package patient;

import patient.bitalino.BitalinoManager;
import patient.network.PatientClient;
import patient.network.PatientClientException;
import patient.symptoms.Symptoms;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Locale;


public class PatientGUI extends JFrame {

    private final PatientClient client = new PatientClient();
    private boolean connected = false;
    private String currentUsername = null;

    // Signal acquisition state
    private final AtomicBoolean acquiring = new AtomicBoolean(false);
    private final AtomicBoolean acquisitionError = new AtomicBoolean(false);
    private Thread acquisitionThread;

    // Prevents multiple connection loss notifications
    private final AtomicBoolean connectionLostHandled = new AtomicBoolean(false);

    // Navigation layout
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel mainPanel = new JPanel(cardLayout);

    // Auth components
    private JTextField ipField;
    private JTextField portField;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JButton loginButton;
    private JButton registerButton;

    // Patient menu components
    private JLabel welcomeLabel;
    private JCheckBox sleepinessCheck;
    private JCheckBox headacheCheck;
    private JCheckBox awakeningsCheck;
    private JCheckBox nonRestorativeCheck;
    private JButton sendSymptomsButton;

    private JTextField bitalinoPortField;
    private JButton startSignalsButton;
    private JButton stopSignalsButton;
    private JLabel signalStatusLabel;
    private JButton disconnectButton;

    // Waveform graphs
    private SignalGraphPanel ecgGraph;
    private SignalGraphPanel emgGraph;

    // Log console
    private JTextArea logArea;
    /**
     * Creates the graphical interface of the patient client. It configures the window, builds
     * the authentication screen, the patient menu screen and the log panel, and shows the
     * authentication screen.
     *
     * Steps followed by the constructor:
     * 1. Sets the title, the size and the position of the window.
     * 2. Sets that the window is not closed automatically, so the client can disconnect first.
     * 3. Builds the authentication screen and the patient menu screen.
     * 4. Adds the screens and the log panel to the window.
     * 5. Adds a listener that disconnects safely when the window is closed.
     * 6. Shows the authentication screen.
     */
    public PatientGUI() {
        setTitle("Telemedicine System - Patient Client");
        setSize(680, 740);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Build screens
        mainPanel.add(buildAuthPanel(), "AUTH");
        mainPanel.add(buildPatientMenuPanel(), "MENU");

        add(mainPanel, BorderLayout.CENTER);
        add(buildLogPanel(), BorderLayout.SOUTH);

        // Safe disconnect when closing the window
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleExit();
            }
        });

        cardLayout.show(mainPanel, "AUTH");
    }
    /**
     * Builds the authentication screen of the patient client. It contains the fields to enter
     * the server IP and port, the username and the password, and the buttons to log in and
     * to register.
     *
     * Steps followed by the method:
     * 1. Creates the panel with a grid layout.
     * 2. Adds the title of the application.
     * 3. Adds the fields for the server IP, the server port, the username and the password.
     * 4. Adds the Login and Register buttons.
     * 5. Links the buttons to the authentication handler.
     *
     * @return the panel with the authentication screen
     */
    private JPanel buildAuthPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(20, 30, 20, 30));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("TELEMEDICINE SYSTEM", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 0, 20, 0);
        panel.add(title, gbc);

        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 6, 6, 6);

        // Server IP
        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Server IP:"), gbc);
        ipField = new JTextField("localhost", 18);
        gbc.gridx = 1;
        panel.add(ipField, gbc);

        // Server Port
        gbc.gridx = 0; gbc.gridy = 2;
        panel.add(new JLabel("Server Port:"), gbc);
        portField = new JTextField("8080", 18);
        gbc.gridx = 1;
        panel.add(portField, gbc);

        // Username
        gbc.gridx = 0; gbc.gridy = 3;
        panel.add(new JLabel("Username:"), gbc);
        usernameField = new JTextField(18);
        gbc.gridx = 1;
        panel.add(usernameField, gbc);

        // Password
        gbc.gridx = 0; gbc.gridy = 4;
        panel.add(new JLabel("Password:"), gbc);
        passwordField = new JPasswordField(18);
        gbc.gridx = 1;
        panel.add(passwordField, gbc);

        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
        loginButton = new JButton("Login");
        registerButton = new JButton("Register");
        buttonPanel.add(loginButton);
        buttonPanel.add(registerButton);

        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        panel.add(buttonPanel, gbc);

        loginButton.addActionListener(e -> handleAuth(false));
        registerButton.addActionListener(e -> handleAuth(true));

        return panel;
    }
    /**
     * Builds the main screen of the patient, shown after logging in. It contains a header with
     * the welcome message and the disconnect button, the section to send the symptoms and the
     * section to acquire and send the physiological signals with their live graphs.
     *
     * Steps followed by the method:
     * 1. Creates the container panel.
     * 2. Builds the header with the welcome message and the Disconnect button.
     * 3. Builds the symptoms section with the four checkboxes and the Send Symptoms button.
     * 4. Builds the signals section with the port field, the Start and Stop Acquisition buttons,
     *    the status label and the ECG and EMG graphs.
     * 5. Links each button to its handler.
     * 6. Adds both sections to the container and returns it.
     *
     * @return the panel with the main screen of the patient
     */
    private JPanel buildPatientMenuPanel() {
        JPanel container = new JPanel(new BorderLayout(10, 10));
        container.setBorder(new EmptyBorder(12, 18, 8, 18));

        // Top header
        JPanel headerPanel = new JPanel(new BorderLayout());
        welcomeLabel = new JLabel("Welcome, Patient");
        welcomeLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        disconnectButton = new JButton("Disconnect");
        disconnectButton.addActionListener(e -> handleDisconnect());
        headerPanel.add(welcomeLabel, BorderLayout.WEST);
        headerPanel.add(disconnectButton, BorderLayout.EAST);
        container.add(headerPanel, BorderLayout.NORTH);

        // Center content: Symptoms + Signals + Waveforms
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));

        // 1. Symptoms section (2x2 grid + button so it stays compact)
        JPanel symptomsPanel = new JPanel(new BorderLayout(5, 5));
        symptomsPanel.setBorder(BorderFactory.createTitledBorder("1. Daily Symptoms"));

        JPanel checksGrid = new JPanel(new GridLayout(2, 2, 8, 4));
        sleepinessCheck = new JCheckBox("Daytime sleepiness");
        headacheCheck = new JCheckBox("Morning headache");
        awakeningsCheck = new JCheckBox("Nighttime awakenings");
        nonRestorativeCheck = new JCheckBox("Non-restorative sleep");

        checksGrid.add(sleepinessCheck);
        checksGrid.add(headacheCheck);
        checksGrid.add(awakeningsCheck);
        checksGrid.add(nonRestorativeCheck);

        sendSymptomsButton = new JButton("Send Symptoms");
        sendSymptomsButton.addActionListener(e -> handleSendSymptoms());

        symptomsPanel.add(checksGrid, BorderLayout.CENTER);
        symptomsPanel.add(sendSymptomsButton, BorderLayout.SOUTH);

        // 2. Signals controls + live waveform panels
        JPanel signalsPanel = new JPanel(new BorderLayout(8, 8));
        signalsPanel.setBorder(BorderFactory.createTitledBorder("2. Physiological Signals (BITalino)"));

        JPanel controlsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        controlsRow.add(new JLabel("Port:"));
        bitalinoPortField = new JTextField("COM4", 8);
        controlsRow.add(bitalinoPortField);

        startSignalsButton = new JButton("Start Acquisition");
        stopSignalsButton = new JButton("Stop Acquisition");
        stopSignalsButton.setEnabled(false);

        startSignalsButton.addActionListener(e -> handleStartSignals());
        stopSignalsButton.addActionListener(e -> handleStopSignals());

        controlsRow.add(startSignalsButton);
        controlsRow.add(stopSignalsButton);

        signalStatusLabel = new JLabel("Status: Idle");
        controlsRow.add(signalStatusLabel);

        // Graphs container (ECG on top, EMG below)
        JPanel graphsPanel = new JPanel(new GridLayout(2, 1, 6, 6));
        ecgGraph = new SignalGraphPanel("ECG Signal", new Color(0, 120, 215));
        emgGraph = new SignalGraphPanel("EMG Signal", new Color(0, 150, 80));
        graphsPanel.add(ecgGraph);
        graphsPanel.add(emgGraph);

        signalsPanel.add(controlsRow, BorderLayout.NORTH);
        signalsPanel.add(graphsPanel, BorderLayout.CENTER);

        centerPanel.add(symptomsPanel);
        centerPanel.add(Box.createVerticalStrut(8));
        centerPanel.add(signalsPanel);

        container.add(centerPanel, BorderLayout.CENTER);
        return container;
    }
    /**
     * Builds the activity log panel shown at the bottom of the window. It contains a text area,
     * that cannot be edited by the user, where the messages of the application are shown, with
     * a scroll bar.
     *
     * Steps followed by the method:
     * 1. Creates the panel with the title "Activity Log".
     * 2. Creates the text area and makes it read-only.
     * 3. Adds the text area to a scroll pane.
     * 4. Adds the scroll pane to the panel and returns it.
     *
     * @return the panel with the activity log
     */
    private JPanel buildLogPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Activity Log"));

        logArea = new JTextArea(6, 40);
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        JScrollPane scrollPane = new JScrollPane(logArea);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }
    /**
     * Adds a message to the activity log of the window and scrolls to the last message.
     * The update is done in the Swing event thread, so it can be called safely from any thread.
     *
     * @param message message to show in the activity log
     */
    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
    /**
     * Makes sure that the client is connected to the server. If it is not connected, it reads the
     * IP and the port from the fields of the window, connects to the server and writes a message
     * in the activity log. If it is already connected, it does nothing.
     *
     * Steps followed by the method:
     * 1. Checks if the client is already connected.
     * 2. Reads the IP and the port from the fields of the window.
     * 3. Checks that the port is a valid number.
     * 4. Connects to the server.
     * 5. Marks the client as connected and writes a message in the log.
     *
     * @throws PatientClientException if the port is not a valid number or the connection to the server fails
     */
    private void ensureConnected() throws PatientClientException {
        if (!connected) {
            String ip = ipField.getText().trim();
            int port;
            try {
                port = Integer.parseInt(portField.getText().trim());
            } catch (NumberFormatException e) {
                throw new PatientClientException("Invalid port number.", e);
            }
            client.connect(ip, port);
            connected = true;
            log("Connected to server at " + ip + ":" + port);
        }
    }
    /**
     * Handles patient registration and login through the authentication screen.
     * It validates the credentials, establishes a connection if necessary and
     * authenticates the patient. Communication is performed in a background
     * thread to prevent the graphical interface from freezing.
     *
     * This method also supports manual reconnection after a connection loss.
     * Once a new connection is established, the connection loss notification
     * flag is reset so future interruptions can be handled.
     *
     * Steps followed by the method:
     * 1. Reads the username and password from the authentication fields.
     * 2. Validates the credentials and displays a warning if they are invalid.
     * 3. Temporarily disables the Login and Register buttons.
     * 4. Starts a background thread and connects to the server if necessary.
     * 5. Resets the connection loss notification flag after connecting.
     * 6. Registers the patient if registration was requested.
     * 7. Attempts to log in using the provided credentials.
     * 8. Displays the patient menu if authentication succeeds.
     * 9. Shows an error message if registration or login fails.
     * 10. If a PatientClientException occurs, calls handleConnectionLost().
     * 11. Re-enables the authentication buttons when the operation finishes.
     *
     * @param isRegister true to register and then log in, false to only log in
     */
    private void handleAuth(boolean isRegister) {
        String username = usernameField.getText().strip();
        String password = new String(passwordField.getPassword());

        String validationError = PatientApp.validateCredentials(username, password);
        if (validationError != null) {
            JOptionPane.showMessageDialog(this, validationError, "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setAuthButtonsEnabled(false);

        new Thread(() -> {
            try {
                ensureConnected();
                connectionLostHandled.set(false);

                if (isRegister) {
                    boolean registered = client.register(username, password);
                    log(registered ? "Registration successful." : "Registration failed.");
                    if (!registered) {
                        SwingUtilities.invokeLater(() ->
                                JOptionPane.showMessageDialog(this, "Registration failed (username may already exist).",
                                        "Error", JOptionPane.ERROR_MESSAGE));
                        return;
                    }
                }

                boolean loggedIn = client.login(username, password);
                if (loggedIn) {
                    currentUsername = username;
                    log("Login successful as: " + currentUsername);
                    SwingUtilities.invokeLater(() -> {
                        welcomeLabel.setText("Welcome, " + currentUsername);
                        cardLayout.show(mainPanel, "MENU");
                    });
                } else {
                    log("Invalid credentials.");
                    SwingUtilities.invokeLater(() ->
                            JOptionPane.showMessageDialog(this, "Invalid credentials.", "Login Failed", JOptionPane.ERROR_MESSAGE));
                }

            } catch (PatientClientException ex) {
                log("Connection error: " + ex.getMessage());
                handleConnectionLost();

            } finally {
                SwingUtilities.invokeLater(() -> setAuthButtonsEnabled(true));
            }
        }).start();
    }


    /**
     * Handles the submission of the patient's daily symptoms to the hospital server.
     * It collects the selected symptoms and sends them through PatientClient
     * using a background thread to keep the graphical interface responsive.
     *
     * If a communication exception occurs, the connection loss handler is called
     * to notify the patient and return to the authentication screen.
     *
     * Steps followed by the method:
     * 1. Reads the four symptom checkboxes.
     * 2. Creates a Symptoms object containing the selected values.
     * 3. Temporarily disables the Send Symptoms button.
     * 4. Starts a background thread to send the symptoms to the server.
     * 5. Displays a confirmation if the symptoms are stored successfully.
     * 6. Displays an error message if the server rejects the operation.
     * 7. If a PatientClientException occurs, calls handleConnectionLost().
     * 8. Re-enables the Send Symptoms button when the operation finishes.
     */

    private void handleSendSymptoms() {
        Symptoms symptoms = new Symptoms(
                sleepinessCheck.isSelected(),
                headacheCheck.isSelected(),
                awakeningsCheck.isSelected(),
                nonRestorativeCheck.isSelected()
        );

        sendSymptomsButton.setEnabled(false);

        new Thread(() -> {
            try {
                boolean ok = client.sendSymptoms(symptoms, currentUsername);
                if (ok) {
                    log("Symptoms successfully stored on the server.");
                    SwingUtilities.invokeLater(() ->
                            JOptionPane.showMessageDialog(this, "Symptoms saved successfully!", "Success", JOptionPane.INFORMATION_MESSAGE));
                } else {
                    log("Failed to store symptoms on the server.");
                    SwingUtilities.invokeLater(() ->
                            JOptionPane.showMessageDialog(this, "Failed to store symptoms.", "Error", JOptionPane.ERROR_MESSAGE));
                }
            } catch (PatientClientException ex) {
                log("Error sending symptoms: " + ex.getMessage());
                handleConnectionLost();

            } finally {
                SwingUtilities.invokeLater(() -> sendSymptomsButton.setEnabled(true));
            }
        }).start();
    }

    /**
     * Handles the start of physiological signal acquisition using the BITalino device.
     * It first notifies the hospital server that a new acquisition is starting.
     * If the server accepts the request, a separate thread acquires ECG and EMG
     * samples, sends them to the server and updates the live waveform graphs.
     *
     * If the initial communication with the server fails, the connection loss
     * handler is called to notify the patient and allow manual reconnection.
     * Errors occurring inside the acquisition thread are recorded separately.
     *
     * Steps followed by the method:
     * 1. Reads the configured BITalino port.
     * 2. Disables the relevant buttons and sets the acquisition status to Starting.
     * 3. Clears the ECG and EMG graphs.
     * 4. Sends SIGNAL_START to the server in a background thread.
     * 5. Checks whether the server responds with SIGNAL_START_OK.
     * 6. If the request is rejected, restores the buttons and stops.
     * 7. Marks the acquisition as active and enables the Stop Acquisition button.
     * 8. Creates a separate thread to start BITalino streaming.
     * 9. Continuously acquires blocks of 500 samples and sends them to the server.
     * 10. Updates the ECG and EMG graphs with the acquired samples.
     * 11. If an acquisition error occurs, records it and stops BITalino streaming.
     * 12. If the initial server communication fails, calls handleConnectionLost().
     */
    private void handleStartSignals() {
        String bitalinoPort = bitalinoPortField.getText().trim();

        startSignalsButton.setEnabled(false);
        sendSymptomsButton.setEnabled(false);
        disconnectButton.setEnabled(false);
        signalStatusLabel.setText("Status: Starting...");
        ecgGraph.clear();
        emgGraph.clear();

        new Thread(() -> {
            try {
                String response = client.sendSignalStart(currentUsername);
                log("Server: " + response);

                if (!"SIGNAL_START_OK".equals(response)) {
                    SwingUtilities.invokeLater(() -> {
                        signalStatusLabel.setText("Status: Failed to start");
                        startSignalsButton.setEnabled(true);
                        sendSymptomsButton.setEnabled(true);
                        disconnectButton.setEnabled(true);
                    });
                    return;
                }

                acquiring.set(true);
                acquisitionError.set(false);

                SwingUtilities.invokeLater(() -> {
                    stopSignalsButton.setEnabled(true);
                    signalStatusLabel.setText("Status: Acquiring...");
                });

                BitalinoManager manager = new BitalinoManager();
                String usernameToUse = currentUsername;

                acquisitionThread = new Thread(() -> {
                    try {
                        manager.startStreaming(
                                bitalinoPort.isEmpty() ? null : bitalinoPort, 100);
                        log("BITalino streaming started using " +
                                (bitalinoPort.isEmpty() ? "automatic port detection" : bitalinoPort));
                        while (acquiring.get()) {
                            double[][] signals = manager.streamSignals(500);
                            client.sendSignals(usernameToUse, signals[0], signals[1]);

                            // Update live waveform graphs
                            ecgGraph.updateData(signals[0]);
                            emgGraph.updateData(signals[1]);

                            log("Sent block of " + signals[0].length + " ECG/EMG samples.");
                        }
                    } catch (Throwable e) {
                        acquisitionError.set(true);
                        log("Acquisition error: " + e.getMessage());
                    } finally {
                        try {
                            manager.stopStreaming();
                        } catch (Exception e) {
                            log("Error stopping BITalino: " + e.getMessage());
                        }
                    }
                });

                acquisitionThread.start();

            } catch (PatientClientException ex) {
                log("Error starting signals: " + ex.getMessage());

                SwingUtilities.invokeLater(() -> {
                    signalStatusLabel.setText("Status: Connection lost");
                    startSignalsButton.setEnabled(true);
                    sendSymptomsButton.setEnabled(true);
                    disconnectButton.setEnabled(true);
                });

                handleConnectionLost();
            }
        }).start();
    }

    /**
     * Handles the termination of an ongoing physiological signal acquisition.
     * It stops the acquisition loop, waits for the acquisition thread to finish
     * and notifies the hospital server that the acquisition has ended.
     *
     * If an acquisition error was previously detected, SIGNAL_END_ERROR is sent
     * instead of SIGNAL_END. If communication with the server fails, the connection
     * loss handler is called to allow the patient to reconnect manually.
     *
     * Steps followed by the method:
     * 1. Disables the Stop Acquisition button and updates the status to Stopping.
     * 2. Sets the acquisition flag to false.
     * 3. Starts a background thread to complete the stopping procedure.
     * 4. Waits for the acquisition thread to finish using join().
     * 5. Sends SIGNAL_END_ERROR if an acquisition error occurred.
     * 6. Otherwise, sends SIGNAL_END to the server.
     * 7. Writes the server response in the activity log.
     * 8. If a PatientClientException occurs, calls handleConnectionLost().
     * 9. If the waiting thread is interrupted, restores its interruption status.
     * 10. Restores the acquisition controls and sets the status to Idle.
     */
    private void handleStopSignals() {
        stopSignalsButton.setEnabled(false);
        signalStatusLabel.setText("Status: Stopping...");
        acquiring.set(false);

        new Thread(() -> {
            try {
                if (acquisitionThread != null) {
                    acquisitionThread.join();
                }

                String response;
                if (acquisitionError.get()) {
                    response = client.sendSignalEndError(currentUsername);
                } else {
                    response = client.sendSignalEnd(currentUsername);
                }
                log("Server: " + response);

            } catch (PatientClientException ex) {

                log("Error stopping acquisition: " + ex.getMessage());

                handleConnectionLost();

            } catch (InterruptedException ex) {

                Thread.currentThread().interrupt();
                log("Acquisition stopping interrupted.");

            } finally {
                SwingUtilities.invokeLater(() -> {
                    signalStatusLabel.setText("Status: Idle");
                    startSignalsButton.setEnabled(true);
                    sendSymptomsButton.setEnabled(true);
                    disconnectButton.setEnabled(true);
                });
            }
        }).start();
    }

    /**
     * Handles a detected interruption of the connection to the hospital server.
     * It displays a warning message, stops the acquisition loop if it is active
     * and initiates the disconnection procedure without closing the application.
     *
     * An AtomicBoolean prevents multiple connection loss notifications from
     * being displayed simultaneously. After acknowledging the warning, the
     * patient is returned to the authentication screen, where a new connection
     * can be established manually when the server becomes available.
     *
     * Steps followed by the method:
     * 1. Checks whether a connection loss is already being handled.
     * 2. Returns immediately if another notification is already in progress.
     * 3. Sets the acquisition flag to false to request termination of the loop.
     * 4. Records the connection interruption in the activity log.
     * 5. Schedules a warning dialog on the Swing event dispatch thread.
     * 6. Displays the connection loss message to the patient.
     * 7. Calls handleDisconnect() after the patient acknowledges the warning.
     */
    private void handleConnectionLost() {

        if (!connectionLostHandled.compareAndSet(false, true)) {
            return;
        }

        acquiring.set(false);

        log("Connection interrupted: hospital server unavailable.");

        SwingUtilities.invokeLater(() -> {

            JOptionPane.showMessageDialog(
                    this,
                    "Connection interrupted.\n" +
                            "The hospital server is unavailable.\n" +
                            "Please reconnect when the server is running.",
                    "Connection Lost",
                    JOptionPane.WARNING_MESSAGE
            );

            handleDisconnect();
        });
    }



    /**
     * Handles patient disconnection from the hospital server.
     * It attempts to close the current connection, clears the patient session
     * information and returns the interface to the authentication screen.
     *
     * This method is used both when the patient presses the Disconnect button
     * and when handleConnectionLost() is called after a connection interruption.
     * The disconnection is performed in a background thread to avoid freezing
     * the graphical interface.
     *
     * Steps followed by the method:
     * 1. Starts a background thread to perform the disconnection.
     * 2. Calls PatientClient.disconnect() if the client is marked as connected.
     * 3. Records any disconnection error in the activity log.
     * 4. Resets the connection state and clears the current username.
     * 5. Clears the authentication fields and symptom selections.
     * 6. Resets the acquisition status and clears the ECG and EMG graphs.
     * 7. Returns to the authentication screen without closing the application.
     *
     * After disconnection, the patient can establish a new connection by
     * entering their credentials and pressing Login.
     */
    private void handleDisconnect() {
        new Thread(() -> {
            try {
                if (connected) {
                    client.disconnect(currentUsername);
                }
            } catch (PatientClientException ex) {
                log("Disconnect error: " + ex.getMessage());
            } finally {
                connected = false;
                currentUsername = null;
                log("Disconnected from server.");
                SwingUtilities.invokeLater(() -> {
                    usernameField.setText("");
                    passwordField.setText("");
                    sleepinessCheck.setSelected(false);
                    headacheCheck.setSelected(false);
                    awakeningsCheck.setSelected(false);
                    nonRestorativeCheck.setSelected(false);
                    signalStatusLabel.setText("Status: Idle");
                    ecgGraph.clear();
                    emgGraph.clear();
                    cardLayout.show(mainPanel, "AUTH");
                });
            }
        }).start();
    }
    /**
     * Handles the closing of the window. If the acquisition of signals is active, it shows a
     * warning and does not close. Otherwise, it disconnects from the server, if the client is
     * connected, and ends the application.
     *
     * Steps followed by the method:
     * 1. Checks if the acquisition is active and, if so, shows a warning and stops.
     * 2. In a separate thread, disconnects from the server if the client is connected.
     * 3. Ends the application, even if the disconnection fails.
     */
    private void handleExit() {
        if (acquiring.get()) {
            JOptionPane.showMessageDialog(this, "Please stop signal acquisition before closing.",
                    "Acquisition Active", JOptionPane.WARNING_MESSAGE);
            return;
        }
        new Thread(() -> {
            try {
                if (connected) {
                    client.disconnect(currentUsername);
                }
            } catch (PatientClientException ignored) {
            } finally {
                System.exit(0);
            }
        }).start();
    }
    /**
     * Enables or disables the Login and Register buttons.
     *
     * @param enabled true to enable the buttons, false to disable them
     */
    private void setAuthButtonsEnabled(boolean enabled) {
        loginButton.setEnabled(enabled);
        registerButton.setEnabled(enabled);
    }

    /**
     * Lightweight Swing panel that plots a physiological waveform in real time.
     */
    private static class SignalGraphPanel extends JPanel {
        private final String title;
        private final Color lineColor;
        private double[] samples = new double[0];

        public SignalGraphPanel(String title, Color lineColor) {
            this.title = title;
            this.lineColor = lineColor;
            setPreferredSize(new Dimension(560, 120));
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        }

        public void updateData(double[] newSamples) {
            if (newSamples == null) return;
            this.samples = newSamples.clone();
            SwingUtilities.invokeLater(this::repaint);
        }

        public void clear() {
            this.samples = new double[0];
            SwingUtilities.invokeLater(this::repaint);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();

            // Subtle horizontal midline
            g2.setColor(new Color(235, 235, 235));
            g2.drawLine(0, height / 2, width, height / 2);

            // Title label
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.drawString(title, 8, 15);

            if (samples.length < 2) {
                g2.setColor(Color.GRAY);
                g2.setFont(new Font("SansSerif", Font.ITALIC, 11));
                g2.drawString("Waiting for signal data...", 8, height / 2 - 4);
                return;
            }

            // Find min and max for auto-scaling
            double min = samples[0];
            double max = samples[0];
            for (double v : samples) {
                if (v < min) min = v;
                if (v > max) max = v;
            }
            double range = max - min;
            if (range == 0) range = 1.0;

            int topPad = 22;
            int bottomPad = 10;
            int plotHeight = height - topPad - bottomPad;

            g2.setColor(lineColor);
            g2.setStroke(new BasicStroke(1.5f));

            double xStep = (double) width / (samples.length - 1);
            for (int i = 0; i < samples.length - 1; i++) {
                int x1 = (int) (i * xStep);
                int x2 = (int) ((i + 1) * xStep);
                int y1 = topPad + (int) ((1.0 - (samples[i] - min) / range) * plotHeight);
                int y2 = topPad + (int) ((1.0 - (samples[i + 1] - min) / range) * plotHeight);
                g2.drawLine(x1, y1, x2, y2);
            }
        }
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.ENGLISH);
        SwingUtilities.invokeLater(() -> {
            PatientGUI gui = new PatientGUI(); // o ServerGUI en el archivo del servidor
            gui.setVisible(true);
        });
    }

}


