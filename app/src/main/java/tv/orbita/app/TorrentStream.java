package tv.orbita.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.libtorrent4j.*;
import org.libtorrent4j.swig.settings_pack;

/** Owns one magnet session and exposes only the selected file over a private loopback URL. */
final class TorrentStream implements AutoCloseable {
  static final class Stats {
    final int peers;
    final long bytesPerSecond, downloaded, fileSize;
    final boolean metadataReady;

    Stats(int peers, long bytesPerSecond, long downloaded, long fileSize, boolean metadataReady) {
      this.peers = peers;
      this.bytesPerSecond = bytesPerSecond;
      this.downloaded = downloaded;
      this.fileSize = fileSize;
      this.metadataReady = metadataReady;
    }
  }

  enum Failure { ENGINE, METADATA, NO_VIDEO, STORAGE, DATA }
  interface Listener {
    default void buffering(long available, long target) { }
    default void expired() { }
    void ready(String url);
    void failed(Failure reason);
  }

  private static final long MIN_FREE = TorrentBufferPlan.STORAGE_RESERVE;
  private static final long IDLE_MS = 150000;
  private final String bufferSetting;
  private final File cache;
  private final String magnet;
  private final int fileIndex, timeout;
  private final Listener listener;
  private final String token = "/" + UUID.randomUUID().toString() + "/video";
  private String path;
  private final Set<Socket> clients = Collections.newSetFromMap(new ConcurrentHashMap<Socket, Boolean>());
  private final ExecutorService workers = Executors.newFixedThreadPool(4);
  private final Semaphore connections = new Semaphore(4);
  private final Object demandLock = new Object();
  private final Object mediaReadLock = new Object();

  private volatile boolean closed;
  private volatile long touched = now();
  private volatile ServerSocket server;
  private TorrentHandle handle;
  private File file;
  private long offset, size;
  private volatile Stats stats;
  private long sampledAt;
  private int pieceLength, demandStart = -1, demandEnd = -1;

  TorrentStream(File cache, String magnet, int fileIndex, int timeout, Listener listener) {
    this(cache, magnet, fileIndex, timeout, "32", listener);
  }

  TorrentStream(File cache, String magnet, int fileIndex, int timeout, String bufferSetting, Listener listener) {
    this.bufferSetting = bufferSetting;
    this.cache = cache;
    this.magnet = magnet;
    this.fileIndex = fileIndex;
    this.timeout = timeout;
    this.listener = listener;
  }

  Stats stats() { return stats; }

  private TorrentStatus sampleStatus() {
    TorrentStatus status = handle.status(true);
    long time = now();
    if (stats == null || time - sampledAt >= 600) {
      sampledAt = time;
      boolean hasMetadata = status.hasMetadata();
      long downloaded = size > 0 ? Math.min(size, status.totalWantedDone()) : status.totalPayloadDownload();
      stats = new Stats(status.numPeers(), status.downloadPayloadRate(), downloaded, size, hasMetadata);
    }
    return status;
  }

  void start() {
    new Thread(this::run, "orbita-torrent").start();
  }

