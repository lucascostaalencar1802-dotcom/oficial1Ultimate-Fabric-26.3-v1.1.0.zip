package br.oficial1.ultimate;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Queue;

public final class Oficial1Ultimate implements ModInitializer {
    public static final String MOD_ID = "oficial1ultimate";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final UltimateData DATA = new UltimateData();
    public static final UltimateWorldSystems WORLD = new UltimateWorldSystems();
    private static final Queue<Runnable> NEXT_TICK = new ArrayDeque<>();
    private static int ticks;

    /** Executa no fim do tick (somente na thread do servidor). */
    static void later(Runnable task) { NEXT_TICK.add(task); }

    static Component msg(String text) { return Component.literal("§6§lOFICIAL1 §8» §r" + text); }
    static void tell(ServerPlayer p, String text) { p.sendSystemMessage(msg(text)); }

    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> { DATA.load(server); WORLD.load(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Pets.removeAll();
            DATA.save(server); WORLD.save(); NEXT_TICK.clear();
        });

        // Um único tick: cada sistema só percorre seus próprios registros ativos.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (int i = NEXT_TICK.size(); i > 0; i--) NEXT_TICK.remove().run();
            ticks++;
            if (ticks % 2 == 0) Pets.move(server);
            if (ticks % 20 == 0) { Pets.maintain(server); Prison.enforceAll(server); }
            if (ticks % 6000 == 0) DATA.save(server);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            DATA.player(p.getUUID()).name = p.getName().getString();
            later(() -> Prison.enforce(server, p.getUUID()));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Pets.despawn(handler.getPlayer().getUUID()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                later(() -> Prison.enforce(newPlayer.level().getServer(), newPlayer.getUUID())));

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> Pets.onLoad(entity));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !Pets.isPet(entity));
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                Pets.isPet(entity) ? InteractionResult.FAIL : InteractionResult.PASS);

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!(player instanceof ServerPlayer sp)) return true;
            if (WORLD.isJailed(sp.getUUID())) { tell(sp, "§cVocê está preso."); return false; }
            boolean allowed = WORLD.canBuild(sp, world, pos);
            if (!allowed) tell(sp, "§cTerreno protegido por outro jogador.");
            return allowed;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            boolean blocked = WORLD.isJailed(sp.getUUID());
            Item held = player.getItemInHand(hand).getItem();
            if (!blocked && (held instanceof BlockItem || held instanceof BucketItem)) {
                BlockPos target = hit.getBlockPos().relative(hit.getDirection());
                blocked = !WORLD.canBuild(sp, world, hit.getBlockPos()) || !WORLD.canBuild(sp, world, target);
            }
            if (!blocked) return InteractionResult.PASS;
            tell(sp, "§cVocê não pode fazer isso aqui.");
            sp.containerMenu.sendAllDataToRemote();
            return InteractionResult.FAIL;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> UltimateCommands.register(dispatcher));
        LOGGER.info("Oficial1Ultimate inicializado.");
    }
}
