package de.lardtom.propwash.dev;

import com.mojang.brigadier.tree.CommandNode;
import de.lardtom.propwash.bp.rules.GameRuleRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.TreeSet;

final class ServerCommandCheck {
    private static final List<String> REQUIRED = List.of("clear", "rules");
    private static final List<String> ABSENT = List.of("share", "webexport", "zone");
    private static String summary = "";

    private ServerCommandCheck() {
    }

    static @Nullable String check(MinecraftServer server) {
        CommandNode<CommandSourceStack> root = server.getCommands().getDispatcher().getRoot();
        CommandNode<CommandSourceStack> propwash = root.getChild("propwash");
        if (propwash == null) {
            return "/propwash fehlt";
        }
        TreeSet<String> children = new TreeSet<>();
        propwash.getChildren().forEach(child -> children.add(child.getName()));
        for (String name : REQUIRED) {
            if (!children.contains(name)) {
                return "/propwash " + name + " fehlt (da: " + children + ")";
            }
        }
        for (String name : ABSENT) {
            if (children.contains(name)) {
                return "/propwash " + name + " darf im Backport nicht da sein";
            }
        }
        CommandNode<CommandSourceStack> gamerule = root.getChild("gamerule");
        int rules = 0;
        if (gamerule != null) {
            for (CommandNode<CommandSourceStack> child : gamerule.getChildren()) {
                ResourceLocation id = ResourceLocation.tryParse(child.getName());
                if (id != null && GameRuleRegistry.containsKey(id)) {
                    rules++;
                }
            }
        }
        if (rules == 0 || rules != GameRuleRegistry.size()) {
            return "Spielregeln im Befehl /gamerule: " + rules + ", angemeldet: " + GameRuleRegistry.size();
        }
        summary = "/propwash " + children + ", " + rules + " Spielregeln";
        return null;
    }

    static String summary() {
        return summary;
    }
}
