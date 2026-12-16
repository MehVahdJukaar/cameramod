package net.mehvahdjukaar.vista.common.broadcast;

import net.mehvahdjukaar.vista.VistaMod;
import net.mehvahdjukaar.vista.common.cassette.CassetteItem;
import net.mehvahdjukaar.vista.common.cassette.CassetteTape;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeContent;
import net.mehvahdjukaar.vista.common.picture_tape.PictureTapeItem;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

//what to play. server and client data object
public sealed interface FeedSignal {

    FeedSignal NONE = new None();
    FeedSignal NOISE = new Noise();

    //keep items only here
    static FeedSignal of(ItemStack stack) {
        if (stack.isEmpty()) return NONE;
        if (stack.getItem() instanceof CassetteItem) {
            var tape = stack.get(VistaMod.CASSETTE_TAPE_COMPONENT.get());
            return tape == null ? NOISE : new Cassette(tape);
        }
        if (stack.getItem() instanceof PictureTapeItem) return new Pictures(PictureTapeItem.getContent(stack));
        UUID feed = stack.get(VistaMod.LINKED_FEED_COMPONENT.get());
        return feed == null ? NOISE : new Live(feed);
    }

    record None() implements FeedSignal {
    }

    record Live(UUID feedId) implements FeedSignal {
    }

    //something in there but nothing to play
    record Noise() implements FeedSignal {
    }

    record Cassette(Holder<CassetteTape> tape) implements FeedSignal {
    }

    record Pictures(PictureTapeContent content) implements FeedSignal {
    }
}
