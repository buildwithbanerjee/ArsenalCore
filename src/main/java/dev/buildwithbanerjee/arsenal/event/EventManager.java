package dev.buildwithbanerjee.arsenal.event;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.util.TimeUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.Registry;
import org.bukkit.NamespacedKey;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;

import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Server events from events.yml. Only one event runs at a time. Events can be started by command or
 * automatically (every X minutes or at fixed times of day). During an event the plugin can change weapon
 * cooldowns, give potion effects, count kills and reward the top players.
 */
public class EventManager {

    private final ArsenalPlugin plugin;
    private final YamlFile file;
    private final Map<String, Long> lastRun = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private BukkitTask ticker;
    private String activeId;
    private long endsAt;
    private String lastMinuteChecked = "";
    private BossBar bossBar;
    private long startedAt;

    public EventManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
    }

    public void start() {
        if (ticker != null) {
            ticker.cancel();
        }
        long now = System.currentTimeMillis();
        for (String id : ids()) {
            lastRun.putIfAbsent(id, now);
        }
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void shutdown() {
        if (activeId != null) {
            stopEvent(false);
        }
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    public List<String> ids() {
        ConfigurationSection s = file.get().getConfigurationSection("events");
        return s == null ? new ArrayList<>() : new ArrayList<>(s.getKeys(false));
    }

    public boolean isActive() {
        return activeId != null;
    }

    public String activeDisplayName() {
        if (activeId == null) {
            return Text.color(plugin.messages().raw("events.none"));
        }
        return Text.color(section(activeId).getString("display-name", activeId));
    }

    public String timeLeft() {
        return activeId == null ? "-" : TimeUtil.format(endsAt - System.currentTimeMillis());
    }

    public double cooldownMultiplier() {
        if (activeId == null) {
            return 1.0;
        }
        return Math.max(0.0, section(activeId).getDouble("weapon-cooldown-multiplier", 1.0));
    }

    private ConfigurationSection section(String id) {
        ConfigurationSection s = file.get().getConfigurationSection("events." + id);
        return s != null ? s : file.get().createSection("events." + id);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (activeId != null) {
            if (now >= endsAt) {
                stopEvent(true);
            } else {
                applyEffects();
                updateBossBar();
            }
            return;
        }
        if (!file.get().getBoolean("settings.scheduler-enabled", true)) {
            return;
        }
        int online = Bukkit.getOnlinePlayers().size();
        String minute = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        boolean newMinute = !minute.equals(lastMinuteChecked);
        lastMinuteChecked = minute;
        for (String id : ids()) {
            ConfigurationSection s = section(id);
            ConfigurationSection schedule = s.getConfigurationSection("schedule");
            if (schedule == null || !schedule.getBoolean("enabled", false)) {
                continue;
            }
            if (online < schedule.getInt("min-players", 1)) {
                continue;
            }
            if (newMinute && schedule.getStringList("times").contains(minute)) {
                startEvent(id);
                return;
            }
            long interval = schedule.getLong("interval-minutes", 0) * 60_000L;
            if (interval > 0 && now - lastRun.getOrDefault(id, now) >= interval) {
                startEvent(id);
                return;
            }
        }
    }

    public boolean startEvent(String id) {
        if (activeId != null || !file.get().isConfigurationSection("events." + id)) {
            return false;
        }
        ConfigurationSection s = section(id);
        activeId = id;
        endsAt = System.currentTimeMillis() + s.getLong("duration-seconds", 600) * 1000L;
        lastRun.put(id, System.currentTimeMillis());
        kills.clear();
        startedAt = System.currentTimeMillis();
        createBossBar(s);
        Map<String, String> ph = Map.of("event", Text.color(s.getString("display-name", id)),
                "duration", TimeUtil.format(endsAt - System.currentTimeMillis()));
        for (String line : s.getStringList("start-messages")) {
            Bukkit.broadcastMessage(Text.color(Text.replace(line, ph)));
        }
        showTitle(s.getString("start-title", ""), s.getString("start-subtitle", ""), ph);
        for (String cmd : s.getStringList("start-commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), Text.replace(cmd, ph));
        }
        applyEffects();
        plugin.discord().send("event-start", plugin.messages().get("discord.event-start",
                "event", s.getString("display-name", id), "duration", ph.get("duration")));
        plugin.getLogger().info("Event started: " + id);
        return true;
    }

    public boolean stopEvent(boolean giveRewards) {
        if (activeId == null) {
            return false;
        }
        String id = activeId;
        ConfigurationSection s = section(id);
        activeId = null;
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
        Map<String, String> ph = new HashMap<>();
        ph.put("event", Text.color(s.getString("display-name", id)));

        List<Map.Entry<UUID, Integer>> top = kills.entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                .collect(Collectors.toList());
        for (int i = 0; i < 3; i++) {
            if (i < top.size()) {
                Player p = Bukkit.getPlayer(top.get(i).getKey());
                String name = p != null ? p.getName() : Bukkit.getOfflinePlayer(top.get(i).getKey()).getName();
                ph.put("top" + (i + 1), name == null ? "-" : name);
                ph.put("top" + (i + 1) + "_kills", String.valueOf(top.get(i).getValue()));
            } else {
                ph.put("top" + (i + 1), "-");
                ph.put("top" + (i + 1) + "_kills", "0");
            }
        }
        for (String line : s.getStringList("end-messages")) {
            Bukkit.broadcastMessage(Text.color(Text.replace(line, ph)));
        }
        showTitle(s.getString("end-title", ""), s.getString("end-subtitle", ""), ph);
        for (String cmd : s.getStringList("end-commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), Text.replace(cmd, ph));
        }
        if (giveRewards) {
            ConfigurationSection rewards = s.getConfigurationSection("rewards");
            if (rewards != null) {
                String participant = rewards.getString("participants", "");
                if (!participant.isEmpty()) {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        plugin.rewards().give(p, participant);
                    }
                }
                for (int i = 0; i < 3 && i < top.size(); i++) {
                    String reward = rewards.getString("top-" + (i + 1), "");
                    Player p = Bukkit.getPlayer(top.get(i).getKey());
                    if (!reward.isEmpty() && p != null) {
                        plugin.rewards().give(p, reward);
                    }
                }
            }
        }
        kills.clear();
        plugin.discord().send("event-end", plugin.messages().get("discord.event-end",
                "event", s.getString("display-name", id), "top1", ph.get("top1"), "top1_kills", ph.get("top1_kills")));
        plugin.getLogger().info("Event ended: " + id);
        return true;
    }

    private void createBossBar(ConfigurationSection s) {
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
        if (!s.getBoolean("bossbar.enabled", true)) {
            return;
        }
        BarColor color;
        BarStyle style;
        try {
            color = BarColor.valueOf(s.getString("bossbar.color", "YELLOW").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            color = BarColor.YELLOW;
        }
        try {
            style = BarStyle.valueOf(s.getString("bossbar.style", "SEGMENTED_10").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            style = BarStyle.SOLID;
        }
        bossBar = Bukkit.createBossBar("", color, style);
        updateBossBar();
    }

    private void updateBossBar() {
        if (bossBar == null || activeId == null) {
            return;
        }
        ConfigurationSection s = section(activeId);
        long total = Math.max(1, endsAt - startedAt);
        long left = Math.max(0, endsAt - System.currentTimeMillis());
        bossBar.setProgress(Math.max(0.0, Math.min(1.0, left / (double) total)));
        String title = s.getString("bossbar.title", "%event% &7- &f%time% left");
        bossBar.setTitle(Text.color(title.replace("%event%", s.getString("display-name", activeId))
                .replace("%time%", TimeUtil.format(left))));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!bossBar.getPlayers().contains(p)) {
                bossBar.addPlayer(p);
            }
        }
    }

    public void removeFromBossBar(Player player) {
        if (bossBar != null) {
            bossBar.removePlayer(player);
        }
    }

    private void showTitle(String title, String subtitle, Map<String, String> ph) {
        if ((title == null || title.isEmpty()) && (subtitle == null || subtitle.isEmpty())) {
            return;
        }
        Title t = Title.title(Text.component(Text.replace(title, ph)), Text.component(Text.replace(subtitle, ph)),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(800)));
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(t);
        }
    }

    private void applyEffects() {
        if (activeId == null) {
            return;
        }
        List<String> effects = section(activeId).getStringList("effects");
        if (effects.isEmpty()) {
            return;
        }
        for (String entry : effects) {
            String[] parts = entry.split(":");
            PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(parts[0].toLowerCase(Locale.ROOT)));
            if (type == null) {
                continue;
            }
            int level = 1;
            if (parts.length > 1) {
                try {
                    level = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ignored) {
                    // keep 1
                }
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.addPotionEffect(new PotionEffect(type, 60, Math.max(0, level - 1), true, false, true));
            }
        }
    }

    public void recordKill(Player killer, LivingEntity victim) {
        if (activeId == null) {
            return;
        }
        String count = section(activeId).getString("count-kills", "ALL").toUpperCase(Locale.ROOT);
        boolean isPlayer = victim instanceof Player;
        if (count.equals("NONE") || (count.equals("PLAYERS") && !isPlayer) || (count.equals("MOBS") && isPlayer)) {
            return;
        }
        kills.merge(killer.getUniqueId(), 1, Integer::sum);
    }

    public int eventKills(Player player) {
        return kills.getOrDefault(player.getUniqueId(), 0);
    }

    public Map<String, String> describe() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String id : ids()) {
            ConfigurationSection s = section(id);
            ConfigurationSection schedule = s.getConfigurationSection("schedule");
            String when = "manual";
            if (schedule != null && schedule.getBoolean("enabled", false)) {
                List<String> parts = new ArrayList<>();
                if (schedule.getLong("interval-minutes", 0) > 0) {
                    parts.add("every " + schedule.getLong("interval-minutes") + "m");
                }
                if (!schedule.getStringList("times").isEmpty()) {
                    parts.add("at " + String.join(", ", schedule.getStringList("times")));
                }
                when = parts.isEmpty() ? "manual" : String.join(" + ", parts);
            }
            out.put(id, Text.color(s.getString("display-name", id)) + " (" + TimeUtil.format(s.getLong("duration-seconds", 600) * 1000L) + ", " + when + ")");
        }
        return out;
    }
}
