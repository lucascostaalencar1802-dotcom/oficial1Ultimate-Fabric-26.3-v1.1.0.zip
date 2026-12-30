package br.oficial1.ultimate;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;

/** Prisão: o tempo é contado pelo relógio real, inclusive com o jogador offline. */
final class Prison {
    private static final UltimateWorldSystems WORLD = Oficial1Ultimate.WORLD;
    private Prison() {}

    static UltimateWorldSystems.Position here(ServerPlayer p) {
        UltimateWorldSystems.Position pos = new UltimateWorldSystems.Position();
        pos.dimension = p.level().dimension().identifier().toString();
        pos.x = p.getX(); pos.y = p.getY(); pos.z = p.getZ();
        pos.yaw = p.getYRot(); pos.pitch = p.getXRot();
        return pos;
    }

    static void setCell(ServerPlayer p, int radius) {
        UltimateWorldSystems.Position pos = here(p);
        pos.radius = radius;
        WORLD.setCell(pos);
        Oficial1Ultimate.tell(p, "§aCela definida aqui, raio de " + radius + " blocos.");
    }

    static void setReleasePoint(ServerPlayer p) {
        WORLD.setReleasePoint(here(p));
        Oficial1Ultimate.tell(p, "§aPonto de libertação definido.");
    }

    static boolean jail(ServerPlayer target, int minutes) {
        if (WORLD.cell() == null) return false;
        WORLD.jail(target.getUUID(), target.getName().getString(),
                System.currentTimeMillis() + minutes * 60_000L, here(target));
        Oficial1Ultimate.tell(target, "§cVocê foi preso por " + minutes + " minuto(s).");
        enforce(target.level().getServer(), target.getUUID());
        return true;
    }

    static boolean pardon(MinecraftServer server, UUID id) {
        UltimateWorldSystems.Jail jail = WORLD.jailRecord(id);
        if (jail == null) return false;
        jail.until = System.currentTimeMillis();
        WORLD.save();
        enforce(server, id);
        return true;
    }

    static void enforceAll(MinecraftServer server) {
        for (UUID id : WORLD.prisoners()) enforce(server, id);
    }

    static void enforce(MinecraftServer server, UUID id) {
        UltimateWorldSystems.Jail jail = WORLD.jailRecord(id);
        if (jail == null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p == null || !p.isAlive()) return; // liberta ou reposiciona quando voltar

        if (jail.until > 0 && System.currentTimeMillis() >= jail.until) {
            if (!teleport(server, p, jail.previous)) teleport(server, p, WORLD.releasePoint());
            WORLD.release(id);
            Oficial1Ultimate.tell(p, "§aSua pena terminou. Você está livre.");
            return;
        }
        UltimateWorldSystems.Position cell = WORLD.cell();
        if (cell == null) return;
        double dx = p.getX() - cell.x, dy = p.getY() - cell.y, dz = p.getZ() - cell.z;
        boolean outside = !p.level().dimension().identifier().toString().equals(cell.dimension)
                || dx * dx + dy * dy + dz * dz > (double) cell.radius * cell.radius;
        if (outside) teleport(server, p, cell);
    }

    private static boolean teleport(MinecraftServer server, ServerPlayer p, UltimateWorldSystems.Position pos) {
        if (pos == null) return false;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(pos.dimension)));
        if (level == null) return false;
        p.stopRiding();
        p.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), pos.yaw, pos.pitch, true);
        return true;
    }
}
