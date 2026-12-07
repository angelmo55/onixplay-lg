package tv.orbita.app;

import android.media.MediaDataSource;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Reads verified pieces from disk without passing requests through Android's HTTP player. */
final class TorrentMediaSource extends MediaDataSource {
  private final TorrentStream torrent;
  private final AtomicBoolean closed = new AtomicBoolean();

  TorrentMediaSource(TorrentStream torrent) {
    this.torrent = torrent;
  }

  @Override public int readAt(long position, byte[] buffer, int offset, int size) throws IOException {
    return torrent.readAt(position, buffer, offset, size, closed);
  }

  @Override public long getSize() {
    return torrent.length();
  }

  @Override public void close() {
    closed.set(true);
  }
}
