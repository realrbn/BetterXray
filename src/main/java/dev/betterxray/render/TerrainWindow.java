package dev.betterxray.render;

/** Immutable horizontal footprint, shared by all mesh workers. Each row is a contiguous span. */
final class TerrainWindow {
    private static final int BUFFER = 8;
    private final int x, z, firstRow;
    final int radius;
    private final int[] left, right;

    TerrainWindow(int x, int z, int radius, TerrainWindow previous) {
        this.x = x;
        this.z = z;
        this.radius = radius;
        firstRow = (z - radius - BUFFER - 8) >> 4;
        int rows = ((z + radius + BUFFER - 8) >> 4) - firstRow + 1;
        left = new int[rows];
        right = new int[rows];
        for (int i = 0; i < rows; i++) {
            int row = firstRow + i;
            int dz = row * 16 + 8 - z;
            int width = halfWidth(radius, dz);
            int lo = (x - width + 7) >> 4;
            int hi = (x + width - 8) >> 4;
            if (previous != null) {
                // Keep old chunks in the outer half-chunk band, but never add new ones there.
                int old = row - previous.firstRow;
                if (old >= 0 && old < previous.left.length) {
                    int outer = halfWidth(radius + BUFFER, dz);
                    int a = Math.max(previous.left[old], (x - outer + 7) >> 4);
                    int b = Math.min(previous.right[old], (x + outer - 8) >> 4);
                    if (a <= b) {
                        if (lo > hi) { lo = a; hi = b; }
                        else { lo = Math.min(lo, a); hi = Math.max(hi, b); }
                    }
                }
            }
            left[i] = lo;
            right[i] = hi;
        }
    }

    private static int halfWidth(int radius, int dz) {
        int square = radius * radius - dz * dz;
        return square < 0 ? -1 : (int)Math.sqrt(square);
    }

    boolean needsMove(int px, int pz) {
        return Math.abs(x - px) >= 4 || Math.abs(z - pz) >= 4;
    }

    boolean contains(int cx, int cz) {
        int row = cz - firstRow;
        return row >= 0 && row < left.length && cx >= left[row] && cx <= right[row];
    }

    interface Change { void accept(int cx, int cz); }

    /** Visit only the two ends of each row, even when the windows are far apart. */
    void difference(TerrainWindow other, Change change) {
        for (int i = 0; i < left.length; i++) {
            int row = firstRow + i;
            int j = row - other.firstRow;
            int cx = left[i];
            if (j >= 0 && j < other.left.length) {
                while (cx <= right[i] && cx < other.left[j]) change.accept(cx++, row);
                cx = Math.max(cx, other.right[j] + 1);
            }
            while (cx <= right[i]) change.accept(cx++, row);
        }
    }
}
