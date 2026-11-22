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
     * Handles the Login and Register buttons. It validates the credentials, connects to the
     * server and registers (if requested) and logs in the user. If the login is successful, it
     * shows the patient menu. The communication with the server is done in a separate thread
     * so the window does not freeze.
     *
     * Steps followed by the method:
     * 1. Reads the username and the password from the fields of the window.
     * 2. Validates the credentials and shows a warning if they are not valid.
     * 3. Disables the authentication buttons.
     * 4. In a separate thread, connects to the server if it is not connected yet.
     * 5. If it is a registration, registers the user and stops if the registration fails.
     * 6. Logs in the user. If it succeeds, shows the patient menu; if not, shows an error message.
     * 7. If there is a communication error, writes it in the log, marks the client as not
     *    connected and shows an error message.
     * 8. Enables the authentication buttons again.
     *
     * @param isRegister true if the user wants to register (and then log in), false to only log in
     */
    private void handleAuth(boolean isRegister) {
        String username = usernameField.getText();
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
                log("Error: " + ex.getMessage());
                connected = false;
                SwingUtilities.invokeLater(() ->
                        JOptionPane.showMessageDialog(this, ex.getMessage(), "Connection Error", JOptionPane.ERROR_MESSAGE));
            } finally {
                SwingUtilities.invokeLater(() -> setAuthButtonsEnabled(true));
            }
        }).start();
    }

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
                SwingUtilities.invokeLater(() ->
                        JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
            } finally {
                SwingUtilities.invokeLater(() -> sendSymptomsButton.setEnabled(true));
            }
        }).start();
    }
    /**
     * Handles the Start Acquisition button. It tells the server that the transmission of signals
     * starts and then launches a thread that acquires blocks of samples from the BITalino, sends
     * them to the server and shows them in the live graphs, until the acquisition is stopped.
     *
     * Steps followed by the method:
     * 1. Reads the port of the BITalino from the field of the window.
     * 2. Disables the buttons, sets the status to starting and clears the graphs.
     * 3. In a separate thread, tells the server that the signals transmission starts.
     * 4. If the server does not answer SIGNAL_START_OK, enables the buttons again and stops.
     * 5. Marks the acquisition as started and enables the Stop Acquisition button.
     * 6. In another thread, connects to the BITalino and, while the acquisition is active,
     *    reads blocks of 500 samples, sends them to the server and updates the ECG and EMG graphs.
     * 7. If there is an error in the acquisition, it marks it and writes it in the log. In any
     *    case, it stops the BITalino at the end.
     * 8. If there is an error communicating with the server at the beginning, writes it in the
     *    log and enables the buttons again.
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
                        manager.startStreaming(bitalinoPort, 100);
                        log("BITalino streaming started on " + bitalinoPort);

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
                    signalStatusLabel.setText("Status: Error");
                    startSignalsButton.setEnabled(true);
                    sendSymptomsButton.setEnabled(true);
                    disconnectButton.setEnabled(true);
                });
            }
        }).start();
    }
    /**
     * Handles the Stop Acquisition button. It stops the acquisition of signals, waits for the
     * acquisition thread to finish and tells the server that the transmission has ended, or that
     * it has ended with an error if the acquisition failed. The communication with the server is
     * done in a separate thread so the window does not freeze.
     *
     * Steps followed by the method:
     * 1. Disables the Stop Acquisition button and sets the status to stopping.
     * 2. Marks the acquisition as stopped, so the acquisition thread leaves its loop.
     * 3. In a separate thread, waits for the acquisition thread to finish.
     * 4. Tells the server that the transmission has ended, or ended with an error if the
     *    acquisition failed, and writes the answer in the log.
     * 5. If there is an error, writes it in the log.
     * 6. Sets the status to idle and enables the buttons again.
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

            } catch (Exception ex) {
                log("Error stopping acquisition: " + ex.getMessage());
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
     * Handles the Disconnect button. It disconnects the client from the server, clears the data
     * of the window and shows the authentication screen again. The disconnection is done in a
     * separate thread so the window does not freeze.
     *
     * Steps followed by the method:
     * 1. In a separate thread, disconnects from the server if the client is connected.
     * 2. If there is an error disconnecting, writes it in the log.
     * 3. Marks the client as not connected, removes the current user and writes a message in the log.
     * 4. Clears the username and password fields, the symptom checkboxes, the status label and the graphs.
     * 5. Shows the authentication screen.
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


