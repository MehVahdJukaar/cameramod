package net.mehvahdjukaar.vista.integration;

import net.mehvahdjukaar.candlelight.api.PlatformImpl;
import net.mehvahdjukaar.moonlight.api.platform.PlatHelper;
import net.mehvahdjukaar.moonlight.api.platform.RegHelper;
import net.mehvahdjukaar.moonlight.api.platform.configs.ConfigBuilder;
import net.mehvahdjukaar.vista.api.VistaClientApi;
import net.mehvahdjukaar.vista.api.client.IExtraViewRenderer;
import net.mehvahdjukaar.vista.api.client.VistaPass;
import net.mehvahdjukaar.vista.integration.computer_craft.CCCompat;
import net.mehvahdjukaar.vista.integration.entity_culling.EntityCullingCompat;
import net.mehvahdjukaar.vista.integration.exposure.ExposureCompat;
import net.mehvahdjukaar.vista.integration.flashback.FlashbackCompat;
import net.mehvahdjukaar.vista.integration.haunted_harvest.HauntedHarvestCompat;
import net.mehvahdjukaar.vista.integration.iris.IrisCompat;
import net.mehvahdjukaar.vista.integration.joy_of_painting.JoyOfPaintingCompat;
import net.mehvahdjukaar.vista.integration.quark.QuarkLens;
import net.mehvahdjukaar.vista.integration.supplementaries.SuppCompat;

import java.util.function.UnaryOperator;

public class CompatHandler {

    public static final boolean EXPOSURE = PlatHelper.isModLoaded("exposure");
    public static final boolean DISTANT_HORIZONS = PlatHelper.isModLoaded("distanthorizons");
    public static final boolean COMPUTER_CRAFT = PlatHelper.isModLoaded("computercraft");
    public static final boolean SUPPLEMENTARIES = PlatHelper.isModLoaded("supplementaries");
    public static final boolean QUARK = PlatHelper.isModLoaded("quark");
    public static final boolean IRIS = PlatHelper.isModLoaded("iris") || PlatHelper.isModLoaded("oculus");
    public static final boolean SODIUM = PlatHelper.isModLoaded("sodium") || PlatHelper.isModLoaded("embeddium");
    public static final boolean ENTITYCULLING = PlatHelper.isModLoaded("entityculling");
    public static final boolean ALEX_CAVES = PlatHelper.isModLoaded("alexs-caves");
    public static final boolean FLASHBACK = PlatHelper.isModLoaded("flashback");
    public static final boolean VEIL = PlatHelper.isModLoaded("veil");
    public static final boolean VEIL_BONK = PlatHelper.isModLoaded("veil_bonk");
    public static final boolean IRIS_BONK = PlatHelper.isModLoaded("iris_bonk");
    public static final boolean VAMPIRISM = PlatHelper.isModLoaded("vampirism");
    public static final boolean SUPERNATURAL = PlatHelper.isModLoaded("supernatural");
    public static final boolean CREATE = PlatHelper.isModLoaded("create");
    public static final boolean CREATE_ADDITION = PlatHelper.isModLoaded("createaddition");
    public static final boolean POWER_GRID = PlatHelper.isModLoaded("powergrid");
    public static final boolean ELECTRO_ENERGETICS = PlatHelper.isModLoaded("electroenergetics");
    public static final boolean TFMG = PlatHelper.isModLoaded("tfmg");
    public static final boolean AERONAUTICS = PlatHelper.isModLoaded("aeronautics");
    public static final boolean JOY_OF_PAINTING = PlatHelper.isModLoaded("xercapaint");
    public static final boolean HAUNTED_HARVEST = PlatHelper.isModLoaded("hauntedharvest");
    public static final boolean REFURBISHED_FURNITURE = PlatHelper.isModLoaded("refurbished_furniture");
    public static final boolean CAMERA_MOD = PlatHelper.isModLoaded("camera");
    public static final boolean THE_BEYOND = PlatHelper.isModLoaded("the_beyond");
    public static final boolean VISTA_AERO = PlatHelper.isModLoaded("vista_aero");
    public static final boolean WATERMEDIA = PlatHelper.isModLoaded("watermedia");

    public static boolean hasForgeEnergyMod() {
        return CREATE_ADDITION || POWER_GRID || ELECTRO_ENERGETICS;
    }

    public static void init() {
        initPlat();
        if (EXPOSURE) ExposureCompat.init();
        if (SUPPLEMENTARIES) SuppCompat.init();
        if (COMPUTER_CRAFT) CCCompat.init();
        if (JOY_OF_PAINTING) JoyOfPaintingCompat.init();
        if (HAUNTED_HARVEST) HauntedHarvestCompat.init();
        PlatHelper.addCommonSetup(() -> {
            if (COMPUTER_CRAFT) CCCompat.setup();
            setupPlat();
        });
    }

    @PlatformImpl
    public static void initPlat() {
        throw new AssertionError();
    }

    @PlatformImpl
    public static void setupPlat() {
        throw new AssertionError();
    }

    public static void addItemsToTabs(RegHelper.ItemToTabEvent event) {
    }

    public static void addConfigs(ConfigBuilder builder) {
        if (IRIS) IrisCompat.addConfigs(builder);
    }

    //later ones wrap the earlier ones
    public static void initClient() {
        if (QUARK) VistaClientApi.registerLens(new QuarkLens());
        if (IRIS) wrapFeedsWith(IrisCompat::decorateRendererWithoutShaderPacks);
        if (ENTITYCULLING) wrapFeedsWith(EntityCullingCompat::decorateRenderWithoutCulling);
        if (FLASHBACK) wrapFeedsWith(FlashbackCompat::decorateRenderRestoringMatrices);
    }

    private static void wrapFeedsWith(UnaryOperator<Runnable> decorator) {
        VistaClientApi.registerExtraViewRenderer(new IExtraViewRenderer() {
            @Override
            public void wrapPassRenderer(VistaPass pass, Runnable render) {
                decorator.apply(render).run();
            }
        });
    }
}
