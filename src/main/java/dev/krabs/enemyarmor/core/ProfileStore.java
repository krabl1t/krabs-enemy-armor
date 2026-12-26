package dev.krabs.enemyarmor.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** One JSON file per server or world, so profiles never mix between them. */
public final class ProfileStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path dir;

    public ProfileStore(Path dir) { this.dir = dir; }

    public Path fileFor(String serverKey) {
        String key = serverKey.toLowerCase(Locale.ROOT);
        String safe = key.replaceAll("[^a-z0-9.-]", "_");
        if (safe.length() > 60) safe = safe.substring(0, 60);
        return dir.resolve(safe + "-" + Integer.toHexString(key.hashCode()) + ".json");
    }

    public List<PlayerRecord> load(String serverKey, int expireDays, long now) {
        List<PlayerRecord> out = new ArrayList<>();
        try {
            Path f = fileFor(serverKey);
            if (!Files.exists(f)) return out;
            PlayerRecord[] all = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), PlayerRecord[].class);
            if (all == null) return out;
            for (PlayerRecord r : all) {
                if (r == null || r.uuid == null || r.pieces == null || r.pieces.length != 4) continue;
                if (Arrays.stream(r.pieces).anyMatch(p -> p == null || p.accuracy == null)) continue;
                if (expireDays > 0 && now - r.lastSeenMillis > expireDays * 86_400_000L) continue;
                out.add(r);
            }
        } catch (IOException | RuntimeException ignored) { }
        return out;
    }

    public void save(String serverKey, Collection<PlayerRecord> records) {
        try {
            Files.createDirectories(dir);
            Path f = fileFor(serverKey);
            Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(records.toArray(new PlayerRecord[0])), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { }
    }

    public void delete(String serverKey) {
        try { Files.deleteIfExists(fileFor(serverKey)); } catch (IOException ignored) { }
    }
}
