package server.network;

import server.HospitalServer;
import server.database.DatabaseManager;
import server.storage.PhysiologicalFileManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;

/**
 * Task that attends one doctor connected to the hospital server. The server creates one
 * DoctorHandler for each doctor that connects, and each one runs in its own thread, so
 * several doctors can work at the same time without blocking each other.
 *
 * The communication uses text messages. The doctor sends one line with a command and the
 * server answers with one line. The fields of a message are separated by "|".
 *
 * Messages that the server understands:
 * DOCTOR_LOGIN|username|password: starts the session of the doctor.
 * LIST_PATIENTS: asks for the usernames of all the patients.
 * GET_SYMPTOMS|patient: asks for the symptoms that the patient has reported.
 * GET_ACQUISITIONS|patient: asks for the monitoring sessions of the patient.
 * GET_SIGNAL|patient|acquisitionId: asks for the recorded signal of one monitoring session.
 * ADD_NOTE|patient|text: adds a clinical note about the patient.
 * GET_NOTES|patient: asks for the notes written about the patient.
 * DISCONNECT: closes the connection.
 *
 * The doctor can only read the data of the patients and add notes. There is no message that
 * modifies the symptoms, the acquisitions or the signal files, so the original measurements
 * are never changed. The notes are stored in their own table with the date and time.
 */
public class DoctorHandler implements Runnable {

    /** Maximum number of characters that a note can have. It avoids notes that are too long. */
    private static final int MAX_NOTE_LENGTH=500;

    /** Socket connected to the doctor. It is the communication channel with his or her application. */
    private final Socket doctorSocket;

    /**
     * Username of the doctor once he or she has logged in. While it is null the doctor is not
     * authenticated, and the server refuses every command except DOCTOR_LOGIN and DISCONNECT.
     */
    private String doctorUsername=null;

    /**
     * Creates the handler that will attend one doctor. It only stores the socket; the
     * communication starts when the thread calls the method run.
     *
     * @param doctorSocket socket connected to the doctor, obtained from the accept method of the server
     */
    public DoctorHandler(Socket doctorSocket) {
        this.doctorSocket=doctorSocket;
    }

