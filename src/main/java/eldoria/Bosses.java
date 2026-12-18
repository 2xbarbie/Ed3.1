package eldoria;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;

public class Bosses {
    enum Type {
        GRAVE("&5Gravewarden", EntityType.ZOMBIE, 250, 9, "grave_core"),
        TIDE("&3Tide Tyrant", EntityType.DROWNED, 450, 12, "tide_pearl"),
        ASHEN("&cThe Ashen King", EntityType.WITHER_SKELETON, 800, 16, "ashen_heart");

        final String name, drop; final EntityType entity; final double health, damage;
        Type(String name, EntityType entity, double health, double damage, String drop) {
            this.name = name; this.entity = entity; this.health = health; this.damage = damage; this.drop = drop;
        }
    }

    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final NamespacedKey key;
    private final Map<UUID, Integer> phases = new HashMap<>();
    private int tick;

    public Bosses(Rpg plugin) {
        key = new NamespacedKey(plugin, "boss");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 20);
    }

    public void spawn(Type type, Location at) {
        LivingEntity boss = (LivingEntity) at.getWorld().spawnEntity(at, type.entity);
        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(type.health);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(type.damage);
        boss.setHealth(type.health);
        boss.setCustomName(Rpg.color(type.name));
        boss.setCustomNameVisible(true);
        boss.setPersistent(false);
        boss.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.name());
        bars.put(boss.getUniqueId(), Bukkit.createBossBar(Rpg.color(type.name), BarColor.RED, BarStyle.SEGMENTED_10));
    }

    public Type typeOf(Entity e) {
        String s = e.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return s == null ? null : Type.valueOf(s);
    }

    private void tick() {
        tick++;
        Iterator<Map.Entry<UUID, BossBar>> it = bars.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, BossBar> entry = it.next();
            BossBar bar = entry.getValue();
            if (!(Bukkit.getEntity(entry.getKey()) instanceof LivingEntity boss) || boss.isDead()) {
                bar.removeAll();
                it.remove();
                continue;
            }
            Type type = typeOf(boss);
            bar.setProgress(Math.max(0, Math.min(1, boss.getHealth() / type.health)));
            bar.removeAll();
            List<Player> near = new ArrayList<>();
            for (Player p : boss.getWorld().getPlayers())
                if (p.getLocation().distanceSquared(boss.getLocation()) < 1600) { near.add(p); bar.addPlayer(p); }
            double hp = boss.getHealth() / type.health;
            int phase = hp > 0.66 ? 1 : hp > 0.33 ? 2 : 3;
            if (phase > phases.getOrDefault(boss.getUniqueId(), 1)) {
                phases.put(boss.getUniqueId(), phase);
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 72000, phase - 2 < 0 ? 0 : phase - 2));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 72000, phase - 2));
                for (Player p : near) p.sendTitle(Rpg.color(type.name), Rpg.color("&cPhase " + phase), 5, 40, 10);
                ability(type, boss, near);
            }
            if (!near.isEmpty() && tick % (10 - phase * 2) == 0) ability(type, boss, near);
            if (!near.isEmpty() && phase >= 2 && tick % 7 == 0) special(type, boss, near);
        }
    }

    private void ability(Type type, LivingEntity boss, List<Player> near) {
        World w = boss.getWorld();
        for (Player p : near) {
            switch (type) {
                case GRAVE -> { p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1)); p.sendMessage(Rpg.color("&5The graves grasp at your feet!")); }
                case TIDE -> { p.setVelocity(boss.getLocation().toVector().subtract(p.getLocation().toVector()).multiply(0.15).setY(0.6)); p.sendMessage(Rpg.color("&3The tide drags you in!")); }
                case ASHEN -> { w.strikeLightning(p.getLocation()); p.setFireTicks(100); p.sendMessage(Rpg.color("&cBURN.")); }
            }
        }
        EntityType minion = type == Type.TIDE ? EntityType.DROWNED : type == Type.ASHEN ? EntityType.BLAZE : EntityType.SKELETON;
        for (int i = 0; i < 2; i++) w.spawnEntity(boss.getLocation().add(i * 2 - 1, 0, 1), minion);
    }

    private void special(Type type, LivingEntity boss, List<Player> near) {
        World w = boss.getWorld();
        Player target = near.get(new Random().nextInt(near.size()));
        switch (type) {
            case GRAVE -> {
                w.spawnParticle(Particle.EXPLOSION, boss.getLocation(), 8, 3, 0.5, 3);
                for (Player p : near) if (p.getLocation().distanceSquared(boss.getLocation()) < 36) { p.damage(8, boss); p.setVelocity(new org.bukkit.util.Vector(0, 1, 0)); }
            }
            case TIDE -> {
                boss.teleport(target.getLocation());
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
                boss.setHealth(Math.min(type.health, boss.getHealth() + 15));
            }
            case ASHEN -> {
                for (Player p : near) {
                    org.bukkit.util.Vector dir = p.getEyeLocation().toVector().subtract(boss.getEyeLocation().toVector()).normalize();
                    boss.launchProjectile(SmallFireball.class, dir);
                }
                target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
            }
        }
    }

    public void clear() {
        bars.forEach((id, bar) -> { bar.removeAll(); Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); });
        bars.clear();
    }
}
