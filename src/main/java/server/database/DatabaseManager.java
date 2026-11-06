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
        return DriverManager.getConnection(URL);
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

        String symptomsSql = "CREATE TABLE IF NOT EXISTS symptoms (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT NOT NULL, " +
                "daytime_sleepiness INTEGER NOT NULL, " +
                "morning_headache INTEGER NOT NULL, " +
                "nighttime_awakenings INTEGER NOT NULL, " +
                "non_restorative_sleep INTEGER NOT NULL, " +
                "date_time TEXT NOT NULL, " +
                "FOREIGN KEY(username) REFERENCES patients(username)" +
                ")";

        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {

            statement.execute(symptomsSql);
        }
    }

    public static void saveSymptoms(String username,
                                    boolean daytimeSleepiness,
                                    boolean morningHeadache,
                                    boolean nighttimeAwakenings,
                                    boolean nonRestorativeSleep) throws SQLException {

        String sql = "INSERT INTO symptoms " +
                "(username, daytime_sleepiness, morning_headache, nighttime_awakenings, non_restorative_sleep, date_time) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setBoolean(2, daytimeSleepiness);
            statement.setBoolean(3, morningHeadache);
            statement.setBoolean(4, nighttimeAwakenings);
            statement.setBoolean(5, nonRestorativeSleep);
            statement.setString(6, LocalDateTime.now().toString());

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
    public static void main(String[] args) {
        try (Connection connection = connect()) {
            System.out.println("Connection to SQLite established.");
            createTables();
            showSymptoms();
            System.out.println("Patients table created successfully.");
        } catch (SQLException e) {
            System.out.println("Error connecting to SQLite: " + e.getMessage());
        }
    }


}