    /**
     * Attends one doctor connected to the server. It reads the messages sent by the doctor
     * until he or she disconnects, and answers each of them according to the protocol.
     *
     * Steps followed by the method:
     * 1. Opens the reader and the writer of the socket of the doctor. They are declared in a
     * try-with-resources, so the socket and the streams are closed automatically at the end.
     * 2. Reads the messages one by one until the doctor disconnects or the connection ends.
     * 3. DOCTOR_LOGIN: validates the credentials and answers DOCTOR_LOGIN_OK or DOCTOR_LOGIN_ERROR.
     * 4. DISCONNECT: ends the loop, which closes the connection.
     * 5. Any other message when the doctor has not logged in: answers ERROR_NOT_AUTHENTICATED.
     * 6. LIST_PATIENTS, GET_SYMPTOMS, GET_ACQUISITIONS, GET_SIGNAL, ADD_NOTE and GET_NOTES:
     * delegates the message to its own method, which answers the doctor.
     * 7. Any other message: answers ERROR_UNKNOWN_COMMAND.
     * 8. If the connection fails or is closed abruptly, writes the error on the console.
     * 9. At the end, in every case, subtracts the doctor from the number of active clients.
     */
    @Override
    public void run() {
        String threadName=Thread.currentThread().getName();
        System.out.println("["+threadName+"] Doctor Handler initiated.");

        try (Socket socket=doctorSocket;
             BufferedReader input=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
             PrintWriter output=new PrintWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8),true)) {

            String message;

            while ((message=input.readLine())!=null) {

                if (message.startsWith("DOCTOR_LOGIN|")) {
                    handleLogin(message,output,threadName);
                }
                else if (message.equals("DISCONNECT")||message.startsWith("DISCONNECT|")) {
                    System.out.println("["+threadName+"] Doctor "+doctorUsername+" requested disconnection.");
                    break;
                }
                else if (doctorUsername==null) {
                    output.println("ERROR_NOT_AUTHENTICATED");
                }
                else if (message.equals("LIST_PATIENTS")) {
                    handleListPatients(output,threadName);
                }
                else if (message.startsWith("GET_SYMPTOMS|")) {
                    handleGetSymptoms(message,output,threadName);
                }
                else if (message.startsWith("GET_ACQUISITIONS|")) {
                    handleGetAcquisitions(message,output,threadName);
                }
                else if (message.startsWith("GET_SIGNAL|")) {
                    handleGetSignal(message,output,threadName);
                }

                else if (message.startsWith("ADD_NOTE|")) {
                    handleAddNote(message,output,threadName);
                }
                else if (message.startsWith("GET_NOTES|")) {
                    handleGetNotes(message,output,threadName);
                }
                else if (message.startsWith("GET_NOTES|")) {
                    handleGetNotes(message,output,threadName);
                }
                else if (message.startsWith("GET_ACTIVE_SIGNAL|")) {
                    handleGetActiveSignal(message,output,threadName);
                }
                else {
                    output.println("ERROR_UNKNOWN_COMMAND");
                }

            }

        } catch (SocketException e) {
            System.out.println("["+threadName+"] Doctor disconnected abruptly (restarted connection).");
        } catch (IOException e) {
            System.err.println("["+threadName+"] Doctor connection error: "+e.getMessage());
        } finally {
            HospitalServer.activeClients.decrementAndGet();

            System.out.println("["+threadName
                    +"] Doctor disconnected. Active clients: "
                    +HospitalServer.activeClients.get());
        }
    }

    /**
     * Handles the message DOCTOR_LOGIN|username|password. It checks the credentials of the doctor
     * in the database. The password is compared using its hash, so it is never stored as plain text.
     * If the login is correct, the username is saved in this handler, which unlocks the rest of
     * the commands for the connection.
     *
     * Steps followed by the method:
     * 1. Splits the message by "|" into its three parts.
     * 2. If the message does not have exactly three parts, or the doctor has already logged in,
     * answers DOCTOR_LOGIN_ERROR and finishes.
     * 3. Asks the database if the username and the password are valid.
     * 4. If they are valid, saves the username and answers DOCTOR_LOGIN_OK.
     * 5. If they are not valid, answers DOCTOR_LOGIN_ERROR.
     * 6. If the database fails, writes the error on the console and answers DOCTOR_LOGIN_ERROR.
     *
     * @param message    message received from the doctor, with the format DOCTOR_LOGIN|username|password
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleLogin(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|");

        if (parts.length!=3||doctorUsername!=null) {
            output.println("DOCTOR_LOGIN_ERROR");
            return;
        }

        try {
            if (DatabaseManager.validateDoctorLogin(parts[1],parts[2])) {
                doctorUsername=parts[1];
                System.out.println("["+threadName+"] The doctor "+doctorUsername+" has logged in.");
                output.println("DOCTOR_LOGIN_OK");
            } else {
                output.println("DOCTOR_LOGIN_ERROR");
            }

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error during doctor login: "+e.getMessage());
            output.println("DOCTOR_LOGIN_ERROR");
        }
    }

    /**
     * Handles the message LIST_PATIENTS. It lets the doctor see which patients exist, so he or she
     * can select one of them. The answer is PATIENTS| followed by the usernames separated by ";".
     * If there are no patients the answer is PATIENTS| with nothing after it.
     *
     * Steps followed by the method:
     * 1. Asks the database for the usernames of all the patients.
     * 2. Joins them in one text separated by ";".
     * 3. Sends the answer PATIENTS|name1;name2;name3.
     * 4. If the database fails, writes the error on the console and answers LIST_PATIENTS_ERROR.
     *
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleListPatients(PrintWriter output,String threadName) {

        try {
            output.println("PATIENTS|"+String.join(";",DatabaseManager.listPatients()));

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error listing patients: "+e.getMessage());
            output.println("LIST_PATIENTS_ERROR");
        }
    }

    /**
     * Handles the message GET_SYMPTOMS|patient. It lets the doctor review the symptoms that the
     * patient reported, with the date of each report. The answer is SYMPTOMS_LIST| followed by the
     * records separated by ";". Each record has the date, daytime sleepiness, morning headache,
     * nighttime awakenings and non restorative sleep, separated by ",".
     *
     * Steps followed by the method:
     * 1. Splits the message by "|".
     * 2. If the message does not have exactly two parts, or the patient does not exist,
     * answers GET_SYMPTOMS_ERROR and finishes.
     * 3. Asks the database for the symptoms of the patient.
     * 4. Joins the records and sends SYMPTOMS_LIST|record1;record2.
     * 5. If the database fails, writes the error on the console and answers GET_SYMPTOMS_ERROR.
     *
     * @param message    message received from the doctor, with the format GET_SYMPTOMS|patient
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleGetSymptoms(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        try {
            if (parts.length!=2||!DatabaseManager.patientExists(parts[1])) {
                output.println("GET_SYMPTOMS_ERROR");
                return;
            }

            output.println("SYMPTOMS_LIST|"+joinRecords(DatabaseManager.getSymptoms(parts[1])));

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error getting symptoms: "+e.getMessage());
            output.println("GET_SYMPTOMS_ERROR");
        }
    }

    /**
     * Handles the message GET_ACQUISITIONS|patient. It lets the doctor review the previous
     * monitoring sessions of the patient. The answer is ACQUISITIONS_LIST| followed by the
     * acquisitions separated by ";". Each record has the identifier, the start date and time,
     * the end date and time and the status (ACTIVE, COMPLETED or INTERRUPTED), separated by ",".
     * The end time is empty if the session has not finished.
     *
     * Steps followed by the method:
     * 1. Splits the message by "|".
     * 2. If the message does not have exactly two parts, or the patient does not exist,
     * answers GET_ACQUISITIONS_ERROR and finishes.
     * 3. Asks the database for the acquisitions of the patient.
     * 4. Joins the records and sends ACQUISITIONS_LIST|record1;record2.
     * 5. If the database fails, writes the error on the console and answers GET_ACQUISITIONS_ERROR.
     *
     * @param message    message received from the doctor, with the format GET_ACQUISITIONS|patient
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleGetAcquisitions(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        try {
            if (parts.length!=2||!DatabaseManager.patientExists(parts[1])) {
                output.println("GET_ACQUISITIONS_ERROR");
                return;
            }

            output.println("ACQUISITIONS_LIST|"+joinRecords(DatabaseManager.getAcquisitions(parts[1])));

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error getting acquisitions: "+e.getMessage());
            output.println("GET_ACQUISITIONS_ERROR");
        }
    }

    /**
     * Handles the message GET_SIGNAL|patient|acquisitionId. It lets the doctor see the signal
     * recorded in one monitoring session. The signal is in a file, which has many lines, so the
     * answer has two parts: first SIGNAL_FILE|N, where N is the number of lines, and then the N
     * lines of the file. With the number of lines the doctor knows exactly how many lines to read.
     *
     * For security, the doctor does not send the path of the file. The server obtains it from the
     * database, and only if the acquisition belongs to that patient. This way the doctor cannot
     * ask for any other file of the server.
     *
     * Steps followed by the method:
     * 1. Splits the message by "|". If it does not have exactly three parts, answers GET_SIGNAL_ERROR.
     * 2. Converts the identifier of the acquisition into a number.
     * 3. Asks the database for the path of the file of that acquisition and that patient.
     * 4. If there is no such acquisition, answers GET_SIGNAL_ERROR and finishes.
     * 5. Reads all the lines of the file.
     * 6. Sends SIGNAL_FILE|N followed by the N lines of the file.
     * 7. If the identifier is not a number, or the database or the file fail, writes the error
     * on the console and answers GET_SIGNAL_ERROR.
     *
     * @param message    message received from the doctor, with the format GET_SIGNAL|patient|acquisitionId
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleGetSignal(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        if (parts.length!=3) {
            output.println("GET_SIGNAL_ERROR");
            return;
        }

        try {
            int acquisitionId=Integer.parseInt(parts[2]);

            String filePath=DatabaseManager.getAcquisitionFilePath(acquisitionId,parts[1]);

            if (filePath==null) {
                output.println("GET_SIGNAL_ERROR");
                return;
            }

            List<String> lines=PhysiologicalFileManager.readSignalFile(filePath);

            output.println("SIGNAL_FILE|"+lines.size());
            for (String line:lines) {
                output.println(line);
            }

        } catch (NumberFormatException | SQLException | IOException e) {
            System.err.println("["+threadName+"] Error getting signal: "+e.getMessage());
            output.println("GET_SIGNAL_ERROR");
        }
    }

    /**
     * Handles the message ADD_NOTE|patient|text. It lets the doctor add a clinical comment about
     * a patient. The note is stored in its own table, together with the doctor, the patient and
     * the date and time, so the original measurements and symptoms are not modified.
     *
     * The text is rejected if it is empty, if it is longer than the maximum length, or if it
     * contains the character ";", because that character separates the notes when they are sent
     * back with GET_NOTES.
     *
     * Steps followed by the method:
     * 1. Splits the message by "|". If it does not have exactly three parts, answers ADD_NOTE_ERROR.
     * 2. Removes the spaces at the beginning and at the end of the text.
     * 3. If the text is empty, too long or contains ";", answers ADD_NOTE_ERROR and finishes.
     * 4. If the patient does not exist, answers ADD_NOTE_ERROR and finishes.
     * 5. Stores the note in the database with the doctor who is logged in.
     * 6. Writes on the console who added the note and answers ADD_NOTE_OK.
     * 7. If the database fails, writes the error on the console and answers ADD_NOTE_ERROR.
     *
     * @param message    message received from the doctor, with the format ADD_NOTE|patient|text
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleAddNote(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        if (parts.length!=3) {
            output.println("ADD_NOTE_ERROR");
            return;
        }

        String note=parts[2].trim();

        if (note.isEmpty()||note.length()>MAX_NOTE_LENGTH||note.contains(";")) {
            output.println("ADD_NOTE_ERROR");
            return;
        }

        try {
            if (!DatabaseManager.patientExists(parts[1])) {
                output.println("ADD_NOTE_ERROR");
                return;
            }

            DatabaseManager.addNote(doctorUsername,parts[1],note);
            System.out.println("["+threadName+"] Note added by "+doctorUsername+" about "+parts[1]+".");
            output.println("ADD_NOTE_OK");

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error adding note: "+e.getMessage());
            output.println("ADD_NOTE_ERROR");
        }
    }

    /**
     * Handles the message GET_NOTES|patient. It lets the doctor review the notes written about a
     * patient, with the date and time of each one. The answer is NOTES_LIST| followed by the notes
     * separated by ";". Each record has the date and time, the doctor and the text, separated by ",".
     *
     * Steps followed by the method:
     * 1. Splits the message by "|".
     * 2. If the message does not have exactly two parts, or the patient does not exist,
     * answers GET_NOTES_ERROR and finishes.
     * 3. Asks the database for the notes of the patient.
     * 4. Joins the records and sends NOTES_LIST|record1;record2.
     * 5. If the database fails, writes the error on the console and answers GET_NOTES_ERROR.
     *
     * @param message    message received from the doctor, with the format GET_NOTES|patient
     * @param output     writer used to answer the doctor
     * @param threadName name of the thread, used in the console messages
     */
    private void handleGetNotes(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        try {
            if (parts.length!=2||!DatabaseManager.patientExists(parts[1])) {
                output.println("GET_NOTES_ERROR");
                return;
            }

            output.println("NOTES_LIST|"+joinRecords(DatabaseManager.getNotes(parts[1])));

        } catch (SQLException e) {
            System.err.println("["+threadName+"] Error getting notes: "+e.getMessage());
            output.println("GET_NOTES_ERROR");
        }
    }
    /**
     * Handles the message GET_ACTIVE_SIGNAL|patient. Streams the latest recorded lines of an
     * active monitoring session so the doctor can visualize ECG and EMG in real time.
     */
    private void handleGetActiveSignal(String message,PrintWriter output,String threadName) {

        String[] parts=message.split("\\|",-1);

        if (parts.length!=2) {
            output.println("GET_ACTIVE_SIGNAL_ERROR");
            return;
        }

        try {
            String filePath=DatabaseManager.getActiveAcquisitionFilePath(parts[1]);

            if (filePath==null) {
                output.println("NO_ACTIVE_SIGNAL");
                return;
            }

            List<String> lines=PhysiologicalFileManager.readSignalFile(filePath);

            output.println("ACTIVE_SIGNAL_FILE|"+lines.size());
            for (String line:lines) {
                output.println(line);
            }

        } catch (SQLException | IOException e) {
            System.err.println("["+threadName+"] Error getting active signal: "+e.getMessage());
            output.println("GET_ACTIVE_SIGNAL_ERROR");
        }
    }

    /**
     * Converts a list of records into one text that can be sent in a single line. The fields of
     * each record are separated by "," and the records are separated by ";". It is used by the
     * methods that answer with a list (symptoms, acquisitions and notes).
     *
     * Steps followed by the method:
     * 1. Creates an empty text.
     * 2. Goes through the records one by one.
     * 3. From the second record on, adds ";" before it to separate it from the previous one.
     * 4. Joins the fields of the record with "," and adds them to the text.
     * 5. Returns the final text. If there are no records, the text is empty.
     *
     * @param records list of records, each one an array of fields
     * @return the text with all the records separated by ";"
     */
    private String joinRecords(List<String[]> records) {

        StringBuilder text=new StringBuilder();

        for (int i=0;i<records.size();i++) {
            if (i>0) {
                text.append(";");
            }
            text.append(String.join(",",records.get(i)));
        }

        return text.toString();
    }
}
