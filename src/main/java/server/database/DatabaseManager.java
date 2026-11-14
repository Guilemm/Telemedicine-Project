package server.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;

//This is for managing the database, here info of symptons, signs and date of patients will be stored, and we can add users as well with password for every registered patient
public class DatabaseManager {
    private static final String URL = "jdbc:sqlite:telemedicine.db";

    public static Connection connect() throws SQLException {

        Connection connection = DriverManager.getConnection(URL);

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }

        return connection;
    }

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
