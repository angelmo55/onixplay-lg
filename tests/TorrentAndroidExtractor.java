package tv.orbita.app;

import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.nio.ByteBuffer;

/** Runs on Android to exercise the platform extractor over the same data source as the player. */
public final class TorrentAndroidExtractor {
  public static void verify(TorrentStream torrent) throws Exception {
    MediaExtractor extractor = new MediaExtractor();
    try (TorrentMediaSource data = new TorrentMediaSource(torrent)) {
      extractor.setDataSource(data);
      for (int i = 0; i < extractor.getTrackCount(); i++) {
        String mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
        if (mime == null || !mime.startsWith("video/")) continue;
        extractor.selectTrack(i);
        if (extractor.readSampleData(ByteBuffer.allocateDirect(256 * 1024), 0) <= 0)
          throw new AssertionError("Android extractor could not read a video sample");
        System.out.println("OK · Android media extractor read a video sample from disk");
        return;
      }
      throw new AssertionError("Android extractor found no video track");
    } finally {
      extractor.release();
    }
  }
}
