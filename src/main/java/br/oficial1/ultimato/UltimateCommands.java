package br.oficial1.ultimate;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class UltimateCommands {
    static final org.slf4j.Logger LOG = Oficial1Ultimate.LOGGER;
    private static final UltimateData DATA = Oficial1Ultimate.DATA;
    private UltimateCommands() {}

    private static Component msg(String text) {
        return Component.literal("§6§lOFICIAL1 §8» §r" + text);
    }
    private static void ok(CommandSourceStack source, String text) {
        source.sendSuccess(() -> msg(text), false);
    }
    private static int fail(CommandSourceStack source, String text) {
        source.sendFailure(msg(text)); return 0;
    }
    private static ServerPlayer player(CommandSourceStack source) throws CommandSyntaxException {
        return source.getPlayerOrException();
    }
    private static Map<UUID,String> onlineNames(CommandSourceStack source) {
        Map<UUID,String> result = new HashMap<>();
        source.getServer().getPlayerList().getPlayers().forEach(p -> result.put(p.getUUID(), p.getName().getString()));
        return result;
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("o1")
            .then(Commands.literal("ajuda").executes(c -> {
                ok(c.getSource(), "Comandos: menu, leilao, perfil, profissao, titulo, saldo, depositar, sacar, pagar, diaria, empresa, casa, pet, missoes, conquistas, amigos, reputacao, cidade, ranking, terreno e jornal.");
                ok(c.getSource(), "Admin: /o1 admin dinheiro <jogador> <valor> | /o1 admin eleicao finalizar");
                return 1;
            }))
            .then(Commands.literal("perfil").executes(c -> {
                ServerPlayer p = player(c.getSource()); UltimateData.PlayerData x = DATA.player(p.getUUID());
                ok(c.getSource(), "Perfil de " + p.getName().getString() + "\nProfissão: " + x.profession +
                        "\nTítulo: " + x.title + "\nNível: " + x.level + " | XP: " + x.xp +
                        "\nCarteira: $" + x.cash + " | Banco: $" + x.bank +
                        "\nReputação: " + x.reputation + "\nEmpresa: " + empty(x.company) +
                        "\nCasa: " + empty(x.house) + "\nMascote escolhido: " + empty(x.pet));
                return 1;
            }))
            .then(Commands.literal("profissao").then(Commands.argument("nome", StringArgumentType.word())
                .suggests((c,b) -> { for (String s : new String[]{"construtor","ferreiro","minerador","fazendeiro","comerciante"}) b.suggest(s); return b.buildFuture(); })
                .executes(c -> {
                    ServerPlayer p = player(c.getSource()); String job = StringArgumentType.getString(c,"nome");
                    if (!DATA.setProfession(p.getUUID(), job)) return fail(c.getSource(),"Profissão inválida.");
                    ok(c.getSource(),"Profissão definida: §e" + job + "§a. A primeira escolha vale 10 XP."); return 1;
                })))
            .then(Commands.literal("titulo").then(Commands.argument("nome", StringArgumentType.greedyString()).executes(c -> {
                ServerPlayer p = player(c.getSource()); String title = StringArgumentType.getString(c,"nome").trim();
                if (title.isBlank() || title.length() > 24) return fail(c.getSource(),"O título deve ter de 1 a 24 caracteres.");
                DATA.player(p.getUUID()).title = title; ok(c.getSource(),"Título alterado para §b" + title); return 1;
            })))
            .then(Commands.literal("saldo").executes(c -> {
                ServerPlayer p = player(c.getSource()); UltimateData.PlayerData x = DATA.player(p.getUUID());
                ok(c.getSource(),"Carteira: §6$" + x.cash + " §7| Banco: §6$" + x.bank); return 1;
            }))
            .then(Commands.literal("depositar").then(Commands.argument("valor", LongArgumentType.longArg(1)).executes(c -> {
                ServerPlayer p = player(c.getSource()); long n = LongArgumentType.getLong(c,"valor");
                if (!DATA.deposit(p.getUUID(),n)) return fail(c.getSource(),"Saldo insuficiente ou valor inválido.");
                ok(c.getSource(),"Você depositou §6$" + n); return 1;
            })))
            .then(Commands.literal("sacar").then(Commands.argument("valor", LongArgumentType.longArg(1)).executes(c -> {
                ServerPlayer p = player(c.getSource()); long n = LongArgumentType.getLong(c,"valor");
                if (!DATA.withdraw(p.getUUID(),n)) return fail(c.getSource(),"Saldo bancário insuficiente.");
                ok(c.getSource(),"Você sacou §6$" + n); return 1;
            })))
            .then(Commands.literal("pagar").then(Commands.argument("jogador",StringArgumentType.word())
                .then(Commands.argument("valor",LongArgumentType.longArg(1)).executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    ServerPlayer target = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                    if (target == null) return fail(c.getSource(),"O jogador precisa estar online.");
                    long n = LongArgumentType.getLong(c,"valor");
                    if (!DATA.pay(p.getUUID(),target.getUUID(),n)) return fail(c.getSource(),"Não foi possível transferir. Confira o saldo.");
                    ok(c.getSource(),"Você enviou §6$" + n + "§r para " + target.getName().getString());
                    target.sendSystemMessage(msg("Você recebeu §6$" + n + "§r de " + p.getName().getString())); return 1;
                }))))
            .then(Commands.literal("diaria").executes(c -> {
                ServerPlayer p = player(c.getSource());
                if (!DATA.daily(p.getUUID(),System.currentTimeMillis())) return fail(c.getSource(),"Sua recompensa diária já foi resgatada. Volte depois de 24 horas.");
                ok(c.getSource(),"Recompensa diária: §6$500 §ae 25 XP."); return 1;
            }))
            .then(Commands.literal("empresa")
                .then(Commands.literal("criar").then(Commands.argument("nome",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); String n = StringArgumentType.getString(c,"nome");
                    if (!DATA.createCompany(p.getUUID(),n)) return fail(c.getSource(),"Não foi possível criar. Custa $2500, o nome deve ser único e você não pode ter outra empresa.");
                    ok(c.getSource(),"Empresa §e" + n + " §acriada!"); return 1;
                })))
                .then(Commands.literal("info").then(Commands.argument("nome",StringArgumentType.word()).executes(c -> {
                    String info = DATA.companyInfo(StringArgumentType.getString(c,"nome"));
                    if (info == null) return fail(c.getSource(),"Empresa não encontrada.");
                    ok(c.getSource(),info); return 1;
                })))
                .then(Commands.literal("depositar").then(Commands.argument("valor",LongArgumentType.longArg(1)).executes(c -> {
                    ServerPlayer p = player(c.getSource()); long n = LongArgumentType.getLong(c,"valor");
                    if (!DATA.companyDeposit(p.getUUID(),n)) return fail(c.getSource(),"Entre em uma empresa e confira seu saldo.");
                    ok(c.getSource(),"Depósito empresarial: §6$" + n); return 1;
                })))
                .then(Commands.literal("sacar").then(Commands.argument("valor",LongArgumentType.longArg(1)).executes(c -> {
                    ServerPlayer p = player(c.getSource()); long n = LongArgumentType.getLong(c,"valor");
                    if (!DATA.companyWithdraw(p.getUUID(),n)) return fail(c.getSource(),"Somente o dono pode sacar do caixa da empresa.");
                    ok(c.getSource(),"Retirada empresarial: §6$" + n); return 1;
                })))
                .then(Commands.literal("convidar").then(Commands.argument("jogador",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    ServerPlayer target = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                    if (target == null || !DATA.companyInvite(p.getUUID(),target.getUUID())) return fail(c.getSource(),"Você precisa ser dono de uma empresa e o jogador deve estar online e sem empresa.");
                    target.sendSystemMessage(msg("Você recebeu um convite empresarial. Use /o1 empresa aceitar " + p.getName().getString()));
                    ok(c.getSource(),"Convite enviado."); return 1;
                })))
                .then(Commands.literal("aceitar").then(Commands.argument("empresa",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); String n = StringArgumentType.getString(c,"empresa");
                    if (!DATA.companyJoin(p.getUUID(),n)) return fail(c.getSource(),"Convite não encontrado ou você já pertence a uma empresa.");
                    ok(c.getSource(),"Você entrou na empresa §e" + n); return 1;
                })))
                .then(Commands.literal("sair").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    if (!DATA.companyLeave(p.getUUID())) return fail(c.getSource(),"O dono não pode sair; transfira a empresa ou encerre-a primeiro.");
                    ok(c.getSource(),"Você saiu da empresa."); return 1;
                })))
            .then(Commands.literal("casa")
                .then(Commands.literal("comprar").then(Commands.argument("nome",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); String n = StringArgumentType.getString(c,"nome");
                    if (!DATA.buyHouse(p.getUUID(),n,5000)) return fail(c.getSource(),"A casa custa $5000; nome deve ser único e você só pode registrar uma casa.");
                    ok(c.getSource(),"Casa registrada: §e" + n + "§a. Observação: este registro não protege blocos do mundo."); return 1;
                })))
                .then(Commands.literal("vender").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    if (!DATA.sellHouse(p.getUUID())) return fail(c.getSource(),"Você não possui uma casa registrada.");
                    ok(c.getSource(),"Casa vendida pela metade do preço."); return 1;
                })))
            .then(Commands.literal("pet")
                .then(Commands.literal("guardar").executes(c -> { Pets.store(player(c.getSource())); return 1; }))
                .then(Commands.literal("chamar").executes(c -> Pets.call(player(c.getSource())) ? 1 : 0))
                .then(Commands.argument("tipo",StringArgumentType.word())
                    .suggests((c,b) -> { for (String s : Pets.TYPES) b.suggest(s); return b.buildFuture(); })
                    .executes(c -> Pets.choose(player(c.getSource()), StringArgumentType.getString(c,"tipo")) ? 1 : 0)))
            .then(Commands.literal("missoes")
                .then(Commands.literal("lista").executes(c -> {
                    ok(c.getSource(),"Missões: perfil (consulte /o1 perfil); profissao (escolha /o1 profissao construtor); empresa (crie /o1 empresa criar nome); amizade (adicione /o1 amigos adicionar jogador). Cada missão pode ser resgatada uma vez."); return 1;
                }))
                .then(Commands.literal("resgatar").then(Commands.argument("missao",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); String m = StringArgumentType.getString(c,"missao");
                    if (!DATA.claimDailyMission(p.getUUID(),m)) return fail(c.getSource(),"Missão inválida, já resgatada ou objetivo ainda não concluído.");
                    ok(c.getSource(),"Missão concluída! §6$300 §ae 40 XP."); return 1;
                }))))
            .then(Commands.literal("conquistas").executes(c -> {
                ServerPlayer p = player(c.getSource()); var x = DATA.player(p.getUUID());
                ok(c.getSource(),"Conquistas: " + x.achievements.size() + " | Missões concluídas: " + x.completedMissions.size() + " | Nível: " + x.level);
                return 1;
            }))
            .then(Commands.literal("amigos")
                .then(Commands.literal("lista").executes(c -> {
                    ServerPlayer p = player(c.getSource()); String list = DATA.friends(p.getUUID(),onlineNames(c.getSource()));
                    ok(c.getSource(),"Amigos: " + (list.isBlank() ? "nenhum" : list)); return 1;
                }))
                .then(Commands.literal("adicionar").then(Commands.argument("jogador",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); ServerPlayer t = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                    if (t == null || !DATA.addFriend(p.getUUID(),t.getUUID())) return fail(c.getSource(),"Jogador offline, já é amigo ou nome inválido.");
                    ok(c.getSource(),"Agora você e " + t.getName().getString() + " são amigos."); return 1;
                })))
                .then(Commands.literal("remover").then(Commands.argument("jogador",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); ServerPlayer t = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                    if (t == null || !DATA.removeFriend(p.getUUID(),t.getUUID())) return fail(c.getSource(),"Jogador precisa estar online e na sua lista.");
                    ok(c.getSource(),"Amizade removida."); return 1;
                }))))
            .then(Commands.literal("reputacao").then(Commands.argument("jogador",StringArgumentType.word()).executes(c -> {
                ServerPlayer p = player(c.getSource()); ServerPlayer t = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                if (t == null || !DATA.commend(p.getUUID(),t.getUUID())) return fail(c.getSource(),"Jogador offline, você não pode avaliar a si mesmo ou já elogiou este jogador.");
                ok(c.getSource(),"Você elogiou " + t.getName().getString() + "."); t.sendSystemMessage(msg("Você recebeu +1 de reputação!")); return 1;
            })))
            .then(Commands.literal("cidade")
                .then(Commands.literal("candidatar").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    if (!DATA.nominate(p.getUUID())) return fail(c.getSource(),"Você já está inscrito como candidato.");
                    ok(c.getSource(),"Candidatura registrada!"); return 1;
                }))
                .then(Commands.literal("votar").then(Commands.argument("jogador",StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = player(c.getSource()); ServerPlayer t = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                    if (t == null || !DATA.vote(p.getUUID(),t.getUUID())) return fail(c.getSource(),"Candidato não encontrado ou não está inscrito.");
                    ok(c.getSource(),"Voto registrado para " + t.getName().getString()); return 1;
                })))
                .then(Commands.literal("resultado").executes(c -> {
                    ok(c.getSource(),"Eleição: " + DATA.electionResults(onlineNames(c.getSource())) + "\nPrefeito atual: " + (DATA.mayor().isBlank() ? "não definido" : DATA.nameOf(UUID.fromString(DATA.mayor())))); return 1;
                })))
            .then(Commands.literal("ranking").executes(c -> {
                ok(c.getSource(),"Ranking de patrimônio:\n" + DATA.leaderboard()); return 1;
            }))
            .then(Commands.literal("admin").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("dinheiro").then(Commands.argument("jogador",StringArgumentType.word())
                    .then(Commands.argument("valor",LongArgumentType.longArg(1)).executes(c -> {
                        ServerPlayer t = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c,"jogador"));
                        if (t == null) return fail(c.getSource(),"Jogador precisa estar online.");
                        long n = LongArgumentType.getLong(c,"valor");
                        if (!DATA.addCash(t.getUUID(),n)) return fail(c.getSource(),"Valor inválido.");
                        ok(c.getSource(),"Adicionado §6$" + n + " §7para " + t.getName().getString()); return 1;
                    }))))
                .then(Commands.literal("eleicao").then(Commands.literal("finalizar").executes(c -> {
                    if (!DATA.finishElection()) return fail(c.getSource(),"Não há candidatos para finalizar a eleição.");
                    ok(c.getSource(),"Eleição finalizada. Consulte /o1 cidade resultado."); return 1;
                }))))
            .then(Commands.literal("terreno")
                .then(Commands.literal("proteger").then(Commands.argument("raio", com.mojang.brigadier.arguments.IntegerArgumentType.integer(4, 32)).executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    int radius = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "raio");
                    if (!Oficial1Ultimate.WORLD.claim(p, radius)) return fail(c.getSource(), "Área sobreposta ou raio inválido.");
                    ok(c.getSource(), "Terreno protegido! Raio: " + radius + " blocos."); return 1;
                })))
                .then(Commands.literal("remover").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    if (!Oficial1Ultimate.WORLD.unclaim(p)) return fail(c.getSource(), "Você não está dentro de um terreno seu.");
                    ok(c.getSource(), "Proteção removida."); return 1;
                }))
                .then(Commands.literal("info").executes(c -> {
                    String info = Oficial1Ultimate.WORLD.claimInfo(player(c.getSource()));
                    if (info == null) return fail(c.getSource(), "Você não possui terreno protegido neste local.");
                    ok(c.getSource(), info); return 1;
                })))
            .then(Commands.literal("jornal").then(Commands.literal("ler").executes(c -> {
                var list = Oficial1Ultimate.WORLD.news();
                ok(c.getSource(), list.isEmpty() ? "O jornal ainda não tem notícias." : "Últimas notícias:\n" + String.join("\n", list));
                return 1;
            })))
            .then(Commands.literal("admin").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("anunciar").then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                    String text = StringArgumentType.getString(c, "texto");
                    if (text.length() > 180) return fail(c.getSource(), "Aviso limitado a 180 caracteres.");
                    Oficial1Ultimate.WORLD.announce(text);
                    c.getSource().getServer().getPlayerList().broadcastSystemMessage(msg("§eNotícia: §f" + text), false);
                    ok(c.getSource(), "Notícia publicada no jornal."); return 1;
                })))
                .then(Commands.literal("boss").then(Commands.literal("invocar").executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    c.getSource().getServer().getCommands().performPrefixedCommand(
                        c.getSource().getServer().createCommandSourceStack().withLevel(p.level()).withPosition(p.position()),
                        "summon minecraft:wither ~ ~1 ~");
                    ok(c.getSource(), "Wither invocado para o evento. Prepare os jogadores!"); return 1;
                })))
                .then(Commands.literal("prisao").then(Commands.argument("jogador", StringArgumentType.word())
                    .then(Commands.argument("minutos", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10080)).executes(c -> {
                        ServerPlayer target = c.getSource().getServer().getPlayerList().getPlayerByName(StringArgumentType.getString(c, "jogador"));
                        if (target == null) return fail(c.getSource(), "Jogador precisa estar online.");
                        int mins = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "minutos");
                        if (!Prison.jail(target, mins)) return fail(c.getSource(), "Configure a cela antes: /o1 admin cela");
                        ok(c.getSource(), target.getName().getString() + " preso por " + mins + " minuto(s)."); return 1;
                    }))))
                .then(Commands.literal("prisao-limpar").then(Commands.argument("jogador", StringArgumentType.word()).executes(c -> {
                    String name = StringArgumentType.getString(c, "jogador");
                    ServerPlayer target = c.getSource().getServer().getPlayerList().getPlayerByName(name);
                    UUID id = target != null ? target.getUUID() : DATA.idByName(name);
                    if (id == null || !Prison.pardon(c.getSource().getServer(), id)) return fail(c.getSource(), "Registro de prisão não encontrado.");
                    ok(c.getSource(), "Pena encerrada. Se estiver offline, será libertado ao entrar."); return 1;
                })))
                .then(Commands.literal("cela")
                    .executes(c -> { Prison.setCell(player(c.getSource()), 4); return 1; })
                    .then(Commands.argument("raio", com.mojang.brigadier.arguments.IntegerArgumentType.integer(2, 32)).executes(c -> {
                        Prison.setCell(player(c.getSource()), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "raio")); return 1;
                    })))
                .then(Commands.literal("liberacao").executes(c -> { Prison.setReleasePoint(player(c.getSource())); return 1; })))
            .then(Commands.literal("menu").executes(c -> { Menus.main(player(c.getSource())); return 1; }))
            .then(Commands.literal("leilao")
                .executes(c -> { Menus.auction(player(c.getSource()), 0); return 1; })
                .then(Commands.literal("vender").then(Commands.argument("preco", LongArgumentType.longArg(1, 1_000_000_000L)).executes(c -> {
                    ServerPlayer p = player(c.getSource());
                    int slot = p.getInventory().getSelectedSlot();
                    return Auction.sell(p, slot, p.getInventory().getItem(slot).copy(), LongArgumentType.getLong(c, "preco")) ? 1 : 0;
                }))))
        );
    }
    private static String empty(String value) { return value == null || value.isBlank() ? "Nenhum" : value; }
}
