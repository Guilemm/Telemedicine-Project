package server.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

//This is for managing the data base, here info of symptons, signs and date of patients will be stored, and we can add users as well with password for every registered patient
public class DatabaseManager {
    private static final String URL = "jdbc:sqlite:telemedicine.db";

    public static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL);
    }

    public static void main(String[] args) {
        try (Connection connection = connect()) {
            System.out.println("Connection to SQLite established.");
        } catch (SQLException e) {
            System.out.println("Error connecting to SQLite: " + e.getMessage());
        }
    }


}