  private void run() {
    SessionManager session = null;
    File folder = null;
    try {
      if (closed) return;
      if (cache.getUsableSpace() < MIN_FREE) throw new StreamException(Failure.STORAGE);
      folder = new File(cache.getCanonicalFile(), "orbita-p2p-" + UUID.randomUUID().toString());
      if (!folder.mkdir()) throw new StreamException(Failure.STORAGE);

      session = new SessionManager();
      SessionParams sessionParams = new SessionParams(settings("0.0.0.0:0,[::]:0", true));
      sessionParams.setPosixDiskIO();
      session.start(sessionParams);
      AddTorrentParams parameters = AddTorrentParams.parseMagnetUri(magnet);
      parameters.setSavePath(folder.getPath());
      parameters.setFlags(parameters.getFlags().and_(TorrentFlags.AUTO_MANAGED.inv())
          .or_(TorrentFlags.UPLOAD_MODE).or_(TorrentFlags.DEFAULT_DONT_DOWNLOAD));
      org.libtorrent4j.swig.error_code error = new org.libtorrent4j.swig.error_code();
      handle = new TorrentHandle(session.swig().add_torrent(parameters.swig(), error));
      if (error.value() != 0 || !handle.isValid()) throw new StreamException(Failure.ENGINE);
      handle.resume();
      for (TcpEndpoint peer : parameters.peers()) handle.swig().connect_peer(peer.swig());
      long deadline = now() + timeout;

      TorrentInfo info = null;
      while (!closed && now() < deadline) {
        if (sampleStatus().hasMetadata()) {
          info = handle.torrentFile();
          if (info != null && info.isValid()) break;
        }
        Thread.sleep(220);
      }
      if (closed) return;
      if (info == null || !info.isValid()) throw new StreamException(Failure.METADATA);
      select(info, folder);
      prebuffer(folder);
      if (closed) return;
      server = new ServerSocket();
      server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 6);
      server.setSoTimeout(500);
      touched = now();
      listener.ready("http://127.0.0.1:" + server.getLocalPort() + path);
      while (!closed) {
        if (folder.getUsableSpace() < MIN_FREE) throw new StreamException(Failure.STORAGE);
        if (now() - touched > IDLE_MS) {
          listener.expired();
          return;
        }
        if (sampleStatus().errorCode().isError()) throw new StreamException(Failure.DATA);
        try {
          Socket socket = server.accept();
          if (!connections.tryAcquire()) {
            socket.close();
            continue;
          }
          clients.add(socket);
          workers.execute(() -> serve(socket));
        } catch (SocketTimeoutException timeout) {
          // Periodically check storage, torrent status and cancellation.
        }
      }
    } catch (StreamException e) {
      if (!closed) listener.failed(e.reason);
    } catch (Exception | LinkageError e) {
      if (!closed) listener.failed(Failure.ENGINE);
    } finally {
      close();
      workers.shutdown();
      try {
        while (!workers.awaitTermination(1, TimeUnit.SECONDS)) {
          for (Socket socket : clients) closeSocket(socket);
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } finally {
        try {
          synchronized (mediaReadLock) {
            if (session != null && handle != null && handle.isValid())
              session.remove(handle, SessionHandle.DELETE_FILES);
          }
        } finally {
          // No HTTP clients retain the files now. Remove the cache even if
          // a native outstanding tracker request delays session shutdown.
          if (folder != null) deleteVisit(folder);
          try {
            if (session != null) session.stop();
          } finally {
            if (folder != null) deleteVisit(folder);
          }
        }
      }
    }
  }

