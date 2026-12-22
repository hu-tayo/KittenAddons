package dev.hyperionoverlay;

/** A closed, horizontal annulus; its outer edge is the configured radius. */
public final class RingGeometry {
    public static final int SEGMENTS = 192;
    private RingGeometry() {}

    @FunctionalInterface
    public interface VertexSink { void vertex(float x, float z); }

    public static void emit(double radius, double width, VertexSink sink) {
        double inner = Math.max(0, radius - width);
        for (int i = 0; i < SEGMENTS; i++) {
            double a = 2 * Math.PI * i / SEGMENTS;
            double b = 2 * Math.PI * ((i + 1) % SEGMENTS) / SEGMENTS;
            sink.vertex((float) (radius * Math.cos(a)), (float) (radius * Math.sin(a)));
            sink.vertex((float) (inner * Math.cos(a)), (float) (inner * Math.sin(a)));
            sink.vertex((float) (inner * Math.cos(b)), (float) (inner * Math.sin(b)));
            sink.vertex((float) (radius * Math.cos(b)), (float) (radius * Math.sin(b)));
        }
    }
}
