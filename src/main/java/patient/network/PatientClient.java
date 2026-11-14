package patient.network;

import patient.symptoms.Symptoms;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

//This is for communication with the hospital through the network
public class PatientClient {

    private Socket socket;
    private PrintWriter printWriter;
    private BufferedReader bufferedReader;

    public void connect(String ip, int port) throws PatientClientException {
        try {
            socket=new Socket(ip, port);
            socket.setSoTimeout(10000);
            printWriter=new PrintWriter(socket.getOutputStream(), true);
            bufferedReader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            System.out.println("Connection established");
        } catch (IOException ex) {
            throw new PatientClientException("Could not connect to the server at "+ip+":"+port, ex);
        }
    }

    // Send patient symptoms to the hospital
    public boolean sendSymptoms(Symptoms symptoms, String patientName) throws PatientClientException {

        if (symptoms == null) {
            throw new IllegalArgumentException("Symptoms cannot be null");
        }

        String message = symptoms.toProtocolMessage(patientName);

        String response = sendRequest(message);

        return "SYMPTOMS_OK".equals(response);
    }

    private String sendRequest(String request) throws PatientClientException {

        try {
            printWriter.println(request);

            if (printWriter.checkError()) {
                throw new IOException("Error sending request");
            }

            String response = bufferedReader.readLine(); //Receives answer from the server, If the server confirms that the
            // symptoms were successfully stored by returning "SYMPTOMS_OK", sendSymptoms() will return true.

            if (response == null) {
                throw new IOException("Server disconnected");
            }

            return response;

        } catch (IOException ex) {
            throw new PatientClientException(
                    "Communication error", ex
            );
        }
    }


    public void sendSignals(String patientName, double[] ecg, double[] emg) throws PatientClientException{
        // Convert ECG to a text divided by comas
        StringBuilder ecgStr = new StringBuilder();
        for (int i = 0; i < ecg.length; i++) {
            ecgStr.append(ecg[i]);
            if (i < ecg.length - 1) ecgStr.append(",");
        }

        // Convert EMG to a text divided by comas
        StringBuilder emgStr = new StringBuilder();
        for (int i = 0; i < emg.length; i++) {
            emgStr.append(emg[i]);
            if (i < emg.length - 1) emgStr.append(",");
        }

        // Send ECG and EMG as separate data messages
        printWriter.println("SIGNAL_DATA|" + patientName + "|ECG|" + ecgStr);
        printWriter.println("SIGNAL_DATA|" + patientName + "|EMG|" + emgStr);

        if (printWriter.checkError()) {
            throw new PatientClientException(
                    "Error sending signal data",
                    new IOException("Error writing to socket")
            );
        }

    }

    public String sendSignalStart(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_START|" + patientName + "|ECG,EMG");
    }

    public String sendSignalEnd(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_END|" + patientName + "|ECG,EMG");
    }

    public String sendSignalEndError(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_END_ERROR|" + patientName + "|ECG,EMG");
    }


    public boolean register(String username, String password) throws PatientClientException {

        String message = "REGISTER|" + username + "|" + password;

        String response = sendRequest(message);

        return "REGISTER_OK".equals(response);
    }

    public boolean login(String username, String password) throws PatientClientException {

        String message = "LOGIN|" + username + "|" + password;

        String response = sendRequest(message);

        return "LOGIN_OK".equals(response);
    }


    public void disconnect(String username) throws PatientClientException {

        try {
            if (socket != null && !socket.isClosed()) {

                if (username != null) {
                    printWriter.println("DISCONNECT|" + username);
                }
                else{
                    printWriter.println("DISCONNECT");
                }

                socket.close();
            }

            System.out.println("Disconnected from hospital server");

        } catch (IOException ex) {
            throw new PatientClientException("Error closing the connection", ex);
        }
    }
}
