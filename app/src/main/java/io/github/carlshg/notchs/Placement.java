package io.github.carlshg.notchs;

/** Coordinates are physical screen pixels. Camera bounds and system-bar insets come from WindowMetrics. */
final class Placement {
    final int x, y, width, headroom, maxHeight;

    private Placement(int x, int y, int width, int headroom, int maxHeight) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.headroom = headroom;
        this.maxHeight = maxHeight;
    }

    static Placement fit(int screenWidth, int screenHeight, int safeLeft, int safeRight,
                         int statusBottom, int bottomInset, int cameraX, int cameraTop, int cameraBottom,
                         int widthWanted, int margin, int offsetX, int offsetY) {
        int left = safeLeft + margin;
        int right = Math.max(left + 1, screenWidth - safeRight - margin);
        int width = Math.min(widthWanted, right - left);
        boolean camera = cameraBottom > cameraTop;
        int center = (camera ? cameraX : screenWidth / 2) + offsetX;
        int x = Math.max(left, Math.min(center - width / 2, right - width));
        int safeTop = Math.max(statusBottom, camera ? cameraBottom : 0);
        int y = Math.max(0, (camera ? cameraTop : safeTop) + offsetY);
        int headroom = Math.max(0, safeTop + Math.max(0, offsetY) - y);
        return new Placement(x, y, width, headroom, Math.max(1, screenHeight - y - bottomInset - margin));
    }
}
