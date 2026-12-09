package activation.Screen.Lobby;

/** Coordinates refer to the uncropped 1254px square photo, with the origin at its top left. */
final class CourtyardPath {
    // Doorstep, clear aisle beside the palm beds, final position on the marble.
    /** Slots stored as <code>CourtyardPath[]</code>. */
    static final CourtyardPath[] SLOTS = {
            new CourtyardPath(.259,.781, .235,.829, .244,.891, .313,.923, .389,.949),
            new CourtyardPath(.600,.781, .606,.818, .625,.858, .666,.898, .622,.936),
            new CourtyardPath(.183,.782, .173,.812, .157,.875),
            new CourtyardPath(.862,.783, .858,.822, .842,.884)
    };
    // The railings/door jambs at y=.78 and the floor seams converge near y=.69.
    /**
     * Returns the result of the body height operation.
     *
     * @param y y (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    static double bodyHeight(double y) { return .97 * (y - .687); }
    /** Xs stored as <code>double[]</code>. */
    private final double[] xs, ys, distances;
    /** Length stored as <code>double</code>. */
    final double length;

    /**
     * Creates a new <code>CourtyardPath</code>.
     *
     * @param points points (<code>double[]</code>)
     */
    private CourtyardPath(double... points) {
        int last = points.length / 2 - 1, steps = 16;
        xs = new double[last * steps + 1];
        ys = new double[xs.length];
        distances = new double[xs.length];
        for (int i = 0; i < xs.length; i++) {
            int section = Math.min(last - 1, i / steps);
            double t = (i - section * steps) / (double) steps;
            xs[i] = spline(points, section, last, 0, t);
            ys[i] = spline(points, section, last, 1, t);
            if (i > 0) {
                double dx = xs[i] - xs[i-1], dy = ys[i] - ys[i-1];
                // Travel into depth covers less screen space than an equal lateral stride.
                double distance = Math.hypot(dx, dy * 3.9);
                // Store metres along the route; each rendered gait supplies its speed in metres/second.
                distances[i] = distances[i-1] + 1.74 * distance / bodyHeight((ys[i] + ys[i-1]) / 2);
            }
        }
        length = distances[distances.length - 1];
    }

    /**
     * Returns the result of the spline operation.
     *
     * @param p p (<code>double[]</code>)
     * @param i i (<code>int</code>)
     * @param last last (<code>int</code>)
     * @param axis axis (<code>int</code>)
     * @param t t (<code>double</code>)
     * @return the resulting <code>double</code> value
     */
    private static double spline(double[] p, int i, int last, int axis, double t) {
        double a = p[2 * Math.max(0, i-1) + axis], b = p[2*i + axis];
        double c = p[2*(i+1) + axis], d = p[2*Math.min(last, i+2) + axis];
        return .5 * (2*b + (-a+c)*t + (2*a-5*b+4*c-d)*t*t + (-a+3*b-3*c+d)*t*t*t);
    }

    /**
     * Performs the sample operation.
     *
     * @param travelled travelled (<code>double</code>)
     * @param actor actor (<code>LobbyActor</code>)
     */
    void sample(double travelled, LobbyActor actor) {
        travelled = Math.min(length, Math.max(0, travelled));
        int hi = java.util.Arrays.binarySearch(distances, travelled);
        if (hi < 0) hi = -hi - 1;
        hi = Math.max(1, Math.min(hi, distances.length - 1));
        int lo = hi - 1;
        double f = (travelled - distances[lo]) / (distances[hi] - distances[lo]);
        actor.x = xs[lo] + f * (xs[hi] - xs[lo]);
        actor.y = ys[lo] + f * (ys[hi] - ys[lo]);
        double dx = xs[hi] - xs[lo], dy = ys[hi] - ys[lo];
        actor.bearing = Math.abs(dx) < Math.abs(dy) * .25 ? 0 : (dx < 0 ? -1 : 1);
    }
}
