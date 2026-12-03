package tr.chunkclaim;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class CommandHandler implements CommandExecutor {
    private final ChunkClaimPlugin plugin;

    public CommandHandler(ChunkClaimPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String c = cmd.getName().toLowerCase();

        if (c.equals("set")) {
            return handleAdminSet(sender, args);
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage("§cBu komutu sadece oyuncular kullanabilir.");
            return true;
        }
        Player p = (Player) sender;
        Chunk chunk = p.getLocation().getChunk();
        ClaimManager cm = plugin.getClaimManager();
        ClaimData existing = cm.getClaim(chunk);

        if (c.equals("claim")) {
            if (args.length >= 1 && args[0].equalsIgnoreCase("settings")) {
                if (existing == null || !existing.owner.equals(p.getUniqueId())) {
                    p.sendMessage("§cAyarları açmak için kendi claiminin içinde durmalısın.");
                    return true;
                }
                plugin.getSettingsGUI().open(p, existing);
                return true;
            }
            if (args.length >= 3 && args[0].equalsIgnoreCase("set") && args[1].equalsIgnoreCase("trusted")) {
                if (existing == null || !existing.owner.equals(p.getUniqueId())) {
                    p.sendMessage("§cGüvenilir eklemek için kendi claiminin içinde durmalısın.");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
                existing.trusted.add(target.getUniqueId());
                cm.save();
                p.sendMessage("§a" + args[2] + " §eadlı oyuncu bu claimde güvenilir olarak eklendi.");
                return true;
            }
            if (args.length >= 2 && args[0].equalsIgnoreCase("untrust")) {
                if (existing == null || !existing.owner.equals(p.getUniqueId())) {
                    p.sendMessage("§cBu işlem için kendi claiminin içinde durmalısın.");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                existing.trusted.remove(target.getUniqueId());
                cm.save();
                p.sendMessage("§e" + args[1] + " §cartık bu claimde güvenilir değil.");
                return true;
            }
            if (args.length >= 1 && args[0].equalsIgnoreCase("al")) {
                return handleBuy(p, existing, cm);
            }

            // Default: /claim
            if (existing != null) {
                p.sendMessage("§cBu chunk zaten §e" + existing.ownerName + " §cadlı oyuncuya ait.");
                return true;
            }
            int limit = plugin.getConfig().getInt("max-claims-per-player", 10);
            int current = cm.getClaimCount(p.getUniqueId());
            if (limit > 0 && current >= limit) {
                p.sendMessage("§cMaksimum claim limitine ulaştın (§e" + limit + "§c).");
                return true;
            }
            int freeClaims = plugin.getConfig().getInt("free-claims", 3);
            if (current >= freeClaims) {
                String matName = plugin.getConfig().getString("claim-price.material", "NONE");
                int priceAmt = plugin.getConfig().getInt("claim-price.amount", 0);
                if (!"NONE".equalsIgnoreCase(matName) && priceAmt > 0) {
                    Material mat = Material.matchMaterial(matName);
                    if (mat != null) {
                        if (!ClaimManager.takeItems(p, mat, priceAmt)) {
                            p.sendMessage("§c3. claimden sonrası için §e" + priceAmt + "x " + mat.name() + " §cgerekiyor.");
                            return true;
                        }
                    }
                }
            }
            String key = ClaimManager.chunkKey(chunk);
            ClaimData created = new ClaimData(key, chunk.getWorld().getName(), chunk.getX(), chunk.getZ(), p.getUniqueId(), p.getName());
            cm.addClaim(created);
            p.sendMessage("§a16x16 chunk §e" + p.getName() + " §aadına sahiplenildi! (PvP Kapalı)");
            return true;
        }

        if (c.equals("unclaim")) {
            if (existing == null) {
                p.sendMessage("§cBu chunk kimseye ait değil.");
                return true;
            }
            if (!existing.owner.equals(p.getUniqueId()) && !p.hasPermission("chunkclaimtr.admin")) {
                p.sendMessage("§cBu claim sana ait değil.");
                return true;
            }
            cm.removeClaim(existing.key);
            p.sendMessage("§aClaim başarıyla kaldırıldı.");
            return true;
        }

        if (c.equals("claimsat")) {
            if (existing == null || !existing.owner.equals(p.getUniqueId())) {
                p.sendMessage("§cSatışa çıkarmak için kendi claiminin içinde durmalısın.");
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("iptal")) {
                existing.saleMaterial = null;
                existing.saleAmount = 0;
                cm.save();
                p.sendMessage("§eClaim satış ilanı iptal edildi.");
                return true;
            }
            if (args.length != 2) {
                p.sendMessage("§cKullanım: /claimsat <item> <miktar> veya /claimsat iptal");
                return true;
            }
            Material mat = Material.matchMaterial(args[0].toUpperCase());
            if (mat == null || mat == Material.AIR) {
                p.sendMessage("§cGeçersiz eşya adı: §e" + args[0] + " §7(Örnek: DIAMOND, EMERALD, GOLD_INGOT)");
                return true;
            }
            int amt;
            try {
                amt = Integer.parseInt(args[1]);
                if (amt <= 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                p.sendMessage("§cGeçerli bir pozitif miktar gir.");
                return true;
            }
            existing.saleMaterial = mat.name();
            existing.saleAmount = amt;
            cm.save();
            p.sendMessage("§aBu chunk §e" + amt + "x " + mat.name() + " §akarşılığında satışa çıkarıldı!");
            return true;
        }

        if (c.equals("claimal")) {
            return handleBuy(p, existing, cm);
        }

        return true;
    }

    private boolean handleBuy(Player buyer, ClaimData existing, ClaimManager cm) {
        if (existing == null || !existing.isForSale()) {
            buyer.sendMessage("§cİçinde bulunduğun chunk satılık değil.");
            return true;
        }
        if (existing.owner.equals(buyer.getUniqueId())) {
            buyer.sendMessage("§cKendi claimini satın alamazsın.");
            return true;
        }
        Material mat = Material.matchMaterial(existing.saleMaterial);
        if (mat == null || !ClaimManager.takeItems(buyer, mat, existing.saleAmount)) {
            buyer.sendMessage("§cSatın almak için §e" + existing.saleAmount + "x " + existing.saleMaterial + " §cgerekiyor.");
            return true;
        }
        Player sellerOnline = Bukkit.getPlayer(existing.owner);
        if (sellerOnline != null && sellerOnline.isOnline()) {
            ClaimManager.giveItems(sellerOnline, mat, existing.saleAmount);
            sellerOnline.sendMessage("§a" + buyer.getName() + " §eclaimini §a" + existing.saleAmount + "x " + mat.name() + " §akarşılığında satın aldı!");
        } else {
            cm.addPendingPayout(existing.owner, mat, existing.saleAmount);
        }
        existing.owner = buyer.getUniqueId();
        existing.ownerName = buyer.getName();
        existing.trusted.clear();
        existing.saleMaterial = null;
        existing.saleAmount = 0;
        cm.save();
        buyer.sendMessage("§aTebrikler! Bu chunk artık senin adına geçirildi.");
        return true;
    }

    private boolean handleAdminSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("chunkclaimtr.admin")) {
            sender.sendMessage("§cBu komut için yetkin yok.");
            return true;
        }
        if (args.length >= 3 && args[0].equalsIgnoreCase("claim") && args[1].equalsIgnoreCase("limit")) {
            try {
                int limit = Integer.parseInt(args[2]);
                plugin.getConfig().set("max-claims-per-player", limit);
                plugin.saveConfig();
                sender.sendMessage("§aMaksimum claim limiti §e" + limit + " §aolarak ayarlandı.");
            } catch (NumberFormatException ex) {
                sender.sendMessage("§cKullanım: /set claim limit <sayı>");
            }
            return true;
        }
        if (args.length >= 4 && args[0].equalsIgnoreCase("claim") && args[1].equalsIgnoreCase("price")) {
            String matInput = args[2].toUpperCase();
            if (!"NONE".equals(matInput) && Material.matchMaterial(matInput) == null) {
                sender.sendMessage("§cGeçersiz eşya: §e" + matInput + " §7(Örnek: DIAMOND veya NONE)");
                return true;
            }
            try {
                int amt = Integer.parseInt(args[3]);
                plugin.getConfig().set("claim-price.material", matInput);
                plugin.getConfig().set("claim-price.amount", amt);
                plugin.saveConfig();
                sender.sendMessage("§a3. claimden sonraki fiyat §e" + amt + "x " + matInput + " §aolarak ayarlandı.");
            } catch (NumberFormatException ex) {
                sender.sendMessage("§cKullanım: /set claim price <item|NONE> <miktar>");
            }
            return true;
        }
        sender.sendMessage("§cKullanım: /set claim limit <sayı>  |  /set claim price <item|NONE> <miktar>");
        return true;
    }
}
