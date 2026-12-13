package dev.perimeter.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.core.entity.Polygon;
import java.util.List;
import org.junit.jupiter.api.Test;

class ZoneGeometryTest {

    private static final Polygon ACROSS_ANTIMERIDIAN = Polygon.ofRings(List.of(ring(179.3, 34.0, -179.4, 35.0)));
    private static final Polygon WITH_HOLE = Polygon.ofRings(List.of(ring(172.5, 39.0, 173.9, 40.1), ring(173.0, 39.4, 173.4, 39.8)));

    @Test
    void should_contain_points_on_both_sides_of_180_when_zone_crosses_the_antimeridian() {
        assertThat(ACROSS_ANTIMERIDIAN.contains(34.5, 179.9)).isTrue();
        assertThat(ACROSS_ANTIMERIDIAN.contains(34.5, -179.9)).isTrue();
    }

    @Test
    void should_not_cover_the_rest_of_the_world_when_zone_crosses_the_antimeridian() {
        assertThat(ACROSS_ANTIMERIDIAN.contains(34.5, 170.0)).isFalse();
        assertThat(ACROSS_ANTIMERIDIAN.contains(34.5, 0.0)).isFalse();
        assertThat(ACROSS_ANTIMERIDIAN.contains(34.5, -179.0)).isFalse();
    }

    @Test
    void should_exclude_hole_when_point_is_inside_inner_ring() {
        assertThat(WITH_HOLE.contains(39.2, 172.8)).isTrue();
        assertThat(WITH_HOLE.contains(39.6, 173.2)).isFalse();
    }

    @Test
    void should_give_same_answer_when_ring_is_wound_clockwise() {
        Polygon clockwise = Polygon.ofRings(List.of(List.of(
                point(170.5, 35.1), point(170.7, 35.7), point(171.2, 35.8), point(171.6, 35.5),
                point(171.5, 35.0), point(170.9, 34.95), point(170.5, 35.1))));

        assertThat(clockwise.contains(35.4, 171.0)).isTrue();
        assertThat(clockwise.contains(35.75, 170.55)).isFalse();
    }

    private static List<double[]> ring(double minLon, double minLat, double maxLon, double maxLat) {
        return List.of(point(minLon, minLat), point(maxLon, minLat), point(maxLon, maxLat), point(minLon, maxLat),
                point(minLon, minLat));
    }

    private static double[] point(double lon, double lat) {
        return new double[] {lon, lat};
    }
}
