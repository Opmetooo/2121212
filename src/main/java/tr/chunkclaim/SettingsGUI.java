package tr.chunkclaim;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Collections;

public class SettingsGUI implements Listener {
    public static final String TITLE = "§2Claim Ayarları";
    private final ChunkClaimPlugin plugin;

    public static class SettingsHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public SettingsGUI(ChunkClaimPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, ClaimData claim) {
        Inventory inv = Bukkit.createInventory(new SettingsHolder(), 27, TITLE);
        inv.setItem(10, makeItem(Material.DIAMOND_SWORD, "§ePvP Durumu", claim.pvp));
        inv.setItem(12, makeItem(Material.CHEST, "§eSandık / Örs / Fırın (Yabancılar)", claim.interactContainers));
        inv.setItem(14, makeItem(Material.EMERALD, "§eKöylü Ticareti", claim.villagerTrade));
        inv.setItem(16, makeItem(Material.TNT, "§ePatlama Hasarı", claim.explosions));
        player.openInventory(inv);
    }

    private ItemStack makeItem(Material mat, String name, boolean state) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(Collections.singletonList(state ? "§aAçık (Değiştirmek için tıkla)" : "§cKapalı (Değiştirmek için tıkla)"));
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof SettingsHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        ClaimData claim = plugin.getClaimManager().getClaim(player.getLocation().getChunk());
        if (claim == null || !claim.owner.equals(player.getUniqueId())) {
            player.closeInventory();
            player.sendMessage("§cAyarları değiştirmek için kendi claiminin içinde olmalısın.");
            return;
        }
        int slot = e.getRawSlot();
        if (slot == 10) claim.pvp = !claim.pvp;
        else if (slot == 12) claim.interactContainers = !claim.interactContainers;
        else if (slot == 14) claim.villagerTrade = !claim.villagerTrade;
        else if (slot == 16) claim.explosions = !claim.explosions;
        else return;

        plugin.getClaimManager().save();
        open(player, claim);
    }
}
