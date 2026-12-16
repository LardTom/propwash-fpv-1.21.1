package de.lardtom.propwash.audio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.sounds.SoundSource;

final class AudioTestVolume {
    private static final double AUDIBLE = 0.001;

    private AudioTestVolume() {
    }

    static void audible() {
        OptionInstance<Double> players = Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.PLAYERS);
        if (players.get() <= 0.0) {
            players.set(AUDIBLE);
        }
    }
}
