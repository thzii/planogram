package com.planogram.planogrambackend.media.migration;

import com.planogram.planogrambackend.media.service.MinioServiceImpl;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Explicit offline migration engine. No Spring component or request-path integration. */
public final class LegacyMediaMigration {
    public record Reference(String kind, Object id, String organization, String folder, String url, String ownershipProblem) {}
    public record Entry(Reference reference, String sourceKey, String classification, String reason) {}
    public record Result(Entry entry, String outcome, String reason, boolean copied, boolean verified, boolean updated) {}
    public interface Storage {
        byte[] readLegacy(String key) throws Exception;
        void requirePrivate() throws Exception;
        byte[] readTargetIfPresent(String key) throws Exception;
        boolean createTargetOnly(String key, byte[] bytes, String mime) throws Exception;
    }
    public interface Records { boolean replaceIfUnchanged(Reference reference, String newUrl) throws Exception; }
    private final URI endpoint;
    private final String legacyBucket;
    private final Storage storage;
    private final Records records;
    public LegacyMediaMigration(String endpoint, String legacyBucket, Storage storage, Records records) {
        this.endpoint = URI.create(endpoint);this.legacyBucket = legacyBucket;this.storage = storage;this.records = records;
    }

    public List<Entry> inventory(List<Reference> references) {
        List<Entry> entries = new ArrayList<>();
        for (Reference reference : references) {
            String url = reference.url();
            if (url == null || url.isBlank()) continue;
            if (reference.ownershipProblem() != null || reference.organization() == null
                    || !Set.of("products", "inspections").contains(reference.folder())
                    || !reference.organization().matches("[A-Za-z0-9_-]{1,64}") || "SYSTEM".equals(reference.organization())) {
                entries.add(new Entry(reference, sourceKey(url), "AMBIGUOUS", "Ownership unavailable or inconsistent"));continue;
            }
            if (url.startsWith("/api/media/files/")) {
                String prefix = "/api/media/files/" + reference.organization() + "/" + reference.folder() + "/";
                boolean valid = url.startsWith(prefix) && url.substring(prefix.length()).matches(
                        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|gif|bmp|wbmp)");
                entries.add(new Entry(reference, null, valid ? "ALREADY_PRIVATE" : "AMBIGUOUS",
                        valid ? "Managed reference; no rewrite" : "Managed URL ownership/format mismatch"));continue;
            }
            String key = sourceKey(url);
            entries.add(new Entry(reference, key, key == null ? "SKIPPED" : "ELIGIBLE",
                    key == null ? "External or unsupported legacy URL" : "Authoritative database ownership"));
        }
        Map<String, Set<String>> owners = new HashMap<>();
        for (Entry entry : entries) if (entry.sourceKey() != null) {
            owners.computeIfAbsent(entry.sourceKey(), ignored -> new HashSet<>()).add(entry.classification().equals("ELIGIBLE")
                    ? entry.reference().organization() : "<unresolved>");
        }
        return entries.stream().map(entry -> entry.sourceKey() != null
                && (owners.get(entry.sourceKey()).size() > 1 || owners.get(entry.sourceKey()).contains("<unresolved>"))
                ? new Entry(entry.reference(), entry.sourceKey(), "AMBIGUOUS", "Shared or unresolved object ownership") : entry).toList();
    }

    String sourceKey(String value) {
        try {
            URI uri = URI.create(value);
            if (!Objects.equals(uri.getScheme(), endpoint.getScheme()) || !Objects.equals(uri.getHost(), endpoint.getHost())
                    || uri.getPort() != endpoint.getPort() || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
                    || uri.getHost() == null || !uri.getRawPath().startsWith("/" + legacyBucket + "/")) return null;
            String key = uri.getPath().substring(legacyBucket.length() + 2);
            if (key.isBlank() || key.contains("\\") || Arrays.asList(key.split("/", -1)).contains("..")
                    || Arrays.asList(key.split("/", -1)).contains(".") || key.chars().anyMatch(Character::isISOControl)) return null;
            return key;
        } catch (Exception ignored) { return null; }
    }

    public Result process(Entry entry, boolean migrate) {
        if (!entry.classification().equals("ELIGIBLE")) return new Result(entry, entry.classification(), entry.reason(), false, false, false);
        boolean copied = false, verified = false;
        String stage = "Legacy object read";
        try {
            byte[] bytes = storage.readLegacy(entry.sourceKey());
            stage = "Image content validation";
            String format = format(bytes);
            if (!migrate) return new Result(entry, "DRY_RUN", "Legacy image accessible and validated", false, false, false);
            stage = "Private bucket validation";
            storage.requirePrivate();
            Reference reference = entry.reference();
            String hash = sha256(bytes);
            String identity = reference.organization() + "\n" + reference.folder() + "\n" + entry.sourceKey() + "\n" + hash;
            String id = UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)) + "." + format;
            String key = "organizations/" + reference.organization() + "/" + reference.folder() + "/" + id;
            stage = "Private target read";
            byte[] target = storage.readTargetIfPresent(key);
            if (target == null) {
                stage = "Conditional private copy";
                copied = storage.createTargetOnly(key, bytes, mime(format));
                stage = "Private copy readback";
                target = storage.readTargetIfPresent(key);
            }
            if (target == null || target.length != bytes.length || !hash.equals(sha256(target)))
                return new Result(entry, "FAILED", "Private copy verification failed", copied, false, false);
            verified = true;
            // A changed source must not update a database reference to stale bytes.
            stage = "Legacy source revalidation";
            if (!hash.equals(sha256(storage.readLegacy(entry.sourceKey()))))
                return new Result(entry, "FAILED", "Legacy bytes changed during migration", copied, true, false);
            stage = "Private bucket revalidation";
            storage.requirePrivate();
            stage = "Conditional database URL update";
            boolean updated = records.replaceIfUnchanged(reference, "/api/media/files/" + reference.organization() + "/" + reference.folder() + "/" + id);
            return new Result(entry, updated ? "UPDATED" : "CONFLICT", updated ? "Verified copy; URL updated" : "Database reference/ownership changed",
                    copied, verified, updated);
        } catch (Exception ignored) {
            // SDK/JDBC exceptions may contain credentials, URLs or SQL values; never print them.
            return new Result(entry, "FAILED", stage + " failed", copied, verified, false);
        }
    }

    static String sha256(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    static String format(byte[] bytes) throws Exception {
        if (bytes.length == 0 || bytes.length > MinioServiceImpl.MAX_BYTES) throw new IllegalArgumentException("Unsupported image size");
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("Unsupported image");
            var reader = readers.next();
            try {
                reader.setInput(input);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > 20_000_000) throw new IllegalArgumentException("Unsupported dimensions");
                reader.read(0);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if ("jpeg".equals(format)) format = "jpg";
                mime(format);return format;
            } finally { reader.dispose(); }
        }
    }
    static String mime(String format) {
        return switch (format) {
            case "png" -> "image/png";case "jpg" -> "image/jpeg";case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";case "wbmp" -> "image/vnd.wap.wbmp";
            default -> throw new IllegalArgumentException("Unsupported format");
        };
    }
}
