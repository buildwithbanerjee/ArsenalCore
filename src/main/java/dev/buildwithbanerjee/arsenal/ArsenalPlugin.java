package dev.buildwithbanerjee.arsenal;

import dev.buildwithbanerjee.arsenal.access.AccessManager;
import dev.buildwithbanerjee.arsenal.announce.AnnouncementManager;
import dev.buildwithbanerjee.arsenal.board.BoardManager;
import dev.buildwithbanerjee.arsenal.command.ArsenalCommand;
import dev.buildwithbanerjee.arsenal.config.Messages;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.cooldown.CooldownManager;
import dev.buildwithbanerjee.arsenal.event.EventManager;
import dev.buildwithbanerjee.arsenal.progression.MasteryManager;
import dev.buildwithbanerjee.arsenal.listener.PlayerListener;
import dev.buildwithbanerjee.arsenal.listener.ProtectionListener;
import dev.buildwithbanerjee.arsenal.util.DiscordWebhook;
import dev.buildwithbanerjee.arsenal.util.PapiHook;
import dev.buildwithbanerjee.arsenal.util.WatermarkManager;
import dev.buildwithbanerjee.arsenal.listener.WeaponListener;
import dev.buildwithbanerjee.arsenal.reward.RewardManager;
import dev.buildwithbanerjee.arsenal.weapon.WeaponManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * ArsenalCore: 7 custom ability weapons plus announcements, events, rewards, an admin access list,
 * messages and a sidebar scoreboard, all configured through .yml files.
 */
public final class ArsenalPlugin extends JavaPlugin {

    private YamlFile weaponsFile;
    private YamlFile messagesFile;
    private YamlFile announcementsFile;
    private YamlFile eventsFile;
    private YamlFile rewardsFile;
    private YamlFile accountsFile;
    private YamlFile scoreboardFile;

    private Messages messages;
    private AccessManager access;
    private CooldownManager cooldowns;
    private WeaponManager weapons;
    private AnnouncementManager announcements;
    private EventManager events;
    private RewardManager rewards;
    private BoardManager board;
    private DiscordWebhook discord;
    private WatermarkManager watermark;
    private MasteryManager mastery;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        weaponsFile = new YamlFile(this, "weapons.yml");
        messagesFile = new YamlFile(this, "messages.yml");
        announcementsFile = new YamlFile(this, "announcements.yml");
        eventsFile = new YamlFile(this, "events.yml");
        rewardsFile = new YamlFile(this, "rewards.yml");
        accountsFile = new YamlFile(this, "accounts.yml");
        scoreboardFile = new YamlFile(this, "scoreboard.yml");

        discord = new DiscordWebhook(this);
        messages = new Messages(messagesFile);
        access = new AccessManager(this, accountsFile);
        cooldowns = new CooldownManager(this);
        cooldowns.load();
        weapons = new WeaponManager(this, weaponsFile);
        rewards = new RewardManager(this, rewardsFile);
        events = new EventManager(this, eventsFile);
        announcements = new AnnouncementManager(this, announcementsFile);
        board = new BoardManager(this, scoreboardFile);
        watermark = new WatermarkManager(this);
        mastery = new MasteryManager(this);

        getServer().getPluginManager().registerEvents(new WeaponListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new ProtectionListener(this), this);

        ArsenalCommand command = new ArsenalCommand(this);
        for (String name : new String[]{"arsenal", "daily"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(command);
                pc.setTabCompleter(command);
            }
        }

        events.start();
        announcements.start();
        board.start();
        watermark.start();

        long saveTicks = Math.max(60, getConfig().getLong("cooldowns.autosave-seconds", 300)) * 20L;
        getServer().getScheduler().runTaskTimer(this, () -> {
            cooldowns.save();
            rewards.save();
        }, saveTicks, saveTicks);

        if (PapiHook.isEnabled()) {
            getLogger().info("PlaceholderAPI found - its placeholders work in the scoreboard and announcements.");
        }
        getLogger().info("ArsenalCore enabled with " + weapons.all().size() + " weapons.");
    }

    @Override
    public void onDisable() {
        if (events != null) {
            events.shutdown();
        }
        if (announcements != null) {
            announcements.stop();
        }
        if (board != null) {
            board.shutdown();
        }
        if (watermark != null) {
            watermark.stop();
        }
        if (cooldowns != null) {
            cooldowns.save();
        }
        if (rewards != null) {
            rewards.save();
        }
        if (mastery != null) {
            mastery.save();
        }
    }

    /** /arsenal reload: re-reads every .yml file and restarts timers. */
    public void reloadEverything() {
        reloadConfig();
        weaponsFile.reload();
        messagesFile.reload();
        announcementsFile.reload();
        eventsFile.reload();
        rewardsFile.reload();
        accountsFile.reload();
        scoreboardFile.reload();
        weapons.load();
        events.start();
        announcements.start();
        board.start();
        watermark.start();
    }

    public Messages messages() {
        return messages;
    }

    public AccessManager access() {
        return access;
    }

    public CooldownManager cooldowns() {
        return cooldowns;
    }

    public WeaponManager weapons() {
        return weapons;
    }

    public AnnouncementManager announcements() {
        return announcements;
    }

    public EventManager events() {
        return events;
    }

    public RewardManager rewards() {
        return rewards;
    }

    public BoardManager board() {
        return board;
    }

    public DiscordWebhook discord() {
        return discord;
    }

    public MasteryManager mastery() {
        return mastery;
    }
}
