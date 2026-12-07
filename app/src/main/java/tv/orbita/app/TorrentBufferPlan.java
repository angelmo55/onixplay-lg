package tv.orbita.app;

final class TorrentBufferPlan {
  static final long MIB = 1024L * 1024;
  static final long STORAGE_RESERVE = 96 * MIB;
  final long headEnd;
  final long tailStart;
  final long size;
  final boolean automatic;

  private TorrentBufferPlan(long size, long target, boolean automatic) {
    this.size = size;
    this.automatic = automatic;
    headEnd = target == size ? size : target - Math.min(automatic ? MIB : 2 * MIB, target / (automatic ? 4 : 5));
    tailStart = size - (target - headEnd);
  }

  static TorrentBufferPlan create(long size, long usableSpace, String setting) {
    boolean automatic = "auto".equals(setting);
    long requested = (automatic ? 4 : "10".equals(setting) ? 10 : "64".equals(setting) ? 64 : 32) * MIB;
    long available = Math.max(0L, usableSpace - STORAGE_RESERVE - 8 * MIB);
    return new TorrentBufferPlan(size, Math.min(size, Math.min(requested, available)), automatic);
  }

  long target() {
    return headEnd + (size - tailStart);
  }

  boolean ready(long head, long tail, long headReadyMillis) {
    return head >= headEnd && (head + tail >= target() || automatic && headReadyMillis >= 2500);
  }

  boolean canStart() {
    return target() >= Math.min(size, (automatic ? 2 : 4) * MIB);
  }
}
