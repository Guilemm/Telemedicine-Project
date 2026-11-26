package patient.network;

import patient.symptoms.Symptoms;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

//This is for communication with the hospital through the network
public class PatientClient {

    private Socket socket;
    private PrintWriter printWriter;
    private BufferedReader bufferedReader;
    /**
     * Connects the patient client to the hospital server. It creates the socket with the given
     * IP and port, sets a read timeout of 10 seconds and creates the streams used to send and
     * receive text with the server.
     *
     * Steps followed by the method:
     * 1. Creates the socket to the server.
     * 2. Sets the read timeout to 10 seconds.
     * 3. Creates the writer to send text to the server (with automatic flush).
     * 4. Creates the reader to receive text from the server.
     * 5. Prints a message when the connection is established.
     *
     * @param ip   IP address of the server
     * @param port port of the server
     * @throws PatientClientException if the connection to the server cannot be established
     */
    public void connect(String ip, int port) throws PatientClientException {
        try {
            socket = new Socket(ip, port);
            socket.setSoTimeout(10000);

            printWriter = new PrintWriter(
                    new OutputStreamWriter(
                            socket.getOutputStream(),
                            StandardCharsets.UTF_8), true);

            bufferedReader = new BufferedReader(
                    new InputStreamReader(
                            socket.getInputStream(),
                            StandardCharsets.UTF_8));

            System.out.println("Connection established");

        } catch (IOException ex) {
            throw new PatientClientException(
                    "Could not connect to the server at " + ip + ":" + port, ex);
        }
    }

    /**
     * Sends the symptoms of a patient to the server. It converts the symptoms into a protocol
     * message, sends it and checks the answer of the server.
     *
     * Steps followed by the method:
     * 1. Checks that the symptoms are not null.
     * 2. Builds the protocol message with the symptoms and the name of the patient.
     * 3. Sends the message to the server and gets the answer.
     * 4. Checks that the answer is SYMPTOMS_OK.
     *
     * @param symptoms    symptoms of the patient
     * @param patientName name of the patient
     * @return true if the server confirms that the symptoms have been received (SYMPTOMS_OK), false otherwise
     * @throws PatientClientException if there is an error communicating with the server
     * @throws IllegalArgumentException if the symptoms are null
     */
    // Send patient symptoms to the hospital
    public boolean sendSymptoms(Symptoms symptoms, String patientName) throws PatientClientException {

        if (symptoms == null) {
            throw new IllegalArgumentException("Symptoms cannot be null");
        }

        String message = symptoms.toProtocolMessage(patientName);

        String response = sendRequest(message);

        return "SYMPTOMS_OK".equals(response);
    }
    /**
     * Sends a request to the server and waits for its answer.
     *
     * Steps followed by the method:
     * 1. Sends the request to the server.
     * 2. Checks that the request has been sent without errors.
     * 3. Reads the answer of the server.
     * 4. Checks that the server has not disconnected.
     * 5. Returns the answer.
     *
     * @param request message to send to the server
     * @return the answer of the server (one line of text)
     * @throws PatientClientException if the request cannot be sent, the answer cannot be read
     *                                or the server has disconnected
     */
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

    /**
     * Sends the ECG and EMG signals of a patient to the server. Each signal is converted into
     * a text with the values separated by commas and sent in a separate message.
     *
     * Steps followed by the method:
     * 1. Converts the ECG values into a text separated by commas.
     * 2. Converts the EMG values into a text separated by commas.
     * 3. Sends a SIGNAL_DATA message for the ECG and another one for the EMG.
     * 4. Checks that the messages have been sent without errors.
     *
     * @param patientName name of the patient
     * @param ecg         values of the ECG signal
     * @param emg         values of the EMG signal
     * @throws PatientClientException if there is an error sending the signal data to the server
     */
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
    /**
     * Tells the server that the patient is going to start sending signals. The message
     * indicates the name of the patient and the signals that will be sent (ECG and EMG).
     *
     * @param patientName name of the patient
     * @return the answer of the server
     * @throws PatientClientException if there is an error communicating with the server
     */
    public String sendSignalStart(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_START|" + patientName + "|ECG,EMG");
    }
    /**
     * Tells the server that the patient has finished sending signals. The message indicates
     * the name of the patient and the signals that were sent (ECG and EMG).
     *
     * @param patientName name of the patient
     * @return the answer of the server
     * @throws PatientClientException if there is an error communicating with the server
     */
    public String sendSignalEnd(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_END|" + patientName + "|ECG,EMG");
    }
    /**
     * Tells the server that the sending of signals of the patient has finished because of an
     * error. The message indicates the name of the patient and the signals that were being
     * sent (ECG and EMG).
     *
     * @param patientName name of the patient
     * @return the answer of the server
     * @throws PatientClientException if there is an error communicating with the server
     */
    public String sendSignalEndError(String patientName)
            throws PatientClientException {

        return sendRequest("SIGNAL_END_ERROR|" + patientName + "|ECG,EMG");
    }

    /**
     * Registers a new user in the server. It sends the username and the password and checks
     * the answer of the server.
     *
     * Steps followed by the method:
     * 1. Builds the protocol message with the username and the password.
     * 2. Sends the message to the server and gets the answer.
     * 3. Checks that the answer is REGISTER_OK.
     *
     * @param username username of the new user
     * @param password password of the new user
     * @return true if the server confirms the registration (REGISTER_OK), false otherwise
     * @throws PatientClientException if there is an error communicating with the server
     */
    public boolean register(String username, String password) throws PatientClientException {

        String message = "REGISTER|" + username + "|" + password;

        String response = sendRequest(message);

        return "REGISTER_OK".equals(response);
    }
    /**
     * Logs a user in the server. It sends the username and the password and checks the
     * answer of the server.
     *
     * Steps followed by the method:
     * 1. Builds the protocol message with the username and the password.
     * 2. Sends the message to the server and gets the answer.
     * 3. Checks that the answer is LOGIN_OK.
     *
     * @param username username of the user
     * @param password password of the user
     * @return true if the server accepts the credentials (LOGIN_OK), false otherwise
     * @throws PatientClientException if there is an error communicating with the server
     */
    public boolean login(String username, String password) throws PatientClientException {

        String message = "LOGIN|" + username + "|" + password;

        String response = sendRequest(message);

        return "LOGIN_OK".equals(response);
    }

    /**
     * Disconnects the client from the hospital server. It tells the server that the client is
     * leaving and then closes the socket.
     *
     * Steps followed by the method:
     * 1. Checks that the socket exists and is not already closed.
     * 2. Sends the DISCONNECT message to the server, with the username if it is given.
     * 3. Closes the socket.
     * 4. Prints a message when the client is disconnected.
     *
     * @param username username of the user that is disconnecting, or null if there is no user logged in
     * @throws PatientClientException if there is an error closing the connection
     */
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
