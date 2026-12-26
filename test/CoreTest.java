import dev.krabs.enemyarmor.core.*;
import java.nio.file.*;
import java.util.*;

/** Plain-Java tests for the logic that does not need Minecraft. */
public class CoreTest {
    static int passed, failed;
    static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    static void check(String what, boolean ok) {
        if (ok) passed++; else { failed++; System.out.println("FAIL " + what); }
    }

    static Seen s(String id, int damage, int max, boolean mending) { return new Seen(id, damage, max, mending, 0); }

    static Observation obs(UUID id, String name, boolean hit, Seen... p) { return new Observation(id, name, 5, hit, false, p); }

    static Observation full(UUID id, int helmet, int chest, boolean hit) {
        return obs(id, "p", hit, s("helm", helmet, 407, true), s("chest", chest, 592, false), s("legs", 0, 555, false), Seen.EMPTY);
    }

    public static void main(String[] args) throws Exception {
        Tracker t = new Tracker();
        t.update(List.of(full(A, 0, 0, false)), 1000);
        PieceState helm = t.get(A).pieces[0];
        check("full reading before verification is unknown", helm.accuracy == Accuracy.UNKNOWN);

        t.update(List.of(full(A, 60, 0, true)), 1050);
        check("damage is exact", helm.accuracy == Accuracy.EXACT && helm.remaining == 347);
        check("combat loss counted", helm.combatLoss == 60);
        check("pieces independent", t.get(A).pieces[1].remaining == 592 && t.get(A).pieces[1].combatLoss == 0);
        check("other piece exact once server verified", t.get(A).pieces[1].accuracy == Accuracy.EXACT);
        check("empty slot is not present", !t.get(A).pieces[3].present());

        t.update(List.of(full(A, 20, 0, false)), 1100);
        check("mending updates current value", helm.remaining == 387 && helm.lastChange == PieceState.Change.MENDING_LIKELY);
        t.update(List.of(full(A, 20, 30, false)), 1150);
        t.update(List.of(full(A, 20, 10, false)), 1200);
        check("repair without mending has unknown cause", t.get(A).pieces[1].lastChange == PieceState.Change.REPAIR_UNKNOWN_CAUSE);
        t.update(List.of(full(A, 0, 10, false)), 1250);
        check("fully mended is exact and 100%", helm.accuracy == Accuracy.EXACT && helm.percent() == 100);

        t.update(List.of(full(A, 0, 10, false), full(B, 100, 200, false)), 1300);
        check("players independent", t.get(A).pieces[0].remaining == 407 && t.get(B).pieces[0].remaining == 307);
        t.update(List.of(full(B, 100, 200, false)), 1400);
        check("player out of range is outdated", !t.get(A).live && t.get(B).live);
        check("outdated player not ranked as live", t.ranked(A, 1400).size() == 1);
        t.update(List.of(full(A, 5, 10, false), full(B, 100, 200, false)), 1500);
        check("re-entering resumes", t.get(A).live && t.get(A).pieces[0].remaining == 402);
        check("target ranked first", t.ranked(B, 1500).get(0).uuid.equals(B));
        t.update(List.of(obs(A, "renamed", false, Seen.EMPTY, Seen.EMPTY, Seen.EMPTY, Seen.EMPTY)), 1600);
        check("rename keeps one profile", t.all().size() == 2 && t.get(A).name.equals("renamed"));

        Tracker br = new Tracker();
        br.update(List.of(full(A, 402, 0, true)), 0);
        br.update(List.of(obs(A, "p", true, Seen.EMPTY, Seen.EMPTY, Seen.EMPTY, Seen.EMPTY)), 50);
        PieceState broke = br.get(A).pieces[0];
        check("break detected", broke.broken && broke.percent() == 0 && broke.accuracy == Accuracy.ESTIMATED);
        check("healthy piece removed is not broken", !br.get(A).pieces[1].present());

        Tracker hidden = new Tracker();
        for (int i = 0; i < 3; i++) hidden.update(List.of(full(A, 0, 0, true)), i);
        check("hidden server stays unknown at first", hidden.get(A).pieces[0].accuracy == Accuracy.UNKNOWN);
        for (int i = 3; i < 10; i++) hidden.update(List.of(full(A, 0, 0, true)), i);
        PieceState h = hidden.get(A).pieces[0];
        check("hidden server becomes estimated, never exact", h.accuracy == Accuracy.ESTIMATED && h.remaining < 407);

        PieceState p = new PieceState();
        p.maxDurability = 528; p.remaining = 527;
        check("99% not 100%", p.percent() == 99);
        p.remaining = 1;
        check("1% not 0%", p.percent() == 1);
        p.remaining = 347;
        Config c = new Config();
        p.accuracy = Accuracy.EXACT;
        check("66% is yellow", p.percent() == 66 && c.durabilityColor(p).equals(c.colorYellow));
        p.remaining = 0;
        check("0% is broken color", c.durabilityColor(p).equals(c.colorBroken));
        p.accuracy = Accuracy.UNKNOWN;
        check("unknown has its own color", c.durabilityColor(p).equals(c.colorUnknown));

        Path dir = Files.createTempDirectory("krabs");
        ProfileStore store = new ProfileStore(dir);
        store.save("Play.Example.net:25565", t.all());
        List<PlayerRecord> back = store.load("play.example.net:25565", 30, 2000);
        check("profiles reload", back.size() == 2);
        check("reloaded profiles are outdated", back.stream().noneMatch(r -> r.live));
        check("servers separated", store.load("other.example.net", 30, 2000).isEmpty());
        check("old profiles expire", store.load("play.example.net:25565", 1, 3 * 86_400_000L).isEmpty());
        Files.writeString(store.fileFor("bad"), "{not json");
        check("corrupt profile file ignored", store.load("bad", 30, 0).isEmpty());

        Path cf = dir.resolve("c.json");
        Files.writeString(cf, "{\"trackingDistance\": 9999, \"colorRed\": \"oops\", \"displayMode\": \"NOPE\"}");
        Config loaded = Config.load(cf);
        check("config clamps and repairs", loaded.trackingDistance == 128 && loaded.colorRed.equals("#FF5555")
                && loaded.displayMode == Config.DisplayMode.TARGET);
        Files.writeString(cf, "garbage{{");
        check("broken config falls back", Config.load(cf).trackingDistance == 32 && Files.exists(dir.resolve("c.json.broken")));

        double[] mid = Projection.toScreen(0, 0, 10, 0, 0, 70, 800, 600);
        check("ahead projects to center", Math.abs(mid[0] - 400) < 1e-6 && Math.abs(mid[1] - 300) < 1e-6);
        check("behind is hidden", Projection.toScreen(0, 0, -10, 0, 0, 70, 800, 600) == null);
        check("facing south, +X is on the left", Projection.toScreen(1, 0, 10, 0, 0, 70, 800, 600)[0] < 400);
        check("higher is higher on screen", Projection.toScreen(0, 1, 10, 0, 0, 70, 800, 600)[1] < 300);
        double[] f = Projection.forward(37, 25);
        double[] c2 = Projection.toScreen(f[0] * 8, f[1] * 8, f[2] * 8, 37, 25, 90, 800, 600);
        check("rotated camera centers its look point", Math.abs(c2[0] - 400) < 1e-6 && Math.abs(c2[1] - 300) < 1e-6);
        check("angle", Math.abs(Projection.angleTo(1, 0, 1, 0, 0) - 45) < 1e-6);

        Tracker perf = new Tracker();
        List<Observation> many = new ArrayList<>();
        for (int i = 0; i < 100; i++) many.add(full(new UUID(1, i), i + 1, i, false));
        long start = System.nanoTime();
        for (int i = 0; i < 2000; i++) perf.update(many, i);
        double ms = (System.nanoTime() - start) / 2000 / 1e6;
        System.out.printf("tracking core, 100 players: %.3f ms per scan%n", ms);

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
