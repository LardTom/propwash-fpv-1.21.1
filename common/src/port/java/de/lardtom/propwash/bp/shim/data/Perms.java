package de.lardtom.propwash.bp.shim.data;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

public final class Perms {
    public static final int GAMEMASTERS = Commands.LEVEL_GAMEMASTERS;

    private Perms() {
    }

    public static boolean gamemaster(Player player) {
        return player.hasPermissions(GAMEMASTERS);
    }

    public static boolean gamemaster(CommandSourceStack source) {
        return source.hasPermission(GAMEMASTERS);
    }

    public static boolean level(Player player, int level) {
        return player.hasPermissions(Math.max(0, Math.min(level, Commands.LEVEL_OWNERS)));
    }

    public static Predicate<CommandSourceStack> gamemasters() {
        return source -> source.hasPermission(GAMEMASTERS);
    }
}
