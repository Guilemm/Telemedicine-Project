package server.storage;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

// This stores physiological signals ONLY in a file, not in the database
public class PhysiologicalFileManager {
    /**
     * Creates the text file where the signals of an acquisition are saved and writes its header.
     * The name of the file is built with the username, the session and the current date and
     * time, so each acquisition has its own file.
     *
     * Steps followed by the method:
     * 1. Gets the current date and time with milliseconds.
     * 2. Builds the name of the file with the username, the session ID and the date and time.
     * 3. Creates the file and writes the header: the patient, the session ID, the start time and
     *    the title of the sensor data.
     * 4. Returns the name of the file.
     *
     * @param patientUsername username of the patient who is acquiring the signals
     * @param sessionId       identifier of the session of the patient
     * @return the name of the file created for the acquisition
     * @throws IOException if the file cannot be created or written
     */

    public static String startSignalRecording(String patientUsername, int sessionId) throws IOException {

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));

        String fileName = patientUsername + "_session" + sessionId + "_" + timestamp + ".txt";

        try (FileWriter fileWriter = new FileWriter(fileName)) {

            fileWriter.write("Patient: " + patientUsername + System.lineSeparator());
            fileWriter.write("Session ID: " + sessionId + System.lineSeparator());
            fileWriter.write("Start Time: " + LocalDateTime.now() + System.lineSeparator());
            fileWriter.write("Sensor Data (ECG/EMG): " + System.lineSeparator());
        }

        return fileName;
    }
    /**
     * Ends the recording file of an acquisition by writing the end time and the final status at
     * the end of the file. If the file already has an end time, it is not modified, so the method
     * can be called more than once for the same file.
     *
     * Steps followed by the method:
     * 1. Reads the content of the file.
     * 2. Checks if the file already has an end time and, if so, finishes without writing.
     * 3. Opens the file to append at the end.
     * 4. Writes the end time and the status of the acquisition.
     *
     * @param fileName name of the recording file
     * @param status   final status of the acquisition (for example COMPLETED or INTERRUPTED)
     * @throws IOException if the file cannot be read or written
     */
    public static void endSignalRecording(String fileName, String status) throws IOException {

        // Read the file to check if the recording was already finished
        String content = Files.readString(Path.of(fileName));

        // If End Time already exists, do not write it again. Esta parte se hace para el caso en el que  el txt se guarda correctamente, pero falla la actualización de SQLite al terminar una adquisición, entonces se mete en el finally de patienthandler, y vuelve a ejecutar este metodo
        if (content.lines().anyMatch(line -> line.startsWith("End Time:"))) {
            return;
        }

        // Otherwise, write the end time and status
        try (FileWriter fileWriter = new FileWriter(fileName, true)) {
            fileWriter.write("End Time: " + LocalDateTime.now() + System.lineSeparator());
            fileWriter.write("Status: " + status + System.lineSeparator());
        }

    }
    /**
     * Appends a block of samples of a signal at the end of the recording file. Each block is
     * written in a new line with the format signalType|samples, without deleting the previous data.
     *
     * Steps followed by the method:
     * 1. Opens the file to append at the end.
     * 2. Writes a line with the type of signal and its samples.
     *
     * @param fileName   name of the recording file
     * @param signalType type of the signal (ECG or EMG)
     * @param samples    samples of the signal, separated by commas
     * @throws IOException if the file cannot be written
     */
    public static void appendSignalData(String fileName, String signalType, String samples) throws IOException {

        // Append new samples without deleting previous data
        try (FileWriter fileWriter = new FileWriter(fileName, true)) {

            fileWriter.write(signalType + "|" + samples + System.lineSeparator());
        }
    }
    /**
     * Reads all the lines of a recorded signal file. It is used to send the signal of a monitoring
     * session to a doctor. The file is only read, never modified.
     *
     * Steps followed by the method:
     * 1. Converts the name of the file into a path.
     * 2. Reads all the lines of the file.
     * 3. Returns the lines in a list.
     *
     * @param fileName path of the file to read
     * @return list with the lines of the file
     * @throws IOException if the file does not exist or cannot be read
     */
    public static List<String> readSignalFile(String fileName) throws IOException {

        return Files.readAllLines(Path.of(fileName));
    }

}