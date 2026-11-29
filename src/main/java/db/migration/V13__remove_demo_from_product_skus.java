package db.migration;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Renames business codes in place, including the SKU snapshots on past orders. */
public class V13__remove_demo_from_product_skus extends BaseJavaMigration {
    private record Rename(long id, String sku) {}

    private static String normalize(String sku) {
        if (!sku.toLowerCase(Locale.ROOT).contains("demo")) return sku;
        return sku.replaceAll("(?i)demo", "").replaceAll("[-_]{2,}", "-")
            .replaceAll("^[-_]+|[-_]+$", "").toUpperCase(Locale.ROOT);
    }

    private static List<Rename> plan(Connection connection, String table, boolean unique) throws SQLException {
        var changes = new ArrayList<Rename>();
        var codes = new HashSet<String>();
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT id,sku FROM " + table + " ORDER BY id FOR UPDATE")) {
            while (rows.next()) {
                String old = rows.getString("sku"), next = normalize(old);
                if (!old.equals(next) && !next.matches("[A-Z0-9_-]{2,50}")) {
                    throw new SQLException("SKU normalization would create an invalid code in " + table
                        + " at id=" + rows.getLong("id"));
                }
                if (unique && !codes.add(next.toUpperCase(Locale.ROOT))) {
                    throw new SQLException("SKU normalization would create duplicate code: " + next);
                }
                if (!old.equals(next)) changes.add(new Rename(rows.getLong("id"), next));
            }
        }
        return changes;
    }

    private static void apply(Connection connection, String table, List<Rename> changes) throws SQLException {
        String version = table.equals("products") ? ",version=version+1" : "";
        try (var update = connection.prepareStatement("UPDATE " + table + " SET sku=?" + version + " WHERE id=?")) {
            for (var change : changes) {
                update.setString(1, change.sku());
                update.setLong(2, change.id());
                update.executeUpdate();
            }
        }
    }

    @Override public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        // MySQL does not wrap all migrations in a DDL transaction. This migration is DML only.
        boolean ownsTransaction = connection.getAutoCommit();
        if (ownsTransaction) connection.setAutoCommit(false);
        try {
            var products = plan(connection, "products", true);
            var items = plan(connection, "order_items", false);
            apply(connection, "products", products);
            apply(connection, "order_items", items);
            if (ownsTransaction) connection.commit();
        } catch (Exception failure) {
            if (ownsTransaction) connection.rollback();
            throw failure;
        } finally {
            if (ownsTransaction) connection.setAutoCommit(true);
        }
    }
}
