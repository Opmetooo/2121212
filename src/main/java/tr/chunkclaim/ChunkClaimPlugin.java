package tr.chunkclaim;

import org.bukkit.plugin.java.JavaPlugin;

public class ChunkClaimPlugin extends JavaPlugin {
    private ClaimManager claimManager;
    private SettingsGUI settingsGUI;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.claimManager = new ClaimManager(this);
        this.claimManager.load();
        this.settingsGUI = new SettingsGUI(this);

        CommandHandler ch = new CommandHandler(this);
        getCommand("claim").setExecutor(ch);
        getCommand("unclaim").setExecutor(ch);
        getCommand("claimsat").setExecutor(ch);
        getCommand("claimal").setExecutor(ch);
        getCommand("set").setExecutor(ch);

        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(this.settingsGUI, this);
        getLogger().info("ChunkClaimTR aktif!");
    }

    @Override
    public void onDisable() {
        if (claimManager != null) claimManager.save();
    }

    public ClaimManager getClaimManager() {
        return claimManager;
    }

    public SettingsGUI getSettingsGUI() {
        return settingsGUI;
    }
}