  static SettingsPack settings(String listen, boolean dht) {
    SettingsPack settings = new SettingsPack();
    settings.listenInterfaces(listen);
    settings.setEnableDht(dht);
    settings.setEnableLsd(false);
    settings.setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), false);
    settings.setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), false);
    settings.connectionsLimit(24);
    settings.maxQueuedDiskBytes(2 * 1024 * 1024);
    settings.uploadRateLimit(512 * 1024);
    settings.stopTrackerTimeout(1);
    return settings;
  }

  private void select(TorrentInfo info, File folder) throws IOException {
    FileStorage files = info.files();
    int selected = fileIndex;
    if (selected == -1) {
      long largest = 0;
      for (int i = 0; i < files.numFiles(); i++) {
        if (isRegular(files, i) && isVideo(files.fileName(i)) && files.fileSize(i) > largest) {
          largest = files.fileSize(i);
          selected = i;
        }
      }
    }
    if (selected < 0 || selected >= files.numFiles() || !isRegular(files, selected)
        || !isVideo(files.fileName(selected)) || files.fileSize(selected) == 0)
      throw new StreamException(Failure.NO_VIDEO);
    file = new File(folder, files.filePath(selected)).getCanonicalFile();
    if (!file.getPath().startsWith(folder.getCanonicalPath() + File.separator))
      throw new StreamException(Failure.NO_VIDEO);
    String name = file.getName();
    path = token + name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    offset = files.fileOffset(selected);
    size = files.fileSize(selected);
    pieceLength = info.pieceLength();
    if (pieceLength <= 0) throw new StreamException(Failure.DATA);
    Priority[] priorities = Priority.array(Priority.IGNORE, files.numFiles());
    priorities[selected] = Priority.DEFAULT;
    handle.prioritizeFiles(priorities);
    handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD);
    handle.unsetFlags(TorrentFlags.UPLOAD_MODE);
  }

  private void prebuffer(File folder) throws IOException, InterruptedException {
    TorrentBufferPlan plan = TorrentBufferPlan.create(size, folder.getUsableSpace(), bufferSetting);
    if (!plan.canStart()) throw new StreamException(Failure.STORAGE);
    long headEnd = plan.headEnd;
    long tailStart = plan.tailStart;
    BitSet verified = new BitSet();
    int start = pieceAt(0), head = pieceAt(headEnd - 1);
    int tail = tailStart == size ? -1 : pieceAt(tailStart);
    int end = pieceAt(size - 1);
    long target = plan.target();
    for (int i = start; i <= head; i++) handle.setPieceDeadline(i,
        (int) Math.min(5000, (i - (long) start) * 80));
    for (int i = Math.max(head + 1, tail); tail >= 0 && i <= end; i++)
      handle.setPieceDeadline(i, 800 + (int) Math.min(5000, (i - (long) tail) * 80));
    long lastProgress = now();
    long previous = -1;
    long headReadyAt = -1;
    while (!closed) {
      if (folder.getUsableSpace() < MIN_FREE) throw new StreamException(Failure.STORAGE);
      if (sampleStatus().errorCode().isError()) throw new StreamException(Failure.DATA);
      long headAvailable = availableIn(0, headEnd, verified);
      long tailAvailable = availableIn(tailStart, size, verified);
      long available = headAvailable + tailAvailable;
      if (headAvailable >= headEnd && headReadyAt < 0) headReadyAt = now();
      if (available > previous) {
        listener.buffering(available, target);
        previous = available;
        lastProgress = now();
      }
      if (plan.ready(headAvailable, tailAvailable, headReadyAt < 0 ? 0 : now() - headReadyAt)) return;
      if (now() - lastProgress >= timeout) throw new StreamException(Failure.DATA);
      Thread.sleep(500);
    }
  }

  private long availableIn(long from, long to, BitSet verified) {
    if (from >= to) return 0;
    long total = 0;
    for (int i = pieceAt(from); i <= pieceAt(to - 1); i++) {
      long origin = (long) i * pieceLength - offset;
      if (verified.get(i) || handle.havePiece(i)) {
        verified.set(i);
        total += Math.min(to, origin + pieceLength) - Math.max(from, origin);
      }
    }
    return total;
  }

  private int pieceAt(long position) {
    return (int) ((offset + position) / pieceLength);
  }

  long length() { return size; }

  int readAt(long position, byte[] buffer, int start, int requested,
      java.util.concurrent.atomic.AtomicBoolean cancelled) throws IOException {
    if (requested == 0) return 0;
    if (position < 0 || position >= size) return -1;
    synchronized (mediaReadLock) {
      int piece = pieceAt(position);
      waitForPiece(piece, cancelled);
      int count = (int) Math.min(Math.min(requested, size - position),
          pieceLength - (offset + position) % pieceLength);
      try (RandomAccessFile data = new RandomAccessFile(file, "r")) {
        data.seek(position);
        data.readFully(buffer, start, count);
        touched = now();
        return count;
      }
    }
  }

  private void serve(Socket socket) {
    try (Socket connection = socket) {
      connection.setSoTimeout(4000);
      InputStream request = new BufferedInputStream(connection.getInputStream());
      OutputStream output = new BufferedOutputStream(connection.getOutputStream(), 65536);
      String[] line = readLine(request).split(" ", 3);
      if (line.length != 3) return;
      if (!path.equals(line[1])) {
        header(output, "404 Not Found", "Content-Length: 0\r\n");
        return;
      }
      boolean head = "HEAD".equals(line[0]);
      if (!head && !"GET".equals(line[0])) {
        header(output, "405 Method Not Allowed", "Allow: GET, HEAD\r\nContent-Length: 0\r\n");
        return;
      }
      String range = "";
      for (int i = 0; i < 50; i++) {
        String field = readLine(request);
        if (field.isEmpty()) break;
        if (field.regionMatches(true, 0, "Range:", 0, 6)) range = field.substring(6).trim();
        if (i == 49) return;
      }
      Range selected = Range.parse(range, size);
      if (selected == null) {
        header(output, "416 Range Not Satisfiable", "Content-Range: bytes */" + size + "\r\nContent-Length: 0\r\n");
        return;
      }
      touched = now();
      if (!head) waitForPiece((int) ((offset + selected.start) / pieceLength));
      String fields = "Accept-Ranges: bytes\r\nContent-Type: " + type(file.getName())
          + "\r\nContent-Length: " + (selected.end - selected.start + 1) + "\r\n";
      if (!range.isEmpty()) fields += "Content-Range: bytes " + selected.start + "-" + selected.end + "/" + size + "\r\n";
      header(output, range.isEmpty() ? "200 OK" : "206 Partial Content", fields);
      if (!head) copy(selected, output);
    } catch (IOException | RuntimeException ignored) {
      // The player closes range requests during a seek or when leaving playback.
    } finally {
      clients.remove(socket);
      connections.release();
    }
  }

  private void copy(Range selected, OutputStream output) throws IOException {
    byte[] buffer = new byte[65536];
    try (RandomAccessFile data = new RandomAccessFile(file, "r")) {
      data.seek(selected.start);
      long position = selected.start;
      while (position <= selected.end) {
        long absolute = offset + position;
        int piece = (int) (absolute / pieceLength);
        waitForPiece(piece);
        int count = (int) Math.min(Math.min(buffer.length, selected.end - position + 1),
            pieceLength - absolute % pieceLength);
        data.readFully(buffer, 0, count);
        output.write(buffer, 0, count);
        position += count;
        touched = now();
      }
      output.flush();
    }
  }

  private void waitForPiece(int piece) throws IOException {
    waitForPiece(piece, null);
  }

  private void waitForPiece(int piece, java.util.concurrent.atomic.AtomicBoolean cancelled) throws IOException {
    if (closed || cancelled != null && cancelled.get()) throw new EOFException();
    if (handle.havePiece(piece)) return;
    synchronized (demandLock) {
      if (closed) throw new EOFException();
      if (piece < demandStart || piece > demandEnd) {
        handle.clearPieceDeadlines();
        demandStart = piece;
        demandEnd = Math.min(piece + 8, (int) ((offset + size - 1) / pieceLength));
        for (int i = demandStart; i <= demandEnd; i++)
          handle.setPieceDeadline(i, (i - demandStart) * 200);
      } else {
        handle.setPieceDeadline(piece, 0);
      }
    }
    long deadline = now() + timeout;
    while (!closed && (cancelled == null || !cancelled.get()) && now() < deadline) {
      if (handle.havePiece(piece)) return;
      try { Thread.sleep(125); }
      catch (InterruptedException stopped) {
        Thread.currentThread().interrupt();
        throw new EOFException();
      }
    }
    if (!closed && (cancelled == null || !cancelled.get())) listener.failed(Failure.DATA);
    throw new EOFException();
  }

  void keepAlive() {
    touched = now();
  }

  @Override public void close() {
    closed = true;
    ServerSocket listenerSocket = server;
    if (listenerSocket != null) {
      try { listenerSocket.close(); } catch (IOException ignored) { }
    }
    for (Socket socket : clients) closeSocket(socket);
  }

  private static void closeSocket(Socket socket) {
    try { socket.close(); } catch (IOException ignored) { }
  }

  private static void header(OutputStream output, String status, String fields) throws IOException {
    output.write(("HTTP/1.1 " + status + "\r\nConnection: close\r\n" + fields + "\r\n")
        .getBytes(StandardCharsets.US_ASCII));
    output.flush();
  }

  private static String readLine(InputStream stream) throws IOException {
    ByteArrayOutputStream line = new ByteArrayOutputStream();
    for (int i = 0; i < 8192; i++) {
      int value = stream.read();
      if (value < 0) throw new EOFException();
      if (value == '\n') return line.toString("US-ASCII");
      if (value != '\r') line.write(value);
    }
    throw new IOException("HTTP request too long");
  }

  private static boolean isRegular(FileStorage files, int index) {
    return !files.padFileAt(index) && !files.fileFlags(index).and_(FileStorage.FLAG_SYMLINK).non_zero();
  }

  private static boolean isVideo(String name) {
    return name.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|m4v|mkv|webm|avi|mov|ts|m2ts|mpeg|mpg|wmv|ogv|flv|3gp)$");
  }

  private static String type(String name) {
    String lower = name.toLowerCase(Locale.ROOT);
    if (lower.endsWith(".mkv")) return "video/x-matroska";
    if (lower.endsWith(".webm")) return "video/webm";
    if (lower.endsWith(".ts") || lower.endsWith(".m2ts")) return "video/mp2t";
    if (lower.endsWith(".mp4") || lower.endsWith(".m4v")) return "video/mp4";
    return "application/octet-stream";
  }

  private static void deleteVisit(File directory) {
    File[] children = directory.listFiles();
    if (children != null) for (File child : children) {
      try {
        if (!child.getCanonicalFile().equals(child.getAbsoluteFile())) {
          child.delete();
          continue;
        }
        deleteVisit(child);
      } catch (IOException ignored) { }
    }
    directory.delete();
  }

  private static long now() {
    return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
  }

  private static final class StreamException extends IOException {
    final Failure reason;
    StreamException(Failure reason) { this.reason = reason; }
  }

  static final class Range {
    final long start, end;
    Range(long start, long end) { this.start = start; this.end = end; }

    static Range parse(String value, long length) {
      if (length <= 0) return null;
      if (value.isEmpty()) return new Range(0, length - 1);
      if (!value.startsWith("bytes=") || value.indexOf(',') >= 0) return null;
      String[] bounds = value.substring(6).split("-", -1);
      if (bounds.length != 2) return null;
      try {
        if (bounds[0].isEmpty()) {
          long suffix = Long.parseLong(bounds[1]);
          return suffix > 0 ? new Range(Math.max(0, length - suffix), length - 1) : null;
        }
        long from = Long.parseLong(bounds[0]);
        long to = bounds[1].isEmpty() ? length - 1 : Math.min(Long.parseLong(bounds[1]), length - 1);
        return from >= 0 && from < length && to >= from ? new Range(from, to) : null;
      } catch (NumberFormatException invalid) {
        return null;
      }
    }
  }
}
