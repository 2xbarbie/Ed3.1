package eldoria;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class Rpg extends JavaPlugin implements Listener {
    record Quest(String title, String story, String goal, String target, int amount, int xp, String reward, int count) {}

    static final List<Quest> STORY = List.of(
        new Quest("Act I-1: A Stranger in Hearth", "maren|You walked in from the fog? Few do any more.|Before I trust you, meet Bram at the forge.", "TALK", "bram", 1, 50, "ember_shard", 2),
        new Quest("I-2: The Restless Fields", "maren|The dead walk our fields each night. Some wear faces I know.|Put ten of them back to rest.", "KILL", "ZOMBIE", 10, 120, "ember_shard", 5),
        new Quest("I-3: Steel and Ember", "bram|Those embers are splinters of the King's heart.|Burn him with his own fire. Forge an Embersteel Sword.", "CRAFT", "ember_sword", 1, 150, "ember_shard", 6),
        new Quest("I-4: Armour for the Road", "bram|A sword without a chestplate is a short story.|Forge the Embersteel Plate.", "CRAFT", "ember_chest", 1, 150, "ember_shard", 4),
        new Quest("I-5: The Old Barrow", "maren|East lies the barrow where we buried our first king.|Something there has begun to knock from inside. Find it.", "REACH", "BARROW", 1, 200, "ember_shard", 6),
        new Quest("I-6: The Warden", "maren|The Gravewarden holds the first seal. He was once our captain.|Stand in the barrow, raise a Grave Sigil, and free him.", "BOSS", "GRAVE", 1, 400, "ember_shard", 8),
        new Quest("Act II-1: Songs in the Marsh", "isolde|Did Maren tell you about her sister? No. She would not.|Fish with me. The water talks to patient people.", "FISH", "ANY", 8, 200, "tide_scale", 3),
        new Quest("II-2: The Drowned Shrine", "isolde|Lyra kept the second seal in a shrine to the west.|She went in the night the King woke. Go and look.", "REACH", "SHRINE", 1, 250, "tide_scale", 2),
        new Quest("II-3: The Tyrant's Name", "maren|You saw the shrine. Then you know what I feared.|Use the Grave Core to make a Tide Sigil. End the Tyrant.", "BOSS", "TIDE", 1, 700, "ember_shard", 10),
        new Quest("II-4: The Truth", "maren|The Tyrant was Lyra. She took the seal and it took her.|The pearl still holds her voice. Free her, or break it for power.|Type /rpg choose mercy or /rpg choose vengeance.", "CHOICE", "ANY", 1, 200, "relic", 1),
        new Quest("Act III-1: The Ashen Road", "bram|Past the burnt land stands his throne. His skeletons guard the road.|Thin them out.", "KILL", "SKELETON", 15, 300, "ember_shard", 8),
        new Quest("III-2: The Throne of Ash", "maren|Before we fight him, you should see where he waits.", "REACH", "THRONE", 1, 300, "ember_shard", 6),
        new Quest("III-3: The Ashen King", "maren|The King was my husband. I sealed him away, and Lyra paid for it.|Forge the Ashen Sigil. Bring friends. Forgive me.", "BOSS", "ASHEN", 1, 2000, "relic", 4));

    static final List<Quest> BOUNTIES = List.of(
        new Quest("Bounty: Webs", "Clear the spiders.", "KILL", "SPIDER", 8, 80, "ember_shard", 3),
        new Quest("Bounty: Bones", "Silence the archers.", "KILL", "SKELETON", 8, 80, "ember_shard", 3),
        new Quest("Bounty: Feast", "The village is hungry.", "FISH", "ANY", 10, 90, "tide_scale", 2));

    private Items items;
    private Bosses bosses;
    private final Random random = new Random();

    static String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private static void tell(CommandSender s, String msg) { s.sendMessage(color(msg)); }

    @Override
    public void onEnable() {
        items = new Items(this);
        bosses = new Bosses(this);
        Builder.build(new WorldCreator(Builder.WORLD).generator(new Terrain()).createWorld());
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override public void onDisable() { if (bosses != null) bosses.clear(); }

    // ---------- saved player data ----------
    private NamespacedKey key(String k) { return new NamespacedKey(this, k); }
    private int num(Player p, String k) { return p.getPersistentDataContainer().getOrDefault(key(k), PersistentDataType.INTEGER, 0); }
    private void set(Player p, String k, int v) { p.getPersistentDataContainer().set(key(k), PersistentDataType.INTEGER, v); }
    private int level(Player p) { return 1 + (int) Math.sqrt(num(p, "xp") / 50.0); }

    private void applyLevel(Player p) {
        p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(20 + Math.min(40, (level(p) - 1) * 2));
    }

    private void addXp(Player p, int amount) {
        int before = level(p);
        set(p, "xp", num(p, "xp") + amount);
        if (level(p) > before) { applyLevel(p); tell(p, "&a&lLEVEL UP! &aYou are now level " + level(p)); }
    }

    private void give(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
    }

    // ---------- quests ----------
    private void progress(Player p, String goal, String target) {
        int s = num(p, "ch");
        if (num(p, "ch_on") == 1 && s < STORY.size() && advance(p, STORY.get(s), "ch_n", goal, target)) {
            set(p, "ch", s + 1);
            set(p, "ch_on", 0);
            if (s + 1 < STORY.size()) tell(p, "&eNext: speak to " + name(STORY.get(s + 1).story().split("\\|")[0]));
            else if (num(p, "mercy") == 1) tell(p, "&6Lyra's voice calms the King. He and Maren say goodbye as the ash turns to snow. Eldoria is free.");
            else tell(p, "&6The stolen tide drowns the King's fire. Maren does not thank you. Eldoria is free, and you are feared.");
        }
        int b = num(p, "bounty");
        if (b > 0 && advance(p, BOUNTIES.get(b - 1), "bounty_n", goal, target)) set(p, "bounty", 0);
    }

    private static String name(String npc) {
        return npc.equals("bram") ? "Bram the Smith" : npc.equals("isolde") ? "Isolde the Fisher" : "Elder Maren";
    }

    private boolean advance(Player p, Quest q, String counter, String goal, String target) {
        if (!q.goal().equals(goal) || !(q.target().equals("ANY") || q.target().equals(target))) return false;
        int n = num(p, counter) + 1;
        set(p, counter, n);
        tell(p, "&7" + q.title() + " " + n + "/" + q.amount());
        if (n < q.amount()) return false;
        set(p, counter, 0);
        ItemStack reward = items.get(q.reward());
        reward.setAmount(q.count());
        give(p, reward);
        addXp(p, q.xp());
        tell(p, "&a&lQuest complete: &f" + q.title());
        return true;
    }

    private void talk(Player p, String npc) {
        int s = num(p, "ch");
        if (s >= STORY.size()) { tell(p, "&6" + name(npc) + ": &fThe nights are quiet now. Bounties: /rpg bounty 1-3"); return; }
        Quest q = STORY.get(s);
        boolean active = num(p, "ch_on") == 1;
        if (active && q.goal().equals("TALK") && q.target().equals(npc)) {
            tell(p, "&6" + name(npc) + ": &fSo she sent you. Then you are one of us.");
            progress(p, "TALK", npc);
            return;
        }
        String[] parts = q.story().split("\\|");
        if (!parts[0].equals(npc)) { tell(p, "&6" + name(npc) + ": &fYou are wanted by " + name(parts[0]) + "."); return; }
        if (!active) { set(p, "ch_on", 1); set(p, "ch_n", 0); }
        tell(p, "&e&l" + q.title());
        for (int i = 1; i < parts.length; i++) tell(p, "&6" + name(npc) + ": &f" + parts[i]);
    }

    @EventHandler
    public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!p.getWorld().getName().equals(Builder.WORLD)) return;
        if (e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        for (Builder.Site site : Builder.Site.values())
            if (site.near(e.getTo(), 18) && !site.near(e.getFrom(), 18)) {
                p.sendTitle(color(site.title), "", 10, 50, 10);
                progress(p, "REACH", site.name());
            }
    }

    // ---------- events ----------
    @EventHandler
    public void join(PlayerJoinEvent e) {
        applyLevel(e.getPlayer());
        tell(e.getPlayer(), "&6Welcome to Eldoria. Type &e/rpg play &6to begin.");
    }

    @EventHandler
    public void talkNpc(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getRightClicked().getScoreboardTags().stream().noneMatch(t -> t.startsWith("npc_"))) return;
        e.setCancelled(true);
        String tag = e.getRightClicked().getScoreboardTags().stream().filter(t -> t.startsWith("npc_")).findFirst().get();
        talk(e.getPlayer(), tag.substring(4));
    }

    @EventHandler
    public void useSigil(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String id = items.id(e.getItem());
        if (id == null || !id.endsWith("_sigil")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Bosses.Type type = Bosses.Type.valueOf(id.replace("_sigil", "").toUpperCase());
        Builder.Site arena = type == Bosses.Type.GRAVE ? Builder.Site.BARROW : type == Bosses.Type.TIDE ? Builder.Site.SHRINE : Builder.Site.THRONE;
        if (!p.getWorld().getName().equals(Builder.WORLD) || !arena.near(p.getLocation(), 20)) { tell(p, "&7This sigil only works at " + arena.title); return; }
        e.getItem().setAmount(e.getItem().getAmount() - 1);
        bosses.spawn(type, p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(5)).add(0, 1, 0));
        Bukkit.broadcastMessage(color("&c" + p.getName() + " has summoned " + type.name + "&c!"));
    }

    @EventHandler
    public void death(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        Bosses.Type boss = bosses.typeOf(e.getEntity());
        if (boss != null) {
            e.getDrops().clear();
            e.getDrops().add(items.get(boss.drop));
            // everyone nearby gets credit, so parties work
            for (Player near : e.getEntity().getWorld().getPlayers()) {
                if (near.getLocation().distanceSquared(e.getEntity().getLocation()) > 1600) continue;
                if (!near.equals(p)) give(near, items.get(boss.drop));
                progress(near, "BOSS", boss.name());
                addXp(near, (int) boss.health);
            }
            return;
        }
        if (p == null || !(e.getEntity() instanceof Monster)) return;
        if (random.nextDouble() < 0.35) e.getDrops().add(items.get("ember_shard"));
        addXp(p, 10);
        progress(p, "KILL", e.getEntityType().name());
    }

    @EventHandler
    public void noSunburn(EntityCombustEvent e) {
        if (bosses.typeOf(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void craft(CraftItemEvent e) {
        String id = items.id(e.getRecipe().getResult());
        if (id != null && e.getWhoClicked() instanceof Player p) progress(p, "CRAFT", id);
    }

    @EventHandler(ignoreCancelled = true)
    public void fish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(e.getCaught() instanceof Item caught)) return;
        Player p = e.getPlayer();
        double roll = random.nextDouble();
        String id = roll < 0.02 ? "relic" : roll < 0.10 ? "moon_eel" : roll < 0.40 ? "tide_scale" : null;
        if (id != null) { caught.setItemStack(items.get(id)); tell(p, "&bYou reeled in something special!"); }
        addXp(p, id == null ? 8 : 25);
        progress(p, "FISH", "ANY");
    }

    @EventHandler
    public void eat(PlayerItemConsumeEvent e) {
        if ("moon_eel".equals(items.id(e.getItem()))) addXp(e.getPlayer(), 100);
    }

    // ---------- commands ----------
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p) || args.length == 0) return false;
        switch (args[0].toLowerCase()) {
            case "play" -> {
                World w = Bukkit.getWorld(Builder.WORLD);
                p.teleport(w.getSpawnLocation());
                p.setRespawnLocation(w.getSpawnLocation(), true);
            }
            case "stats" -> tell(p, "&aLevel " + level(p) + " &7| XP " + num(p, "xp") + " | Story " + num(p, "ch") + "/" + STORY.size());
            case "quests" -> {
                int s = num(p, "ch");
                if (s < STORY.size()) tell(p, num(p, "ch_on") == 1 ? "&e" + STORY.get(s).title() + " " + num(p, "ch_n") + "/" + STORY.get(s).amount()
                        : "&eSpeak to " + name(STORY.get(s).story().split("\\|")[0]));
                int b = num(p, "bounty");
                if (b > 0) tell(p, "&e" + BOUNTIES.get(b - 1).title() + " " + num(p, "bounty_n") + "/" + BOUNTIES.get(b - 1).amount());
            }
            case "choose" -> {
                int s = num(p, "ch");
                String c = args.length > 1 ? args[1].toLowerCase() : "";
                if (s >= STORY.size() || !STORY.get(s).goal().equals("CHOICE") || num(p, "ch_on") != 1 || !(c.equals("mercy") || c.equals("vengeance"))) {
                    tell(p, "&7There is no such choice to make right now."); return true;
                }
                set(p, "mercy", c.equals("mercy") ? 1 : 0);
                if (c.equals("vengeance")) give(p, items.get("tide_blade"));
                progress(p, "CHOICE", "ANY");
            }
            case "bounty" -> {
                int b = args.length > 1 ? "123".indexOf(args[1]) + 1 : 0;
                if (args.length < 2 || args[1].length() != 1 || b == 0) { tell(p, "&e1: 8 spiders, 2: 8 skeletons, 3: 10 catches. Use /rpg bounty <number>"); return true; }
                set(p, "bounty", b);
                set(p, "bounty_n", 0);
                tell(p, "&eAccepted " + BOUNTIES.get(b - 1).title());
            }
            case "recipes" -> items.recipes().forEach(r -> tell(p, "&7" + r));
            case "give" -> {
                if (p.isOp() && args.length > 1 && items.exists(args[1])) give(p, items.get(args[1]));
            }
            default -> { return false; }
        }
        return true;
    }
}
