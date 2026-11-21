package server;

import server.database.DatabaseManager;
import server.network.PatientHandler;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

public class ServerGUI extends JFrame {

    private static final int PORT = 8080;
    private static final String ADMIN_PASSWORD = System.getenv("TELEMEDICINE_ADMIN_PASSWORD");

    private volatile boolean running = false;
    private ServerSocket serverSocket;

    private JLabel statusLabel;
    private JLabel clientsLabel;
    private JButton startButton;
    private JButton shutdownButton;
    private JTextArea logArea;
    private Timer refreshTimer;

    public ServerGUI() {
        setTitle("Telemedicine System - Hospital Server");
        setSize(580, 440);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Top panel: Status + Controls
        JPanel topPanel = new JPanel(new BorderLayout(10, 10));
        topPanel.setBorder(new EmptyBorder(15, 15, 5, 15));

        JPanel infoPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        statusLabel = new JLabel("Status: Stopped");
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        statusLabel.setForeground(new Color(180, 40, 40));

        clientsLabel = new JLabel("Active Patients: 0");
        clientsLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));

        infoPanel.add(statusLabel);
        infoPanel.add(clientsLabel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        startButton = new JButton("Start Server");
        shutdownButton = new JButton("Shutdown Server");
        shutdownButton.setEnabled(false);

        startButton.addActionListener(e -> startServer());
        shutdownButton.addActionListener(e -> requestShutdown());

        buttonPanel.add(startButton);
        buttonPanel.add(shutdownButton);

        topPanel.add(infoPanel, BorderLayout.WEST);
        topPanel.add(buttonPanel, BorderLayout.EAST);

        // Center panel: Server log
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder("Server Activity Log"));

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);

        add(topPanel, BorderLayout.NORTH);
        add(logPanel, BorderLayout.CENTER);

        // Refresh active patients counter every 500 ms
        refreshTimer = new Timer(500, e ->
                clientsLabel.setText("Active Patients: " + HospitalServer.activeClients.get())
        );
        refreshTimer.start();

        // Safe close with window X button
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (running) {
                    requestShutdown();
                } else {
                    refreshTimer.stop();
                    System.exit(0);
                }
            }
        });

        // Capture System.out and System.err from PatientHandler into the GUI log
        redirectSystemStreams();
    }

    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void redirectSystemStreams() {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;

        System.setOut(new PrintStream(createGuiOutputStream(originalOut), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(createGuiOutputStream(originalErr), true, StandardCharsets.UTF_8));
    }

    private OutputStream createGuiOutputStream(PrintStream original) {
        return new OutputStream() {
            private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                original.write(b);
                if (b == '\n') {
                    String line = buffer.toString(StandardCharsets.UTF_8);
                    buffer.reset();
                    log(line);
                } else if (b != '\r') {
                    buffer.write(b);
                }
            }
        };
    }

    private void startServer() {
        // 1. Initialize database
        try {
            DatabaseManager.createTables();
            log("Database initialized successfully.");
        } catch (SQLException e) {
            log("Error initializing database: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "Error initializing database: " + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 2. Check admin password environment variable
        if (ADMIN_PASSWORD == null || ADMIN_PASSWORD.isBlank()) {
            String msg = "ERROR: TELEMEDICINE_ADMIN_PASSWORD environment variable is not configured.";
            log(msg);
            JOptionPane.showMessageDialog(this, msg, "Configuration Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        startButton.setEnabled(false);
        shutdownButton.setEnabled(true);
        running = true;

        statusLabel.setText("Status: Running on port " + PORT);
        statusLabel.setForeground(new Color(0, 140, 60));

        // 3. Accept clients in a background thread
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                log("Server started on port " + PORT + ". Waiting for patients...");

                while (running) {
                    Socket patientSocket = serverSocket.accept();
                    HospitalServer.activeClients.incrementAndGet();
                    log("Patient connected from " + patientSocket.getInetAddress());

                    PatientHandler handler = new PatientHandler(patientSocket);
                    new Thread(handler).start();
                }

            } catch (SocketException e) {
                if (!running) {
                    log("Server has been turned off.");
                } else {
                    log("Server network error: " + e.getMessage());
                }
            } catch (IOException e) {
                log("Server error: " + e.getMessage());
            } finally {
                running = false;
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Status: Stopped");
                    statusLabel.setForeground(new Color(180, 40, 40));
                    startButton.setEnabled(true);
                    shutdownButton.setEnabled(false);
                });
            }
        }).start();
    }

    private void requestShutdown() {
        JPasswordField passwordField = new JPasswordField();
        int option = JOptionPane.showConfirmDialog(
                this,
                passwordField,
                "Enter Admin Password to Shutdown",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (option != JOptionPane.OK_OPTION) {
            return;
        }

        String enteredPassword = new String(passwordField.getPassword());
        if (!ADMIN_PASSWORD.equals(enteredPassword)) {
            log("Incorrect admin password. Shutdown denied.");
            JOptionPane.showMessageDialog(this, "Incorrect password. Access denied.",
                    "Access Denied", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int active = HospitalServer.activeClients.get();
        if (active > 0) {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "There are " + active + " connected patient(s).\nDo you want to shut down the server anyway?",
                    "Active Patients Warning",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) {
                log("Shutdown cancelled.");
                return;
            }
        }

        log("Closing server safely...");
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            log("Error closing socket: " + e.getMessage());
        }

        refreshTimer.stop();
        System.exit(0);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ServerGUI gui = new ServerGUI();
            gui.setVisible(true);
        });
    }
}
