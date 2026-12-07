package tv.orbita.app;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Cliente del protocolo de complementos. No descarga ni resuelve torrents. */
public final class Api {
  public static final String DEFAULT_MANIFEST = "https://fonte.example.invalid/manifest.json";
  public static final String TORRENTIO_MANIFEST = "https://fonte.example.invalid/manifest.json";
  private static final ExecutorService SOURCE_IO = Executors.newFixedThreadPool(4);
  private static final ExecutorService IMAGE_IO = Executors.newFixedThreadPool(3);
  public static final ExecutorService IO = Executors.newFixedThreadPool(5);
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  private static final LruCache<String, Bitmap> IMAGES =
      new LruCache<String, Bitmap>(20 * 1024 * 1024) {
        protected int sizeOf(String k, Bitmap b) {
          return b.getByteCount();
        }
      };

  public interface Result<T> {
    void done(T result, Exception error);
  }

  public interface Work<T> {
    T run() throws Exception;
  }

  public static <T> void async(Work<T> task, Result<T> result) {
    async(IO, task, result);
  }

  static <T> void asyncSource(Work<T> task, Result<T> result) {
    async(SOURCE_IO, task, result);
  }

  private static <T> void async(ExecutorService executor, Work<T> task, Result<T> result) {
    executor.execute(
        () -> {
          T data = null;
          Exception err = null;
          try {
            data = task.run();
          } catch (Exception e) {
            err = e;
          }
          final T d = data;
          final Exception x = err;
          MAIN.post(() -> result.done(d, x));
        });
  }

  public static String base(String url) {
    String x = url.trim().replace("stremio://", "https://");

    while (x.endsWith("/")) x = x.substring(0, x.length() - 1);
    return x.endsWith("/manifest.json") ? x.substring(0, x.length() - 14) : x;
  }

