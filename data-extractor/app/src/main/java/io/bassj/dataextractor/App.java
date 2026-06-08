package io.bassj.dataextractor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class App {

    static final String DB_URL;
    static final String OUTPUT_PATH;

    static {
        Properties props = new Properties();
        try (InputStream in = App.class.getResourceAsStream("/config.properties")) {
            props.load(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError("Failed to load config.properties: " + e.getMessage());
        }
        DB_URL = props.getProperty("dbUrl");
        OUTPUT_PATH = props.getProperty("outputPath");
    }

    public static void main(String[] args) {
        Paths.get(OUTPUT_PATH).toFile().mkdirs();

        try (Connection connection = DriverManager.getConnection(DB_URL, "SA", "")) {
            System.out.println("Connected to HSQLDB: " + connection.getMetaData().getURL());

            extractItems(connection);
            extractFluids(connection);
            extractItemGroups(connection);
            extractFluidGroups(connection);
            extractRecipes(connection);

        } catch (SQLException e) {
            System.err.println("Failed to connect: " + e.getMessage());
            System.exit(1);
        }
    }

    record Item(String imageFilePath, String localizedName, String unlocalizedName) {}

    record Fluid(String imageFilePath, String localizedName, String unlocalizedName) {}

    record Recipe(String id, RecipeType recipeType, List<RecipeItemInput> itemInputs, List<RecipeFluidInput> fluidInputs, List<RecipeItemOutput> itemOutputs, List<RecipeFluidOutput> fluidOutputs) {}

    record RecipeItemInput(int slot, String itemGroupId, int stackSize) {}

    record RecipeFluidInput(int slot, String fluidGroupId, int amount) {}

    record RecipeItemOutput(int slot, String unlocalizedName, int amount, double probability) {}

    record RecipeFluidOutput(int slot, String unlocalizedName, int amount, double probability) {}

    record ItemGroup(String id, List<String> items) {}

    record FluidGroup(String id, List<String> fluids) {}

    record RecipeType(
        String type,
        boolean shapeless,
        int itemInputDimensionWidth,
        int itemInputDimensionHeight,
        int itemOutputDimensionWidth,
        int itemOutputDimensionHeight,
        int fluidInputDimensionWidth,
        int fluidInputDimensionHeight,
        int fluidOutputDimensionWidth,
        int fluidOutputDimensionHeight
    ) {}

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
        try (FileWriter writer = new FileWriter(Paths.get(OUTPUT_PATH, "items.json").toFile())) {
            gson.toJson(items, writer);
        } catch (IOException e) {
            System.err.println("Failed to write items.json: " + e.getMessage());
        }

        System.out.println("Extracted " + items.size() + " items to items.json");
    }

    static void extractFluids(Connection connection) throws SQLException {
        List<Fluid> fluids = new ArrayList<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT IMAGE_FILE_PATH, LOCALIZED_NAME, UNLOCALIZED_NAME FROM FLUID")) {
            while (rs.next()) {
                fluids.add(new Fluid(
                    rs.getString("IMAGE_FILE_PATH"),
                    rs.getString("LOCALIZED_NAME"),
                    rs.getString("UNLOCALIZED_NAME")
                ));
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(Paths.get(OUTPUT_PATH, "fluids.json").toFile())) {
            gson.toJson(fluids, writer);
        } catch (IOException e) {
            System.err.println("Failed to write fluids.json: " + e.getMessage());
        }

        System.out.println("Extracted " + fluids.size() + " fluids to fluids.json");
    }

    static void extractItemGroups(Connection connection) throws SQLException {
        Map<String, ItemGroup> groupMap = new LinkedHashMap<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT igs.ITEM_GROUP_ID, i.UNLOCALIZED_NAME " +
                 "FROM ITEM_GROUP_ITEM_STACKS igs " +
                 "JOIN ITEM i ON i.ID = igs.ITEM_STACKS_ITEM_ID " +
                 "ORDER BY igs.ITEM_GROUP_ID")) {
            while (rs.next()) {
                String groupId = rs.getString("ITEM_GROUP_ID");
                groupMap.computeIfAbsent(groupId, id -> new ItemGroup(id, new ArrayList<>()))
                        .items().add(rs.getString("UNLOCALIZED_NAME"));
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(Paths.get(OUTPUT_PATH, "item_groups.json").toFile())) {
            gson.toJson(groupMap.values(), writer);
        } catch (IOException e) {
            System.err.println("Failed to write item_groups.json: " + e.getMessage());
        }

        System.out.println("Extracted " + groupMap.size() + " item groups to item_groups.json");
    }

    static void extractFluidGroups(Connection connection) throws SQLException {
        Map<String, FluidGroup> groupMap = new LinkedHashMap<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT fgs.FLUID_GROUP_ID, f.UNLOCALIZED_NAME " +
                 "FROM FLUID_GROUP_FLUID_STACKS fgs " +
                 "JOIN FLUID f ON f.ID = fgs.FLUID_STACKS_FLUID_ID " +
                 "ORDER BY fgs.FLUID_GROUP_ID")) {
            while (rs.next()) {
                String groupId = rs.getString("FLUID_GROUP_ID");
                groupMap.computeIfAbsent(groupId, id -> new FluidGroup(id, new ArrayList<>()))
                        .fluids().add(rs.getString("UNLOCALIZED_NAME"));
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(Paths.get(OUTPUT_PATH, "fluid_groups.json").toFile())) {
            gson.toJson(groupMap.values(), writer);
        } catch (IOException e) {
            System.err.println("Failed to write fluid_groups.json: " + e.getMessage());
        }

        System.out.println("Extracted " + groupMap.size() + " fluid groups to fluid_groups.json");
    }

    static void extractRecipes(Connection connection) throws SQLException {
        Map<String, Recipe> recipeMap = new LinkedHashMap<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT r.ID, rt.TYPE, rt.SHAPELESS, " +
                 "rt.ITEM_INPUT_DIMENSION_WIDTH, rt.ITEM_INPUT_DIMENSION_HEIGHT, " +
                 "rt.ITEM_OUTPUT_DIMENSION_WIDTH, rt.ITEM_OUTPUT_DIMENSION_HEIGHT, " +
                 "rt.FLUID_INPUT_DIMENSION_WIDTH, rt.FLUID_INPUT_DIMENSION_HEIGHT, " +
                 "rt.FLUID_OUTPUT_DIMENSION_WIDTH, rt.FLUID_OUTPUT_DIMENSION_HEIGHT " +
                 "FROM RECIPE r JOIN RECIPE_TYPE rt ON rt.ID = r.RECIPE_TYPE_ID")) {
            while (rs.next()) {
                String id = rs.getString("ID");
                RecipeType recipeType = new RecipeType(
                    rs.getString("TYPE"),
                    rs.getBoolean("SHAPELESS"),
                    rs.getInt("ITEM_INPUT_DIMENSION_WIDTH"),
                    rs.getInt("ITEM_INPUT_DIMENSION_HEIGHT"),
                    rs.getInt("ITEM_OUTPUT_DIMENSION_WIDTH"),
                    rs.getInt("ITEM_OUTPUT_DIMENSION_HEIGHT"),
                    rs.getInt("FLUID_INPUT_DIMENSION_WIDTH"),
                    rs.getInt("FLUID_INPUT_DIMENSION_HEIGHT"),
                    rs.getInt("FLUID_OUTPUT_DIMENSION_WIDTH"),
                    rs.getInt("FLUID_OUTPUT_DIMENSION_HEIGHT")
                );
                recipeMap.put(id, new Recipe(id, recipeType, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
            }
        }

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT rig.RECIPE_ID, rig.ITEM_INPUTS_ID, rig.ITEM_INPUTS_KEY, MIN(igs.ITEM_STACKS_STACK_SIZE) AS STACK_SIZE " +
                 "FROM RECIPE_ITEM_GROUP rig " +
                 "JOIN ITEM_GROUP_ITEM_STACKS igs ON igs.ITEM_GROUP_ID = rig.ITEM_INPUTS_ID " +
                 "GROUP BY rig.RECIPE_ID, rig.ITEM_INPUTS_ID, rig.ITEM_INPUTS_KEY " +
                 "ORDER BY rig.RECIPE_ID, rig.ITEM_INPUTS_KEY")) {
            while (rs.next()) {
                Recipe recipe = recipeMap.get(rs.getString("RECIPE_ID"));
                if (recipe != null) recipe.itemInputs().add(new RecipeItemInput(
                    rs.getInt("ITEM_INPUTS_KEY"),
                    rs.getString("ITEM_INPUTS_ID"),
                    rs.getInt("STACK_SIZE")
                ));
            }
        }

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT rfg.RECIPE_ID, rfg.FLUID_INPUTS_ID, rfg.FLUID_INPUTS_KEY, MIN(fgs.FLUID_STACKS_AMOUNT) AS AMOUNT " +
                 "FROM RECIPE_FLUID_GROUP rfg " +
                 "JOIN FLUID_GROUP_FLUID_STACKS fgs ON fgs.FLUID_GROUP_ID = rfg.FLUID_INPUTS_ID " +
                 "GROUP BY rfg.RECIPE_ID, rfg.FLUID_INPUTS_ID, rfg.FLUID_INPUTS_KEY " +
                 "ORDER BY rfg.RECIPE_ID, rfg.FLUID_INPUTS_KEY")) {
            while (rs.next()) {
                Recipe recipe = recipeMap.get(rs.getString("RECIPE_ID"));
                if (recipe != null) recipe.fluidInputs().add(new RecipeFluidInput(
                    rs.getInt("FLUID_INPUTS_KEY"),
                    rs.getString("FLUID_INPUTS_ID"),
                    rs.getInt("AMOUNT")
                ));
            }
        }

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT rio.RECIPE_ID, i.UNLOCALIZED_NAME, rio.ITEM_OUTPUTS_KEY, rio.ITEM_OUTPUTS_VALUE_STACK_SIZE, rio.ITEM_OUTPUTS_VALUE_PROBABILITY " +
                 "FROM RECIPE_ITEM_OUTPUTS rio " +
                 "JOIN ITEM i ON i.ID = rio.ITEM_OUTPUTS_VALUE_ITEM_ID " +
                 "ORDER BY rio.RECIPE_ID, rio.ITEM_OUTPUTS_KEY")) {
            while (rs.next()) {
                Recipe recipe = recipeMap.get(rs.getString("RECIPE_ID"));
                if (recipe != null) recipe.itemOutputs().add(new RecipeItemOutput(
                    rs.getInt("ITEM_OUTPUTS_KEY"),
                    rs.getString("UNLOCALIZED_NAME"),
                    rs.getInt("ITEM_OUTPUTS_VALUE_STACK_SIZE"),
                    rs.getDouble("ITEM_OUTPUTS_VALUE_PROBABILITY")
                ));
            }
        }

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                 "SELECT rfo.RECIPE_ID, f.UNLOCALIZED_NAME, rfo.FLUID_OUTPUTS_KEY, rfo.FLUID_OUTPUTS_VALUE_AMOUNT, rfo.FLUID_OUTPUTS_VALUE_PROBABILITY " +
                 "FROM RECIPE_FLUID_OUTPUTS rfo " +
                 "JOIN FLUID f ON f.ID = rfo.FLUID_OUTPUTS_VALUE_FLUID_ID " +
                 "ORDER BY rfo.RECIPE_ID, rfo.FLUID_OUTPUTS_KEY")) {
            while (rs.next()) {
                Recipe recipe = recipeMap.get(rs.getString("RECIPE_ID"));
                if (recipe != null) recipe.fluidOutputs().add(new RecipeFluidOutput(
                    rs.getInt("FLUID_OUTPUTS_KEY"),
                    rs.getString("UNLOCALIZED_NAME"),
                    rs.getInt("FLUID_OUTPUTS_VALUE_AMOUNT"),
                    rs.getDouble("FLUID_OUTPUTS_VALUE_PROBABILITY")
                ));
            }
        }

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(Paths.get(OUTPUT_PATH, "recipes.json").toFile())) {
            gson.toJson(recipeMap.values(), writer);
        } catch (IOException e) {
            System.err.println("Failed to write recipes.json: " + e.getMessage());
        }

        System.out.println("Extracted " + recipeMap.size() + " recipes to recipes.json");
    }
}
