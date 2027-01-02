package peak.reallypeak.client.photon;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.HashMap;


public final class TriangleQuads {

    private record Corner(int x, int y, int z, int u, int v) {
    }

    private record Edge(Corner from, Corner to) {
    }

    private TriangleQuads() {
    }

    /**
     * Rewrites a triangle list as a quad list, in place. A triangle without a partner becomes a quad with
     * its last corner repeated.
     *
     * @param geometry {@code x, y, z, nx, ny, nz} per vertex
     * @param uvs      {@code u, v} per vertex
     * @param colors   one per vertex
     */
    public static void pair(FloatArrayList geometry, FloatArrayList uvs, IntArrayList colors) {
        int triangles = colors.size() / 3;
        var waiting = new HashMap<Edge, Integer>();
        var partner = new int[triangles]; // the other triangle's right-angle vertex, or -1
        var right = new int[triangles];   // own right-angle vertex, or -1
        var merged = new boolean[triangles];

        for (int t = 0; t < triangles; t++) {
            partner[t] = -1;
            right[t] = rightAngle(uvs, t * 3);
            if (right[t] < 0) continue;

            var start = corner(geometry, uvs, previous(right[t]));
            var end = corner(geometry, uvs, next(right[t]));
            // the diagonal runs end → start here, so the other half runs start → end
            var other = waiting.remove(new Edge(start, end));
            if (other != null && !sameUv(uvs, right[other], right[t])) {
                partner[other] = right[t];
                merged[t] = true;
            } else {
                if (other != null) waiting.put(new Edge(start, end), other);
                waiting.put(new Edge(end, start), t);
            }
        }

        var outGeometry = new FloatArrayList();
        var outUvs = new FloatArrayList();
        var outColors = new IntArrayList();
        for (int t = 0; t < triangles; t++) {
            if (merged[t]) continue;
            int a, b, c, d;
            if (partner[t] >= 0) {
                a = previous(right[t]);
                b = right[t];
                c = next(right[t]);
                d = partner[t];
            } else {
                a = t * 3;
                b = a + 1;
                c = a + 2;
                d = c;
            }
            for (int vertex : new int[]{a, b, c, d}) {
                for (int i = 0; i < 6; i++) outGeometry.add(geometry.getFloat(vertex * 6 + i));
                outUvs.add(uvs.getFloat(vertex * 2));
                outUvs.add(uvs.getFloat(vertex * 2 + 1));
                outColors.add(colors.getInt(vertex));
            }
        }

        geometry.clear();
        geometry.addAll(outGeometry);
        uvs.clear();
        uvs.addAll(outUvs);
        colors.clear();
        colors.addAll(outColors);
    }

    private static int next(int vertex) {
        return vertex / 3 * 3 + (vertex + 1) % 3;
    }

    private static int previous(int vertex) {
        return vertex / 3 * 3 + (vertex + 2) % 3;
    }

    /** The vertex whose two edges run along u and along v, or -1. */
    private static int rightAngle(FloatArrayList uvs, int first) {
        for (int vertex = first; vertex < first + 3; vertex++) {
            int p = previous(vertex), n = next(vertex);
            float u = uvs.getFloat(vertex * 2), v = uvs.getFloat(vertex * 2 + 1);
            float pu = uvs.getFloat(p * 2), pv = uvs.getFloat(p * 2 + 1);
            float nu = uvs.getFloat(n * 2), nv = uvs.getFloat(n * 2 + 1);
            boolean alongU = same(v, pv) && !same(u, pu) && same(u, nu) && !same(v, nv);
            boolean alongV = same(u, pu) && !same(v, pv) && same(v, nv) && !same(u, nu);
            if (alongU || alongV) return vertex;
        }
        return -1;
    }

    private static boolean same(float a, float b) {
        return Math.abs(a - b) < 1e-5f;
    }

    private static boolean sameUv(FloatArrayList uvs, int a, int b) {
        return same(uvs.getFloat(a * 2), uvs.getFloat(b * 2)) && same(uvs.getFloat(a * 2 + 1), uvs.getFloat(b * 2 + 1));
    }

    private static Corner corner(FloatArrayList geometry, FloatArrayList uvs, int vertex) {
        return new Corner(
                Float.floatToIntBits(geometry.getFloat(vertex * 6)),
                Float.floatToIntBits(geometry.getFloat(vertex * 6 + 1)),
                Float.floatToIntBits(geometry.getFloat(vertex * 6 + 2)),
                Float.floatToIntBits(uvs.getFloat(vertex * 2)),
                Float.floatToIntBits(uvs.getFloat(vertex * 2 + 1)));
    }
}
