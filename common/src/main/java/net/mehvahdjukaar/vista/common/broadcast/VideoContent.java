package net.mehvahdjukaar.vista.common.broadcast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.cassette.CassetteItem;
import net.mehvahdjukaar.vista.common.cassette.CassetteTape;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeItem;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;
import java.util.function.Function;

//what to play. server and client data object
public sealed interface VideoContent {

    VideoContent NONE = new None();
    VideoContent NOISE = new Noise();

    Codec<VideoContent> CODEC = Codec.lazyInitialized(
            () -> VistaMod.VIDEO_CONTENT_REGISTRY.byNameCodec()
                    .dispatch(VideoContent::codec, Function.identity()));

    //keep items only here
    static VideoContent of(ItemStack stack) {
        if (stack.isEmpty()) return NONE;
        if (stack.getItem() instanceof CassetteItem) {
            var tape = stack.get(VistaMod.CASSETTE_TAPE_COMPONENT.get());
            return tape == null ? NOISE : new Cassette(tape);
        }
        if (stack.getItem() instanceof PictureTapeItem) return new Pictures(PictureTapeItem.getContent(stack));
        UUID feed = stack.get(VistaMod.LINKED_FEED_COMPONENT.get());
        return feed == null ? NOISE : new Live(feed);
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

}
