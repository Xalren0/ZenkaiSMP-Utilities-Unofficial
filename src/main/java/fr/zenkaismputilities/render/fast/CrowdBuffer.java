package fr.zenkaismputilities.render.fast;

import java.util.List;

/** Added to BufferBuilder: a reserved place is filled later, by {@link CrowdWork}. */
public interface CrowdBuffer {
    /** True when a whole face can be written now, in a known format. */
    boolean zenkaismp$ready();

    /** Reserves room for these faces and returns its address. Only to be requested when the buffer is ready. */
    long zenkaismp$reserve(int quads);

    /** True when the vertices are in the extended Oculus format. */
    boolean zenkaismp$extended();

    /** Jobs still writing into this buffer. */
    List<CrowdWork> zenkaismp$works();

    /** Orders of transparent faces still being written into this buffer. */
    List<QuadSort> zenkaismp$sorts();

    /** Faces computed separately, to be copied here in this order. */
    List<LateWork> zenkaismp$late();

    /** Like zenkaismp$reserve, without first copying what is pending: for LateWork only. */
    long zenkaismp$append(int quads);
}
