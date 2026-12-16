package net.mehvahdjukaar.vista.common.picture_tape;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class PictureTapeContent {

    public static final int DEFAULT_SPEED = 40;

    public static final Codec<PictureTapeContent> CODEC = Codec.withAlternative(
            RecordCodecBuilder.create(i -> i.group(
                    ItemStack.CODEC.listOf().fieldOf("pictures").forGetter(p -> p.pictures),
                    Codec.INT.optionalFieldOf("play_speed", DEFAULT_SPEED).forGetter(p -> p.playSpeed)
            ).apply(i, PictureTapeContent::new)),
            // tapes written before the speed was stored were just a bare picture list
            ItemStack.CODEC.listOf().xmap(PictureTapeContent::new, p -> p.pictures));

    public static final StreamCodec<RegistryFriendlyByteBuf, PictureTapeContent> STREAM_CODEC = StreamCodec.composite(
            ItemStack.LIST_STREAM_CODEC, p -> p.pictures,
            ByteBufCodecs.VAR_INT, p -> p.playSpeed,
            PictureTapeContent::new);

    public static final PictureTapeContent EMPTY = new PictureTapeContent(List.of());

    private final List<ItemStack> pictures;
    private final int playSpeed;

    public PictureTapeContent(List<ItemStack> pictures, int playSpeed) {
        this.pictures = List.copyOf(pictures);
        this.playSpeed = playSpeed;
    }

    public PictureTapeContent(List<ItemStack> pictures) {
        this(pictures, DEFAULT_SPEED);
    }

    public int playbackSpeed() {
        return playSpeed;
    }

    public Stream<ItemStack> pictures() {
        return pictures.stream();
    }

    @Nullable
    public ItemStack getPicture(int index) {
        return pictures.get(index);
    }

    public int size() {
        return pictures.size();
    }

    public PictureTapeContent withInsertedAtIndex(int index, ItemStack picture) {
        List<ItemStack> newPictures = new ArrayList<>(this.pictures);
        if (index < 0 || index > newPictures.size()) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + newPictures.size());
        }
        newPictures.add(index, picture);
        return new PictureTapeContent(newPictures, playSpeed);
    }

    public PictureTapeContent withRemovedAtIndex(int index) {
        List<ItemStack> newPictures = new ArrayList<>(this.pictures);
        if (index < 0 || index >= newPictures.size()) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + newPictures.size());
        }
        newPictures.remove(index);
        return new PictureTapeContent(newPictures, playSpeed);
    }

    public PictureTapeContent withPlaySpeed(int speed) {
        return new PictureTapeContent(this.pictures, speed);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null || obj.getClass() != this.getClass()) return false;
        var that = (PictureTapeContent) obj;
        return this.playSpeed == that.playSpeed && ItemStack.listMatches(this.pictures, that.pictures);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashStackList(pictures) + playSpeed;
    }

    @Override
    public String toString() {
        return "PictureTapeContent[pictures=" + pictures + ", playSpeed=" + playSpeed + ']';
    }
}
