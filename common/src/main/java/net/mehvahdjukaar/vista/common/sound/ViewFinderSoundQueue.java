package net.mehvahdjukaar.vista.common.sound;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;

public class ViewFinderSoundQueue {

    private static final int MAX_SIZE = 16;

    private final ArrayDeque<QueuedSound> sounds = new ArrayDeque<>();
    private long added = 0;

    public void addAll(List<QueuedSound> list) {
        for (QueuedSound s : list) {
            if (sounds.size() >= MAX_SIZE) {
                sounds.pollFirst();
            }
            sounds.addLast(s);
            added++;
        }
    }

    public long getAdded() {
        return added;
    }

    //non draining every tv keeps its crsor
    public void forEachSince(long cursor, Consumer<QueuedSound> consumer) {
        long skip = cursor - (added - sounds.size());
        for (QueuedSound s : sounds) {
            if (skip-- > 0) {
                continue;
            }
            consumer.accept(s);
        }
    }
}
