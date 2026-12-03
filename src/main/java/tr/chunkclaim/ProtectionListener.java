package tr.chunkclaim;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class ProtectionListener implements Listener {
    private final ChunkClaimPlugin plugin;
    private final Map<UUID, String> lastZone = new HashMap<>();

    public ProtectionListener(ChunkClaimPlugin plugin) {
        this.plugin = plugin;
    }

    private void sendActionBar(Player p, String msg) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(msg));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.getClaimManager().deliverPendingPayouts(e.getPlayer());
        lastZone.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastZone.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        Chunk from = e.getFrom().getChunk();
        Chunk to = e.getTo().getChunk();
        if (from.getX() == to.getX() && from.getZ() == to.getZ() && from.getWorld().equals(to.getWorld())) return;

        Player p = e.getPlayer();
        ClaimData claim = plugin.getClaimManager().getClaim(to);
        String prev = lastZone.getOrDefault(p.getUniqueId(), "WILD");

        if (claim == null) {
            if (!"WILD".equals(prev)) {
                sendActionBar(p, "§eClaim dışına çıktınız");
                lastZone.put(p.getUniqueId(), "WILD");
            }
            return;
        }

        if (claim.owner.equals(p.getUniqueId())) {
            String state = "OWN:" + p.getUniqueId();
            if (!state.equals(prev)) {
                sendActionBar(p, "§aBurası senin claimin");
                lastZone.put(p.getUniqueId(), state);
            }
        } else {
            String state = "OTHER:" + claim.owner + ":" + claim.pvp + ":" + claim.isForSale();
            if (!state.equals(prev)) {
                String msg = "§c" + claim.ownerName;
                if (claim.pvp) msg += " §8| §4PvP Açık!";
                if (claim.isForSale()) msg += " §8| §6Satılık: " + claim.saleAmount + "x " + claim.saleMaterial + " (/claimal)";
                sendActionBar(p, msg);
                lastZone.put(p.getUniqueId(), state);
            }
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("chunkclaimtr.admin") && p.isOp()) return;
        ClaimData claim = plugin.getClaimManager().getClaim(e.getBlock().getChunk());
        if (claim != null && !claim.isMember(p.getUniqueId())) {
            e.setCancelled(true);
            p.sendMessage("§cBu claimde blok kıramazsın.");
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (p.hasPermission("chunkclaimtr.admin") && p.isOp()) return;
        ClaimData claim = plugin.getClaimManager().getClaim(e.getBlock().getChunk());
        if (claim != null && !claim.isMember(p.getUniqueId())) {
            e.setCancelled(true);
            p.sendMessage("§cBu claimde blok koyamazsın.");
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null) return;
        Player p = e.getPlayer();
        if (p.hasPermission("chunkclaimtr.admin") && p.isOp()) return;
        ClaimData claim = plugin.getClaimManager().getClaim(b.getChunk());
        if (claim == null || claim.isMember(p.getUniqueId())) return;

        Material m = b.getType();
        String name = m.name();
        if (m.isInteractable() || name.contains("CHEST") || name.contains("ANVIL") || name.contains("FURNACE")
                || name.contains("SHULKER") || name.contains("DOOR") || name.contains("BUTTON")
                || name.contains("LEVER") || name.contains("BARREL") || name.contains("HOPPER")
                || name.contains("DISPENSER") || name.contains("DROPPER") || name.contains("CRAFTING")) {
            if (!claim.interactContainers) {
                e.setCancelled(true);
                p.sendMessage("§cBu claimdeki eşyaları/blokları kullanamazsın.");
            }
        }
    }

    @EventHandler
    public void onVillagerInteract(PlayerInteractEntityEvent e) {
        Entity target = e.getRightClicked();
        if (target instanceof Villager || target instanceof WanderingTrader) {
            ClaimData claim = plugin.getClaimManager().getClaim(target.getLocation().getChunk());
            if (claim != null && !claim.villagerTrade && !claim.isMember(e.getPlayer().getUniqueId())) {
                e.setCancelled(true);
                e.getPlayer().sendMessage("§cBu claimde köylü ticareti kapalı.");
            }
            return;
        }
        ClaimData claim = plugin.getClaimManager().getClaim(target.getLocation().getChunk());
        if (claim != null && !claim.isMember(e.getPlayer().getUniqueId()) && !claim.interactContainers) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent e) {
        ClaimData claim = plugin.getClaimManager().getClaim(e.getEntity().getLocation().getChunk());
        if (claim == null) return;

        Player attacker = null;
        if (e.getDamager() instanceof Player) attacker = (Player) e.getDamager();
        else if (e.getDamager() instanceof Projectile && ((Projectile) e.getDamager()).getShooter() instanceof Player) {
            attacker = (Player) ((Projectile) e.getDamager()).getShooter();
        }

        if (e.getEntity() instanceof Player) {
            if (!claim.pvp && attacker != null) {
                e.setCancelled(true);
                attacker.sendMessage("§cBu claimde PvP kapalı!");
            }
            return;
        }

        if (attacker != null && !(e.getEntity() instanceof Monster) && !claim.isMember(attacker.getUniqueId())) {
            e.setCancelled(true);
            attacker.sendMessage("§cBu claimdeki canlılara zarar veremezsin.");
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        Iterator<Block> it = e.blockList().iterator();
        while (it.hasNext()) {
            ClaimData claim = plugin.getClaimManager().getClaim(it.next().getChunk());
            if (claim != null && !claim.explosions) {
                it.remove();
            }
        }
    }
}
