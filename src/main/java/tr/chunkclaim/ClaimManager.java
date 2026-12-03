package tr.chunkclaim;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ClaimManager {
    private final ChunkClaimPlugin plugin;
    private final Map<String, ClaimData> claims = new HashMap<>();
    private final Map<UUID, List<String>> pendingPayouts = new HashMap<>();
    private File dataFile;

    public ClaimManager(ChunkClaimPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "claims.yml");
    }

    public static String chunkKey(Chunk chunk) {
        return chunk.getWorld().getName() + ":" + chunk.getX() + ":" + chunk.getZ();
    }

    public ClaimData getClaim(Chunk chunk) {
        return claims.get(chunkKey(chunk));
    }

    public int getClaimCount(UUID owner) {
        int count = 0;
        for (ClaimData cd : claims.values()) {
            if (cd.owner.equals(owner)) count++;
        }
        return count;
    }

    public void addClaim(ClaimData data) {
        claims.put(data.key, data);
        save();
    }

    public void removeClaim(String key) {
        claims.remove(key);
        save();
    }

    public void addPendingPayout(UUID seller, Material mat, int amount) {
        pendingPayouts.computeIfAbsent(seller, k -> new ArrayList<>()).add(mat.name() + ":" + amount);
        save();
    }

    public void deliverPendingPayouts(Player player) {
        List<String> list = pendingPayouts.remove(player.getUniqueId());
        if (list == null || list.isEmpty()) return;
        for (String entry : list) {
            String[] parts = entry.split(":");
            if (parts.length != 2) continue;
            Material mat = Material.matchMaterial(parts[0]);
            int amt = Integer.parseInt(parts[1]);
            if (mat != null && amt > 0) {
                giveItems(player, mat, amt);
                player.sendMessage("§aÇevrimdışıyken satılan claiminden §e" + amt + "x " + mat.name() + " §akazandın!");
            }
        }
        save();
    }

    public static int countItems(Player player, Material mat) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == mat) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public static boolean takeItems(Player player, Material mat, int amount) {
        if (countItems(player, mat) < amount) return false;
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack item = contents[i];
            if (item != null && item.getType() == mat) {
                int take = Math.min(remaining, item.getAmount());
                item.setAmount(item.getAmount() - take);
                if (item.getAmount() <= 0) contents[i] = null;
                remaining -= take;
            }
        }
        player.getInventory().setContents(contents);
        return true;
    }

    public static void giveItems(Player player, Material mat, int amount) {
        int remaining = amount;
        int maxStack = mat.getMaxStackSize();
        while (remaining > 0) {
            int give = Math.min(remaining, maxStack);
            HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(mat, give));
            for (ItemStack drop : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
            remaining -= give;
        }
    }

    public void load() {
        claims.clear();
        pendingPayouts.clear();
        if (!dataFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection sec = cfg.getConfigurationSection("claims");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection c = sec.getConfigurationSection(key);
                if (c == null) continue;
                String world = c.getString("world");
                int x = c.getInt("x");
                int z = c.getInt("z");
                UUID owner = UUID.fromString(c.getString("owner"));
                String ownerName = c.getString("ownerName", "Bilinmiyor");
                ClaimData data = new ClaimData(key, world, x, z, owner, ownerName);
                data.pvp = c.getBoolean("pvp", false);
                data.interactContainers = c.getBoolean("interactContainers", false);
                data.villagerTrade = c.getBoolean("villagerTrade", true);
                data.explosions = c.getBoolean("explosions", false);
                data.saleMaterial = c.getString("saleMaterial", null);
                data.saleAmount = c.getInt("saleAmount", 0);
                for (String t : c.getStringList("trusted")) {
                    try { data.trusted.add(UUID.fromString(t)); } catch (Exception ignored) {}
                }
                claims.put(key, data);
            }
        }
        ConfigurationSection paySec = cfg.getConfigurationSection("payouts");
        if (paySec != null) {
            for (String uid : paySec.getKeys(false)) {
                pendingPayouts.put(UUID.fromString(uid), new ArrayList<>(paySec.getStringList(uid)));
            }
        }
    }

    public void save() {
        if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        for (ClaimData d : claims.values()) {
            String path = "claims." + d.key;
            cfg.set(path + ".world", d.world);
            cfg.set(path + ".x", d.x);
            cfg.set(path + ".z", d.z);
            cfg.set(path + ".owner", d.owner.toString());
            cfg.set(path + ".ownerName", d.ownerName);
            cfg.set(path + ".pvp", d.pvp);
            cfg.set(path + ".interactContainers", d.interactContainers);
            cfg.set(path + ".villagerTrade", d.villagerTrade);
            cfg.set(path + ".explosions", d.explosions);
            cfg.set(path + ".saleMaterial", d.saleMaterial);
            cfg.set(path + ".saleAmount", d.saleAmount);
            List<String> tList = new ArrayList<>();
            for (UUID u : d.trusted) tList.add(u.toString());
            cfg.set(path + ".trusted", tList);
        }
        for (Map.Entry<UUID, List<String>> e : pendingPayouts.entrySet()) {
            cfg.set("payouts." + e.getKey().toString(), e.getValue());
        }
        try {
            cfg.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("claims.yml kaydedilemedi: " + e.getMessage());
        }
    }
}
