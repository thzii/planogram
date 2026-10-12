package com.planogram.planogrambackend.media.migration;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import io.minio.MinioClient;
import org.bson.Document;
import java.sql.DriverManager;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Standalone main only: never boots Spring, Hibernate, Kafka or application services. */
public final class LegacyMediaMigrationTool {
    public static void main(String[] args) {
        if (args.length == 1 && "--help".equals(args[0])) {
            System.out.println("LegacyMediaMigrationTool [--dry-run|--migrate]. Default: read-only inventory/content checks. Configuration: existing process environment keys. Never deletes objects or changes policies.");return;
        }
        try {
            if (args.length > 1 || (args.length == 1 && !Set.of("--dry-run", "--migrate").contains(args[0])))
                throw new IllegalArgumentException("Unsupported mode");
            boolean migrate = args.length == 1 && "--migrate".equals(args[0]);
            String legacy = env("MINIO_BUCKET"), endpoint = env("MINIO_ENDPOINT");
            String target = System.getenv("MINIO_PRIVATE_BUCKET");
            if (target == null || target.isBlank()) target = legacy + "-private";
            var client = MinioClient.builder().endpoint(endpoint).credentials(env("MINIO_ACCESS_KEY"), env("MINIO_SECRET_KEY")).build();
            var storage = new LegacyMediaStorage(client, legacy, target);
            String jdbc = "jdbc:mariadb://" + env("MARIADB_HOST") + ":" + env("MARIADB_PORT") + "/" + env("MARIADB_DATABASE");
            var connectionString = new ConnectionString(env("MONGODB_URI"));
            if (connectionString.getDatabase() == null) throw new IllegalArgumentException("Mongo database must be explicit");
            try (var sql = DriverManager.getConnection(jdbc, env("MARIADB_USERNAME"), env("MARIADB_PASSWORD"));
                 var mongo = MongoClients.create(connectionString)) {
                sql.setReadOnly(!migrate);
                var records = new LegacyMediaRecords(sql, mongo.getDatabase(connectionString.getDatabase()));
                var engine = new LegacyMediaMigration(endpoint, legacy, storage, records);
                // Complete ownership inventory and legacy listing before any migration writes.
                var entries = engine.inventory(records.inventory());
                var legacyObjects = storage.legacyObjects();
                if (migrate) storage.requirePrivate();
                var counts = new TreeMap<String, Integer>();
                int copied = 0, verified = 0, updated = 0, failed = 0;
                for (var entry : entries) {
                    if (entry.sourceKey() != null) legacyObjects.remove(entry.sourceKey());
                    var result = engine.process(entry, migrate);
                    counts.merge(result.outcome(), 1, Integer::sum);
                    if (result.copied()) copied++;if (result.verified()) verified++;if (result.updated()) updated++;
                    if (Set.of("FAILED", "CONFLICT").contains(result.outcome())) failed++;
                    System.out.println(new Document("kind", entry.reference().kind()).append("id", String.valueOf(entry.reference().id()))
                            .append("organization", entry.reference().organization()).append("classification", entry.classification())
                            .append("outcome", result.outcome()).append("reason", result.reason()).toJson());
                }
                for (String orphan : legacyObjects) System.out.println(new Document("classification", "ORPHAN_OBJECT")
                        .append("keySha256", LegacyMediaMigration.sha256(orphan.getBytes(StandardCharsets.UTF_8))).toJson());
                System.out.println(new Document("mode", migrate ? "MIGRATE" : "DRY_RUN").append("counts", counts)
                        .append("orphanObjects", legacyObjects.size()).append("copied", copied).append("verified", verified)
                        .append("dbUpdated", updated).append("failed", failed).append("legacyPolicyChanged", false)
                        .append("safeToDisableLegacyPublicAccess", false).toJson());
                if (failed > 0) System.exit(2);
            }
        } catch (Exception ignored) {
            System.err.println("Migration stopped: configuration, schema, inventory or storage unavailable. No legacy policy was changed. Inspect prerequisites without logging credentials.");
            System.exit(1);
        }
    }
    private static String env(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Required configuration missing");
        return value;
    }
}
