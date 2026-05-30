package com.psdk.database;

import com.psdk.PSDK;

import java.io.File;
import java.io.InputStream;
import java.sql.*;
import java.util.logging.Level;

public class DatabaseManager {

    private final PSDK plugin;
    private Connection connection;
    private File databaseFile;

    public DatabaseManager(PSDK plugin) {
        this.plugin = plugin;
    }

    public boolean initialize() {
        try {
            databaseFile = new File(plugin.getDataFolder(), "psdk.db");
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }

            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());

            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode=WAL");
                stmt.execute("PRAGMA synchronous=NORMAL");
                stmt.execute("PRAGMA cache_size=2000");
                stmt.execute("PRAGMA foreign_keys=ON");
            }

            runSchemaMigration();
            plugin.getLogger().info("Banco de dados SQLite inicializado.");
            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Erro ao inicializar banco de dados!", e);
            return false;
        }
    }

    private void runSchemaMigration() throws SQLException {
        InputStream schemaStream = plugin.getResource("schema.sql");
        if (schemaStream == null) {
            plugin.getLogger().severe("schema.sql não encontrado nos resources do plugin!");
            return;
        }

        String version = plugin.getDescription().getVersion();
        SchemaManager schemaManager = new SchemaManager(plugin.getLogger());
        schemaManager.migrate(connection, schemaStream, version);
    }

    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        }
        return connection;
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao fechar banco de dados", e);
        }
    }
}
