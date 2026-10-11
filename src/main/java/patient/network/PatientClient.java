package patient.network;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

//This is for communication with the hospital through the network
public class PatientClient {
    private Socket socket;
    private PrintWriter printWriter;

    public void connect(String ip, int port) throws PatientClientException {
        try {
            socket=new Socket(ip, port);
            printWriter=new PrintWriter(socket.getOutputStream(), true);
            System.out.println("Connection established");
        } catch (IOException ex) {
            throw new PatientClientException("Could not connect to the server at "+ip+":"+port, ex);
        }
    }

    public void sendMessage(String message) {
        printWriter.println(message);
    }

    public void disconnect() throws PatientClientException {
        try {
            printWriter.close();
            socket.close();
        } catch (IOException ex) {
            throw new PatientClientException("Error closing the connection", ex);
        }
    }
}
