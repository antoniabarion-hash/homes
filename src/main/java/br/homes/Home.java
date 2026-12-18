package br.homes;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

public final class Home {
    public final int slot;
    public String name;
    public Material icon;
    public final String world;
    public final double x, y, z;
    public final float yaw, pitch;

    public Home(int slot, String name, Material icon, String world, double x, double y, double z, float yaw, float pitch) {
        this.slot = slot; this.name = name; this.icon = icon;
        this.world = world; this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.pitch = pitch;
    }

    public static Home at(int slot, Location l) {
        return new Home(slot, "Casa " + slot, Material.WHITE_BED, l.getWorld().getName(),
                l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    /** null se o mundo não existir mais. */
    public Location toLocation() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z, yaw, pitch);
    }
}
