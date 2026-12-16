package de.lardtom.justmoreparts.preset;

import de.lardtom.justmoreparts.JustMoreParts;
import de.lardtom.propwash.api.build.BuildSpec;
import de.lardtom.propwash.api.build.DroneData;
import de.lardtom.propwash.api.build.DronePreset;
import de.lardtom.propwash.api.build.PaintSpec;
import de.lardtom.propwash.api.build.TuneSpec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class JmpPresets {
    public static final int NO_COLOR = -1;

    public static final List<Entry> ALL = List.of(
            new Entry("lr7_8s", SizeClass.LONG_RANGE, "lr_7_deadcat", "stack_30_8s_100a", "m2807_1100", "p178_40_2b_cfn",
                    "digital_lr", "b8s_2200", 0x1B1D20, 0x1F6FEB, 0x79C0FF),
            new Entry("xclass13h_8s", SizeClass.X_CLASS, "xclass_13_h", "stack_30_8s_100a", "m4214_400", "p330_60_3b_cfn",
                    "digital_lr", "b8s_5000", 0x1B1D20, 0xFF4D4D, 0xFF4D4D));

    private JmpPresets() {
    }

    public static ResourceLocation part(String text) {
        return text.indexOf(':') < 0 ? JustMoreParts.id(text) : ResourceLocation.parse(text);
    }

    public static Entry byPath(String path) {
        for (Entry entry : ALL) {
            if (entry.path().equals(path)) {
                return entry;
            }
        }
        throw new IllegalArgumentException("unbekanntes Preset: " + path);
    }

    public enum SizeClass {
        WHOOP,
        TOOTHPICK,
        CINEWHOOP,
        FIVE_INCH,
        LONG_RANGE,
        X_CLASS
    }

    public record Entry(String path, SizeClass sizeClass, String frame, String stack, String motor, String prop, String video,
                        String battery, int frameColor, int tpuColor, int motorColor) {
        public ResourceLocation id() {
            return JustMoreParts.id(this.path);
        }

        public String translationKey() {
            return JustMoreParts.MOD_ID + ".preset." + this.path;
        }

        public BuildSpec build() {
            return BuildSpec.of(part(this.frame), part(this.stack), part(this.motor), part(this.prop), part(this.video), part(this.battery));
        }

        public PaintSpec paint() {
            PaintSpec paint = PaintSpec.DEFAULT.with("frame", this.frameColor).with("motors", this.motorColor);
            return this.tpuColor == NO_COLOR ? paint : paint.with("tpu", this.tpuColor);
        }

        public DroneData data() {
            return new DroneData(this.build(), this.paint(), TuneSpec.EMPTY, Optional.empty());
        }

        public DronePreset preset() {
            return DronePreset.of(this.id(), this.data());
        }
    }
}
