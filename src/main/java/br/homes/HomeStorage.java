package br.homes;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HomeStorage {
    private final HomesPlugin plugin;
    private final File dir;
    private final Map<UUID, YamlConfiguration> cache = new HashMap<>();

    public HomeStorage(HomesPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data");
        dir.mkdirs();
    }

    private File file(UUID id) { return new File(dir, id + ".yml"); }

    private YamlConfiguration load(UUID id) {
        return cache.computeIfAbsent(id, k -> YamlConfiguration.loadConfiguration(file(k)));
    }

    public void unload(UUID id) { cache.remove(id); }

    public Home get(UUID id, int slot) {
        ConfigurationSection s = load(id).getConfigurationSection("homes." + slot);
        if (s == null) return null;
        Material icon = Material.matchMaterial(s.getString("icon", "WHITE_BED"));
        if (icon == null) icon = Material.WHITE_BED;
        return new Home(slot, s.getString("name", "Casa " + slot), icon, s.getString("world", "world"),
                s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                (float) s.getDouble("yaw"), (float) s.getDouble("pitch"));
    }

    public void save(UUID id, Home h) {
        YamlConfiguration c = load(id);
        String p = "homes." + h.slot + ".";
        c.set(p + "name", h.name);
        c.set(p + "icon", h.icon.name());
        c.set(p + "world", h.world);
        c.set(p + "x", h.x); c.set(p + "y", h.y); c.set(p + "z", h.z);
        c.set(p + "yaw", h.yaw); c.set(p + "pitch", h.pitch);
        flush(id, c);
    }

    public void delete(UUID id, int slot) {
        YamlConfiguration c = load(id);
        c.set("homes." + slot, null);
        flush(id, c);
    }

    private void flush(UUID id, YamlConfiguration c) {
        try { c.save(file(id)); }
        catch (IOException e) { plugin.getLogger().severe("Falha ao salvar homes de " + id + ": " + e.getMessage()); }
    }
}
