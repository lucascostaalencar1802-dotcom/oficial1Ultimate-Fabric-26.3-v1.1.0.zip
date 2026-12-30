package br.oficial1.ultimate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Persistent world features: protected plots, server news and jail records. */
public final class UltimateWorldSystems {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("oficial1ultimate-world.json");
    private final Map<String, Claim> claims = new LinkedHashMap<>();
    private final Map<String, Jail> jailed = new HashMap<>();
    private final List<String> news = new ArrayList<>();
    private Position cell, releasePoint;
    private boolean loadFailed;

    public synchronized void load() {
        claims.clear(); jailed.clear(); news.clear(); cell = null; releasePoint = null; loadFailed = false;
        if (!Files.exists(FILE)) return;
        try (Reader r = Files.newBufferedReader(FILE)) {
            Snapshot s = GSON.fromJson(r, Snapshot.class);
            if (s == null) { loadFailed = true; return; }
            cell = s.cell; releasePoint = s.releasePoint;
            if (s.claims != null) claims.putAll(s.claims);
            if (s.jailed != null) jailed.putAll(s.jailed);
            if (s.news != null) news.addAll(s.news);
        } catch (Exception e) { loadFailed = true; Oficial1Ultimate.LOGGER.error("Could not load world data", e); }
    }
    public synchronized void save() {
        if (loadFailed) return;
        try {
            Files.createDirectories(FILE.getParent()); Snapshot s = new Snapshot();
            s.claims.putAll(claims); s.jailed.putAll(jailed); s.news.addAll(news); s.cell = cell; s.releasePoint = releasePoint;
            Path tmp = FILE.resolveSibling(FILE.getFileName()+".tmp");
            try (Writer w = Files.newBufferedWriter(tmp)) { GSON.toJson(s,w); }
            try { Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
            catch (Exception ignored) { Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception e) { Oficial1Ultimate.LOGGER.error("Could not save world data",e); }
    }
    public synchronized boolean claim(ServerPlayer p, int radius) {
        if (radius < 4 || radius > 32) return false;
        // Limites fixos para impedir crescimento ilimitado dos dados de proteção.
        String owner = p.getUUID().toString();
        long owned = claims.values().stream().filter(old -> old.owner.equals(owner)).count();
        if (owned >= 3 || claims.size() >= 5000) return false;
        BlockPos pos=p.blockPosition(); Claim c=new Claim(); c.owner=owner;
        c.dimension=p.level().dimension().identifier().toString(); c.x1=pos.getX()-radius; c.x2=pos.getX()+radius;
        c.z1=pos.getZ()-radius; c.z2=pos.getZ()+radius; c.y1=p.level().getMinY(); c.y2=p.level().getMaxY();
        for (Claim old:claims.values()) if(old.dimension.equals(c.dimension)&&overlap(c,old)) return false;
        claims.put(UUID.randomUUID().toString(),c); save(); return true;
    }
    public synchronized boolean unclaim(ServerPlayer p) {
        boolean removed=claims.entrySet().removeIf(e -> e.getValue().owner.equals(p.getUUID().toString()) &&
            e.getValue().dimension.equals(p.level().dimension().identifier().toString()) && inside(e.getValue(),p.blockPosition()));
        if(removed) save(); return removed;
    }
    public synchronized boolean canBuild(ServerPlayer p, Level level, BlockPos pos) {
        String dim=level.dimension().identifier().toString();
        for(Claim c:claims.values()) if(c.dimension.equals(dim)&&inside(c,pos)&&!c.owner.equals(p.getUUID().toString())) return false;
        return true;
    }
    public synchronized String claimInfo(ServerPlayer p) {
        return claims.values().stream().filter(c->c.owner.equals(p.getUUID().toString())&&c.dimension.equals(p.level().dimension().identifier().toString()))
            .map(c->"Área protegida: X "+c.x1+" até "+c.x2+", Z "+c.z1+" até "+c.z2).findFirst().orElse(null);
    }
    public synchronized void announce(String text) { news.add(0,text); while(news.size()>10) news.remove(news.size()-1); save(); }
    public synchronized List<String> news() { return List.copyOf(news); }
    public synchronized Position cell() { return cell; }
    public synchronized Position releasePoint() { return releasePoint; }
    public synchronized void setCell(Position p) { cell = p; save(); }
    public synchronized void setReleasePoint(Position p) { releasePoint = p; save(); }
    /** previous só é guardado na primeira prisão, para não virar a própria cela. */
    public synchronized void jail(UUID id, String name, long until, Position previous) {
        Jail j = jailed.computeIfAbsent(id.toString(), k -> new Jail());
        j.name = name; j.until = until;
        if (j.previous == null) j.previous = previous;
        save();
    }
    public synchronized Jail jailRecord(UUID id) { return jailed.get(id.toString()); }
    public synchronized boolean release(UUID id) { boolean b = jailed.remove(id.toString()) != null; if (b) save(); return b; }
    public synchronized boolean isJailed(UUID id) { return jailed.containsKey(id.toString()); }
    public synchronized List<UUID> prisoners() { return jailed.keySet().stream().map(UUID::fromString).toList(); }
    private static boolean inside(Claim c,BlockPos p){return p.getX()>=c.x1&&p.getX()<=c.x2&&p.getZ()>=c.z1&&p.getZ()<=c.z2&&p.getY()>=c.y1&&p.getY()<=c.y2;}
    private static boolean overlap(Claim a,Claim b){return a.x1<=b.x2&&a.x2>=b.x1&&a.z1<=b.z2&&a.z2>=b.z1;}
    private static final class Snapshot { Map<String,Claim> claims=new LinkedHashMap<>();Map<String,Jail> jailed=new HashMap<>();List<String> news=new ArrayList<>();Position cell,releasePoint; }
    private static final class Claim { String owner="",dimension="";int x1,x2,y1,y2,z1,z2; }
    public static final class Jail { public String name = ""; public long until; public Position previous; }
    public static final class Position {
        public String dimension = ""; public double x, y, z; public float yaw, pitch; public int radius = 4;
    }
}
