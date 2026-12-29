package tn.esprit.mission.config;

import java.sql.DatabaseMetaData;
import java.util.Locale;
import javax.sql.DataSource;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Creation events precede executions; existing MySQL schemas need the nullable column too. */
@Component
@Order(0)
public class MissionOutboxSchemaMigration implements ApplicationRunner {
    private final DataSource dataSource;
    public MissionOutboxSchemaMigration(DataSource dataSource) { this.dataSource = dataSource; }

    @Override public void run(ApplicationArguments arguments) throws Exception {
        try (var connection = dataSource.getConnection()) {
            var metadata = connection.getMetaData();
            var product = metadata.getDatabaseProductName().toLowerCase(Locale.ROOT);
            if (!product.contains("mysql") && !product.contains("mariadb")) return;
            boolean required = false;
            try (var column = metadata.getColumns(connection.getCatalog(), null,
                    "mission_event_outbox", "execution_id")) {
                required = column.next() && column.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls;
            }
            if (required) {
                try (var statement = connection.createStatement()) {
                    statement.executeUpdate("ALTER TABLE mission_event_outbox MODIFY COLUMN execution_id BIGINT NULL");
                }
            }
        }
    }
}
