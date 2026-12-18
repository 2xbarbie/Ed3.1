package eldoria;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Ladder;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Builds the town, the three boss arenas and the dungeons under them, once. */
public class Builder {
    static final String WORLD = "eldoria3";
    static final int Y = 70;

    enum Site {
        TOWN(0, 0, "&aHearth Village"), BARROW(250, 0, "&5The Old Barrow"),
        SHRINE(-250, 150, "&3The Drowned Shrine"), THRONE(0, -350, "&cThe Throne of Ash");
        final int x, z; final String title;
        Site(int x, int z, String title) { this.x = x; this.z = z; this.title = title; }
        boolean near(Location l, int r) { return Math.hypot(l.getX() - x, l.getZ() - z) <= r; }
    }

    static void fill(World w, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) w.getBlockAt(x, y, z).setType(m, false);
    }

    static void build(World w) {
        NamespacedKey key = new NamespacedKey("eldoria", "built");
        if (w.getPersistentDataContainer().has(key)) return;
        town(w);
        arena(w, Site.BARROW, Material.MOSSY_STONE_BRICKS, Material.BONE_BLOCK, EntityType.SKELETON);
        arena(w, Site.SHRINE, Material.PRISMARINE_BRICKS, Material.SEA_LANTERN, EntityType.DROWNED);
        arena(w, Site.THRONE, Material.POLISHED_BLACKSTONE_BRICKS, Material.MAGMA_BLOCK, EntityType.BLAZE);
        w.setSpawnLocation(0, Y + 1, 4);
        w.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
    }

    private static void town(World w) {
        fill(w, -24, Y + 1, -24, 24, Y + 15, 24, Material.AIR);
        fill(w, -24, Y, -24, 24, Y, 24, Material.GRASS_BLOCK);
        fill(w, -24, Y, -2, 24, Y, 2, Material.DIRT_PATH);
        fill(w, -2, Y, -24, 2, Y, 24, Material.DIRT_PATH);
        for (int[] h : new int[][]{{-16, -14}, {10, -14}, {-16, 8}, {10, 8}}) {
            int x = h[0], z = h[1];
            fill(w, x, Y, z, x + 6, Y + 4, z + 6, Material.OAK_PLANKS);
            fill(w, x + 1, Y + 1, z + 1, x + 5, Y + 3, z + 5, Material.AIR);
            fill(w, x - 1, Y + 5, z - 1, x + 7, Y + 5, z + 7, Material.DARK_OAK_PLANKS);
            for (int cx : new int[]{x, x + 6}) for (int cz : new int[]{z, z + 6}) fill(w, cx, Y + 1, cz, cx, Y + 4, cz, Material.OAK_LOG);
            int door = z < 0 ? z + 6 : z;
            fill(w, x + 3, Y + 1, door, x + 3, Y + 2, door, Material.AIR);
            fill(w, x, Y + 2, z + 3, x, Y + 2, z + 3, Material.GLASS);
            w.getBlockAt(x + 1, Y + 1, z + 3).setType(Material.LANTERN);
        }
        w.getBlockAt(13, Y + 1, -11).setType(Material.ANVIL);
        fill(w, -1, Y, -1, 1, Y + 1, 1, Material.COBBLESTONE);
        fill(w, 0, Y, 0, 0, Y + 1, 0, Material.WATER);
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-5, 5}) {
            fill(w, x, Y + 1, z, x, Y + 3, z, Material.OAK_FENCE);
            w.getBlockAt(x, Y + 4, z).setType(Material.GLOWSTONE);
        }
        npc(w, 4, -4, "maren", "&6Elder Maren");
        npc(w, 11, -5, "bram", "&6Bram the Smith");
        npc(w, -6, 4, "isolde", "&6Isolde the Fisher");
    }

    private static void npc(World w, int x, int z, String id, String name) {
        Villager v = (Villager) w.spawnEntity(new Location(w, x + 0.5, Y + 1, z + 0.5), EntityType.VILLAGER);
        v.setCustomName(Rpg.color(name));
        v.setCustomNameVisible(true);
        v.setAI(false);
        v.setInvulnerable(true);
        v.setRemoveWhenFarAway(false);
        v.addScoreboardTag("npc_" + id);
    }

    private static void arena(World w, Site s, Material floor, Material accent, EntityType guard) {
        for (int dx = -18; dx <= 18; dx++)
            for (int dz = -18; dz <= 18; dz++)
                if (dx * dx + dz * dz <= 324) {
                    fill(w, s.x + dx, Y + 1, s.z + dz, s.x + dx, Y + 14, s.z + dz, Material.AIR);
                    w.getBlockAt(s.x + dx, Y, s.z + dz).setType(floor, false);
                }
        for (int i = 0; i < 8; i++) {
            int x = s.x + (int) Math.round(15 * Math.cos(i * Math.PI / 4)), z = s.z + (int) Math.round(15 * Math.sin(i * Math.PI / 4));
            fill(w, x, Y + 1, z, x, Y + 6, z, floor);
            w.getBlockAt(x, Y + 7, z).setType(accent, false);
        }
        // dungeon: a room under the arena, reached by a ladder
        fill(w, s.x - 8, Y - 12, s.z - 8, s.x + 8, Y - 6, s.z + 8, floor);
        fill(w, s.x - 7, Y - 11, s.z - 7, s.x + 7, Y - 7, s.z + 7, Material.AIR);
        fill(w, s.x + 12, Y - 11, s.z, s.x + 12, Y, s.z, floor);
        fill(w, s.x + 8, Y - 11, s.z, s.x + 11, Y - 10, s.z, Material.AIR);
        for (int y = Y - 11; y <= Y; y++) {
            Block b = w.getBlockAt(s.x + 11, y, s.z);
            Ladder ladder = (Ladder) Material.LADDER.createBlockData();
            ladder.setFacing(BlockFace.WEST);
            b.setBlockData(ladder, false);
        }
        for (int dz : new int[]{-5, 5}) {
            Block b = w.getBlockAt(s.x - 5, Y - 11, s.z + dz);
            b.setType(Material.SPAWNER);
            CreatureSpawner spawner = (CreatureSpawner) b.getState();
            spawner.setSpawnedType(guard);
            spawner.update();
        }
        Block c = w.getBlockAt(s.x - 7, Y - 11, s.z);
        c.setType(Material.CHEST);
        ((Chest) c.getState()).getBlockInventory().addItem(new ItemStack(Material.DIAMOND, 3), new ItemStack(Material.IRON_INGOT, 16),
                new ItemStack(Material.GOLD_BLOCK, 2), new ItemStack(Material.OBSIDIAN, 2), new ItemStack(Material.GOLDEN_APPLE, 2));
    }
}
