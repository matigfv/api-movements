package api.movements.integration

import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.testcontainers.containers.MySQLContainer
import spock.lang.Shared
import spock.lang.Specification

import java.sql.Connection
import java.sql.DriverManager
import java.sql.Statement

class CategoryReferenceMigrationTest extends Specification {

    @Shared
    MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withTmpFs(["/var/lib/mysql": "rw"])

    def setupSpec() {
        mysql.start()
    }

    def cleanupSpec() {
        mysql.stop()
    }

    private static long insert(Connection connection, String sql) {
        def statement = connection.createStatement()
        statement.executeUpdate(sql, Statement.RETURN_GENERATED_KEYS)
        def keys = statement.generatedKeys
        keys.next()
        return keys.getLong(1)
    }

    private static List<List<Object>> rows(Connection connection, String sql) {
        def result = connection.createStatement().executeQuery(sql)
        def columns = result.metaData.columnCount
        def rows = []
        while (result.next()) {
            rows << (1..columns).collect { result.getObject(it) }
        }
        return rows
    }

    def "067 - should move every category reference to the workspace category, creating the missing ones"() {
        given:
        def connection = DriverManager.getConnection(mysql.jdbcUrl, mysql.username, mysql.password)
        def database = DatabaseFactory.instance.findCorrectDatabaseImplementation(new JdbcConnection(connection))
        def liquibase = new Liquibase("db/changelog/changelog.yaml", new ClassLoaderResourceAccessor(), database)
        def pending = liquibase.listUnrunChangeSets(new Contexts(), new LabelExpression())
        liquibase.update(pending.findIndexOf { it.filePath.contains("067_") }, new Contexts(), new LabelExpression())
        connection.autoCommit = true

        def linked = insert(connection, "INSERT INTO category (description) VALUES ('MIG_LINKED')")
        def orphan = insert(connection, "INSERT INTO category (description) VALUES ('MIG_ORPHAN')")
        def currency = insert(connection, "INSERT INTO currency (symbol, description) VALUES ('MIG', 'Migration')")
        def existing = insert(connection,
                "INSERT INTO workspace_categories (workspace_id, category_id, is_active) VALUES (1, ${linked}, TRUE)")
        def movement = insert(connection, "INSERT INTO movements (amount, date, description, type, currency_id, " +
                "workspace_id, user_id) VALUES (10, '2026-01-01', 'x', 'DEBITO', ${currency}, 1, 1)")
        insert(connection, "INSERT INTO movement_categories (movement_id, category_id) VALUES (${movement}, ${linked})")
        insert(connection, "INSERT INTO movement_categories (movement_id, category_id) VALUES (${movement}, ${orphan})")
        insert(connection, "INSERT INTO budget (workspace_id, category_id, currency_id, amount) " +
                "VALUES (2, ${linked}, ${currency}, 5)")
        insert(connection, "INSERT INTO category_rule (workspace_id, merchant_key, category_id) VALUES (1, 'SHOP', ${orphan})")
        insert(connection, "INSERT INTO badges (workspace_id, category_id, type, year, month) " +
                "VALUES (1, ${linked}, 'BUDGET_MET', 2026, 1)")

        when:
        def remaining = liquibase.listUnrunChangeSets(new Contexts(), new LabelExpression())
        liquibase.update(remaining.findIndexOf { it.filePath.contains("069_") }, new Contexts(), new LabelExpression())

        then:
        def reference = "INNER JOIN workspace_categories wc ON wc.id = t.workspace_category_id " +
                "INNER JOIN category c ON c.id = wc.category_id"
        rows(connection, "SELECT wc.workspace_id, c.description, wc.is_active FROM movement_categories t ${reference} " +
                "ORDER BY c.description") == [[1L, "MIG_LINKED", true], [1L, "MIG_ORPHAN", false]]
        rows(connection, "SELECT wc.workspace_id, c.description, wc.is_active FROM budget t ${reference}") ==
                [[2L, "MIG_LINKED", false]]
        rows(connection, "SELECT c.description FROM category_rule t ${reference}") == [["MIG_ORPHAN"]]
        rows(connection, "SELECT wc.id FROM badges t ${reference}") == [[existing]]

        when:
        liquibase.update(new Contexts(), new LabelExpression())

        then:
        rows(connection, "SHOW TABLES LIKE 'category_rule'") == []

        cleanup:
        connection?.close()
    }
}
