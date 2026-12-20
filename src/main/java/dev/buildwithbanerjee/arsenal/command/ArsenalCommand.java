package dev.buildwithbanerjee.arsenal.command;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.access.AccessManager;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * /arsenal (alias /ars) and /daily.
 */
public class ArsenalCommand implements TabExecutor {

    private final ArsenalPlugin plugin;

    public ArsenalCommand(ArsenalPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("daily")) {
            if (sender instanceof Player player) {
                plugin.rewards().claimDaily(player);
            } else {
                plugin.messages().send(sender, "general.players-only");
            }
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            for (String line : plugin.messages().list("help")) {
                sender.sendMessage(line);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "board" -> {
                if (!(sender instanceof Player player)) {
                    plugin.messages().send(sender, "general.players-only");
                    return true;
                }
                plugin.messages().send(player, plugin.board().toggle(player) ? "board.shown" : "board.hidden");
                return true;
            }
            case "mute" -> {
                if (!(sender instanceof Player player)) {
                    plugin.messages().send(sender, "general.players-only");
                    return true;
                }
                plugin.messages().send(player, plugin.board().toggleAnnouncements(player)
                        ? "announcements.unmuted" : "announcements.muted");
                return true;
            }
            case "info" -> {
                sender.sendMessage(Text.color("&b" + plugin.getName() + " &7v" + plugin.getDescription().getVersion()
                        + " &8- &7" + plugin.weapons().all().size() + " weapons loaded"));
                return true;
            }
            case "mastery" -> {
                if (!plugin.mastery().isEnabled()) {
                    sender.sendMessage(Text.color("&cWeapon mastery is currently disabled."));
                    return true;
                }
                if (!(sender instanceof Player viewer)) {
                    if (args.length < 2) {
                        plugin.messages().send(sender, "general.players-only");
                        return true;
                    }
                    Player target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        plugin.messages().send(sender, "general.player-not-found", "player", args[1]);
                        return true;
                    }
                    plugin.mastery().show(sender instanceof Player p ? p : target, target);
                    return true;
                }
                Player target = viewer;
                if (args.length > 1) {
                    if (!check(sender, "give")) {
                        return true;
                    }
                    target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        plugin.messages().send(sender, "general.player-not-found", "player", args[1]);
                        return true;
                    }
                }
                plugin.mastery().show(viewer, target);
                return true;
            }
            case "gui", "menu" -> {
                if (!(sender instanceof Player player)) {
                    plugin.messages().send(sender, "general.players-only");
                    return true;
                }
                if (!check(sender, "give")) {
                    return true;
                }
                new dev.buildwithbanerjee.arsenal.gui.WeaponMenu(plugin).open(player);
                return true;
            }
            case "list" -> {
                if (!check(sender, "give")) {
                    return true;
                }
                plugin.messages().send(sender, "weapon.list-header");
                for (Weapon w : plugin.weapons().all()) {
                    sender.sendMessage(Text.color(" &8- &f" + w.id() + " &7(" + w.type() + ") &8» " + w.displayName()));
                }
                return true;
            }
            case "give" -> {
                return give(sender, args);
            }
            case "cooldown" -> {
                return cooldown(sender, args);
            }
            case "event" -> {
                return event(sender, args);
            }
            case "reward" -> {
                return reward(sender, args);
            }
            case "announce" -> {
                if (!check(sender, "announce")) {
                    return true;
                }
                if (args.length < 2) {
                    plugin.messages().send(sender, "general.usage", "usage", "/arsenal announce <id>");
                    return true;
                }
                if (plugin.announcements().send(args[1])) {
                    plugin.access().log(sender, "announce " + args[1]);
                } else {
                    plugin.messages().send(sender, "announcements.unknown", "id", args[1]);
                }
                return true;
            }
            case "broadcast" -> {
                if (!check(sender, "announce")) {
                    return true;
                }
                if (args.length < 2) {
                    plugin.messages().send(sender, "general.usage", "usage", "/arsenal broadcast <message>");
                    return true;
                }
                String msg = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                plugin.announcements().broadcast(msg);
                plugin.access().log(sender, "broadcast " + msg);
                return true;
            }
            case "reload" -> {
                if (!check(sender, "reload")) {
                    return true;
                }
                plugin.reloadEverything();
                plugin.access().log(sender, "reload");
                plugin.messages().send(sender, "general.reloaded");
                return true;
            }
            case "account" -> {
                return account(sender, args);
            }
            default -> {
                plugin.messages().send(sender, "general.unknown-command");
                return true;
            }
        }
    }

    private boolean check(CommandSender sender, String group) {
        if (plugin.access().canUse(sender, group)) {
            return true;
        }
        if (plugin.access().isConsoleOnly(group)) {
            plugin.messages().send(sender, "access.console-only");
        } else {
            plugin.messages().send(sender, "access.denied");
        }
        return false;
    }

    private boolean give(CommandSender sender, String[] args) {
        if (!check(sender, "give")) {
            return true;
        }
        if (args.length < 3) {
            plugin.messages().send(sender, "general.usage", "usage", "/arsenal give <player> <weapon|all> [amount]");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.messages().send(sender, "general.player-not-found", "player", args[1]);
            return true;
        }
        int amount = 1;
        if (args.length > 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException e) {
                plugin.messages().send(sender, "general.invalid-number", "value", args[3]);
                return true;
            }
        }
        List<Weapon> toGive = new ArrayList<>();
        if (args[2].equalsIgnoreCase("all")) {
            toGive.addAll(plugin.weapons().all());
        } else {
            Weapon weapon = plugin.weapons().get(args[2]);
            if (weapon == null) {
                plugin.messages().send(sender, "weapon.unknown", "weapon", args[2]);
                return true;
            }
            toGive.add(weapon);
        }
        for (Weapon weapon : toGive) {
            for (var left : target.getInventory().addItem(plugin.weapons().createItem(weapon, amount)).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), left);
            }
            plugin.messages().send(sender, "weapon.given", "weapon", Text.color(weapon.displayName()), "player", target.getName());
            plugin.messages().send(target, "weapon.received", "weapon", Text.color(weapon.displayName()));
        }
        plugin.access().log(sender, "give " + target.getName() + " " + args[2] + " x" + amount);
        return true;
    }

    private boolean cooldown(CommandSender sender, String[] args) {
        if (!check(sender, "cooldown")) {
            return true;
        }
        if (args.length < 3 || !args[1].equalsIgnoreCase("reset")) {
            plugin.messages().send(sender, "general.usage", "usage", "/arsenal cooldown reset <player|all|global>");
            return true;
        }
        String who = args[2];
        if (who.equalsIgnoreCase("global")) {
            plugin.cooldowns().resetGlobal();
        } else if (who.equalsIgnoreCase("all")) {
            plugin.cooldowns().resetGlobal();
            for (Player p : Bukkit.getOnlinePlayers()) {
                plugin.cooldowns().reset(p.getUniqueId());
            }
        } else {
            Player target = Bukkit.getPlayerExact(who);
            if (target == null) {
                plugin.messages().send(sender, "general.player-not-found", "player", who);
                return true;
            }
            plugin.cooldowns().reset(target.getUniqueId());
        }
        plugin.access().log(sender, "cooldown reset " + who);
        plugin.messages().send(sender, "cooldown.reset", "player", who);
        return true;
    }

    private boolean event(CommandSender sender, String[] args) {
        if (!check(sender, "event")) {
            return true;
        }
        if (args.length < 2) {
            plugin.messages().send(sender, "general.usage", "usage", "/arsenal event <start <id>|stop|list>");
            return true;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                plugin.messages().send(sender, "events.list-header");
                for (Map.Entry<String, String> e : plugin.events().describe().entrySet()) {
                    sender.sendMessage(Text.color(" &8- &f" + e.getKey() + " &8» ") + e.getValue());
                }
                if (plugin.events().isActive()) {
                    plugin.messages().send(sender, "events.running", "event", plugin.events().activeDisplayName(),
                            "time", plugin.events().timeLeft());
                }
            }
            case "start" -> {
                if (args.length < 3) {
                    plugin.messages().send(sender, "general.usage", "usage", "/arsenal event start <id>");
                    return true;
                }
                if (plugin.events().isActive()) {
                    plugin.messages().send(sender, "events.already-running");
                } else if (plugin.events().startEvent(args[2])) {
                    plugin.access().log(sender, "event start " + args[2]);
                } else {
                    plugin.messages().send(sender, "events.unknown", "id", args[2]);
                }
            }
            case "stop" -> {
                if (plugin.events().stopEvent(args.length < 3 || !args[2].equalsIgnoreCase("norewards"))) {
                    plugin.access().log(sender, "event stop");
                } else {
                    plugin.messages().send(sender, "events.not-running");
                }
            }
            default -> plugin.messages().send(sender, "general.usage", "usage", "/arsenal event <start <id>|stop|list>");
        }
        return true;
    }

    private boolean reward(CommandSender sender, String[] args) {
        if (!check(sender, "reward")) {
            return true;
        }
        if (args.length >= 2 && args[1].equalsIgnoreCase("list")) {
            plugin.messages().send(sender, "rewards.list-header");
            for (String id : plugin.rewards().ids()) {
                sender.sendMessage(Text.color(" &8- &f" + id));
            }
            return true;
        }
        if (args.length < 4 || !args[1].equalsIgnoreCase("give")) {
            plugin.messages().send(sender, "general.usage", "usage", "/arsenal reward <give <player|all> <id>|list>");
            return true;
        }
        String id = args[3];
        if (!plugin.rewards().exists(id)) {
            plugin.messages().send(sender, "rewards.unknown", "reward", id);
            return true;
        }
        List<Player> targets = new ArrayList<>();
        if (args[2].equalsIgnoreCase("all")) {
            targets.addAll(Bukkit.getOnlinePlayers());
        } else {
            Player p = Bukkit.getPlayerExact(args[2]);
            if (p == null) {
                plugin.messages().send(sender, "general.player-not-found", "player", args[2]);
                return true;
            }
            targets.add(p);
        }
        for (Player p : targets) {
            plugin.rewards().give(p, id);
        }
        plugin.access().log(sender, "reward give " + args[2] + " " + id);
        plugin.messages().send(sender, "rewards.given", "reward", id, "player", args[2]);
        return true;
    }

    private boolean account(CommandSender sender, String[] args) {
        if (!check(sender, "account")) {
            return true;
        }
        if (args.length < 2) {
            plugin.messages().send(sender, "general.usage", "usage", "/arsenal account <list|add <name> <uuid> [role]|remove <name>>");
            return true;
        }
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                plugin.messages().send(sender, "access.list-header");
                for (String line : plugin.access().describeAccounts()) {
                    sender.sendMessage(Text.color(" &8- &f" + line));
                }
            }
            case "add" -> {
                if (args.length < 4) {
                    plugin.messages().send(sender, "general.usage", "usage", "/arsenal account add <name> <uuid> [role]");
                    return true;
                }
                try {
                    UUID.fromString(args[3]);
                } catch (IllegalArgumentException e) {
                    plugin.messages().send(sender, "access.bad-uuid", "value", args[3]);
                    return true;
                }
                String role = args.length > 4 ? args[4] : "ADMIN";
                plugin.access().addAccount(args[2], args[3], role);
                plugin.access().log(sender, "account add " + args[2] + " " + role);
                plugin.messages().send(sender, "access.added", "name", args[2], "role", role.toUpperCase(Locale.ROOT));
            }
            case "remove" -> {
                if (args.length < 3) {
                    plugin.messages().send(sender, "general.usage", "usage", "/arsenal account remove <name>");
                    return true;
                }
                if (plugin.access().removeAccount(args[2])) {
                    plugin.access().log(sender, "account remove " + args[2]);
                    plugin.messages().send(sender, "access.removed", "name", args[2]);
                } else {
                    plugin.messages().send(sender, "access.not-found", "name", args[2]);
                }
            }
            default -> plugin.messages().send(sender, "general.usage", "usage", "/arsenal account <list|add|remove>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("daily")) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("help", "board", "mute", "info", "mastery"));
            if (plugin.access().canUse(sender, "give")) {
                options.addAll(List.of("give", "list", "gui"));
            }
            if (plugin.access().canUse(sender, "cooldown")) {
                options.add("cooldown");
            }
            if (plugin.access().canUse(sender, "event")) {
                options.add("event");
            }
            if (plugin.access().canUse(sender, "reward")) {
                options.add("reward");
            }
            if (plugin.access().canUse(sender, "announce")) {
                options.addAll(List.of("announce", "broadcast"));
            }
            if (plugin.access().canUse(sender, "reload")) {
                options.add("reload");
            }
            if (plugin.access().canUse(sender, "account")) {
                options.add("account");
            }
        } else {
            String sub = args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
                case "mastery" -> {
                    if (args.length == 2 && plugin.access().canUse(sender, "give")) {
                        options.addAll(onlineNames());
                    }
                }
                case "give" -> {
                    if (args.length == 2) {
                        options.addAll(onlineNames());
                    } else if (args.length == 3) {
                        options.add("all");
                        plugin.weapons().all().forEach(w -> options.add(w.id()));
                    }
                }
                case "cooldown" -> {
                    if (args.length == 2) {
                        options.add("reset");
                    } else if (args.length == 3) {
                        options.addAll(onlineNames());
                        options.addAll(List.of("all", "global"));
                    }
                }
                case "event" -> {
                    if (args.length == 2) {
                        options.addAll(List.of("start", "stop", "list"));
                    } else if (args.length == 3 && args[1].equalsIgnoreCase("start")) {
                        options.addAll(plugin.events().ids());
                    } else if (args.length == 3 && args[1].equalsIgnoreCase("stop")) {
                        options.add("norewards");
                    }
                }
                case "reward" -> {
                    if (args.length == 2) {
                        options.addAll(List.of("give", "list", "gui"));
                    } else if (args.length == 3 && args[1].equalsIgnoreCase("give")) {
                        options.addAll(onlineNames());
                        options.add("all");
                    } else if (args.length == 4) {
                        options.addAll(plugin.rewards().ids());
                    }
                }
                case "announce" -> {
                    if (args.length == 2) {
                        options.addAll(plugin.announcements().ids());
                    }
                }
                case "account" -> {
                    if (args.length == 2 && AccessManager.isConsole(sender)) {
                        options.addAll(List.of("list", "add", "remove"));
                    }
                }
                default -> {
                }
            }
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).collect(Collectors.toList());
    }

    private List<String> onlineNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
    }
}
