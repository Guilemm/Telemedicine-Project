package server.storage;

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// This stores physiological signals ONLY in a file, not in the database
public class PhysiologicalFileManager {


    public static String startSignalRecording(String patientUsername) throws IOException {

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));

        String fileName = patientUsername + "_" + timestamp + ".txt";

        try (FileWriter fileWriter = new FileWriter(fileName)) {

            fileWriter.write("Patient: " + patientUsername
                    + System.lineSeparator());

            fileWriter.write("Record Date: " + timestamp
                    + System.lineSeparator());

            fileWriter.write("Sensor Data (ECG/EMG): "
                    + System.lineSeparator());
        }

        return fileName;
    }

    public static void appendSignalData(String fileName, String signalType, String samples) throws IOException {

        // Append new samples without deleting previous data
        try (FileWriter fileWriter = new FileWriter(fileName, true)) {

            fileWriter.write(signalType + "|" + samples + System.lineSeparator());
        }
    }

}