package io.bassj.dataextractor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class App {

    public static void main(String[] args) {
        String jdbcUrl = "jdbc:hsqldb:hsql://localhost/nesql";
        String user = "SA";
        String password = "";

        try (Connection connection = DriverManager.getConnection(jdbcUrl, user, password)) {
            System.out.println("Connected to HSQLDB: " + connection.getMetaData().getURL());

            extractItems(connection);

        } catch (SQLException e) {
            System.err.println("Failed to connect: " + e.getMessage());
            System.exit(1);
        }
    }

    record Item(String imageFilePath, String localizedName, String unlocalizedName) {}

    static void extractItems(Connection connection) throws SQLException {
        List<Item> items = new ArrayList<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT IMAGE_FILE_PATH, LOCALIZED_NAME, UNLOCALIZED_NAME FROM ITEM")) {
            while (rs.next()) {
                items.add(new Item(
                    rs.getString("IMAGE_FILE_PATH"),
                    rs.getString("LOCALIZED_NAME"),
                    rs.getString("UNLOCALIZED_NAME")
                ));
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter("items.json")) {
            gson.toJson(items, writer);
        } catch (IOException e) {
            System.err.println("Failed to write items.json: " + e.getMessage());
            System.exit(1);
        }

        System.out.println("Extracted " + items.size() + " items to items.json");
    }
}
