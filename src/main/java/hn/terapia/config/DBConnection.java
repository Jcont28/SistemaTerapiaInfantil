package hn.terapia.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    static {
        try {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(
                "No se encontro el driver JDBC de SQL Server: " + e.getMessage()
            );
        }
    }

    public static Connection getConnection() throws SQLException {
        String url = requiredEnv("DB_URL");
        String user = requiredEnv("DB_USER");
        String password = requiredEnv("DB_PASSWORD");

        return DriverManager.getConnection(url, user, password);
    }

    private static String requiredEnv(String name) throws SQLException {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new SQLException(
                "Falta configurar la variable de entorno obligatoria: " + name
            );
        }
        return value;
    }
}
