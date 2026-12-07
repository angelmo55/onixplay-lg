package tv.orbita.app;

import java.util.Map;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.TransferListener;

/** HTTP policy shared by manifests, segments and progressive media in Media3. */
final class PlaybackHttp {
  private PlaybackHttp() {}

  static DefaultHttpDataSource.Factory create(Map<String,String> headers, TransferListener listener) {
    return new DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setUserAgent(headers.get("User-Agent") == null ? "SmartPlayOrbita/1.2" : headers.get("User-Agent"))
        .setConnectTimeoutMs(8000)
        .setReadTimeoutMs(12000)
        .setDefaultRequestProperties(headers)
        .setTransferListener(listener);
  }
}
