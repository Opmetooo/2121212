package tr.chunkclaim;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ClaimData {
    public final String key;
    public final String world;
    public final int x;
    public final int z;
    public UUID owner;
    public String ownerName;
    public final Set<UUID> trusted = new HashSet<>();

    public boolean pvp = false;
    public boolean interactContainers = false;
    public boolean villagerTrade = true;
    public boolean explosions = false;

    public String saleMaterial = null;
    public int saleAmount = 0;

    public ClaimData(String key, String world, int x, int z, UUID owner, String ownerName) {
        this.key = key;
        this.world = world;
        this.x = x;
        this.z = z;
        this.owner = owner;
        this.ownerName = ownerName;
    }

    public boolean isForSale() {
        return saleMaterial != null && saleAmount > 0;
    }

    public boolean isMember(UUID uuid) {
        return owner.equals(uuid) || trusted.contains(uuid);
    }
}
