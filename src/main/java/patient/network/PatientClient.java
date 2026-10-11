package patient.network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

//This is for communication with the hospital through the network
public class PatientClient {

    private final String serverAddress;
    private final int port;

    private Socket socket;
    private PrintWriter output;
    private BufferedReader input;

    public PatientClient(String serverAddress, int port) {
        this.serverAddress = serverAddress;
        this.port = port;
    }

    // STEP 1: Connect to the hospital server
    public void connect() throws IOException {

        socket = new Socket(serverAddress, port);
        socket.setSoTimeout(10000);

        output = new PrintWriter(socket.getOutputStream(), true);

        input = new BufferedReader(new InputStreamReader(socket.getInputStream()));

        System.out.println("Connected to hospital server!");
    }

    // STEP 2: Send a message using the existing connection
    public String sendMessage(String message) throws IOException {

        if (socket == null || socket.isClosed()) {
            throw new IOException("Patient is not connected.");
        }

        output.println(message);

        if (output.checkError()) {
            throw new IOException("Error sending message to server.");
        }

        String response = input.readLine();

        if (response == null) {
            throw new IOException("Server closed the connection.");
        }

        return response;
    }

    // STEP 3: Close the connection
    public void disconnect() throws IOException {

        if (socket != null && !socket.isClosed()) {
            socket.close();
        }

        System.out.println("Disconnected from hospital server.");
    }

}
