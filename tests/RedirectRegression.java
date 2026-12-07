package tv.orbita.app;

import java.lang.reflect.*;
import java.net.URL;
import java.util.Collections;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DataSpec;

/** Exercises the pinned Media3 redirect implementation, without a media download. */
public final class RedirectRegression {
  public static void main(String[] args) throws Exception {
    Method redirect = DefaultHttpDataSource.class.getDeclaredMethod("handleRedirect", URL.class, String.class, DataSpec.class);
    redirect.setAccessible(true);
    DefaultHttpDataSource enabled = PlaybackHttp.create(Collections.emptyMap(), null).createDataSource();
    URL secure = (URL)redirect.invoke(enabled, new URL("http://media.example/video"), "https://cdn.example/video", null);
    if (!"https".equals(secure.getProtocol())) throw new AssertionError("HTTP to HTTPS");
    URL plain = (URL)redirect.invoke(enabled, new URL("https://media.example/video"), "http://cdn.example/video", null);
    if (!"http".equals(plain.getProtocol())) throw new AssertionError("HTTPS to HTTP");
    URL relative = (URL)redirect.invoke(enabled, new URL("https://media.example/old/video"), "../new/video", null);
    if (!relative.toString().equals("https://media.example/new/video")) throw new AssertionError("Relative Location");
    boolean rejected = false;
    try { redirect.invoke(enabled, new URL("https://media.example/video"), "ftp://cdn.example/video", null); }
    catch (InvocationTargetException expected) { rejected = true; }
    if (!rejected) throw new AssertionError("Non HTTP redirect accepted");
    System.out.println("PASS: Media3 production factory follows both HTTP/HTTPS directions and relative Location; rejects FTP.");
  }
}
