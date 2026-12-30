package br.oficial1.ultimate;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Leilão de preço fixo. O item anunciado sai do inventário e fica retido (escrow)
 * no arquivo de dados até ser vendido ou cancelado. Tudo roda na thread do servidor,
 * então duas compras do mesmo anúncio nunca acontecem ao mesmo tempo.
 */
final class Auction {
    private static final UltimateData DATA = Oficial1Ultimate.DATA;
    private Auction() {}

    static boolean sell(ServerPlayer p, int slot, ItemStack expected, long price) {
        ItemStack current = p.getInventory().getItem(slot);
        if (expected.isEmpty() || !ItemStack.matches(current, expected)) return fail(p, "O item mudou ou sua mão está vazia.");
        if (price <= 0 || price > 1_000_000_000L) return fail(p, "Preço inválido.");
        if (!DATA.canList(p.getUUID())) return fail(p, "Limite de anúncios atingido ou leilão indisponível.");
        String json = encode(server(p), current);
        if (json == null) return fail(p, "Este item não pode ser anunciado.");
        ItemStack held = current.copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        DATA.addListing(p.getUUID(), json, price);
        if (!persist(p)) Oficial1Ultimate.tell(p, "§eAviso: falha ao gravar no disco; veja o log do servidor.");
        Oficial1Ultimate.tell(p, "§aAnunciado: " + held.getCount() + "x " + held.getHoverName().getString() + " por $" + price);
        return true;
    }

    static boolean buy(ServerPlayer p, String id) {
        UltimateData.MarketListing l = DATA.listing(id);
        if (l == null) return fail(p, "Esse anúncio não está mais disponível.");
        if (l.seller.equals(p.getUUID().toString())) return fail(p, "Você não pode comprar o próprio anúncio.");
        ItemStack item = decode(server(p), l.item);
        if (item.isEmpty()) return fail(p, "O item deste anúncio não pôde ser lido.");
        if (p.getInventory().getFreeSlot() < 0) return fail(p, "Libere um espaço no inventário.");
        if (!DATA.purchase(id, p.getUUID())) return fail(p, "Saldo insuficiente na carteira.");
        String name = item.getHoverName().getString();
        int count = item.getCount();
        p.getInventory().add(item);
        persist(p);
        Oficial1Ultimate.tell(p, "§aCompra concluída: " + count + "x " + name);
        ServerPlayer seller = server(p).getPlayerList().getPlayer(UUID.fromString(l.seller));
        if (seller != null) Oficial1Ultimate.tell(seller, "§aVocê vendeu " + count + "x " + name + " por $" + l.price);
        return true;
    }

    static boolean cancel(ServerPlayer p, String id) {
        UltimateData.MarketListing l = DATA.listing(id);
        if (l == null || !l.seller.equals(p.getUUID().toString())) return fail(p, "Anúncio não encontrado.");
        ItemStack item = decode(server(p), l.item);
        if (item.isEmpty()) return fail(p, "O item não pôde ser lido; ele continua guardado.");
        if (p.getInventory().getFreeSlot() < 0) return fail(p, "Libere um espaço no inventário.");
        if (!DATA.removeListing(id)) return false;
        p.getInventory().add(item);
        persist(p);
        Oficial1Ultimate.tell(p, "§aAnúncio cancelado e item devolvido.");
        return true;
    }

    /** Grava o leilão e os inventários juntos para reduzir o risco de duplicar em uma queda. */
    private static boolean persist(ServerPlayer p) {
        MinecraftServer server = server(p);
        boolean saved = DATA.save(server);
        server.getPlayerList().saveAll();
        return saved;
    }

    static String encode(MinecraftServer server, ItemStack stack) {
        return ItemStack.CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), stack)
                .result().map(JsonElement::toString).orElse(null);
    }
    static ItemStack decode(MinecraftServer server, String json) {
        try {
            return ItemStack.CODEC.parse(server.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                    JsonParser.parseString(json)).result().orElse(ItemStack.EMPTY);
        } catch (RuntimeException e) {
            Oficial1Ultimate.LOGGER.warn("Item de leilão ilegível", e);
            return ItemStack.EMPTY;
        }
    }
    private static MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }
    private static boolean fail(ServerPlayer p, String text) { Oficial1Ultimate.tell(p, "§c" + text); return false; }
}
