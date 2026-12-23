package net.mehvahdjukaar.vista.configs;

import com.mojang.serialization.Codec;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigBuilder;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigType;
import net.mehvahdjukaar.moonlight.api.platform.configs.ModConfigHolder;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.integration.CompatHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;

import java.util.Arrays;
import java.util.function.Supplier;

public class CommonConfigs {


    public static final ModConfigHolder SPEC;

    public static final Supplier<Boolean> TV_ENABLED;
    public static final Supplier<Integer> TV_MAX_CONNECTED_TV_SIZE;
    public static final Supplier<Boolean> TV_SQUARE_ASPECT_RATIO;
    public static final Supplier<Boolean> TV_SNEAK_TO_EJECT;
    public static final Supplier<Integer> MAX_CONNECTED_MIRROR_SIZE;
    public static final Supplier<Boolean> MIRROR_SQUARE_ASPECT_RATIO;
    public static final Supplier<MirrorPlacement> MIRROR_PLACEMENT;
    public static final Supplier<Boolean> MIRROR_ENABLED;
    public static final Supplier<Boolean> CASSETTE_ENABLED;
    public static final Supplier<Boolean> CREEPER_DROP;
    public static final Supplier<Boolean> CHEST_DROP;
    public static final Supplier<Boolean> WAVE_GATE_ENABLED;
    public static final Supplier<Boolean> WAVE_GATE_CRAFTABLE;
    public static final Supplier<Boolean> BURNED_CASSETTE_ENABLED;
    public static final Supplier<Boolean> BURNED_CASSETTE_CRAFTABLE;
    public static final Supplier<Boolean> BURNED_CASSETTE_ONE_TIME_USE;
    public static final Supplier<Boolean> VIEW_FINDER_ENABLED;
    public static final Supplier<Integer> SEND_CHUNKS_VIEWED_BY_VIEW_FINDER;
    public static final Supplier<Boolean> LOAD_CHUNKS_VIEWED_BY_VIEW_FINDER;
    public static final Supplier<ViewFinderInteraction> VIEW_FINDER_INTERACTION;
    public static final Supplier<AudioRecording> VIEW_FINDER_RECORD_AUDIO;
    public static final Supplier<EnergyMode> TV_CONSUME_ENERGY;
    public static final Supplier<Integer> TV_ENERGY_CONSUMPTION_RATE;
    public static final Supplier<Boolean> PICTURE_TAPE_ENABLED;
    public static final Supplier<Integer> PICTURE_TAPE_MAX_ENTRIES;
    public static final Supplier<Boolean> PROJECTOR_ENABLED;
    public static final Supplier<Float> PROJECTOR_FOV;
    public static final Supplier<Integer> PROJECTOR_MAX_RANGE;

