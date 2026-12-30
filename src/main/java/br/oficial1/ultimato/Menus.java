package br.oficial1.ultimate;

import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

/** Todas as telas do /o1 menu. Cada ação reabre a tela já atualizada. */
final class Menus {
    private static final UltimateData DATA = Oficial1Ultimate.DATA;
    private static final UltimateWorldSystems WORLD = Oficial1Ultimate.WORLD;
    private static final String[] JOBS = {"construtor", "ferreiro", "minerador", "fazendeiro", "comerciante"};
    private static final int BACK = 49;
    private Menus() {}

    private static Gui screen(ServerPlayer p, String title) {
        Gui g = new Gui(title);
        g.button(BACK, Gui.icon(Items.ARROW, "§eVoltar", "Menu principal"), () -> main(p));
        return g;
    }
    private static ItemStack icon(Item item, String name, String... lore) { return Gui.icon(item, name, lore); }
    private static String or(String value) { return value.isBlank() ? "Nenhum" : value; }
    private static void result(ServerPlayer p, boolean ok, String success, String failure) {
        Oficial1Ultimate.tell(p, ok ? "§a" + success : "§c" + failure);
    }
    private static List<ServerPlayer> others(ServerPlayer p) {
        return p.level().getServer().getPlayerList().getPlayers().stream().filter(o -> o != p).limit(45).toList();
    }
    private static boolean admin(ServerPlayer p) {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    static void main(ServerPlayer p) {
        new Gui("OFICIAL1")
            .button(10, icon(Items.PLAYER_HEAD, "§ePerfil", "Seus dados"), () -> profile(p))
            .button(11, icon(Items.EMERALD, "§aEconomia", "Carteira, diária e pagamentos"), () -> economy(p))
            .button(12, icon(Items.GOLD_INGOT, "§6Banco", "Depositar e sacar"), () -> bank(p))
            .button(13, icon(Items.ANVIL, "§bEmpresas", "Sua empresa"), () -> company(p))
            .button(14, icon(Items.OAK_DOOR, "§eCasas", "Registro de casa"), () -> house(p))
            .button(15, icon(Items.IRON_PICKAXE, "§fProfissões", "Escolha um trabalho"), () -> jobs(p))
            .button(16, icon(Items.WRITABLE_BOOK, "§dMissões", "Resgate recompensas"), () -> missions(p))
            .button(19, icon(Items.POPPY, "§cAmigos", "Adicionar e remover"), () -> friends(p))
            .button(20, icon(Items.BONE, "§eMascotes", "Chamar e guardar"), () -> pets(p))
            .button(21, icon(Items.CHEST, "§6Leilão", "Comprar e vender itens"), () -> auction(p, 0))
            .button(22, icon(Items.IRON_BARS, "§7Prisão", "Sua situação"), () -> prison(p))
            .button(23, icon(Items.DIAMOND, "§bRanking", "Os 10 mais ricos"), () -> ranking(p))
            .button(24, icon(Items.PAPER, "§fJornal", "Últimas notícias"), () -> news(p))
            .open(p);
    }

    private static void profile(ServerPlayer p) {
        UltimateData.PlayerData x = DATA.player(p.getUUID());
        screen(p, "Perfil").info(22, icon(Items.PLAYER_HEAD, "§e" + p.getName().getString(),
            "Título: " + x.title, "Profissão: " + x.profession, "Nível: " + x.level + " | XP: " + x.xp,
            "Reputação: " + x.reputation, "Empresa: " + or(x.company), "Casa: " + or(x.house),
            "Mascote: " + or(x.pet))).open(p);
    }

    private static void economy(ServerPlayer p) {
        UltimateData.PlayerData x = DATA.player(p.getUUID());
        screen(p, "Economia")
            .info(20, icon(Items.EMERALD, "§aSaldo", "Carteira: $" + x.cash, "Banco: $" + x.bank))
            .button(22, icon(Items.CLOCK, "§eRecompensa diária", "$500 e 25 XP a cada 24h"), () -> {
                result(p, DATA.daily(p.getUUID(), System.currentTimeMillis()), "Recompensa recebida!", "Volte depois de 24 horas.");
                economy(p);
            })
            .button(24, icon(Items.GOLD_NUGGET, "§6Pagar jogador", "Escolha quem vai receber"), () -> payList(p))
            .open(p);
    }
    private static void payList(ServerPlayer p) {
        Gui g = screen(p, "Pagar quem?");
        int slot = 0;
        for (ServerPlayer o : others(p)) g.button(slot++, icon(Items.PLAYER_HEAD, "§e" + o.getName().getString()),
                () -> payAmount(p, o.getUUID()));
        g.open(p);
    }
    private static void payAmount(ServerPlayer p, UUID target) {
        Gui g = screen(p, "Pagar " + DATA.nameOf(target));
        int slot = 20;
        for (long value : new long[]{10, 100, 1000, 10000}) {
            g.button(slot++, icon(Items.EMERALD, "§aEnviar $" + value, "Sua carteira: $" + DATA.player(p.getUUID()).cash), () -> {
                result(p, DATA.pay(p.getUUID(), target, value), "Pagamento enviado.", "Saldo insuficiente.");
                payAmount(p, target);
            });
        }
        g.open(p);
    }

    private static void bank(ServerPlayer p) {
        UltimateData.PlayerData x = DATA.player(p.getUUID());
        Gui g = screen(p, "Banco").info(4, icon(Items.GOLD_INGOT, "§6Saldo", "Carteira: $" + x.cash, "Banco: $" + x.bank));
        long[] values = {100, 1000, x.cash};
        long[] outs = {100, 1000, x.bank};
        String[] labels = {"$100", "$1000", "tudo"};
        for (int i = 0; i < 3; i++) {
            long in = values[i], out = outs[i];
            g.button(20 + i * 2, icon(Items.EMERALD, "§aDepositar " + labels[i]), () -> {
                result(p, DATA.deposit(p.getUUID(), in), "Depósito feito.", "Saldo insuficiente."); bank(p);
            });
            g.button(29 + i * 2, icon(Items.GOLD_NUGGET, "§eSacar " + labels[i]), () -> {
                result(p, DATA.withdraw(p.getUUID(), out), "Saque feito.", "Saldo insuficiente."); bank(p);
            });
        }
        g.open(p);
    }

    private static void company(ServerPlayer p) {
        UUID id = p.getUUID();
        UltimateData.PlayerData x = DATA.player(id);
        Gui g = screen(p, "Empresas");
        if (x.company.isEmpty()) {
            String name = "Cia_" + p.getName().getString();
            g.button(4, icon(Items.ANVIL, "§aCriar " + name, "Custa $2500", "Outro nome: /o1 empresa criar <nome>"), () -> {
                result(p, DATA.createCompany(id, name), "Empresa criada!", "Saldo insuficiente ou nome em uso."); company(p);
            });
            int slot = 18;
            for (String invite : DATA.invitesFor(id).stream().limit(27).toList()) {
                g.button(slot++, icon(Items.PAPER, "§bAceitar convite: " + invite), () -> {
                    result(p, DATA.companyJoin(id, invite), "Você entrou na empresa.", "Convite indisponível."); company(p);
                });
            }
        } else {
            g.info(4, icon(Items.ANVIL, "§b" + x.company, String.valueOf(DATA.companyInfo(x.company))));
            g.button(20, icon(Items.EMERALD, "§aDepositar $100"), () -> {
                result(p, DATA.companyDeposit(id, 100), "Depositado.", "Saldo insuficiente."); company(p);
            });
            g.button(22, icon(Items.GOLD_INGOT, "§eSacar $100", "Somente o dono"), () -> {
                result(p, DATA.companyWithdraw(id, 100), "Sacado.", "Sem permissão ou caixa insuficiente."); company(p);
            });
            g.button(24, icon(Items.PLAYER_HEAD, "§bConvidar", "Somente o dono"), () -> inviteList(p));
            g.button(31, icon(Items.BARRIER, "§cSair da empresa", "O dono não pode sair"), () -> {
                result(p, DATA.companyLeave(id), "Você saiu.", "O dono não pode sair."); company(p);
            });
        }
        g.open(p);
    }
    private static void inviteList(ServerPlayer p) {
        Gui g = screen(p, "Convidar");
        int slot = 0;
        for (ServerPlayer o : others(p)) g.button(slot++, icon(Items.PLAYER_HEAD, "§e" + o.getName().getString()), () -> {
            boolean ok = DATA.companyInvite(p.getUUID(), o.getUUID());
            result(p, ok, "Convite enviado.", "Você precisa ser o dono e o alvo não pode ter empresa.");
            if (ok) Oficial1Ultimate.tell(o, "Você recebeu um convite. Veja em /o1 menu > Empresas.");
            company(p);
        });
        g.open(p);
    }

    private static void house(ServerPlayer p) {
        UUID id = p.getUUID();
        UltimateData.PlayerData x = DATA.player(id);
        Gui g = screen(p, "Casas");
        if (x.house.isEmpty()) {
            String name = "Casa_" + p.getName().getString();
            g.button(22, icon(Items.OAK_DOOR, "§aComprar " + name, "Custa $5000", "Não protege blocos (use /o1 terreno)"), () -> {
                result(p, DATA.buyHouse(id, name, 5000), "Casa registrada.", "Saldo insuficiente ou nome em uso."); house(p);
            });
        } else {
            g.button(22, icon(Items.OAK_DOOR, "§cVender " + x.house, "Devolve metade do preço"), () -> {
                result(p, DATA.sellHouse(id), "Casa vendida.", "Não foi possível vender."); house(p);
            });
        }
        g.open(p);
    }

    private static void jobs(ServerPlayer p) {
        Item[] icons = {Items.BRICKS, Items.ANVIL, Items.IRON_PICKAXE, Items.WHEAT, Items.EMERALD};
        String current = DATA.player(p.getUUID()).profession;
        Gui g = screen(p, "Profissões");
        for (int i = 0; i < JOBS.length; i++) {
            String job = JOBS[i];
            g.button(20 + i, icon(icons[i], "§e" + job, job.equals(current) ? "Profissão atual" : "Clique para escolher"), () -> {
                result(p, DATA.setProfession(p.getUUID(), job), "Profissão: " + job, "Profissão inválida."); jobs(p);
            });
        }
        g.open(p);
    }

    private static void missions(ServerPlayer p) {
        String[][] list = {{"perfil", "Consultar o perfil"}, {"profissao", "Ter uma profissão"},
                {"empresa", "Estar em uma empresa"}, {"amizade", "Ter um amigo"}};
        Gui g = screen(p, "Missões");
        int slot = 19;
        for (String[] m : list) {
            boolean done = DATA.player(p.getUUID()).completedMissions.contains(m[0]);
            g.button(slot, icon(done ? Items.BOOK : Items.WRITABLE_BOOK, "§d" + m[1],
                    done ? "Já resgatada" : "Clique para resgatar $300 e 40 XP"), () -> {
                result(p, DATA.claimDailyMission(p.getUUID(), m[0]), "Missão concluída!", "Já resgatada ou incompleta."); missions(p);
            });
            slot += 2;
        }
        g.open(p);
    }

    private static void friends(ServerPlayer p) {
        Gui g = screen(p, "Amigos");
        int slot = 0;
        for (String raw : DATA.player(p.getUUID()).friends.stream().limit(45).toList()) {
            UUID friend = UUID.fromString(raw);
            g.button(slot++, icon(Items.PLAYER_HEAD, "§a" + DATA.nameOf(friend), "Clique para remover"), () -> {
                result(p, DATA.removeFriend(p.getUUID(), friend), "Amizade removida.", "Não encontrado."); friends(p);
            });
        }
        g.button(53, icon(Items.POPPY, "§cAdicionar amigo"), () -> addFriend(p));
        g.open(p);
    }
    private static void addFriend(ServerPlayer p) {
        Gui g = screen(p, "Adicionar amigo");
        int slot = 0;
        for (ServerPlayer o : others(p)) g.button(slot++, icon(Items.PLAYER_HEAD, "§e" + o.getName().getString()), () -> {
            result(p, DATA.addFriend(p.getUUID(), o.getUUID()), "Amigo adicionado.", "Vocês já são amigos."); friends(p);
        });
        g.open(p);
    }

    private static void pets(ServerPlayer p) {
        Item[] icons = {Items.BONE, Items.COD, Items.LEAD, Items.SWEET_BERRIES, Items.FEATHER};
        Gui g = screen(p, "Mascotes");
        for (int i = 0; i < Pets.TYPES.size(); i++) {
            String type = Pets.TYPES.get(i);
            g.button(20 + i, icon(icons[i], "§e" + type, "Escolher e chamar"), () -> { Pets.choose(p, type); pets(p); });
        }
        g.button(30, icon(Items.COMPASS, "§aChamar"), () -> { Pets.call(p); pets(p); });
        g.button(32, icon(Items.CHEST, "§cGuardar"), () -> { Pets.store(p); pets(p); });
        g.open(p);
    }

    static void auction(ServerPlayer p, int page) {
        MinecraftServer server = p.level().getServer();
        List<Map.Entry<String, UltimateData.MarketListing>> all = new ArrayList<>(DATA.listings().entrySet());
        all.sort(Comparator.comparingLong((Map.Entry<String, UltimateData.MarketListing> e) -> e.getValue().created).reversed());
        int pages = Math.max(1, (all.size() + 44) / 45);
        int current = Math.max(0, Math.min(page, pages - 1));
        Gui g = screen(p, "Leilão " + (current + 1) + "/" + pages);
        for (int i = current * 45; i < Math.min(all.size(), current * 45 + 45); i++) {
            String id = all.get(i).getKey();
            UltimateData.MarketListing l = all.get(i).getValue();
            boolean mine = l.seller.equals(p.getUUID().toString());
            ItemStack item = Auction.decode(server, l.item);
            if (item.isEmpty()) item = new ItemStack(Items.BARRIER);
            Gui.decorate(item, null, "Preço: $" + l.price, "Vendedor: " + DATA.nameOf(UUID.fromString(l.seller)),
                    mine ? "Clique para cancelar" : "Clique para comprar");
            g.button(i - current * 45, item, () -> confirm(p, id, mine, current));
        }
        if (current > 0) g.button(45, icon(Items.ARROW, "§ePágina anterior"), () -> auction(p, current - 1));
        if (current < pages - 1) g.button(53, icon(Items.ARROW, "§ePróxima página"), () -> auction(p, current + 1));
        g.button(47, icon(Items.EMERALD, "§aVender um item"), () -> chooseItem(p));
        g.info(51, icon(Items.GOLD_INGOT, "§6Carteira: $" + DATA.player(p.getUUID()).cash));
        g.open(p);
    }
    private static void confirm(ServerPlayer p, String id, boolean mine, int page) {
        UltimateData.MarketListing l = DATA.listing(id);
        if (l == null) { auction(p, page); return; }
        ItemStack preview = Auction.decode(p.level().getServer(), l.item);
        if (preview.isEmpty()) preview = new ItemStack(Items.BARRIER);
        Gui g = screen(p, mine ? "Cancelar anúncio?" : "Confirmar compra?");
        g.info(13, preview);
        g.button(29, icon(Items.EMERALD, mine ? "§aCancelar e recuperar" : "§aComprar por $" + l.price), () -> {
            if (mine) Auction.cancel(p, id); else Auction.buy(p, id);
            auction(p, page);
        });
        g.button(33, icon(Items.BARRIER, "§cNão"), () -> auction(p, page));
        g.open(p);
    }
    private static void chooseItem(ServerPlayer p) {
        screen(p, "Clique no item a vender")
            .info(22, icon(Items.PAPER, "§eClique em um item do seu inventário", "A pilha inteira será anunciada"))
            .onInventoryClick(slot -> price(p, slot, p.getInventory().getItem(slot).copy(), 100))
            .open(p);
    }
    private static void price(ServerPlayer p, int slot, ItemStack item, long value) {
        Gui g = screen(p, "Preço: $" + value);
        g.info(13, item.copy());
        long[] steps = {1, 10, 100, 1000, 10000};
        for (int i = 0; i < steps.length; i++) {
            long step = steps[i];
            g.button(20 + i, icon(Items.EMERALD, "§a+" + step), () -> price(p, slot, item, Math.min(1_000_000_000L, value + step)));
            g.button(29 + i, icon(Items.GOLD_NUGGET, "§c-" + step), () -> price(p, slot, item, Math.max(1, value - step)));
        }
        g.button(40, icon(Items.CHEST, "§aAnunciar por $" + value), () -> { Auction.sell(p, slot, item, value); auction(p, 0); });
        g.open(p);
    }

    private static void prison(ServerPlayer p) {
        UltimateWorldSystems.Jail jail = WORLD.jailRecord(p.getUUID());
        String status = jail == null ? "Você está livre."
                : "Restam " + Math.max(1, (jail.until - System.currentTimeMillis() + 59_999) / 60_000) + " minuto(s).";
        Gui g = screen(p, "Prisão");
        g.button(4, icon(Items.IRON_BARS, "§7Sua situação", status, "Clique para atualizar"), () -> prison(p));
        if (admin(p)) {
            g.button(19, icon(Items.COMPASS, "§eDefinir cela aqui", "Raio 4"), () -> { if (admin(p)) Prison.setCell(p, 4); prison(p); });
            g.button(21, icon(Items.OAK_DOOR, "§aDefinir libertação aqui"), () -> { if (admin(p)) Prison.setReleasePoint(p); prison(p); });
            g.button(23, icon(Items.IRON_BARS, "§cPrender jogador"), () -> jailList(p));
            g.button(25, icon(Items.PAPER, "§bLibertar preso"), () -> releaseList(p));
        }
        g.open(p);
    }
    private static void jailList(ServerPlayer p) {
        Gui g = screen(p, "Prender quem?");
        int slot = 0;
        for (ServerPlayer o : others(p)) g.button(slot++, icon(Items.PLAYER_HEAD, "§e" + o.getName().getString()), () -> {
            Gui time = screen(p, "Por quanto tempo?");
            int at = 20;
            for (int minutes : new int[]{5, 15, 60}) {
                time.button(at, icon(Items.CLOCK, "§c" + minutes + " minutos"), () -> {
                    if (admin(p) && !o.hasDisconnected()) result(p, Prison.jail(o, minutes), "Jogador preso.", "Defina a cela primeiro.");
                    prison(p);
                });
                at += 2;
            }
            time.open(p);
        });
        g.open(p);
    }
    private static void releaseList(ServerPlayer p) {
        Gui g = screen(p, "Libertar quem?");
        int slot = 0;
        for (UUID id : WORLD.prisoners().stream().limit(45).toList()) {
            g.button(slot++, icon(Items.PLAYER_HEAD, "§e" + DATA.nameOf(id)), () -> {
                if (admin(p)) result(p, Prison.pardon(p.level().getServer(), id), "Pena encerrada.", "Registro não encontrado.");
                prison(p);
            });
        }
        g.open(p);
    }

    private static void ranking(ServerPlayer p) {
        Gui g = screen(p, "Ranking");
        int position = 0;
        for (UUID id : DATA.topPlayers(10)) {
            g.info(9 + position, icon(Items.PLAYER_HEAD, "§b" + (position + 1) + "º " + DATA.nameOf(id), "Patrimônio: $" + DATA.wealth(id)));
            position++;
        }
        g.open(p);
    }

    private static void news(ServerPlayer p) {
        Gui g = screen(p, "Jornal");
        List<String> news = WORLD.news();
        if (news.isEmpty()) g.info(22, icon(Items.PAPER, "§7Sem notícias ainda"));
        int slot = 9;
        for (String text : news) {
            g.button(slot++, icon(Items.PAPER, "§fNotícia", text.length() > 40 ? text.substring(0, 40) + "…" : text, "Clique para ler no chat"),
                    () -> { Oficial1Ultimate.tell(p, text); news(p); });
        }
        g.open(p);
    }
}
