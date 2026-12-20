package dev.buildwithbanerjee.arsenal.board;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.util.TimeUtil;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import dev.buildwithbanerjee.arsenal.weapon.WeaponManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Sidebar scoreboard from scoreboard.yml. Uses team prefixes so lines update without flicker.
 */
public class BoardManager {

    private static final int MAX_LINES = 15;

    private final ArsenalPlugin plugin;
    private final YamlFile file;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Set<UUID> hidden = new HashSet<>();
    private final Set<UUID> mutedAnnouncements = new HashSet<>();
    private BukkitTask task;

    public BoardManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
    }

    public void start() {
        stop();
        if (!file.get().getBoolean("enabled", true)) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                remove(p);
            }
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            show(p);
        }
        long period = Math.max(5, file.get().getLong("update-ticks", 20));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                update(p);
            }
        }, period, period);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void shutdown() {
        stop();
        for (Player p : Bukkit.getOnlinePlayers()) {
            remove(p);
        }
    }

    public boolean toggle(Player player) {
        if (hidden.remove(player.getUniqueId())) {
            show(player);
            return true;
        }
        hidden.add(player.getUniqueId());
        remove(player);
        return false;
    }

    public boolean toggleAnnouncements(Player player) {
        if (mutedAnnouncements.remove(player.getUniqueId())) {
            return true;
        }
        mutedAnnouncements.add(player.getUniqueId());
        return false;
    }

    public boolean announcementsMuted(Player player) {
        return mutedAnnouncements.contains(player.getUniqueId());
    }

    public void show(Player player) {
        if (!file.get().getBoolean("enabled", true) || hidden.contains(player.getUniqueId())) {
            return;
        }
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("arsenal", Criteria.DUMMY, Text.color(file.get().getString("title", "&b&lSERVER")));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < MAX_LINES; i++) {
            Team team = board.registerNewTeam("line" + i);
            team.addEntry(entry(i));
        }
        boards.put(player.getUniqueId(), board);
        player.setScoreboard(board);
        update(player);
    }

    public void remove(Player player) {
        if (boards.remove(player.getUniqueId()) != null && player.isOnline()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private String entry(int i) {
        return ChatColor.values()[i].toString() + ChatColor.RESET;
    }

    private void update(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            return;
        }
        if (file.get().getStringList("disabled-worlds").contains(player.getWorld().getName())) {
            Objective o = board.getObjective("arsenal");
            if (o != null && o.getDisplaySlot() == DisplaySlot.SIDEBAR) {
                board.clearSlot(DisplaySlot.SIDEBAR);
            }
            return;
        }
        Objective objective = board.getObjective("arsenal");
        if (objective == null) {
            return;
        }
        if (objective.getDisplaySlot() != DisplaySlot.SIDEBAR) {
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        }
        Map<String, String> ph = placeholders(player);
        objective.setDisplayName(Text.color(Text.replace(file.get().getString("title", "&b&lSERVER"), ph)));
        List<String> lines = file.get().getStringList("lines");
        int count = Math.min(MAX_LINES, lines.size());
        for (int i = 0; i < MAX_LINES; i++) {
            Team team = board.getTeam("line" + i);
            if (team == null) {
                continue;
            }
            if (i < count) {
                team.setPrefix(Text.color(dev.buildwithbanerjee.arsenal.util.PapiHook.apply(player, Text.replace(lines.get(i), ph))));
                objective.getScore(entry(i)).setScore(count - i);
            } else {
                board.resetScores(entry(i));
            }
        }
    }

    private Map<String, String> placeholders(Player player) {
        Map<String, String> ph = new HashMap<>();
        ph.put("player", player.getName());
        ph.put("online", String.valueOf(Bukkit.getOnlinePlayers().size()));
        ph.put("max_players", String.valueOf(Bukkit.getMaxPlayers()));
        ph.put("world", player.getWorld().getName());
        ph.put("ping", String.valueOf(player.getPing()));
        ph.put("health", String.valueOf((int) Math.ceil(player.getHealth())));
        ph.put("kills", String.valueOf(player.getStatistic(Statistic.PLAYER_KILLS)));
        ph.put("mob_kills", String.valueOf(player.getStatistic(Statistic.MOB_KILLS)));
        ph.put("deaths", String.valueOf(player.getStatistic(Statistic.DEATHS)));
        ph.put("weapon_kills", String.valueOf(plugin.weapons().kills(player.getInventory().getItemInMainHand())));
        ph.put("event", plugin.events().activeDisplayName());
        ph.put("event_time", plugin.events().timeLeft());
        ph.put("event_kills", String.valueOf(plugin.events().eventKills(player)));
        long daily = plugin.rewards().dailyRemaining(player);
        ph.put("daily", daily <= 0 ? Text.color(plugin.messages().raw("board.ready")) : TimeUtil.format(daily));

        Weapon weapon = plugin.weapons().fromItem(player.getInventory().getItemInMainHand());
        String none = plugin.messages().raw("board.no-weapon");
        String ready = Text.color(plugin.messages().raw("board.ready"));
        if (weapon == null) {
            ph.put("weapon", Text.color(none));
            ph.put("left_ability", "-");
            ph.put("right_ability", "-");
            ph.put("left_cooldown", "-");
            ph.put("right_cooldown", "-");
        } else {
            long l = plugin.weapons().remaining(player, weapon, WeaponManager.Click.LEFT);
            long r = plugin.weapons().remaining(player, weapon, WeaponManager.Click.RIGHT);
            ph.put("weapon", Text.color(weapon.displayName()));
            ph.put("left_ability", weapon.leftName());
            ph.put("right_ability", weapon.rightName());
            ph.put("left_cooldown", l <= 0 ? ready : TimeUtil.format(l));
            ph.put("right_cooldown", r <= 0 ? ready : TimeUtil.format(r));
        }
        return ph;
    }
}
