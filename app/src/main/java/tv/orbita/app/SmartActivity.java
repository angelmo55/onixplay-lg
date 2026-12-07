package tv.orbita.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import android.media.MediaPlayer;
import android.content.res.AssetFileDescriptor;
import java.io.*;
import java.util.*;
import org.json.*;

/** SmartPlay interface with Orbita's Media3 and torrent backend. */
public final class SmartActivity extends Activity {
  private WebView web;
  private boolean destroyed, playing;
  private MediaPlayer introAudio;
  private FrameLayout introLayer;
  private final android.os.Handler introHandler = new android.os.Handler(android.os.Looper.getMainLooper());
  private final SaimoCatalog saimo = new SaimoCatalog((url, limit) ->
      new String(Api.bytes(url, limit, Collections.emptyMap()), "UTF-8"));

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    Ui.fullscreen(this);
    Store prefs = new Store(this);
    if(prefs.value("lang","").isEmpty())prefs.set("lang","es");
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    web = new WebView(this);
    web.setBackgroundColor(Color.rgb(8,12,24));
    WebSettings settings = web.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setUseWideViewPort(true);
    settings.setLoadWithOverviewMode(true);
    settings.setMediaPlaybackRequiresUserGesture(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
    web.addJavascriptInterface(new Bridge(), "SPN");
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest request) {
        Uri uri = request.getUrl();
        if (!"smartplay.local".equals(uri.getHost())) return null;
        try {
          if ("/__proxy".equals(uri.getPath())) {
            String address = uri.getQueryParameter("u");
            if (!PlaybackRoutes.isWeb(address)) throw new IOException("URL inválida");
            byte[] bytes = Api.bytes(address, 16_000_000, Collections.emptyMap());
            return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(bytes));
          }
          String path = uri.getPath();
          if (path == null || path.equals("/")) path = "/index.html";
          if (path.contains("..")) throw new IOException("Ruta inválida");
          String mime = path.endsWith(".js") ? "application/javascript" : path.endsWith(".css") ? "text/css"
              : path.endsWith(".json") ? "application/json" : "text/html";
          return new WebResourceResponse(mime, "UTF-8", getAssets().open(path.substring(1)));
        } catch (Exception failure) {
          String msg=failure.getMessage(); int code=502;
          if(msg!=null&&msg.matches("Servidor HTTP [45][0-9]{2}"))code=Integer.parseInt(msg.substring(msg.length()-3));
          return new WebResourceResponse("text/plain", "UTF-8", code, "Unavailable", Collections.emptyMap(),
              new ByteArrayInputStream("Servicio no disponible".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if ("smartplay.local".equals(r.getUrl().getHost())) return false;
        openExternal(r.getUrl().toString());
        return true;
      }
    });
    FrameLayout scene = new FrameLayout(this);
    scene.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setContentView(scene);
    if (state == null) showBrandIntro(scene);
    web.loadUrl("https://fonte.example.invalid/index.html");
  }

  private void showBrandIntro(FrameLayout scene) {
    introLayer = new FrameLayout(this);
    introLayer.setBackground(new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
        new int[]{0xff030710,0xff131f42,0xff080710}));
    introLayer.setClickable(true); introLayer.setFocusable(true);
    LinearLayout center = new LinearLayout(this);
    center.setOrientation(LinearLayout.VERTICAL); center.setGravity(Gravity.CENTER);
    ImageView icon = new ImageView(this); icon.setImageResource(R.drawable.logo);
    int size = Ui.d(this, 132);
    center.addView(icon, new LinearLayout.LayoutParams(size,size));
    TextView brand = new TextView(this); brand.setText("Ó N I X   P L A Y"); brand.setTextColor(Color.WHITE);
    brand.setTextSize(27); brand.setTypeface(null,android.graphics.Typeface.BOLD); brand.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams title = new LinearLayout.LayoutParams(-1,-2); title.topMargin=Ui.d(this,19); center.addView(brand,title);
    introLayer.addView(center,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
    scene.addView(introLayer,new FrameLayout.LayoutParams(-1,-1));
    introLayer.requestFocus(); icon.setAlpha(0f); icon.setScaleX(.58f); icon.setScaleY(.58f); icon.setRotationY(-110f);
    icon.animate().alpha(1f).scaleX(1f).scaleY(1f).rotationY(0f).setDuration(1500).start();
    brand.setAlpha(0f);brand.setTranslationY(Ui.d(this,12));brand.animate().alpha(1f).translationY(0).setStartDelay(650).setDuration(1000).start();
    try (AssetFileDescriptor audio = getAssets().openFd("onix_intro.wav")) {
      introAudio=new MediaPlayer();introAudio.setDataSource(audio.getFileDescriptor(),audio.getStartOffset(),audio.getLength());
      introAudio.setVolume(.62f,.62f);introAudio.prepare();introAudio.start();
    } catch(Exception ignored){closeIntroAudio();}
    introHandler.postDelayed(()->{if(introLayer!=null){introLayer.animate().alpha(0f).setDuration(300).withEndAction(()->{if(introLayer!=null){scene.removeView(introLayer);introLayer=null;web.requestFocus();}}).start();}closeIntroAudio();},3300);
  }
  private void closeIntroAudio(){if(introAudio!=null){try{introAudio.release();}catch(Exception ignored){}introAudio=null;}}

  private void js(String code) {
    runOnUiThread(() -> { if (!destroyed) web.evaluateJavascript(code, null); });
  }

  private void openExternal(String address) {
    runOnUiThread(() -> {
      if (!PlaybackRoutes.isWeb(address)) return;
      try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address))); }
      catch (ActivityNotFoundException ignored) {
        new AlertDialog.Builder(this).setMessage("Instala un navegador para configurar este proveedor.")
            .setPositiveButton("OK", null).show();
      }
    });
  }

  private void openVideo(JSONObject source, String title, String id, String art, boolean live, String next, String previous) {
    runOnUiThread(() -> {
      if (playing || destroyed) return;
      int kind = PlaybackRoutes.kind(source);
      Store prefs = new Store(this);
      String url = kind == PlaybackRoutes.DIRECT ? source.optString("url") : null;
      boolean embedded = kind == PlaybackRoutes.TORRENT && "embedded".equals(prefs.engineMode());
      if (kind == PlaybackRoutes.TORRENT && !embedded) url = PlaybackRoutes.torrent(prefs.value("engine",PlaybackRoutes.LOCAL_SERVER),source);
      if (url != null && !"internal".equals(prefs.playerMode()) && PlaybackRoutes.requestHeaders(source).length()==0) {
        PlaybackRoutes.external(this,url,title,prefs.playerMode(),false); return;
      }
      if (kind == PlaybackRoutes.EXTERNAL) { openExternal(PlaybackRoutes.externalUrl(source)); return; }
      if (kind == PlaybackRoutes.UNSUPPORTED) {
        js("window.__smartError&&window.__smartError('Esta fuente no contiene un vídeo compatible.')");
        return;
      }
      Intent intent = new Intent(this, PlayerActivity.class);
      intent.putExtra("url", url);
      intent.putExtra("title", title);
      intent.putExtra("videoId", source.optString("_profile", "iptv") + ":" + id);
      intent.putExtra("art", art);
      intent.putExtra("stream", source.toString());
      intent.putExtra("provider", source.optString("_profile", "SmartPlay"));
      intent.putExtra("torrent", kind == PlaybackRoutes.TORRENT);
      intent.putExtra("embeddedTorrent", embedded);
      intent.putExtra("linear", live);
      intent.putExtra("next", next);
      intent.putExtra("previous", previous);
      intent.putExtra("subtitleType", live ? "tv" : id.matches("tt[0-9]+:[0-9]+:[0-9]+") ? "series" : "movie");
      intent.putExtra("subtitleId", id);
      playing = true;
      startActivityForResult(intent, 24);
    });
  }

  final class Bridge {
    @JavascriptInterface public String legacyProfiles() {
      JSONArray out=new JSONArray();
      try { JSONArray old=new JSONArray(getSharedPreferences("onix",MODE_PRIVATE).getString("sources","[]"));
        for(int i=0;i<old.length();i++){JSONObject s=old.optJSONObject(i);if(s==null)continue;String mode=s.optString("mode"),base=s.optString("base");if(base.isEmpty()||!("M3U".equals(mode)||"Xtream".equals(mode)))continue;String id="onix-"+s.optString("id",String.valueOf(i));JSONObject cfg=new JSONObject().put("profileId",id).put("mode","M3U".equals(mode)?"m":"x");if("M3U".equals(mode))cfg.put("m3u",base);else cfg.put("server",base).put("user",s.optString("user")).put("pass",s.optString("pass"));out.put(new JSONObject().put("id",id).put("name",s.optString("name","Mi proveedor")).put("kind","playlist").put("cfg",cfg).put("note","Importado de Ónix Play"));}
      }catch(Exception ignored){}return out.toString();
    }
    @JavascriptInterface public void load(String url) {
      try { openVideo(new JSONObject().put("url", url), "SmartPlay TV", url, "", false, "", ""); }
      catch (JSONException ignored) { }
    }
    @JavascriptInterface public void openSource(String json) {
      try {
        JSONObject request = new JSONObject(json);
        openVideo(request.getJSONObject("source"), request.optString("title", "SmartPlay TV"),
            request.optString("id"), request.optString("art"), request.optBoolean("live"), request.optString("next"), request.optString("previous"));
      } catch (Exception failure) { js("window.__smartError&&window.__smartError('Fuente inválida.')"); }
    }
    @JavascriptInterface public void openBrowser(String url) { openExternal(url); }
    @JavascriptInterface public String settings() {
      try { return SmartPreferences.read(new Store(SmartActivity.this)).toString(); }
      catch(Exception e) { return "{}"; }
    }
    @JavascriptInterface public String saveSettings(String json) {
      try { return SmartPreferences.write(new Store(SmartActivity.this),new JSONObject(json)).toString(); }
      catch(Exception e) { return "{\"error\":\"Configuración inválida\"}"; }
    }
    @JavascriptInterface public void clearHistory() { new Store(SmartActivity.this).clearHistory(); }
    @JavascriptInterface public int savedPosition(String id) { return new Store(SmartActivity.this).position(id); }
    @JavascriptInterface public void language(String value) {
      if (Arrays.asList("es", "pt", "en", "pt-BR").contains(value)) new Store(SmartActivity.this).set("lang", value);
    }
    @JavascriptInterface public void request(String id, String action, String body) {
      Api.async(() -> {
        JSONObject args = new JSONObject(body);
        switch (action) {
          case "saimo.live": return new JSONArray(saimo.live("", false));
          case "saimo.browse": return new JSONArray(saimo.browse(args.getString("type"), args.getString("letter")));
          case "saimo.artwork": {
            JSONArray input = args.getJSONArray("items");
            List<JSONObject> page = new ArrayList<>();
            for (int i = 0; i < Math.min(input.length(), 90); i++) page.add(input.getJSONObject(i));
            saimo.populateArtwork(page);
            return new JSONArray(page);
          }
          case "saimo.resolve": return saimo.resolve(args.getJSONObject("item"));
          case "saimo.metadata": {
            JSONObject item = new JSONObject(args.getJSONObject("item").toString());
            saimo.populateArtwork(Collections.singletonList(item));
            return item;
          }
          case "saimo.refresh": saimo.refresh(); return new JSONObject();
          default: throw new IOException("Operación desconocida");
        }
      }, (value, error) -> {
        String result = value == null ? "null" : value.toString();
        String failure = error == null ? "null" : JSONObject.quote("No se pudo consultar Saimo. Comprueba tu conexión o prueba otro perfil.");
        js("window.__smartReply&&window.__smartReply(" + JSONObject.quote(id) + "," + result + "," + failure + ")");
      });
    }
    @JavascriptInterface public void showKeyboard() {
      runOnUiThread(() -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
          .showSoftInput(web, InputMethodManager.SHOW_IMPLICIT));
    }
    @JavascriptInterface public void exit() { runOnUiThread(() -> new AlertDialog.Builder(SmartActivity.this)
        .setMessage("¿Salir de Ónix Play?").setPositiveButton("Salir", (d,w) -> finish())
        .setNegativeButton("Cancelar", null).show()); }
    @JavascriptInterface public void play() { }
    @JavascriptInterface public void pause() { }
    @JavascriptInterface public void stop() { }
    @JavascriptInterface public void seekTo(long value) { }
    @JavascriptInterface public void setVisible(boolean visible) { }
    @JavascriptInterface public void setRect(double x, double y, double w, double h, boolean full, double iw) { }
  }

  @Override public void onBackPressed() { js("window.__nativeKey&&window.__nativeKey(461)"); }
  @Override public boolean dispatchKeyEvent(KeyEvent event) {
    if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
      if (event.getAction() == KeyEvent.ACTION_UP) onBackPressed();
      return true;
    }
    return super.dispatchKeyEvent(event);
  }
  @Override protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == 24) {
      playing = false;
      js("window.__smartPlaybackClosed&&window.__smartPlaybackClosed(" + result + ")");
    }
  }
  @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); }
  @Override protected void onPause() { closeIntroAudio(); if (web != null) web.onPause(); super.onPause(); }
  @Override protected void onDestroy() {
    destroyed = true;
    introHandler.removeCallbacksAndMessages(null);closeIntroAudio();
    if (web != null) { web.removeJavascriptInterface("SPN"); web.destroy(); }
    super.onDestroy();
  }
}
