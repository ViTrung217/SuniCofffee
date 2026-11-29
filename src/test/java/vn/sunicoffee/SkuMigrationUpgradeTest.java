package vn.sunicoffee;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SkuMigrationUpgradeTest {
    private String database() throws Exception {
        String url = "jdbc:h2:mem:sku-" + UUID.randomUUID()
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("12").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO categories(code,name,description) VALUES ('COFFEE','Coffee','Existing category')");
            sql.executeUpdate("INSERT INTO app_users(full_name,email,password_hash,role,enabled) VALUES ('Existing','existing@example.test','unchanged','CUSTOMER',TRUE)");
            sql.executeUpdate("INSERT INTO products(sku,name,description,price,stock,sales_unit,active,category_id,version) VALUES ('DEMO-CF-001','Existing coffee','Custom description',123000,7,'bag',TRUE,1,4)");
            sql.executeUpdate("INSERT INTO customer_orders(user_id,checkout_token,recipient_name,phone,address,note,status,total,created_at) VALUES (1,'existing-order','Existing','0000000000','Existing address','','PENDING',123000,CURRENT_TIMESTAMP)");
            // This snapshot intentionally predates a product rename.
            sql.executeUpdate("INSERT INTO order_items(order_id,product_id,product_name,sku,unit_price,quantity) VALUES (1,1,'Original name','demo-OLD-CF-001',123000,1)");
            sql.executeUpdate("INSERT INTO cart_items(user_id,product_id,quantity) VALUES (1,1,2)");
            sql.executeUpdate("INSERT INTO product_favorites(user_id,product_id,created_at) VALUES (1,1,CURRENT_TIMESTAMP)");
            sql.executeUpdate("INSERT INTO stock_movements(product_id,type,quantity_delta,balance_after,reason,created_at) VALUES (1,'OPENING',7,7,'Existing balance',CURRENT_TIMESTAMP)");
        }
        return url;
    }

    @Test void renamesCodesAndOrderSnapshotsWithoutChangingBusinessData() throws Exception {
        String url = database();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO products(sku,name,description,price,stock,sales_unit,active,category_id) VALUES ('dEmO-MC-002','Mixed case','Unchanged',500000,2,'unit',FALSE,1)");
            sql.executeUpdate("INSERT INTO products(sku,name,description,price,stock,sales_unit,active,category_id) VALUES ('SHOP-demo-BR-003','Embedded marker','Unchanged',90000,3,'unit',TRUE,1)");
            sql.executeUpdate("INSERT INTO products(sku,name,description,price,stock,sales_unit,active,category_id) VALUES ('CUSTOM-004','Custom','Unchanged',80000,4,'unit',TRUE,1)");
        }
        var flyway = Flyway.configure().dataSource(url, "sa", "").load();
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            try (var rows = sql.executeQuery("SELECT id,sku,name,description,price,stock,category_id,version FROM products ORDER BY id")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong("id")).isEqualTo(1);
                assertThat(rows.getString("sku")).isEqualTo("CF-001");
                assertThat(rows.getString("name")).isEqualTo("Existing coffee");
                assertThat(rows.getString("description")).isEqualTo("Custom description");
                assertThat(rows.getBigDecimal("price")).isEqualByComparingTo("123000");
                assertThat(rows.getInt("stock")).isEqualTo(7);
                assertThat(rows.getLong("category_id")).isEqualTo(1);
                assertThat(rows.getLong("version")).isEqualTo(5);
                rows.next(); assertThat(rows.getString("sku")).isEqualTo("MC-002");
                rows.next(); assertThat(rows.getString("sku")).isEqualTo("SHOP-BR-003");
                rows.next(); assertThat(rows.getString("sku")).isEqualTo("CUSTOM-004");
                assertThat(rows.getLong("version")).isZero();
            }
            try (var rows = sql.executeQuery("SELECT id,order_id,product_id,product_name,sku,unit_price,quantity FROM order_items")) {
                rows.next();
                assertThat(rows.getLong("id")).isEqualTo(1);
                assertThat(rows.getLong("order_id")).isEqualTo(1);
                assertThat(rows.getLong("product_id")).isEqualTo(1);
                assertThat(rows.getString("product_name")).isEqualTo("Original name");
                assertThat(rows.getString("sku")).isEqualTo("OLD-CF-001");
                assertThat(rows.getBigDecimal("unit_price")).isEqualByComparingTo("123000");
                assertThat(rows.getInt("quantity")).isEqualTo(1);
            }
            try (var rows = sql.executeQuery("SELECT c.product_id,c.quantity,f.product_id,s.product_id,s.quantity_delta,s.balance_after FROM cart_items c JOIN product_favorites f ON f.product_id=c.product_id JOIN stock_movements s ON s.product_id=c.product_id")) {
                rows.next();
                assertThat(rows.getLong(1)).isEqualTo(1);
                assertThat(rows.getInt(2)).isEqualTo(2);
                assertThat(rows.getLong(3)).isEqualTo(1);
                assertThat(rows.getLong(4)).isEqualTo(1);
                assertThat(rows.getInt(5)).isEqualTo(7);
                assertThat(rows.getInt(6)).isEqualTo(7);
            }
        }
    }

    private void assertUnchanged(Connection connection) throws Exception {
        try (var sql = connection.createStatement()) {
            try (var rows = sql.executeQuery("SELECT sku,version FROM products WHERE id=1")) {
                rows.next(); assertThat(rows.getString(1)).isEqualTo("DEMO-CF-001");
                assertThat(rows.getLong(2)).isEqualTo(4);
            }
            try (var rows = sql.executeQuery("SELECT COUNT(*) FROM flyway_schema_history WHERE version='13' AND success=TRUE")) {
                rows.next(); assertThat(rows.getInt(1)).isZero();
            }
        }
    }

    @Test void duplicateTargetStopsBeforeAnyRowIsChanged() throws Exception {
        String url = database();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO products(sku,name,description,price,stock,sales_unit,active,category_id) VALUES ('CF-001','Conflicting','Keep',200000,8,'bag',TRUE,1)");
            assertThatThrownBy(() -> Flyway.configure().dataSource(url, "sa", "").load().migrate())
                .hasRootCauseMessage("SKU normalization would create duplicate code: CF-001");
            assertUnchanged(connection);
            try (var rows = sql.executeQuery("SELECT sku FROM order_items")) {
                rows.next(); assertThat(rows.getString(1)).isEqualTo("demo-OLD-CF-001");
            }
        }
    }

    @Test void invalidOrderSnapshotStopsBeforeRenamingProducts() throws Exception {
        String url = database();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("UPDATE order_items SET sku='DeMo' WHERE id=1");
            assertThatThrownBy(() -> Flyway.configure().dataSource(url, "sa", "").load().migrate())
                .hasRootCauseMessage("SKU normalization would create an invalid code in order_items at id=1");
            assertUnchanged(connection);
            try (var rows = sql.executeQuery("SELECT sku FROM order_items")) {
                rows.next(); assertThat(rows.getString(1)).isEqualTo("DeMo");
            }
        }
    }
}
