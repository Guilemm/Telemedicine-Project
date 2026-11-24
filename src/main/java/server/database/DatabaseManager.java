package server.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

//This is for managing the database, here info of symptons, signs and
// date of patients will be stored, and we can add users as well
// with password for every registered patient
public class DatabaseManager {
    private static final String URL = "jdbc:sqlite:telemedicine.db";

    public static Connection connect() throws SQLException {

        Connection connection = DriverManager.getConnection(URL);

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }

        return connection;
    }
    /**
     * Creates the tables of the database if they do not exist yet: patients, sessions, symptoms,
     * acquisitions, doctors and notes. The tables are related by foreign keys: each session
     * belongs to a patient, each symptom record and each acquisition belongs to a session, and
     * each note belongs to a doctor and to a patient. If a table already exists, it is not modified.
     *
     * Steps followed by the method:
     * 1. Creates the table patients, with the username and the password.
     * 2. Creates the table sessions, with the start and end time of each session of a patient.
     * 3. Creates the table symptoms, with the four symptoms and the date of each record.
     * 4. Creates the table acquisitions, with the times, the file path and the status of each
     *    acquisition of signals.
     * 5. Creates the table doctors, with the username and the hash of the password.
     * 6. Creates the table notes, with the doctor, the patient, the text and the date and time of
     *    each note. The notes are stored apart, so the original data of the patients are not modified.
     *
     * @throws SQLException if there is an error connecting to the database or creating a table
     */
    public static void createTables() throws SQLException {

        String sql = "CREATE TABLE IF NOT EXISTS patients (" +
                "username TEXT PRIMARY KEY, " +
                "password TEXT NOT NULL" +
                ")";

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            statement.execute(sql);
        }

        String sessionsSql = "CREATE TABLE IF NOT EXISTS sessions (" +
                "session_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT NOT NULL, " +
                "start_time TEXT NOT NULL, " +
                "end_time TEXT, " +
                "FOREIGN KEY(username) REFERENCES patients(username)" +
                ")";

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            statement.execute(sessionsSql);
        }

        String symptomsSql = "CREATE TABLE IF NOT EXISTS symptoms (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT NOT NULL, " +
                "session_id INTEGER NOT NULL, "+
                "daytime_sleepiness INTEGER NOT NULL, " +
                "morning_headache INTEGER NOT NULL, " +
                "nighttime_awakenings INTEGER NOT NULL, " +
                "non_restorative_sleep INTEGER NOT NULL, " +
                "date_time TEXT NOT NULL, " +
                "FOREIGN KEY(username) REFERENCES patients(username), " +
                "FOREIGN KEY(session_id) REFERENCES sessions(session_id)" +
                ")";

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            statement.execute(symptomsSql);
        }


        String acquisitionsSql = "CREATE TABLE IF NOT EXISTS acquisitions (" +
                "acquisition_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "session_id INTEGER NOT NULL, " +
                "start_time TEXT NOT NULL, " +
                "end_time TEXT, " +
                "file_path TEXT NOT NULL, " +
                "status TEXT NOT NULL, " +
                "FOREIGN KEY(session_id) REFERENCES sessions(session_id)" +
                ")";

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            statement.execute(acquisitionsSql);
        }
        String doctorsSql="CREATE TABLE IF NOT EXISTS doctors ("+
                "username TEXT PRIMARY KEY, "+
                "password TEXT NOT NULL"+
                ")";

        try (Connection connection=connect();
             Statement statement=connection.createStatement()) {

            statement.execute(doctorsSql);
        }

        String notesSql="CREATE TABLE IF NOT EXISTS notes ("+
                "note_id INTEGER PRIMARY KEY AUTOINCREMENT, "+
                "doctor_username TEXT NOT NULL, "+
                "patient_username TEXT NOT NULL, "+
                "content TEXT NOT NULL, "+
                "date_time TEXT NOT NULL, "+
                "FOREIGN KEY(doctor_username) REFERENCES doctors(username), "+
                "FOREIGN KEY(patient_username) REFERENCES patients(username)"+
                ")";

        try (Connection connection=connect();
             Statement statement=connection.createStatement()) {

            statement.execute(notesSql);
        }
    }
    /**
     * Creates a new session for a patient in the database. It stores the username and the
     * current date and time as the start of the session, and returns the identifier that the
     * database has generated for the session.
     *
     * Steps followed by the method:
     * 1. Prepares the insertion in the table sessions with the username and the current time.
     * 2. Executes the insertion.
     * 3. Gets the identifier generated for the new session, using the same connection so it
     *    is not mixed up with the sessions of other patients.
     * 4. Returns the identifier of the session.
     *
     * @param username username of the patient who starts the session
     * @return the identifier (session_id) of the new session
     * @throws SQLException if there is an error accessing the database or the generated
     *                      identifier cannot be retrieved
     */
    public static int createSession(String username) throws SQLException {

        String sql = "INSERT INTO sessions (username, start_time) VALUES (?, ?)";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setString(2, LocalDateTime.now().toString());

            statement.executeUpdate();

            // Recuperamos el session_id generado automáticamente por SQLite, hay que hacerlo asi, ya que al haber varios pacientes si simplemente miramos la last inserted row en general podriamos coger la sessionID de otra sesion
            try (Statement idStatement = connection.createStatement();
                 ResultSet result = idStatement.executeQuery("SELECT last_insert_rowid()")) {

                if (result.next()) {
                    return result.getInt(1);
                }
            }

            throw new SQLException("Could not retrieve the generated session ID");
        }
    }
    /**
     * Ends a session in the database. It stores the current date and time as the end of the
     * session. If the session has already ended, it is not modified.
     *
     * Steps followed by the method:
     * 1. Prepares the update of the table sessions for the given session, only if it has no end time.
     * 2. Sets the current date and time as the end time.
     * 3. Executes the update.
     *
     * @param sessionId identifier of the session to end
     * @throws SQLException if there is an error accessing the database
     */
    public static void endSession(int sessionId) throws SQLException {

        String sql = "UPDATE sessions SET end_time = ? " +
                "WHERE session_id = ? AND end_time IS NULL";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, LocalDateTime.now().toString());
            statement.setInt(2, sessionId);

            statement.executeUpdate();
        }
    }
    /**
     * Creates a new acquisition in the database for a session. It stores the session, the
     * current date and time as the start of the acquisition, the path of the file where the
     * signals are saved and the status ACTIVE, and returns the identifier generated for the
     * acquisition.
     *
     * Steps followed by the method:
     * 1. Prepares the insertion in the table acquisitions.
     * 2. Sets the session, the start time, the file path and the status ACTIVE.
     * 3. Executes the insertion.
     * 4. Gets the identifier generated for the new acquisition, using the same connection.
     * 5. Returns the identifier of the acquisition.
     *
     * @param sessionId identifier of the session the acquisition belongs to
     * @param filePath  path of the file where the signals of the acquisition are saved
     * @return the identifier (acquisition_id) of the new acquisition
     * @throws SQLException if there is an error accessing the database or the generated
     *                      identifier cannot be retrieved
     */
    public static int createAcquisition(int sessionId, String filePath) throws SQLException {

        String sql = "INSERT INTO acquisitions (session_id, start_time, file_path, status) " +
                "VALUES (?, ?, ?, ?)";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, sessionId);
            statement.setString(2, LocalDateTime.now().toString());
            statement.setString(3, filePath);
            statement.setString(4, "ACTIVE");

            statement.executeUpdate();

            // Recuperamos el acquisition_id generado por SQLite en esta conexión
            try (Statement idStatement = connection.createStatement();
                 ResultSet result = idStatement.executeQuery("SELECT last_insert_rowid()")) {

                if (result.next()) {
                    return result.getInt(1);
                }
            }

            throw new SQLException("Could not retrieve the generated acquisition ID");
        }
    }
    /**
     * Ends an acquisition in the database. It stores the current date and time as the end of
     * the acquisition and its final status. If the acquisition has already ended, it is not
     * modified.
     *
     * Steps followed by the method:
     * 1. Prepares the update of the table acquisitions for the given acquisition, only if it has no end time.
     * 2. Sets the current date and time as the end time and the given status.
     * 3. Executes the update.
     *
     * @param acquisitionId identifier of the acquisition to end
     * @param status        final status of the acquisition
     * @throws SQLException if there is an error accessing the database
     */
    public static void endAcquisition(int acquisitionId, String status) throws SQLException {

        String sql = "UPDATE acquisitions SET end_time = ?, status = ? " +
                "WHERE acquisition_id = ? AND end_time IS NULL";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, LocalDateTime.now().toString());
            statement.setString(2, status);
            statement.setInt(3, acquisitionId);

            statement.executeUpdate();
        }
    }
    /**
     * Saves the symptoms of a patient in the database. It stores the username, the session,
     * the value of each of the four symptoms and the current date and time.
     *
     * Steps followed by the method:
     * 1. Prepares the insertion in the table symptoms.
     * 2. Sets the username, the session, the four symptoms and the current date and time.
     * 3. Executes the insertion.
     *
     * @param username            username of the patient
     * @param sessionId           identifier of the session in which the symptoms are sent
     * @param daytimeSleepiness   true if the patient has daytime sleepiness
     * @param morningHeadache     true if the patient has morning headache
     * @param nighttimeAwakenings true if the patient has nighttime awakenings
     * @param nonRestorativeSleep true if the patient has non-restorative sleep
     * @throws SQLException if there is an error accessing the database
     */
    public static void saveSymptoms(String username,
                                    int sessionId,
                                    boolean daytimeSleepiness,
                                    boolean morningHeadache,
                                    boolean nighttimeAwakenings,
                                    boolean nonRestorativeSleep) throws SQLException {

        String sql = "INSERT INTO symptoms " +
                "(username, session_id, daytime_sleepiness, morning_headache, nighttime_awakenings, non_restorative_sleep, date_time) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setInt(2, sessionId);
            statement.setBoolean(3, daytimeSleepiness);
            statement.setBoolean(4, morningHeadache);
            statement.setBoolean(5, nighttimeAwakenings);
            statement.setBoolean(6, nonRestorativeSleep);
            statement.setString(7, LocalDateTime.now().toString());

            statement.executeUpdate();
        }
    }
    /**
     * Registers a new patient in the database. It stores the username and the password in the
     * table patients. If the username already exists, the insertion fails and an exception is thrown.
     *
     * Steps followed by the method:
     * 1. Prepares the insertion in the table patients.
     * 2. Sets the username and the password.
     * 3. Executes the insertion.
     *
     * @param username username of the new patient
     * @param password password of the new patient
     * @return true if the patient has been registered
     * @throws SQLException if there is an error accessing the database or the username already exists
     */
    public static boolean registerPatient(String username, String password) throws SQLException {

        String sql = "INSERT INTO patients(username, password) VALUES(?, ?)";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setString(2, password);

            statement.executeUpdate();

            return true;
        }
    }
    /**
     * Checks if a username and a password are correct. It looks in the table patients for a
     * patient with that username and that password.
     *
     * Steps followed by the method:
     * 1. Prepares the query in the table patients with the username and the password.
     * 2. Executes the query.
     * 3. Returns true if a patient has been found, and false otherwise.
     *
     * @param username username to check
     * @param password password to check
     * @return true if there is a patient with that username and password, false otherwise
     * @throws SQLException if there is an error accessing the database
     */
    public static boolean validateLogin(String username, String password) throws SQLException {

        String sql = "SELECT * FROM patients WHERE username = ? AND password = ?";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setString(2, password);

            ResultSet result = statement.executeQuery();

            return result.next();
        }
    }

    public static void showSymptoms() throws SQLException {

        String sql = "SELECT * FROM symptoms";

        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {

            while (result.next()) {

                System.out.println(
                        "Patient: " + result.getString("username") +
                                " | Sleepiness: " + result.getBoolean("daytime_sleepiness") +
                                " | Headache: " + result.getBoolean("morning_headache") +
                                " | Awakenings: " + result.getBoolean("nighttime_awakenings") +
                                " | Non-restorative sleep: " + result.getBoolean("non_restorative_sleep") +
                                " | Date: " + result.getString("date_time")
                );
            }
        }
    }
    /**
     * Converts a password into its SHA-256 hash written in hexadecimal. A hash is a fixed code
     * calculated from the password that cannot be turned back into the password, so the database
     * never stores the password as plain text. The same password always gives the same hash,
     * which allows checking a login by comparing hashes.
     *
     * Steps followed by the method:
     * 1. Creates the SHA-256 algorithm.
     * 2. Converts the password into bytes using UTF-8.
     * 3. Calculates the hash of those bytes.
     * 4. Writes each byte of the hash as two hexadecimal characters.
     * 5. Returns the resulting text.
     * 6. If the algorithm is not available, throws an exception, because the program cannot
     * work safely without it.
     *
     * @param password password in plain text
     * @return hash of the password as a hexadecimal text
     */
    private static String hashPassword(String password) {

        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] hash=digest.digest(password.getBytes(StandardCharsets.UTF_8));

            StringBuilder text=new StringBuilder();
            for (byte value:hash) {
                text.append(String.format("%02x",value));
            }

            return text.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available",e);
        }
    }

    /**
     * Creates the account of a doctor. Doctors do not register themselves like patients: the
     * administrator of the server creates their accounts. The password is stored as a hash.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares the insertion of the doctor with its parameters.
     * 3. Sets the username and the hash of the password.
     * 4. Executes the insertion.
     * 5. Returns true if the doctor has been created. If the username already exists, the
     * database throws an SQLException.
     *
     * @param username username of the new doctor
     * @param password password of the new doctor in plain text
     * @return true if the doctor has been created
     * @throws SQLException if the username already exists or the database fails
     */
    public static boolean registerDoctor(String username,String password) throws SQLException {

        String sql="INSERT INTO doctors(username, password) VALUES(?, ?)";

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,username);
            statement.setString(2,hashPassword(password));

            statement.executeUpdate();

            return true;
        }
    }

    /**
     * Checks if the username and the password of a doctor are correct. The password received is
     * converted into its hash and compared with the hash stored in the database.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that looks for a doctor with that username and that hash.
     * 3. Executes the query.
     * 4. Returns true if a row has been found, and false if not.
     *
     * @param username username of the doctor
     * @param password password of the doctor in plain text
     * @return true if the credentials are correct
     * @throws SQLException if the database fails
     */
    public static boolean validateDoctorLogin(String username,String password) throws SQLException {

        String sql="SELECT 1 FROM doctors WHERE username = ? AND password = ?";

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,username);
            statement.setString(2,hashPassword(password));

            try (ResultSet result=statement.executeQuery()) {
                return result.next();
            }
        }
    }

    /**
     * Gets the usernames of all the registered patients, so a doctor can select one of them.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Executes a query that gets the usernames ordered alphabetically.
     * 3. Adds each username to a list.
     * 4. Returns the list, which is empty if there are no patients.
     *
     * @return list with the usernames of the patients
     * @throws SQLException if the database fails
     */
    public static List<String> listPatients() throws SQLException {

        String sql="SELECT username FROM patients ORDER BY username";

        List<String> patients=new ArrayList<>();

        try (Connection connection=connect();
             Statement statement=connection.createStatement();
             ResultSet result=statement.executeQuery(sql)) {

            while (result.next()) {
                patients.add(result.getString("username"));
            }
        }

        return patients;
    }

    /**
     * Checks if a patient is registered. It is used before answering a request of a doctor about
     * a patient, to refuse requests about patients that do not exist.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that looks for the patient by username.
     * 3. Executes the query.
     * 4. Returns true if a row has been found, and false if not.
     *
     * @param username username of the patient
     * @return true if the patient exists
     * @throws SQLException if the database fails
     */
    public static boolean patientExists(String username) throws SQLException {

        String sql="SELECT 1 FROM patients WHERE username = ?";

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,username);

            try (ResultSet result=statement.executeQuery()) {
                return result.next();
            }
        }
    }

    /**
     * Gets all the symptom reports that a patient has sent, from the oldest to the newest.
     * Each report is an array with five texts: the date and time, daytime sleepiness, morning
     * headache, nighttime awakenings and non restorative sleep. The four symptoms are "true"
     * or "false".
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that gets the symptoms of the patient.
     * 3. Executes the query.
     * 4. For each row, creates an array with the date and the four symptoms as texts.
     * 5. Returns the list of arrays, which is empty if the patient has sent no reports.
     *
     * @param patientUsername username of the patient
     * @return list of symptom reports
     * @throws SQLException if the database fails
     */
    public static List<String[]> getSymptoms(String patientUsername) throws SQLException {

        String sql="SELECT date_time, daytime_sleepiness, morning_headache, "+
                "nighttime_awakenings, non_restorative_sleep "+
                "FROM symptoms WHERE username = ? ORDER BY id";

        List<String[]> symptoms=new ArrayList<>();

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,patientUsername);

            try (ResultSet result=statement.executeQuery()) {
                while (result.next()) {
                    symptoms.add(new String[]{
                            result.getString("date_time"),
                            String.valueOf(result.getBoolean("daytime_sleepiness")),
                            String.valueOf(result.getBoolean("morning_headache")),
                            String.valueOf(result.getBoolean("nighttime_awakenings")),
                            String.valueOf(result.getBoolean("non_restorative_sleep"))
                    });
                }
            }
        }

        return symptoms;
    }

    /**
     * Gets all the monitoring sessions (acquisitions) of a patient. Each one is an array with
     * four texts: the identifier, the start time, the end time and the status. The end time is
     * an empty text if the acquisition has not finished. The acquisitions are linked to the
     * patient through the table of sessions.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that joins the acquisitions with the sessions of the patient.
     * 3. Executes the query.
     * 4. For each row, creates an array with the identifier, the times and the status.
     * 5. Returns the list of arrays, which is empty if the patient has no acquisitions.
     *
     * @param patientUsername username of the patient
     * @return list of acquisitions
     * @throws SQLException if the database fails
     */
    public static List<String[]> getAcquisitions(String patientUsername) throws SQLException {

        String sql="SELECT a.acquisition_id, a.start_time, a.end_time, a.status "+
                "FROM acquisitions a JOIN sessions s ON a.session_id = s.session_id "+
                "WHERE s.username = ? ORDER BY a.acquisition_id";

        List<String[]> acquisitions=new ArrayList<>();

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,patientUsername);

            try (ResultSet result=statement.executeQuery()) {
                while (result.next()) {
                    String endTime=result.getString("end_time");
                    acquisitions.add(new String[]{
                            String.valueOf(result.getInt("acquisition_id")),
                            result.getString("start_time"),
                            endTime==null?"":endTime,
                            result.getString("status")
                    });
                }
            }
        }

        return acquisitions;
    }

    /**
     * Gets the path of the file of one acquisition, but only if the acquisition belongs to the
     * given patient. The doctor never sends a path, so he or she cannot ask for any other file
     * of the server.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that looks for the acquisition with that identifier among the
     * sessions of that patient.
     * 3. Executes the query.
     * 4. If a row is found, returns the path of the file.
     * 5. If not, returns null.
     *
     * @param acquisitionId identifier of the acquisition
     * @param patientUsername username of the patient that owns the acquisition
     * @return path of the file, or null if the acquisition does not belong to the patient
     * @throws SQLException if the database fails
     */
    public static String getAcquisitionFilePath(int acquisitionId,String patientUsername) throws SQLException {

        String sql="SELECT a.file_path "+
                "FROM acquisitions a JOIN sessions s ON a.session_id = s.session_id "+
                "WHERE a.acquisition_id = ? AND s.username = ?";

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setInt(1,acquisitionId);
            statement.setString(2,patientUsername);

            try (ResultSet result=statement.executeQuery()) {
                if (result.next()) {
                    return result.getString("file_path");
                }
            }
        }

        return null;
    }

    /**
     * Stores a clinical note written by a doctor about a patient. The note goes in its own table,
     * so the original symptoms and measurements are not modified. The date and time of the note
     * are the moment in which it is stored.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares the insertion of the note with its parameters.
     * 3. Sets the doctor, the patient, the text and the current date and time.
     * 4. Executes the insertion.
     *
     * @param doctorUsername username of the doctor who writes the note
     * @param patientUsername username of the patient the note is about
     * @param content text of the note
     * @throws SQLException if the database fails
     */
    public static void addNote(String doctorUsername,String patientUsername,String content) throws SQLException {

        String sql="INSERT INTO notes (doctor_username, patient_username, content, date_time) "+
                "VALUES (?, ?, ?, ?)";

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,doctorUsername);
            statement.setString(2,patientUsername);
            statement.setString(3,content);
            statement.setString(4,LocalDateTime.now().toString());

            statement.executeUpdate();
        }
    }

    /**
     * Gets all the notes written about a patient, from the oldest to the newest. Each note is an
     * array with three texts: the date and time, the doctor who wrote it and the text.
     *
     * Steps followed by the method:
     * 1. Opens a connection with the database.
     * 2. Prepares a query that gets the notes of the patient.
     * 3. Executes the query.
     * 4. For each row, creates an array with the date, the doctor and the text.
     * 5. Returns the list of arrays, which is empty if there are no notes.
     *
     * @param patientUsername username of the patient
     * @return list of notes
     * @throws SQLException if the database fails
     */
    public static List<String[]> getNotes(String patientUsername) throws SQLException {

        String sql="SELECT date_time, doctor_username, content "+
                "FROM notes WHERE patient_username = ? ORDER BY note_id";

        List<String[]> notes=new ArrayList<>();

        try (Connection connection=connect();
             PreparedStatement statement=connection.prepareStatement(sql)) {

            statement.setString(1,patientUsername);

            try (ResultSet result=statement.executeQuery()) {
                while (result.next()) {
                    notes.add(new String[]{
                            result.getString("date_time"),
                            result.getString("doctor_username"),
                            result.getString("content")
                    });
                }
            }
        }

        return notes;
    }
    /**
     * Gets the file path of the currently active acquisition for a patient, or null if none is active.
     */
    public static String getActiveAcquisitionFilePath(String patientUsername) throws SQLException {
        String sql = "SELECT a.file_path " +
                "FROM acquisitions a JOIN sessions s ON a.session_id = s.session_id " +
                "WHERE s.username = ? AND a.status = 'ACTIVE' " +
                "ORDER BY a.acquisition_id DESC LIMIT 1";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, patientUsername);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getString("file_path");
                }
            }
        }
        return null;
    }



}