    static {
        ConfigBuilder builder = ConfigBuilder.create(VistaMod.MOD_ID, ConfigType.COMMON_SYNCED);
builder.enableSidePanel();
        boolean fabric = PlatHelper.getPlatform().isFabric();

        builder.icon("television").push("television");
        builder.affectsDynamicPacks()
                .worldReload();
        TV_ENABLED = builder.mainFeature();
        TV_MAX_CONNECTED_TV_SIZE = builder
                .worldReload()
                .comment("Maximum size of connected TVs (in blocks). Set to 1 to disable multi-block TVs.")
                .define("max_connected_size", 8, 1, 24);
        TV_SQUARE_ASPECT_RATIO = builder
                .comment("Makes connected tvs just have a square aspect ratio. If you set to false cassettes will be stretched and will look worse as a result")
                .define("square_aspect_ratio", true);
        TV_SNEAK_TO_EJECT = builder
                .comment("Swaps TV clicks: right click pauses the cassette and sneak right click ejects it")
                .define("sneak_to_eject", false);
        builder.pop(); // television

        builder.icon("picture_tape").push("picture_tape");
        builder.affectsDynamicPacks()
                .worldReload();
        PICTURE_TAPE_ENABLED = builder.mainFeature();
        PICTURE_TAPE_MAX_ENTRIES = builder
                .comment("Maximum number of pictures (filled maps) a single picture tape can hold.")
                .define("max_entries", 32, 1, 256);
        builder.pop(); // picture_tape

        builder.icon("mirror").push("mirror");
        builder.affectsDynamicPacks()
                .worldReload();
        MIRROR_ENABLED = builder.mainFeature();
        MAX_CONNECTED_MIRROR_SIZE = builder
                .worldReload()
                .comment("Maximum size of connected mirrors (in blocks). Set to 1 to disable multi-block mirrors.")
                .define("max_connected_size", 8, 1, 24);
        MIRROR_SQUARE_ASPECT_RATIO = builder
                .comment("Forces connected mirrors to have a square aspect ratio.")
                .define("square_aspect_ratio", true);
        MIRROR_PLACEMENT = builder
                .comment("Which mirror placements are allowed. NEAR: surface always flush with the front face. FAR: surface always recessed into the block. BOTH: near or far is chosen from where you click along the block's depth axis (near half = near, far half = recessed).")
                .define("placement", MirrorPlacement.BOTH);
        builder.pop(); // mirror

        builder.icon("wave_gate").push("wave_gate");
        builder.affectsDynamicPacks()
                .worldReload()
                .comment("Whether the wave gate exists at all. Disabling hides it from creative tabs and disables its recipe.");
        WAVE_GATE_ENABLED = builder.mainFeature();
        WAVE_GATE_CRAFTABLE = builder
                .affectsDynamicPacks()
                .worldReload()
                .comment("Whether the wave gate is craftable in survival. When off it is creative-only. Ignored when ComputerCraft is installed, which always makes it craftable.")
                .define("craftable", false);
        builder.pop(); // wave_gate

        builder.icon("vista:burned_cassette").push("burned_cassette");
        builder.affectsDynamicPacks()
                .worldReload()
                .comment("Cassette that plays a URL. Conflicts with Wave Gate so only enable one for best experience");
        BURNED_CASSETTE_ENABLED = builder.mainFeature(false);
        BURNED_CASSETTE_CRAFTABLE = builder
                .affectsDynamicPacks()
                .worldReload()
                .comment("Survival crafting and burning")
                .define("craftable", false);
        BURNED_CASSETTE_ONE_TIME_USE = builder
                .define("one_time_use", true);
        builder.pop(); // burned_cassette

        builder.icon("viewfinder").push("view_finder");
        builder.affectsDynamicPacks()
                .worldReload();
        VIEW_FINDER_ENABLED = builder.mainFeature();
        VIEW_FINDER_INTERACTION = builder
                .comment("How right-clicking a view finder behaves. GUI: opens a screen with the lens slot, pitch/yaw angle controls and a 'view' button (sneak to jump straight into viewing). LEGACY: no screen at all - click to look through it directly, and use items on it to insert/remove the lens.")
                .define("interaction", ViewFinderInteraction.GUI);
        VIEW_FINDER_RECORD_AUDIO = builder
                .comment("Makes view finders record nearby sounds and play them on linked TVs. AUTO is off unless Vista Aero is on")
                .define("record_audio", AudioRecording.AUTO);
        SEND_CHUNKS_VIEWED_BY_VIEW_FINDER = builder
                .worldReload()
                .comment("Radius (in chunks) of the extra chunk zone sent to clients for each far-away view finder linked to a nearby TV. Set to 0 to disable client chunk sending.")
                .define("send_viewed_chunks", 4, 0, 16);
        LOAD_CHUNKS_VIEWED_BY_VIEW_FINDER = builder
                .worldReload()
                .comment("Server loads chunks that are near a far away view finder linked to a tv that's close to at least 1 player. Will increase server strain")
                .define("load_viewed_chunks", false);
        builder.pop(); // view_finder

        builder.icon("projector").push("projector");
        builder.affectsDynamicPacks()
                .worldReload();
        PROJECTOR_ENABLED = builder.mainFeature();
        float trig = (float) (2 * Math.atan(0.5)) * Mth.RAD_TO_DEG;
        PROJECTOR_FOV = builder
                .comment("In degrees. Default increases 1 block in size per depth")
                .define("fov", trig, 1f, 90f);
        PROJECTOR_MAX_RANGE = builder
                .comment("Image projecting range, in blocks")
                .define("max_range", 28, 1, 64);
        builder.pop();

        builder.icon("cassette").push("cassettes");
        builder.affectsDynamicPacks()
                .worldReload();
        CASSETTE_ENABLED = builder.mainFeature();
        CREEPER_DROP = builder
                .icon("minecraft:creeper_spawn_egg")
                .worldReload()
                .comment("Whether creepers should drop tapes when killed by the pillagers.")
                .feature("creeper_drop", true);
        CHEST_DROP = builder
                .icon("minecraft:chest")
                .worldReload()
                .comment("Whether loot chests could contain cassette tapes.")
                .feature("chest_drop", true);
        builder.pop(); // cassettes

        builder.push("misc");
        TV_CONSUME_ENERGY = builder
                .worldReload()
                .comment("What powers TVs and projectors. AUTO picks the first available source and only works when Vista Aero is on. OFF needs no power")
                .defineObject("consume_energy", () -> EnergyMode.AUTO, EnergyMode.CODEC);
        TV_ENERGY_CONSUMPTION_RATE = fabric ? () -> 0 : builder
                .comment("Energy consumption rate per tick when a TV or projector is powered and has a cassette.")
                .define("energy_consumption_rate", 20, 1, 10000);
        builder.pop(); // misc

        SPEC = builder.build();
        SPEC.forceLoad();
    }

