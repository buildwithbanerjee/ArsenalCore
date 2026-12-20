package dev.buildwithbanerjee.arsenal.config;

import dev.buildwithbanerjee.arsenal.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads every player-facing message from messages.yml.
 */
public class Messages {

    private final YamlFile file;

    public Messages(YamlFile file) {
        this.file = file;
    }

    public String prefix() {
        return file.get().getString("prefix", "&8[&bArsenal&8] &7");
    }

    public String raw(String path) {
        return file.get().getString(path, "&cMissing message: " + path);
    }

    public String get(String path, String... pairs) {
        return Text.color(Text.replace(raw(path).replace("%prefix%", prefix()), map(pairs)));
    }

    public List<String> list(String path, String... pairs) {
        Map<String, String> placeholders = map(pairs);
        List<String> lines = file.get().getStringList(path);
        lines.replaceAll(line -> Text.color(Text.replace(line.replace("%prefix%", prefix()), placeholders)));
        return lines;
    }

    public void send(CommandSender sender, String path, String... pairs) {
        String msg = raw(path);
        if (msg == null || msg.isEmpty()) {
            return;
        }
        sender.sendMessage(get(path, pairs));
    }

    public void actionBar(Player player, String path, String... pairs) {
        String msg = raw(path);
        if (msg == null || msg.isEmpty()) {
            return;
        }
        player.sendActionBar(Text.component(Text.replace(msg, map(pairs))));
    }

    public static Map<String, String> map(String... pairs) {
        Map<String, String> out = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out.put(pairs[i], pairs[i + 1]);
        }
        return out;
    }
}
