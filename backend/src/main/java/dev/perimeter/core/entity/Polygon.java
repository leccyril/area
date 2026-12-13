package dev.perimeter.core.entity;

import java.util.List;

public record Polygon(List<double[]> outer, List<List<double[]>> holes) {

    private static final double FULL_TURN = 360.0;
    private static final double HALF_TURN = 180.0;

    public static Polygon ofRings(List<List<double[]>> rings) {
        boolean crossesAntimeridian = lonSpan(rings.get(0)) > HALF_TURN;
        List<List<double[]>> normalised = crossesAntimeridian
                ? rings.stream().map(Polygon::shiftWestToEast).toList()
                : rings;
        return new Polygon(normalised.get(0), normalised.subList(1, normalised.size()));
    }

    public boolean contains(double lat, double lon) {
        return containsAt(lat, lon) || containsAt(lat, lon + FULL_TURN);
    }

    private boolean containsAt(double lat, double lon) {
        return inRing(outer, lat, lon) && holes.stream().noneMatch(hole -> inRing(hole, lat, lon));
    }

    private static boolean inRing(List<double[]> ring, double lat, double lon) {
        boolean inside = false;
        for (int i = 0, j = ring.size() - 1; i < ring.size(); j = i++) {
            double[] a = ring.get(i);
            double[] b = ring.get(j);
            boolean straddles = (a[1] > lat) != (b[1] > lat);
            if (straddles && lon < (b[0] - a[0]) * (lat - a[1]) / (b[1] - a[1]) + a[0]) {
                inside = !inside;
            }
        }
        return inside;
    }

    private static double lonSpan(List<double[]> ring) {
        double min = ring.stream().mapToDouble(point -> point[0]).min().orElse(0);
        double max = ring.stream().mapToDouble(point -> point[0]).max().orElse(0);
        return max - min;
    }

    private static List<double[]> shiftWestToEast(List<double[]> ring) {
        return ring.stream()
                .map(point -> point[0] < 0 ? new double[] {point[0] + FULL_TURN, point[1]} : point)
                .toList();
    }
}