    public static void init() {

    }

    public static PowerSource getPowerSource() {
        EnergyMode mode = TV_CONSUME_ENERGY.get();
        boolean fabric = PlatHelper.getPlatform().isFabric();
        return switch (mode) {
            case OFF -> PowerSource.NONE;
            case TFMG -> CompatHandler.TFMG ? PowerSource.TFMG : PowerSource.NONE;
            case FORGE_ENERGY -> fabric ? PowerSource.NONE : PowerSource.FORGE_ENERGY;
            case FURNITURE -> CompatHandler.REFURBISHED_FURNITURE ? PowerSource.FURNITURE : PowerSource.NONE;
            case AUTO -> {
                if (!CompatHandler.VISTA_AERO) yield PowerSource.NONE;
                if (CompatHandler.TFMG) yield PowerSource.TFMG;
                if (!fabric && CompatHandler.hasForgeEnergyMod()) yield PowerSource.FORGE_ENERGY;
                if (CompatHandler.REFURBISHED_FURNITURE) yield PowerSource.FURNITURE;
                yield PowerSource.NONE;
            }
        };
    }

    public static boolean isTvElectricityEnabled() {
        return getPowerSource() == PowerSource.FURNITURE;
    }

    public static boolean doesTvConsumeForgeEnergy() {
        return getPowerSource() == PowerSource.FORGE_ENERGY;
    }

    public static boolean doesTvNeedExternalPower() {
        return getPowerSource() != PowerSource.NONE;
    }

    public static boolean isMirrorEnabled() {
        return MIRROR_ENABLED.get();
    }

    public static boolean isProjectorEnabled() {
        return PROJECTOR_ENABLED.get();
    }

    public static boolean isCrystallineEnabled() {
        return isMirrorEnabled() || isProjectorEnabled();
    }

    public static boolean isTvEnabled() {
        return TV_ENABLED.get();
    }


    public static boolean isViewFinderEnabled() {
        return VIEW_FINDER_ENABLED.get();
    }

    public static boolean isCassetteEnabled() {
        return CASSETTE_ENABLED.get();
    }

    public static boolean isViewFinderGuiEnabled() {
        return VIEW_FINDER_INTERACTION.get() == ViewFinderInteraction.GUI;
    }

    public static boolean doesViewFinderRecordAudio() {
        return switch (VIEW_FINDER_RECORD_AUDIO.get()) {
            case ON -> true;
            case OFF -> false;
            case AUTO -> CompatHandler.VISTA_AERO;
        };
    }

    public static boolean isPictureTapeEnabled() {
        return PICTURE_TAPE_ENABLED.get();
    }

    public static boolean isWaveGateOn() {
        return WAVE_GATE_ENABLED.get();
    }

    public static boolean isWaveGateCraftable() {
        if (!WAVE_GATE_ENABLED.get()) return false;
        if (CompatHandler.COMPUTER_CRAFT) return true;
        return WAVE_GATE_CRAFTABLE.get();
    }

    public static boolean isBurnedCassetteCraftable() {
        return BURNED_CASSETTE_ENABLED.get() && BURNED_CASSETTE_CRAFTABLE.get();
    }

    //TODO:
    public static int distanceFromTvForServerToLoadViewFinders(ServerLevel level) {
        return level.getServer().getPlayerList().getViewDistance();
    }

    public enum EnergyMode implements StringRepresentable {
        AUTO,
        OFF,
        FORGE_ENERGY,
        TFMG,
        FURNITURE;

        //only lists the modes this install can actually use
        public static final Codec<EnergyMode> CODEC = StringRepresentable.fromValues(() -> Arrays.stream(values())
                .filter(EnergyMode::isAvailable).toArray(EnergyMode[]::new));

        public boolean isAvailable() {
            return switch (this) {
                case TFMG -> CompatHandler.TFMG;
                case FORGE_ENERGY -> !PlatHelper.getPlatform().isFabric();
                case FURNITURE -> CompatHandler.REFURBISHED_FURNITURE;
                default -> true;
            };
        }

        @Override
        public String getSerializedName() {
            return name();
        }
    }

    public enum PowerSource {
        NONE,
        FURNITURE,
        TFMG,
        FORGE_ENERGY
    }

    public enum MirrorPlacement {
        NEAR,
        FAR,
        BOTH
    }

    public enum AudioRecording {
        AUTO,
        ON,
        OFF
    }

    public enum ViewFinderInteraction {
        GUI,
        // old behavior: no screen, direct look-through and item-based lens insertion
        LEGACY
    }

}
