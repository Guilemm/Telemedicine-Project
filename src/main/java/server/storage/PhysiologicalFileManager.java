package server.storage;

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// This stores physiological signals ONLY in a file, not in the database
public class PhysiologicalFileManager {

    public static String saveSignals(String patientUsername, String message)
            throws IOException {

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

            fileWriter.write(message + System.lineSeparator());
        }

        return fileName;
    }
}