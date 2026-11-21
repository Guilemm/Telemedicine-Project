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

    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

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


