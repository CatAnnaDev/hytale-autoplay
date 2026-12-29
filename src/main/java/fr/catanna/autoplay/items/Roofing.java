package fr.catanna.autoplay.items;

import fr.catanna.autoplay.items.Canvas.Facing;

record Roofing(Canvas canvas, Timber timber) {
    void alongDepth(int left, int right, int back, int front, int base) {
        for (int x = left - 1; x <= right + 1; x++) {
            int rise = Math.min(x - left, right - x);
            for (int z = back - 1; z <= front + 1; z++) {
                cover(x - left, right - x, Facing.WEST, Facing.EAST, x, base + rise, z);
            }
            gable(x, x, back, back, base, rise);
            gable(x, x, front, front, base, rise);
        }
    }

    void alongWidth(int left, int right, int back, int front, int base) {
        for (int z = back - 1; z <= front + 1; z++) {
            int rise = Math.min(z - back, front - z);
            for (int x = left - 1; x <= right + 1; x++) {
                cover(z - back, front - z, Facing.NORTH, Facing.SOUTH, x, base + rise, z);
            }
            gable(left, left, z, z, base, rise);
            gable(right, right, z, z, base, rise);
        }
    }

    void gable(int left, int right, int back, int front, int base, int rise) {
        canvas.fill(timber.basics().planks(), left, right, base, base + rise - 1, back, front);
    }

    void spire(int left, int right, int back, int front, int base) {
        int peak = (right - left) / 2;
        for (int step = -1; step < peak; step++) {
            for (int x = left + step; x <= right - step; x++) {
                shingle(Facing.SOUTH, x, base + step, front - step);
                shingle(Facing.NORTH, x, base + step, back + step);
            }
            for (int z = back + step + 1; z < front - step; z++) {
                shingle(Facing.WEST, left + step, base + step, z);
                shingle(Facing.EAST, right - step, base + step, z);
            }
        }
        canvas.cube(timber.trim(), left + peak, base + peak - 1, back + peak);
        for (int step = 1; step < peak; step++) {
            for (int x = left + step; x <= right - step; x++) {
                rafter(x, base + step - 1, front - step);
                rafter(x, base + step - 1, back + step);
            }
            for (int z = back + step + 1; z < front - step; z++) {
                rafter(left + step, base + step - 1, z);
                rafter(right - step, base + step - 1, z);
            }
        }
    }

    private void cover(int near, int far, Facing low, Facing high, int x, int y, int z) {
        if (near == far) {
            canvas.cube(timber.ridge(), x, y, z);
        } else {
            shingle(near < far ? low : high, x, y, z);
        }
    }

    private void rafter(int x, int y, int z) {
        canvas.cube(timber.basics().planks(), x, y, z);
    }

    void shingle(Facing facing, int x, int y, int z) {
        canvas.lay(timber.shingle(), facing, x, y, z);
    }
}
