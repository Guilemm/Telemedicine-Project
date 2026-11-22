package server.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;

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
     * Creates the tables of the database if they do not exist yet: patients, sessions, symptoms
     * and acquisitions. The tables are related by foreign keys: each session belongs to a
     * patient, and each symptom record and each acquisition belongs to a session. If a table
     * already exists, it is not modified.
     *
     * Steps followed by the method:
     * 1. Creates the table patients, with the username and the password.
     * 2. Creates the table sessions, with the start and end time of each session of a patient.
     * 3. Creates the table symptoms, with the four symptoms and the date of each record.
     * 4. Creates the table acquisitions, with the times, the file path and the status of each
     *    acquisition of signals.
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


}
