package tv.orbita.app;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.libtorrent4j.*;

/** Transfers real pieces from a local seed before exercising seek ranges and decoding frames. */
public final class TorrentEngineSmoke {
  public static void main(String[] args) throws Exception {
    File root = new File(args[0]), cache = new File(root, "cache");
    if (!cache.mkdir()) throw new IOException("Cannot create test cache");
    TorrentInfo info = new TorrentInfo(new File(root, "fixture.torrent"));
    String peerHost = args.length > 1 ? args[1] : "127.0.0.1";
    int port = Integer.parseInt(new String(Files.readAllBytes(new File(root, "peer.port").toPath()),
        java.nio.charset.StandardCharsets.US_ASCII));
    TorrentStream download = null;
    try {
      String hash = info.infoHash().toHex();
      String magnet = "magnet:?xt=urn:btih:" + hash + "&x.pe=" + peerHost + ":" + port;
      CountDownLatch signal = new CountDownLatch(1);
      java.util.concurrent.atomic.AtomicLong buffer = new java.util.concurrent.atomic.AtomicLong(-1);
      java.util.concurrent.atomic.AtomicLong target = new java.util.concurrent.atomic.AtomicLong();
      long expectedSize = new File(root, "fixture/episode-a.mp4").length();
      AtomicReference<String> address = new AtomicReference<>();
      AtomicReference<TorrentStream.Failure> failure = new AtomicReference<>();
      download = new TorrentStream(cache, magnet, 0, 22000, new TorrentStream.Listener() {
        @Override public void buffering(long available, long required) {
          buffer.set(available);
          target.set(required);
        }
        @Override public void ready(String url) { address.set(url); signal.countDown(); }
        @Override public void failed(TorrentStream.Failure reason) { failure.set(reason); signal.countDown(); }
      });
      download.start();
      check(signal.await(25, TimeUnit.SECONDS) && address.get() != null,
          "Acquired magnet metadata from a real peer" + (failure.get() == null ? "" : " · " + failure.get()));

      check(target.get() == Math.min(expectedSize, 32L * 1024 * 1024) && buffer.get() == target.get(),
          "Completed the required disk buffer before publishing playback");
      byte[] expected = Files.readAllBytes(new File(root, "fixture/episode-a.mp4").toPath());
      byte[] larger = Files.readAllBytes(new File(root, "fixture/episode-b.mp4").toPath());
      check(larger.length > expected.length, "Fixture contains a larger alternate video");
      java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean();
      byte[] disk = new byte[24000];
      int read = download.readAt(32000, disk, 0, disk.length, cancel);
      check(read == 768 && Arrays.equals(Arrays.copyOf(disk, read), Arrays.copyOfRange(expected, 32000, 32768)),
          "Verified direct disk reads across the piece boundary");
      cancel.set(true);
      boolean stopped = false;
      try { download.readAt(0, disk, 0, 5, cancel); } catch (EOFException expectedStop) { stopped = true; }
      check(stopped, "Cancelled a closed player reader");
      URL url = new URL(address.get());
      if (args.length > 1) {
        Class.forName("tv.orbita.app.TorrentAndroidExtractor")
            .getDeclaredMethod("verify", TorrentStream.class).invoke(null, download);
      }
      byte[] suffix = get(url, "bytes=-4188", 206);
      check(Arrays.equals(suffix, Arrays.copyOfRange(expected, expected.length - 4188, expected.length)),
          "Served a verified suffix range from the selected smaller file first");
      check(Arrays.equals(get(url, "bytes=32000-99000", 206), Arrays.copyOfRange(expected, 32000, 99001)),
          "Served exactly the requested seek range across multiple pieces");
      check(Arrays.equals(get(url, "", 200), expected), "Full download matches only the selected file");
      check(get(url, "bytes=999999999-", 416).length == 0, "Rejected an invalid range");
      check(get(new URL(url.getProtocol(), url.getHost(), url.getPort(), "/other"), "", 404).length == 0,
          "Rejected an unrelated loopback path");
      if (args.length == 1) {
        Process decoder = new ProcessBuilder("ffmpeg", "-v", "error", "-i", address.get(),
            "-frames:v", "12", "-f", "null", "-").inheritIO().start();
        check(decoder.waitFor(20, TimeUnit.SECONDS) && decoder.exitValue() == 0,
            "Decoded twelve frames from the loopback video");
      }
      download.close();
      long cleanup = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
      while (cache.list().length != 0 && System.nanoTime() < cleanup) Thread.sleep(100);
      check(cache.list().length == 0, "Cleaned up the temporary torrent files");
    } finally {
      if (download != null) download.close();

    }
  }

  private static byte[] get(URL url, String range, int code) throws Exception {
    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
    conn.setConnectTimeout(4000);
    conn.setReadTimeout(25000);
    if (!range.isEmpty()) conn.setRequestProperty("Range", range);
    try {
      int actual = conn.getResponseCode();
      if (actual != code) throw new IOException("Expected HTTP " + code + " but received " + actual);
      if (code >= 400) return new byte[0];
      try (InputStream in = conn.getInputStream(); ByteArrayOutputStream data = new ByteArrayOutputStream()) {
        byte[] buffer = new byte[16384];
        int count;
        while ((count = in.read(buffer)) != -1) data.write(buffer, 0, count);
        return data.toByteArray();
      }
    } finally {
      conn.disconnect();
    }
  }

  private static void check(boolean passed, String name) {
    if (!passed) throw new AssertionError(name);
    System.out.println("OK · " + name);
  }
}
