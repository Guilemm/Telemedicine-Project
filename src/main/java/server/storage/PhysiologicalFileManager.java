package server.storage;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// This stores physiological signals ONLY in a file, not in the database
public class PhysiologicalFileManager {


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

    public static void appendSignalData(String fileName, String signalType, String samples) throws IOException {

        // Append new samples without deleting previous data
        try (FileWriter fileWriter = new FileWriter(fileName, true)) {

            fileWriter.write(signalType + "|" + samples + System.lineSeparator());
        }
    }

}