package net.mehvahdjukaar.vista.client.renderer;

import net.mehvahdjukaar.moonlight.core.client.DummyCamera;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class FeedSectionOcclusionGraph extends SectionOcclusionGraph {

    private final DummyCamera searchCamera = new DummyCamera();
    private volatile int viewDistance;

    public void updateFrom(Vec3 start, int chunks, boolean smartCull, Frustum frustum,
                           List<SectionRenderDispatcher.RenderSection> sections) {
        searchCamera.setPosition(start);
        viewDistance = chunks;
        update(smartCull, searchCamera, frustum, sections);
    }

    public int getOwnViewDistance() {
        return viewDistance;
    }
}
