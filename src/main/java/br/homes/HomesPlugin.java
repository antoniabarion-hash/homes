package br.homes;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class HomesPlugin extends JavaPlugin implements CommandExecutor, Listener {
    private HomeStorage storage;
    private HomeGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        storage = new HomeStorage(this);
        gui = new HomeGui(this);
        getCommand("homes").setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
    }

    public HomeStorage storage() { return storage; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Apenas jogadores.");
            return true;
        }
        gui.openMain(p, false);
        return true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { storage.unload(e.getPlayer().getUniqueId()); }

    /** Limite de homes do jogador (maior entre o padrão e os ranks que ele possui). */
    public int limitFor(Player p) {
        int best = getConfig().getInt("limits.default", 3);
        ConfigurationSection tiers = getConfig().getConfigurationSection("limits.tiers");
        if (tiers == null) return best;
        for (String tier : tiers.getKeys(false)) {
            if (hasTier(p, tier)) best = Math.max(best, tiers.getInt(tier));
        }
        return best;
    }

    /** Maior limite existente (quantidade de slots mostrados em "Mostrar mais"). */
    public int maxSlots() {
        int max = getConfig().getInt("limits.default", 3);
        ConfigurationSection tiers = getConfig().getConfigurationSection("limits.tiers");
        if (tiers != null) for (String t : tiers.getKeys(false)) max = Math.max(max, tiers.getInt(t));
        return max;
    }

    private boolean hasTier(Player p, String tier) {
        if (p.hasPermission("homes.tier." + tier) || p.hasPermission("group." + tier)) return true;
        for (String tag : p.getScoreboardTags()) if (tag.equalsIgnoreCase(tier)) return true;
        return false;
    }
}
