package net.mehvahdjukaar.vista.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.cassette.CassetteTape;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;
import java.util.function.Function;

/**
 * what to play. server and client data object
 * Implement equals or make it a record
 * register it to the REGISTRY_KEY then register how to play it with VistaClientApi.registerVideoSource
 */
public interface VideoContent {

    ResourceKey<Registry<MapCodec<? extends VideoContent>>> REGISTRY_KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(VistaMod.MOD_ID, "video_content"));

    VideoContent NONE = new None();
    VideoContent NOISE = new Noise();

    Codec<VideoContent> CODEC = Codec.lazyInitialized(
            () -> VistaMod.VIDEO_CONTENT_REGISTRY.byNameCodec()
                    .dispatch(VideoContent::codec, Function.identity()));

    static VideoContent of(ItemStack stack) {
        if (stack.isEmpty()) return NONE;
        if (stack.getItem() instanceof ITvCassette tc) return tc.getVideoContent(stack);
        return NOISE;
    }

    MapCodec<? extends VideoContent> codec();

    record None() implements VideoContent {

        public static final MapCodec<VideoContent> CODEC = MapCodec.unit(() -> NONE);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }

    record Live(UUID feedId) implements VideoContent {
        public static final MapCodec<Live> CODEC = UUIDUtil.CODEC.fieldOf("feed").xmap(Live::new, Live::feedId);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }

    //something in there but nothing to play
    record Noise() implements VideoContent {
        public static final MapCodec<VideoContent> CODEC = MapCodec.unit(() -> NOISE);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }


    record Cassette(Holder<CassetteTape> tape) implements VideoContent {
        public static final MapCodec<Cassette> CODEC = RegistryFixedCodec.create(VistaMod.CASSETTE_TAPE_REGISTRY_KEY).fieldOf("tape")
                .xmap(Cassette::new, Cassette::tape);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }

    record Pictures(PictureTapeContent content) implements VideoContent {
        public static final MapCodec<Pictures> CODEC = PictureTapeContent.CODEC.fieldOf("content").xmap(Pictures::new, Pictures::content);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }

    record Url(String url) implements VideoContent {

        public static final MapCodec<Url> CODEC = Codec.STRING.fieldOf("url").xmap(Url::new, Url::url);

        @Override
        public MapCodec<? extends VideoContent> codec() {
            return CODEC;
        }
    }

}
