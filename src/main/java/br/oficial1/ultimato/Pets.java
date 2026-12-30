package br.oficial1.ultimate;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mascotes vanilla sem IA, movidos pelo mod. O UUID de todo mascote começa com uma
 * marca fixa: cópias antigas salvas em chunks são reconhecidas e removidas ao carregar.
 */
final class Pets {
    static final List<String> TYPES = List.of("cachorro", "gato", "lobo", "raposa", "papagaio");
    private static final long MARK = 0x4F31_5045_5400_4001L;
    private static final Map<UUID, Mob> ACTIVE = new HashMap<>();
    private Pets() {}

    static boolean isPet(Entity e) { return e.getUUID().getMostSignificantBits() == MARK; }

    static boolean choose(ServerPlayer p, String type) {
        if (!Oficial1Ultimate.DATA.setPet(p.getUUID(), type)) {
            Oficial1Ultimate.tell(p, "§cMascote inválido.");
            return false;
        }
        despawn(p.getUUID());
        return call(p);
    }

    static boolean call(ServerPlayer p) {
        UltimateData.PlayerData data = Oficial1Ultimate.DATA.player(p.getUUID());
        if (data.pet.isEmpty()) {
            Oficial1Ultimate.tell(p, "§cEscolha um mascote primeiro: /o1 pet <tipo>");
            return false;
        }
        despawn(p.getUUID());
        data.petActive = true;
        if (!spawn(p, data.pet)) return false;
        Oficial1Ultimate.tell(p, "§aSeu " + data.pet + " está com você.");
        return true;
    }

    static void store(ServerPlayer p) {
        Oficial1Ultimate.DATA.player(p.getUUID()).petActive = false;
        despawn(p.getUUID());
        Oficial1Ultimate.tell(p, "§eMascote guardado.");
    }

    static void despawn(UUID owner) {
        Mob pet = ACTIVE.remove(owner);
        if (pet != null) pet.discard();
    }

    static void removeAll() {
        ACTIVE.values().forEach(Entity::discard);
        ACTIVE.clear();
    }

    static void onLoad(Entity e) {
        if (isPet(e) && !ACTIVE.containsValue(e)) Oficial1Ultimate.later(e::discard);
    }

    private static boolean spawn(ServerPlayer p, String type) {
        if (p.isSpectator() || !p.isAlive()) return false;
        String vanilla = switch (type) {
            case "gato" -> "cat";
            case "raposa" -> "fox";
            case "papagaio" -> "parrot";
            default -> "wolf";
        };
        Entity entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(vanilla))
                .create(p.level(), EntitySpawnReason.COMMAND);
        if (!(entity instanceof Mob mob)) return false;
        mob.setUUID(new UUID(MARK, ThreadLocalRandom.current().nextLong()));
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        if (type.equals("cachorro")) mob.setBaby(true);
        mob.setCustomName(Component.literal("§e" + type + " de " + p.getName().getString()));
        mob.setCustomNameVisible(true);
        mob.setPos(p.getX() + 1, p.getY(), p.getZ() + 1);
        ACTIVE.put(p.getUUID(), mob);
        if (!p.level().addFreshEntity(mob)) {
            ACTIVE.remove(p.getUUID());
            return false;
        }
        return true;
    }

    /** A cada segundo: recria quem sumiu (troca de dimensão, morte, chunk descarregado). */
    static void maintain(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UltimateData.PlayerData data = Oficial1Ultimate.DATA.player(p.getUUID());
            if (!data.petActive || data.pet.isEmpty()) continue;
            Mob pet = ACTIVE.get(p.getUUID());
            if (pet == null || pet.isRemoved() || pet.level() != p.level() || !p.isAlive() || p.isSpectator()) {
                despawn(p.getUUID());
                spawn(p, data.pet);
            } else if (data.pet.equals("cachorro")) {
                pet.setBaby(true);
            }
        }
    }

    /** Aproxima cada mascote ativo do dono. */
    static void move(MinecraftServer server) {
        ACTIVE.forEach((owner, pet) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (p == null || pet.isRemoved() || pet.level() != p.level()) return;
            double dx = p.getX() - pet.getX(), dy = p.getY() - pet.getY(), dz = p.getZ() - pet.getZ();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < 2.5 && Math.abs(dy) < 1) return;
            if (distance > 12) {
                pet.setPos(p.getX(), p.getY(), p.getZ());
                return;
            }
            double step = distance < 2.5 ? 0 : Math.min(0.6, distance - 2.5) / distance;
            pet.setPos(pet.getX() + dx * step, pet.getY() + Math.max(-0.6, Math.min(0.6, dy)), pet.getZ() + dz * step);
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            pet.setYRot(yaw);
            pet.setYHeadRot(yaw);
            pet.setYBodyRot(yaw);
        });
    }
}
