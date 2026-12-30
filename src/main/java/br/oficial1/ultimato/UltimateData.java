package br.oficial1.ultimate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Armazenamento central de todos os módulos.
 * Os dados ficam em config/oficial1ultimate-data.json.
 */
public final class UltimateData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type SAVE_TYPE = new TypeToken<SaveData>() {}.getType();

    private final Map<UUID, PlayerData> players = new HashMap<>();
    private final Map<String, CompanyData> companies = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, HouseData> houses = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, MarketListing> market = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> cityCandidates = new LinkedHashSet<>();
    private final Map<String, Set<String>> votes = new HashMap<>();
    private String mayor = "";
    private Path file;
    private boolean loadFailed;

    public static final int MAX_LISTINGS_PER_PLAYER = 10, MAX_LISTINGS = 500;

    /** false quando o arquivo existe mas não pôde ser lido: nada é gravado por cima dele. */
    public synchronized boolean available() { return !loadFailed; }

    public synchronized void load(MinecraftServer server) {
        file = FabricLoader.getInstance().getConfigDir().resolve("oficial1ultimate-data.json");
        players.clear(); companies.clear(); houses.clear(); market.clear();
        cityCandidates.clear(); votes.clear(); mayor = "";
        loadFailed = false;
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            SaveData data = GSON.fromJson(reader, SAVE_TYPE);
            if (data == null) { loadFailed = true; return; }
            if (data.players != null) data.players.forEach((id, p) -> {
                try { players.put(UUID.fromString(id), p == null ? new PlayerData() : p); }
                catch (IllegalArgumentException ignored) { }
            });
            if (data.companies != null) companies.putAll(data.companies);
            if (data.houses != null) houses.putAll(data.houses);
            if (data.market != null) market.putAll(data.market);
            if (data.cityCandidates != null) cityCandidates.addAll(data.cityCandidates);
            if (data.votes != null) votes.putAll(data.votes);
            mayor = Objects.requireNonNullElse(data.mayor, "");
            sanitize();
            UltimateCommands.LOG.info("Dados carregados: {} perfis, {} empresas.", players.size(), companies.size());
        } catch (Exception e) {
            loadFailed = true;
            UltimateCommands.LOG.error("Não foi possível carregar os dados; o arquivo original foi preservado.", e);
        }
    }

    public synchronized boolean save(MinecraftServer server) {
        if (loadFailed) return false;
        if (file == null) file = FabricLoader.getInstance().getConfigDir().resolve("oficial1ultimate-data.json");
        SaveData data = new SaveData();
        players.forEach((id, p) -> data.players.put(id.toString(), p));
        data.companies.putAll(companies);
        data.houses.putAll(houses);
        data.market.putAll(market);
        data.cityCandidates.addAll(cityCandidates);
        data.votes.putAll(votes);
        data.mayor = mayor;
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp)) { GSON.toJson(data, writer); }
            try { Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
            catch (Exception ignored) { Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (Exception e) {
            UltimateCommands.LOG.error("Erro ao salvar os dados do Oficial1Ultimate.", e);
            return false;
        }
    }

    private void sanitize() {
        players.values().forEach(p -> {
            if (p.friends == null) p.friends = new HashSet<>();
            if (p.achievements == null) p.achievements = new HashSet<>();
            if (p.completedMissions == null) p.completedMissions = new HashSet<>();
            if (p.commended == null) p.commended = new HashSet<>();
            if (p.name == null) p.name = "";
            if (p.cash < 0) p.cash = 0;
            if (p.bank < 0) p.bank = 0;
        });
        companies.values().forEach(c -> {
            if (c.members == null) c.members = new HashSet<>();
            if (c.invites == null) c.invites = new HashSet<>();
            if (c.balance < 0) c.balance = 0;
        });
    }

    public synchronized PlayerData player(UUID id) { return players.computeIfAbsent(id, k -> new PlayerData()); }
    public synchronized boolean setProfession(UUID id, String job) {
        String value = job.toLowerCase(Locale.ROOT);
        if (!Set.of("construtor", "ferreiro", "minerador", "fazendeiro", "comerciante").contains(value)) return false;
        PlayerData p = player(id);
        if (p.profession.equals("Nenhuma")) addXp(id, 10); // XP só na primeira escolha
        p.profession = value;
        return true;
    }
    public synchronized boolean addCash(UUID id, long amount) {
        if (amount <= 0 || Long.MAX_VALUE - player(id).cash < amount) return false;
        player(id).cash += amount; return true;
    }
    public synchronized boolean removeCash(UUID id, long amount) {
        PlayerData p = player(id);
        if (amount <= 0 || p.cash < amount) return false;
        p.cash -= amount; return true;
    }
    public synchronized boolean deposit(UUID id, long amount) {
        PlayerData p = player(id);
        if (amount <= 0 || p.cash < amount || Long.MAX_VALUE - p.bank < amount) return false;
        p.cash -= amount; p.bank += amount; return true;
    }
    public synchronized boolean withdraw(UUID id, long amount) {
        PlayerData p = player(id);
        if (amount <= 0 || p.bank < amount || Long.MAX_VALUE - p.cash < amount) return false;
        p.bank -= amount; p.cash += amount; return true;
    }
    public synchronized boolean pay(UUID from, UUID to, long amount) {
        if (from.equals(to) || !removeCash(from, amount)) return false;
        if (!addCash(to, amount)) { addCash(from, amount); return false; }
        return true;
    }
    public synchronized boolean daily(UUID id, long now) {
        PlayerData p = player(id);
        if (p.lastDaily > 0 && now - p.lastDaily < 86_400_000L) return false;
        p.lastDaily = now; p.cash += 500; p.xp += 25; levelUp(p); return true;
    }
    public synchronized void addXp(UUID id, int amount) {
        if (amount <= 0) return;
        PlayerData p = player(id);
        p.xp += amount;
        levelUp(p);
    }
    private void levelUp(PlayerData p) {
        while (p.xp >= p.level * 100) {
            p.xp -= p.level * 100;
            p.level++;
            p.cash += 250L * p.level;
        }
    }

    public synchronized boolean createCompany(UUID owner, String name) {
        String n = cleanName(name, 24);
        PlayerData p = player(owner);
        if (n == null || !p.company.isEmpty() || companies.containsKey(n) || p.cash < 2500) return false;
        p.cash -= 2500;
        CompanyData c = new CompanyData();
        c.owner = owner.toString(); c.members.add(owner.toString());
        companies.put(n, c); p.company = n;
        return true;
    }
    public synchronized String companyInfo(String name) {
        CompanyData c = companies.get(name);
        if (c == null) return null;
        return "Empresa " + name + " | membros: " + c.members.size() + " | caixa: $" + c.balance;
    }
    public synchronized boolean companyDeposit(UUID id, long amount) {
        PlayerData p = player(id); CompanyData c = companies.get(p.company);
        if (c == null || amount <= 0 || p.cash < amount || Long.MAX_VALUE - c.balance < amount) return false;
        p.cash -= amount; c.balance += amount; return true;
    }
    public synchronized boolean companyWithdraw(UUID id, long amount) {
        PlayerData p = player(id); CompanyData c = companies.get(p.company);
        if (c == null || !c.owner.equals(id.toString()) || amount <= 0 || c.balance < amount) return false;
        c.balance -= amount; p.cash += amount; return true;
    }
    public synchronized boolean companyInvite(UUID owner, UUID target) {
        CompanyData c = companies.get(player(owner).company);
        if (c == null || !c.owner.equals(owner.toString()) || !player(target).company.isEmpty()) return false;
        c.invites.add(target.toString()); return true;
    }
    public synchronized boolean companyJoin(UUID id, String companyName) {
        CompanyData c = companies.get(companyName);
        if (c == null || !c.invites.remove(id.toString()) || !player(id).company.isEmpty()) return false;
        c.members.add(id.toString()); player(id).company = companyName; return true;
    }
    public synchronized boolean companyLeave(UUID id) {
        PlayerData p = player(id); CompanyData c = companies.get(p.company);
        if (c == null || c.owner.equals(id.toString())) return false;
        c.members.remove(id.toString()); p.company = ""; return true;
    }

    public synchronized boolean buyHouse(UUID id, String name, long price) {
        String n = cleanName(name, 32);
        PlayerData p = player(id);
        if (n == null || houses.containsKey(n) || !p.house.isEmpty() || price <= 0 || p.cash < price) return false;
        p.cash -= price;
        HouseData h = new HouseData(); h.owner = id.toString(); h.price = price;
        houses.put(n, h); p.house = n; return true;
    }
    public synchronized boolean sellHouse(UUID id) {
        PlayerData p = player(id); HouseData h = houses.get(p.house);
        if (h == null || !h.owner.equals(id.toString())) return false;
        p.cash += h.price / 2; houses.remove(p.house); p.house = ""; return true;
    }

    public synchronized boolean setPet(UUID id, String pet) {
        String v = pet.toLowerCase(Locale.ROOT);
        if (!Set.of("gato", "cachorro", "lobo", "raposa", "papagaio").contains(v)) return false;
        player(id).pet = v; return true;
    }
    public synchronized boolean claimDailyMission(UUID id, String mission) {
        PlayerData p = player(id);
        String key = mission.toLowerCase(Locale.ROOT);
        if (!Set.of("perfil", "profissao", "empresa", "amizade").contains(key) || p.completedMissions.contains(key)) return false;
        boolean done = switch (key) {
            case "perfil" -> true;
            case "profissao" -> !p.profession.equals("Nenhuma");
            case "empresa" -> !p.company.isEmpty();
            case "amizade" -> !p.friends.isEmpty();
            default -> false;
        };
        if (!done) return false;
        p.completedMissions.add(key); p.cash += 300; p.xp += 40; levelUp(p); return true;
    }
    public synchronized boolean commend(UUID from, UUID to) {
        if (from.equals(to)) return false;
        PlayerData a = player(from);
        if (a.commended.contains(to.toString())) return false;
        a.commended.add(to.toString());
        player(to).reputation++;
        return true;
    }
    public synchronized boolean addFriend(UUID from, UUID to) {
        if (from.equals(to)) return false;
        return player(from).friends.add(to.toString()) && player(to).friends.add(from.toString());
    }
    public synchronized boolean removeFriend(UUID from, UUID to) {
        boolean a = player(from).friends.remove(to.toString());
        boolean b = player(to).friends.remove(from.toString());
        return a || b;
    }
    public synchronized String friends(UUID id, Map<UUID, String> names) {
        return player(id).friends.stream().map(s -> {
            try { UUID u = UUID.fromString(s); return names.getOrDefault(u, u.toString().substring(0, 8)); }
            catch (Exception e) { return "desconhecido"; }
        }).collect(Collectors.joining(", "));
    }
    public synchronized boolean nominate(UUID id) {
        if (cityCandidates.contains(id.toString())) return false;
        cityCandidates.add(id.toString()); return true;
    }
    public synchronized boolean vote(UUID voter, UUID candidate) {
        if (!cityCandidates.contains(candidate.toString())) return false;
        for (Set<String> set : votes.values()) set.remove(voter.toString());
        votes.computeIfAbsent(candidate.toString(), k -> new HashSet<>()).add(voter.toString());
        return true;
    }
    public synchronized String electionResults(Map<UUID, String> names) {
        if (cityCandidates.isEmpty()) return "Não há candidatos. Use /o1 cidade candidatar.";
        return cityCandidates.stream().map(id -> {
            UUID u = UUID.fromString(id);
            return names.getOrDefault(u, id.substring(0, 8)) + ": " + votes.getOrDefault(id, Set.of()).size() + " voto(s)";
        }).collect(Collectors.joining(" | "));
    }
    public synchronized String mayor() { return mayor; }
    public synchronized boolean finishElection() {
        String winner = cityCandidates.stream().max(Comparator.comparingInt(id -> votes.getOrDefault(id, Set.of()).size())).orElse(null);
        if (winner == null) return false;
        mayor = winner; cityCandidates.clear(); votes.clear(); return true;
    }

    public synchronized String leaderboard() {
        return players.entrySet().stream()
                .sorted((a,b) -> Long.compare(total(b.getValue()), total(a.getValue())))
                .limit(10)
                .map(e -> nameOf(e.getKey()) + " $" + total(e.getValue()) + " | nível " + e.getValue().level)
                .collect(Collectors.joining("\n"));
    }
    public synchronized String nameOf(UUID id) {
        PlayerData p = players.get(id);
        return p != null && !p.name.isEmpty() ? p.name : id.toString().substring(0, 8);
    }
    public synchronized UUID idByName(String name) {
        return players.entrySet().stream().filter(e -> e.getValue().name.equalsIgnoreCase(name))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
    public synchronized List<UUID> topPlayers(int limit) {
        return players.entrySet().stream().sorted((a, b) -> Long.compare(total(b.getValue()), total(a.getValue())))
                .limit(limit).map(Map.Entry::getKey).toList();
    }
    public synchronized long wealth(UUID id) { return total(player(id)); }
    public synchronized List<String> invitesFor(UUID id) {
        return companies.entrySet().stream().filter(e -> e.getValue().invites.contains(id.toString()))
                .map(Map.Entry::getKey).toList();
    }

    public synchronized Map<String, MarketListing> listings() { return new LinkedHashMap<>(market); }
    public synchronized MarketListing listing(String id) { return market.get(id); }
    public synchronized boolean canList(UUID seller) {
        return !loadFailed && market.size() < MAX_LISTINGS
                && market.values().stream().filter(l -> l.seller.equals(seller.toString())).count() < MAX_LISTINGS_PER_PLAYER;
    }
    public synchronized void addListing(UUID seller, String itemJson, long price) {
        MarketListing l = new MarketListing();
        l.seller = seller.toString(); l.item = itemJson; l.price = price; l.created = System.currentTimeMillis();
        market.put(UUID.randomUUID().toString(), l);
    }
    /** Debita, credita e remove o anúncio em um único passo. */
    public synchronized boolean purchase(String listingId, UUID buyer) {
        MarketListing l = market.get(listingId);
        if (loadFailed || l == null || l.price <= 0 || l.seller.equals(buyer.toString())) return false;
        UUID seller = UUID.fromString(l.seller);
        if (player(buyer).cash < l.price || Long.MAX_VALUE - player(seller).cash < l.price) return false;
        player(buyer).cash -= l.price;
        player(seller).cash += l.price;
        market.remove(listingId);
        return true;
    }
    public synchronized boolean removeListing(String listingId) { return market.remove(listingId) != null; }

    private long total(PlayerData p) { return p.cash + p.bank; }
    private static String cleanName(String input, int max) {
        if (input == null) return null;
        String n = input.trim();
        if (n.isEmpty() || n.length() > max || !n.matches("[\\p{L}0-9_-]+")) return null;
        return n;
    }

    public static final class PlayerData {
        public String profession = "Nenhuma", title = "Aventureiro", company = "", house = "", pet = "", name = "";
        public boolean petActive = false;
        public int level = 1, xp = 0, reputation = 0;
        public long cash = 1000, bank = 0, lastDaily = 0;
        public Set<String> achievements = new HashSet<>();
        public Set<String> completedMissions = new HashSet<>();
        public Set<String> friends = new HashSet<>();
        public Set<String> commended = new HashSet<>();
    }
    public static final class CompanyData {
        public String owner = "";
        public long balance = 0;
        public Set<String> members = new HashSet<>(), invites = new HashSet<>();
    }
    public static final class HouseData { public String owner = ""; public long price = 0; }
    public static final class MarketListing { public String seller = "", item = ""; public long price = 0, created = 0; }
    private static final class SaveData {
        Map<String, PlayerData> players = new HashMap<>();
        Map<String, CompanyData> companies = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, HouseData> houses = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, MarketListing> market = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String> cityCandidates = new ArrayList<>();
        Map<String, Set<String>> votes = new HashMap<>();
        String mayor = "";
    }
}
