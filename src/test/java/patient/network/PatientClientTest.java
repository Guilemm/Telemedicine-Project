package patient.network;

import org.junit.jupiter.api.Test;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class PatientClientTest {

    @Test
    public void sendMessageArrivesAtServer() throws Exception {
        ServerSocket serverSocket=new ServerSocket(0);
        int port=serverSocket.getLocalPort();
        String[] received=new String[1];

        Thread serverThread=new Thread(()->{
            try {
                Socket socket=serverSocket.accept();
                BufferedReader bufferedReader=new BufferedReader(new InputStreamReader(socket.getInputStream()));
                received[0]=bufferedReader.readLine();
                bufferedReader.close();
                socket.close();
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
        serverThread.start();

        // Simulate a patient sending a message
        try (Socket socket = new Socket("localhost", port);
             PrintWriter printWriter = new PrintWriter(
                     socket.getOutputStream(), true)) {

            printWriter.println("Hola servidor, soy el paciente");
        }

        serverThread.join(5000);
        serverSocket.close();
        assertEquals("Hola servidor, soy el paciente", received[0]);
    }
}