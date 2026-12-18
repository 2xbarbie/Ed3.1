package eldoria;

import java.util.*;
import org.bukkit.Material;
import org.bukkit.generator.*;
import org.bukkit.util.noise.SimplexOctaveGenerator;

/** Hills, rivers, crystal peaks, floating islands and four themed regions. */
public class Terrain extends ChunkGenerator {
    @Override
    public void generateNoise(WorldInfo world, Random random, int cx, int cz, ChunkData data) {
        long seed = world.getSeed();
        SimplexOctaveGenerator hills = new SimplexOctaveGenerator(seed, 5), ranges = new SimplexOctaveGenerator(seed + 1, 3),
                river = new SimplexOctaveGenerator(seed + 2, 2), isle = new SimplexOctaveGenerator(seed + 3, 3), spire = new SimplexOctaveGenerator(seed + 4, 3);
        hills.setScale(0.006); ranges.setScale(0.0025); river.setScale(0.004); isle.setScale(0.012); spire.setScale(0.03);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z;
                double m = Math.max(0, ranges.noise(wx, wz, 0.5, 0.5, true));
                int h = (int) (68 + hills.noise(wx, wz, 0.5, 0.5, true) * 22 + m * m * 150);
                boolean ash = wz < -200, marsh = wx < -150 && !ash, grave = wx > 150 && !ash;
                if (ash) h = 70 + (int) (Math.abs(spire.noise(wx, wz, 0.5, 0.5, true)) * 38);
                if (marsh) h = 62 + (int) (hills.noise(wx, wz, 0.5, 0.5, true) * 3);
                double near = 999;
                for (Builder.Site site : Builder.Site.values()) near = Math.min(near, Math.hypot(wx - site.x, wz - site.z));
                if (near > 70 && Math.abs(river.noise(wx, wz, 0.5, 0.5, true)) < 0.045) h = Math.min(h, 58 + (int) (Math.abs(river.noise(wx, wz, 0.5, 0.5, true)) * 60));
                if (near < 60) h = (int) Math.round(70 + (h - 70) * Math.max(0, (near - 30) / 30));
                data.setBlock(x, world.getMinHeight(), z, Material.BEDROCK);
                for (int y = world.getMinHeight() + 1; y <= h; y++) {
                    Material block = Material.STONE;
                    if (y == h) block = h > 130 ? Material.SNOW_BLOCK : h > 105 ? Material.STONE : h <= 63 ? Material.SAND : Material.GRASS_BLOCK;
                    else if (y > h - 4 && h <= 105) block = h <= 63 ? Material.SAND : Material.DIRT;
                    if (y == h && h > 63 && h <= 105) {
                        if (ash) block = (wx + wz) % 3 == 0 ? Material.BASALT : Material.BLACKSTONE;
                        else if (marsh) block = Material.MUD;
                        else if (grave) block = Material.PODZOL;
                    }
                    if (y == h && h > 105 && h <= 130 && Math.abs(hills.noise(wx, wz, 0.5, 0.5, true)) > 0.6) block = Material.CALCITE;
                    data.setBlock(x, y, z, block);
                }
                for (int y = h + 1; y <= 62; y++) data.setBlock(x, y, z, ash ? Material.LAVA : Material.WATER);
                double n = isle.noise(wx, wz, 0.5, 0.5, true);
                if (n > 0.55 && h < 140 && near > 40) {
                    int thick = (int) ((n - 0.55) * 70) + 2;
                    for (int y = 170 - thick; y <= 170; y++) data.setBlock(x, y, z, y == 170 ? Material.GRASS_BLOCK : y > 168 - 3 ? Material.DIRT : Material.STONE);
                }
            }
        }
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(org.bukkit.World world) { return List.of(new Features()); }

    static class Features extends BlockPopulator {
        @Override
        public void populate(WorldInfo world, Random r, int cx, int cz, LimitedRegion reg) {
            for (int i = 0; i < 3; i++) {
                int x = cx * 16 + r.nextInt(16), z = cz * 16 + r.nextInt(16);
                boolean nearSite = false;
                for (Builder.Site s : Builder.Site.values()) if (Math.hypot(x - s.x, z - s.z) < 50) nearSite = true;
                if (nearSite || r.nextInt(3) != 0) continue;
                int y = 230;
                while (y > 60 && reg.getType(x, y, z) == Material.AIR) y--;
                Material top = reg.getType(x, y, z);
                if (top == Material.WATER || top == Material.LAVA || top.name().contains("LEAVES") || top.name().contains("LOG") || y < 64) continue;
                int base = y + 1, h = 3 + r.nextInt(5);
                if (z < -200) {                                   // charred pillars
                    for (int k = 0; k < h; k++) reg.setType(x, base + k, z, k == 0 ? Material.MAGMA_BLOCK : Material.BASALT);
                } else if (x < -150) {                            // glowing mushrooms
                    for (int k = 0; k < h; k++) reg.setType(x, base + k, z, Material.MUSHROOM_STEM);
                    reg.setType(x, base + h, z, Material.SHROOMLIGHT);
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) reg.setType(x + d[0], base + h - 1, z + d[1], Material.SHROOMLIGHT);
                } else if (x > 150) {                             // bone spikes and graves
                    if (r.nextBoolean()) for (int k = 0; k < h; k++) reg.setType(x, base + k, z, k == h - 1 ? Material.CHISELED_BOOKSHELF : Material.BONE_BLOCK);
                    else { reg.setType(x, base, z, Material.DEEPSLATE_BRICK_WALL); reg.setType(x, base + 1, z, Material.DEEPSLATE_BRICK_WALL); }
                } else if (y > 110) {                             // crystal peaks
                    for (int k = 0; k < h - 1; k++) reg.setType(x, base + k, z, Material.AMETHYST_BLOCK);
                    reg.setType(x, base + h - 1, z, Material.AMETHYST_CLUSTER);
                }
            }
        }
    }

    @Override public boolean shouldGenerateCaves() { return true; }
    @Override public boolean shouldGenerateDecorations() { return true; }
    @Override public boolean shouldGenerateMobs() { return true; }
    @Override public boolean shouldGenerateStructures() { return true; }
}