  public static String normalize(String url) throws Exception {
    String b = base(url);
    URI u = new URI(b);
    if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null
        || u.getRawQuery() != null || u.getRawFragment() != null)
      throw new IOException("Introduce una dirección HTTPS de complemento válida.");
    return b + "/manifest.json";
  }

  public static String enc(String s) {
    try {
      return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
    } catch (Exception e) {
      return "";
    }
  }

  public static String path(
      String manifest, String resource, String type, String id, String extra) {
    return base(manifest)
        + "/"
        + resource
        + "/"
        + enc(type)
        + "/"
        + enc(id)
        + (extra == null || extra.isEmpty() ? "" : "/" + extra)
        + ".json";
  }

  public static byte[] bytes(String address, int max, Map<String, String> headers)
      throws Exception {
    return bytes(address, max, headers, 12000, 18000);
  }

  private static byte[] bytes(String address, int max, Map<String, String> headers,
      int connectTimeout, int readTimeout) throws Exception {
    URL url = new URL(address);
    if (!url.getProtocol().equals("https") && !url.getProtocol().equals("http"))
      throw new IOException("Protocolo no admitido");
    HttpURLConnection c = (HttpURLConnection) url.openConnection();
    c.setConnectTimeout(connectTimeout);
    c.setReadTimeout(readTimeout);
    c.setRequestProperty("User-Agent", "OrbitaTV/2.0");
    c.setRequestProperty("Accept", "*/*");
    if (headers != null)
      for (Map.Entry<String, String> e : headers.entrySet())
        c.setRequestProperty(e.getKey(), e.getValue());
    try {
      int status = c.getResponseCode();
      if (status < 200 || status >= 300) throw new IOException("Servidor HTTP " + status);
      try (InputStream in = c.getInputStream();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        byte[] b = new byte[8192];
        int n, total = 0;
        while ((n = in.read(b)) != -1) {
          total += n;
          if (total > max) throw new IOException("Respuesta demasiado grande");
          out.write(b, 0, n);
        }
        return out.toByteArray();
      }
    } finally {
      c.disconnect();
    }
  }

  static JSONObject health(String address) throws Exception {
    URL url = new URL(address);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
    connection.setConnectTimeout(4000);
    connection.setReadTimeout(4000);
    connection.setInstanceFollowRedirects(false);
    try {
      int status = connection.getResponseCode();
      if (status < 200 || status >= 300) throw new IOException("Servidor HTTP " + status);
      try (InputStream in = connection.getInputStream(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
        byte[] data = new byte[4096];
        int count;
        while ((count = in.read(data)) != -1) {
          if (bytes.size() + count > 65536) throw new IOException("Respuesta demasiado grande");
          bytes.write(data, 0, count);
        }
        return new JSONObject(bytes.toString("UTF-8"));
      }
    } finally {
      connection.disconnect();
    }
  }

  public static JSONObject get(String url) throws Exception {
    return new JSONObject(new String(bytes(url, 8 * 1024 * 1024, null), "UTF-8"));
  }

  static JSONObject fastGet(String url) throws Exception {
    return new JSONObject(new String(bytes(url, 8 * 1024 * 1024, null, 3500, 6500), "UTF-8"));
  }

  static JSONObject fastManifest(String url) throws Exception {
    return validateManifest(fastGet(url));
  }

  public static JSONObject manifest(String url) throws Exception {
    return validateManifest(get(url));
  }

  private static JSONObject validateManifest(JSONObject j) throws IOException {
    if (j.optString("id").isEmpty() || j.optString("name").isEmpty() || !j.has("resources"))
      throw new IOException("El servidor no devuelve un manifiesto compatible.");
    return j;
  }

  public static void image(String url, ImageView view) {
    view.setTag(url);
    view.setImageDrawable(null);
    if (url == null || url.isEmpty()) return;
    Bitmap old = IMAGES.get(url);
    if (old != null) {
      view.setImageBitmap(old);
      return;
    }
    async(
        IMAGE_IO,
        () -> {
          byte[] data = bytes(url, 12 * 1024 * 1024, null);
          BitmapFactory.Options bounds = new BitmapFactory.Options();
          bounds.inJustDecodeBounds = true;
          BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
          int sample = 1;
          while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 900) sample *= 2;
          BitmapFactory.Options options = new BitmapFactory.Options();
          options.inSampleSize = sample;
          Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, options);
          if (b != null) IMAGES.put(url, b);
          return b;
        },
        (b, e) -> {
          if (b != null && url.equals(view.getTag())) view.setImageBitmap(b);
        });
  }

  public static boolean supports(JSONObject manifest, String resource, String type, String id) {
    JSONArray resources = manifest.optJSONArray("resources");
    if (resources == null) return false;
    for (int i = 0; i < resources.length(); i++) {
      Object r = resources.opt(i);
      if (resource.equals(r)) {
        JSONArray types = manifest.optJSONArray("types"),
            prefix = manifest.optJSONArray("idPrefixes");
        return includes(types, type) && prefix(prefix, id);
      }
      if (r instanceof JSONObject) {
        JSONObject o = (JSONObject) r;
        if (resource.equals(o.optString("name"))
            && includes(o.optJSONArray("types"), type)
            && prefix(o.optJSONArray("idPrefixes"), id)) return true;
      }
    }
    return false;
  }

  private static boolean includes(JSONArray a, String value) {
    if (a == null || a.length() == 0) return true;
    for (int i = 0; i < a.length(); i++) if (value.equals(a.optString(i))) return true;
    return false;
  }

  private static boolean prefix(JSONArray a, String id) {
    if (a == null || a.length() == 0) return true;
    for (int i = 0; i < a.length(); i++) if (id.startsWith(a.optString(i))) return true;
    return false;
  }

  public static String error(Exception e) {
    if (e == null) return "";
    if (e instanceof java.net.SocketTimeoutException)
      return "El servidor tardó demasiado. Vuelve a intentarlo.";
    if (e instanceof java.net.UnknownHostException) return "No se pudo encontrar el servidor.";
    if (e instanceof javax.net.ssl.SSLException) return "Falló la conexión segura.";
    String message = e.getMessage();
    return message != null && message.matches("Servidor HTTP [0-9]{3}")
        ? "HTTP " + message.substring(message.length() - 3)
        : "No se pudo conectar al proveedor.";
  }
}
