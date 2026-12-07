package tv.orbita.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.CueGroup;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.TransferListener;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

/** Reproductor Media3 y controles para mando a distancia. */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {
  static final int TRY_BACKUP = RESULT_FIRST_USER + 1;
  static final int PREVIOUS_ITEM = RESULT_FIRST_USER + 2;
  static final int CHANGE_SOURCE = Activity.RESULT_FIRST_USER;
  private boolean handedOff, returningFromVlc;
  private boolean embeddedTorrent;
  private TorrentStream torrentStream;
  private TorrentStream.Failure backgroundTorrentFailure;
  private boolean videoRendered;
  private boolean linear;
  private TorrentStream.Listener torrentListener;
  private ExoPlayer player;
  private PlaybackLoading loading;
  private String loadingPhase;
  private long initialBuffer, initialBufferTarget;
  private NetworkMeter network;
  private long lastNetworkBytes, lastSampleTime, networkRate;
  private SurfaceView surface;
  private SurfaceHolder holder;
  private FrameLayout frame;
  private LinearLayout controls;
  private TextView state, time, toggle, subtitle, nextButton;
  private String nextTitle;
  private String previousTitle;
  private JSONObject history;
  private SubtitleCues cues;
  private int subtitleRequest;
  private JSONArray downloadedSubtitleOptions;
  private boolean lookingUpSubtitles;
  private int bufferedPercent;
  private boolean torrent, completed, nextCancelled;
  private long savedAt;
  private final Runnable openingTimeout = () -> {
    if (!videoRendered) fail(Ui.tr(this, "ExoPlayer no recibió un vídeo reproducible a tiempo.",
        "O ExoPlayer não recebeu um vídeo reproduzível a tempo.",
        "ExoPlayer did not receive playable media in time."));
  };
  private final Runnable subtitleTick = new Runnable() {
    @Override public void run() {
      if (ready && player != null && cues != null) {
        try {
          drawSubtitle(cues.at(position()));
          handler.postDelayed(this, 200);
        } catch (IllegalStateException ignored) {
          drawSubtitle("");
        }
      }
    }
  };
  private SeekBar seek;
  private Handler handler = new Handler();
  private Store store;
  private String url, title, videoId;
  private JSONObject stream;
  private boolean ready = false,
      dragging = false,
      active = false,
      failed = false,
      playWhenReady = true;
  private int resume = 0;
  private MediaSession session;
  private AudioManager audio;
  private AudioManager.OnAudioFocusChangeListener focusListener;
  private boolean noisyRegistered = false;
  private Map<String, String> headers = new HashMap<>();
  private final BroadcastReceiver noisy =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          pause();
        }
      };
  private final Runnable hide =
      () -> {
        if (ready && player != null && player.isPlaying()) {
          controls.setVisibility(View.GONE);
          positionSubtitles();
        }
      };
  private final Runnable tick =
      new Runnable() {
        public void run() {
          if (active && torrentStream != null) torrentStream.keepAlive();
          if (loading != null && loading.getVisibility() == View.VISIBLE) updateLoading();
          if (player != null) bufferedPercent = player.getBufferedPercentage();
          if (ready && player != null) {
            try {
              int pos = position(), dur = duration();
              if (!dragging) {
                seek.setMax(Math.max(dur, 1));
                seek.setProgress(pos);
              }
              time.setText(format(pos) + "  /  " + format(dur));
              if (!completed && SystemClock.elapsedRealtime() - savedAt >= 5000) {
                if (!linear) store.progress(videoId, pos);
                savedAt = SystemClock.elapsedRealtime();
              }
              boolean nextSoon = !linear && !completed && !nextCancelled && dur > 0 && !nextTitle.isEmpty()
                  && store.flag("autoplay", true) && dur - pos <= store.number("nextNotice", 35) * 1000;
              nextButton.setVisibility(nextSoon ? View.VISIBLE : View.GONE);
              updateSession(pos);
            } catch (IllegalStateException ignored) {
            }
          }
          if (active) handler.postDelayed(this, 1000);
        }
      };

  private int d(float v) {
    return Ui.d(this, v);
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    Ui.fullscreen(this);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    store = new Store(this);
    Ui.theme(store);
    nextTitle = getIntent().getStringExtra("next");
    if (nextTitle == null) nextTitle = "";
    previousTitle=getIntent().getStringExtra("previous");
    if(previousTitle==null)previousTitle="";
    torrent = getIntent().getBooleanExtra("torrent", false);
    embeddedTorrent = getIntent().getBooleanExtra("embeddedTorrent", false);
    String item = getIntent().getStringExtra("history");
    if (item != null) {
      try { history = new JSONObject(item); } catch (JSONException ignored) { }
    }
    url = getIntent().getStringExtra("url");
    title = getIntent().getStringExtra("title");
    videoId = getIntent().getStringExtra("videoId");
    if ((url == null && !embeddedTorrent) || videoId == null) {
      finish();
      return;
    }
    linear = getIntent().getBooleanExtra("linear", false);
    resume = linear ? 0 : b == null ? store.position(videoId) : b.getInt("position");
    if (b != null) {
      nextCancelled = b.getBoolean("nextCancelled");
      playWhenReady = b.getBoolean("playWhenReady", true);
    }
    try {
      stream = new JSONObject(getIntent().getStringExtra("stream"));
      JSONObject request = embeddedTorrent ? new JSONObject() : PlaybackRoutes.requestHeaders(stream);
      Iterator<String> keys = request.keys();
      while (keys.hasNext()) {
        String key = keys.next();
        headers.put(key, request.optString(key));
      }
    } catch (Exception ignored) {
      stream = new JSONObject();
    }
    frame = new FrameLayout(this);
    frame.setBackgroundColor(Color.BLACK);
    setContentView(frame);
    surface = new SurfaceView(this);
    frame.addView(surface, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    surface.getHolder().addCallback(this);
    state = Ui.text(this, "Abriendo fuente…", 18, Ui.TEXT);
    state.setPadding(d(25), d(20), d(25), d(20));
    FrameLayout.LayoutParams st = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
    frame.addView(state, st);
    String provider = getIntent().getStringExtra("provider");
    loading = new PlaybackLoading(this, title, getIntent().getStringExtra("art"),
        getIntent().getStringExtra("logo"), provider == null || provider.isEmpty() ? "ExoPlayer" : provider + " · ExoPlayer");
    frame.addView(loading, new FrameLayout.LayoutParams(-1, -1));
    loading.addCancel(() -> { setResult(CHANGE_SOURCE); finish(); });
    showLoading(Ui.tr(this, "Abriendo fuente…", "Abrindo fonte…", "Opening source…"));
    subtitle = Ui.title(this, "", 21);
    subtitle.setTextSize(21f * store.number("subSize", 100) / 100f);
    subtitle.setTextColor(color("subText", "white"));
    subtitle.setGravity(Gravity.CENTER);
    subtitle.setPadding(d(8), d(3), d(8), d(3));
    if (store.flag("subBold", false)) subtitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    subtitle.setShadowLayer(d(3), 0, 0, color("subEdge", "black"));
    subtitle.setVisibility(View.INVISIBLE);
    FrameLayout.LayoutParams sub = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    frame.addView(subtitle, sub);
    frame.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, ob) -> positionSubtitles());
    if (store.flag("clock", false)) {
      TextClock clock = new TextClock(this);
      clock.setFormat12Hour("h:mm a");
      clock.setFormat24Hour("HH:mm");
      clock.setTextColor(Ui.TEXT);
      clock.setPadding(d(16), d(12), d(16), d(12));
      clock.setBackgroundColor(0xb0101927);
      frame.addView(clock, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT));
    }
    nextButton = Ui.button(this, I18n.get(this, "Siguiente episodio") + " · " + nextTitle, this::nextPrompt);
    nextButton.setMaxWidth(d(450));
    nextButton.setMaxLines(2);
    FrameLayout.LayoutParams nextLayout = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
    nextLayout.setMargins(d(24), d(65), d(24), 0);
    frame.addView(nextButton, nextLayout);
    nextButton.setVisibility(View.GONE);
    controls = Ui.column(this);
    controls.setPadding(d(28), d(18), d(28), d(20));
    controls.setBackground(new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0xd014101b, 0xff14101b}));
    TextView heading = Ui.title(this, title, 20);
    heading.setMaxLines(2);
    controls.addView(heading);
    Ui.space(controls, 5);
    time = Ui.text(this, "00:00 / --:--", 12, Ui.MUTED);
    controls.addView(time);
    seek = new SeekBar(this);
    seek.setKeyProgressIncrement(store.jumpMs());
    seek.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
    seek.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
    controls.addView(seek, new LinearLayout.LayoutParams(-1, d(30)));
    seek.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int p, boolean user) {
            if (user) {
              time.setText(format(p));
              if (!dragging && ready && player != null && duration() > 0) player.seekTo(p);
            }
          }

          public void onStartTrackingTouch(SeekBar s) {
            dragging = true;
            handler.removeCallbacks(hide);
          }

          public void onStopTrackingTouch(SeekBar s) {
            dragging = false;
            if (ready) player.seekTo(s.getProgress());
            showControls();
          }
        });
    LinearLayout row = Ui.row(this);
    toggle = Ui.button(this, "Reproducir", this::toggle);
    Ui.primary(toggle);
    row.addView(toggle);
    Ui.space(row, 7);
    row.addView(Ui.button(this, "−" + store.number("jump", 10) + " s", () -> jump(-store.jumpMs())));
    Ui.space(row, 7);
    row.addView(Ui.button(this, "+" + store.number("jump", 10) + " s", () -> jump(store.jumpMs())));
    Ui.space(row, 7);
    row.addView(
        Ui.button(this, "Audio", () -> tracks()));
    Ui.space(row, 7);
    row.addView(Ui.button(this, "Subtítulos", this::subtitles));
    Ui.space(row, 7);
    if(!previousTitle.isEmpty()){
      row.addView(new SkipControl(this,true,linear?Ui.tr(this,"Canal anterior","Canal anterior","Previous channel")
          :Ui.tr(this,"Episodio anterior","Episódio anterior","Previous episode"),()->{setResult(PREVIOUS_ITEM);finish();}));
      Ui.space(row,7);
    }
    if (!nextTitle.isEmpty()) {
      row.addView(new SkipControl(this,false,linear?Ui.tr(this,"Siguiente canal","Próximo canal","Next channel")
          :I18n.get(this,"Siguiente episodio"),this::advance));
      Ui.space(row, 7);
    }
    row.addView(Ui.button(this, "VLC", this::external));
    Ui.space(row, 7);
    row.addView(Ui.button(this, "Salir", () -> finish()));
    HorizontalScrollView buttons = new HorizontalScrollView(this);
    buttons.setHorizontalScrollBarEnabled(false);
    buttons.addView(row);
    controls.addView(buttons);
    frame.addView(controls, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    controls.setVisibility(View.GONE);
    loading.focusCancel();
    audio = (AudioManager) getSystemService(AUDIO_SERVICE);
    focusListener =
        change -> {
          if (change == AudioManager.AUDIOFOCUS_LOSS
              || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause();
        };
    session = new MediaSession(this, "OrbitaTV");
    session.setCallback(
        new MediaSession.Callback() {
          public void onPlay() {
            play();
          }

          public void onPause() {
            pause();
          }

          public void onSeekTo(long p) {
            if (ready) player.seekTo((int) p);
          }

          public void onStop() {
            finish();
          }

          public void onFastForward() {
            jump(store.jumpMs());
          }

          public void onRewind() {
            jump(-store.jumpMs());
          }
        });
    session.setMetadata(
        new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).build());
    session.setActive(true);
    IntentFilter noisyFilter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(noisy, noisyFilter, Context.RECEIVER_NOT_EXPORTED);
    else registerReceiver(noisy, noisyFilter);
    noisyRegistered = true;
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("position", ready && player != null && !completed ? position() : resume);
    b.putBoolean("nextCancelled", nextCancelled);
    b.putBoolean("playWhenReady", playWhenReady);
  }

  public void surfaceCreated(SurfaceHolder h) {
    holder = h;
    if (active && embeddedTorrent && url != null) launchBufferedTorrent();
    else if (active) open();
  }

  public void surfaceChanged(SurfaceHolder h, int f, int w, int height) {}

  public void surfaceDestroyed(SurfaceHolder h) {
    holder = null;
    releasePlayer();
  }

  private void open() {
    if (holder == null || player != null || failed || handedOff || !active) return;
    if (embeddedTorrent && url == null) {
      startTorrent();
      return;
    }
    ready = false;
    videoRendered = false;
    bufferedPercent = 0;
    seek.setEnabled(false);
    network = new NetworkMeter();
    lastNetworkBytes = 0;
    lastSampleTime = SystemClock.elapsedRealtime();
    networkRate = 0;
    showLoading(Ui.tr(this, "Conectando con la fuente…", "Conectando à fonte…", "Connecting to source…"));
    DefaultHttpDataSource.Factory http = PlaybackHttp.create(headers, network);
    DefaultDataSource.Factory data = new DefaultDataSource.Factory(this, http);
    DefaultLoadControl buffer = new DefaultLoadControl.Builder()
        .setBufferDurationsMs(5000, 20000, 1000, 1500)
        .setTargetBufferBytes(24 * 1024 * 1024)
        .build();
    try {
      player = new ExoPlayer.Builder(this,
          new DefaultRenderersFactory(this).setEnableDecoderFallback(true))
          .setMediaSourceFactory(new DefaultMediaSourceFactory(data))
          .setLoadControl(buffer)
          .build();
      ExoPlayer current = player;
      current.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false);
      current.setVideoSurfaceHolder(holder);
      setTrackPreferences();
      current.addListener(new Player.Listener() {
        @Override public void onPlaybackStateChanged(int playbackState) {
          if (player != current) return;
          if (playbackState == Player.STATE_BUFFERING) {
            if (!videoRendered)
              showLoading(Ui.tr(PlayerActivity.this, "Preparando vídeo…", "Preparando vídeo…", "Preparing video…"));
            else showBuffering();
          } else if (playbackState == Player.STATE_READY) {
            state.setVisibility(View.GONE);
            if (!ready) {
              ready = true;
              seek.setEnabled(current.isCurrentMediaItemSeekable());
              applyPreferredFrameRate();
              if (store.flag("subAuto", true) && !current.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_TEXT))
                selectPreferredExternalSubtitle();
              if (playWhenReady) play();
              else playbackVisible();
            }
          } else if (playbackState == Player.STATE_ENDED) {
            markCompleted();
          }
        }

        @Override public void onIsPlayingChanged(boolean playing) {
          if (player == current && playing && !current.getCurrentTracks().containsType(C.TRACK_TYPE_VIDEO))
            playbackVisible();
        }

        @Override public void onRenderedFirstFrame() {
          if (player == current) playbackVisible();
        }

        @Override public void onVideoSizeChanged(androidx.media3.common.VideoSize size) {
          if (player != current || size.width == 0 || size.height == 0) return;
          int width = frame.getWidth(), height = frame.getHeight();
          if (width <= 0 || height <= 0) return;
          float ratio = size.width * size.pixelWidthHeightRatio / size.height;
          int fittedWidth = Math.min(width, Math.round(height * ratio));
          int fittedHeight = Math.min(height, Math.round(width / ratio));
          if (fittedWidth > 0 && fittedHeight > 0)
            surface.setLayoutParams(new FrameLayout.LayoutParams(fittedWidth, fittedHeight, Gravity.CENTER));
        }

        @Override public void onCues(CueGroup group) {
          if (player != current || cues != null) return;
          List<CharSequence> lines = new ArrayList<>();
          for (Cue cue : group.cues) if (cue.text != null) lines.add(cue.text);
          drawSubtitle(android.text.TextUtils.join("\n", lines));
        }

        @Override public void onPlayerError(PlaybackException error) {
          if (player != current) return;
          String code = error.getErrorCodeName();
          if (error.getCause() instanceof HttpDataSource.InvalidResponseCodeException)
            code += " · HTTP " + ((HttpDataSource.InvalidResponseCodeException) error.getCause()).responseCode;
          if (store.flag("diagnostics", false))
            store.set("lastFailure", new java.util.Date() + " · ExoPlayer " + code);
          fail(I18n.get(PlayerActivity.this, "Verifica el enlace o prueba otro reproductor.") + "  (" + code + ")");
        }
      });
      MediaItem.Builder item = new MediaItem.Builder().setUri(url);
      String path = Uri.parse(url).getPath();
      if (path != null) {
        String extension = path.toLowerCase(Locale.ROOT);
        if (extension.endsWith(".m3u8")) item.setMimeType(MimeTypes.APPLICATION_M3U8);
        if (extension.endsWith(".mpd")) item.setMimeType(MimeTypes.APPLICATION_MPD);
      }
      if (resume > 0) current.setMediaItem(item.build(), resume);
      else current.setMediaItem(item.build());
      current.prepare();
      handler.postDelayed(openingTimeout, startupTimeout());
    } catch (RuntimeException e) {
      fail(Ui.tr(this, "No se pudo iniciar ExoPlayer.", "Não foi possível iniciar o ExoPlayer.",
          "Could not start ExoPlayer.") + "  (" + e.getClass().getSimpleName() + ")");
    }
  }

  private int position() {
    return (int) Math.min(Integer.MAX_VALUE, Math.max(0, player.getCurrentPosition()));
  }

  private int duration() {
    long duration = player.getDuration();
    return duration == C.TIME_UNSET ? -1 : (int) Math.min(Integer.MAX_VALUE, duration);
  }

  private void playbackVisible() {
    if (videoRendered) return;
    videoRendered = true;
    handler.removeCallbacks(openingTimeout);
    loading.setVisibility(View.GONE);
    showControls();
    toggle.requestFocus();
  }

  private void markCompleted() {
    completed = true;
    resume = 0;
    if (!linear) {
      store.progress(videoId, 0);
      store.set("watched:" + videoId, true);
    }
    if (!linear && !nextTitle.isEmpty() && store.flag("autoplay", true) && !nextCancelled) {
      advance();
      return;
    }
    playWhenReady = false;
    toggle.setText(I18n.get(this, "Repetir"));
    controls.setVisibility(View.VISIBLE);
    state.setText(I18n.get(this, "Reproducción finalizada"));
    state.setVisibility(View.VISIBLE);
  }

  private void fail(String message) {
    if (failed || !active || isFinishing() || isDestroyed()) return;
    failed = true;
    releasePlayer();
    if (getIntent().getBooleanExtra("tryBackup", false)) {
      setResult(TRY_BACKUP);
      finish();
      return;
    }
    loading.setVisibility(View.GONE);
    state.setText(I18n.get(this, "No se pudo reproducir"));
    state.setVisibility(View.VISIBLE);
    controls.setVisibility(View.VISIBLE);
    new AlertDialog.Builder(this)
        .setTitle(I18n.get(this, torrent && !embeddedTorrent ? "Motor de torrent no disponible" : "Fuente no compatible o no disponible"))
        .setMessage(I18n.get(this, message))
        .setPositiveButton(I18n.get(this, "Abrir externo"), (v, w) -> external())
        .setNeutralButton(
            "Reintentar",
            (v, w) -> {
              failed = false;
              if (embeddedTorrent) stopTorrent();
              open();
            })
        .setNegativeButton(Ui.tr(this, "Cambiar fuente", "Trocar fonte", "Change source"),
            (v, w) -> { setResult(CHANGE_SOURCE); finish(); })
        .show();
  }

  private void toggle() {
    if (!ready || player == null) return;
    if (player.isPlaying()) pause();
    else play();
    showControls();
  }

  private void play() {
    playWhenReady = true;
    if (!ready || player == null) return;
    try {
      if (completed) {
        completed = false;
        player.seekTo(0);
        state.setVisibility(View.GONE);
      }
      int focus = audio.requestAudioFocus(
          focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
      if (focus != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
        playbackVisible();
        state.setText(Ui.tr(this, "Pulsa reproducir para solicitar el audio.",
            "Pressione reproduzir para solicitar o áudio.", "Press play to request audio."));
        state.setVisibility(View.VISIBLE);
        showControls();
        return;
      }
      state.setVisibility(View.GONE);
      player.play();
      if (history != null) {
        store.put("history", history);
        history = null;
      }
      toggle.setText(I18n.get(this, "Pausar"));
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      showControls();
    } catch (Exception e) {
      fail(Api.error(e));
    }
  }

  private void pause() {
    playWhenReady = false;
    if (ready && player != null) {
      try {
        player.pause();
        toggle.setText(I18n.get(this, "Reproducir"));
        showControls();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      } catch (Exception ignored) {
      }
    }
  }

  private void jump(int amount) {
    if (ready && player != null) {
      int dur = duration();
      if (dur <= 0) return;
      player.seekTo(
          Math.max(
              0,
              Math.min(dur > 0 ? dur : Integer.MAX_VALUE, position() + amount)));
      showControls();
    }
  }

  private void showControls() {
    if (loading != null && loading.getVisibility() == View.VISIBLE) return;
    controls.setVisibility(View.VISIBLE);
    positionSubtitles();
    handler.removeCallbacks(hide);
    handler.postDelayed(hide, 6500);
  }

  private void updateSession(int pos) {
    if (session == null || player == null) return;
    boolean playing = ready && player.isPlaying();
    session.setPlaybackState(
        new PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY
                    | PlaybackState.ACTION_PAUSE
                    | PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_SEEK_TO
                    | PlaybackState.ACTION_STOP
                    | PlaybackState.ACTION_FAST_FORWARD
                    | PlaybackState.ACTION_REWIND)
            .setState(
                playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                pos,
                playing ? 1 : 0)
            .build());
  }

  private String format(int ms) {
    if (ms < 0) return "--:--";
    long s = ms / 1000;
    return s >= 3600
        ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
        : String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
  }

  private void tracks() {
    if (!ready || player == null) return;
    ExoPlayer current = player;
    handler.removeCallbacks(hide);
    List<String> labels = new ArrayList<>();
    List<Runnable> selection = new ArrayList<>();
    addTracks(C.TRACK_TYPE_AUDIO, labels, selection);
    if (labels.isEmpty()) {
      Ui.dialog(this, "Audio", Ui.tr(this, "La fuente no ofrece pistas seleccionables.",
          "A fonte não oferece faixas selecionáveis.", "The source has no selectable tracks."));
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(I18n.get(this, "Pista de audio"))
        .setItems(labels.toArray(new String[0]), (dialog, index) -> {
          if (ready && player == current) selection.get(index).run();
        })
        .setOnDismissListener(dialog -> showControls())
        .show();
  }

  private void addTracks(int type, List<String> labels, List<Runnable> selection) {
    for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
      if (group.getType() != type) continue;
      for (int i = 0; i < group.length; i++) {
        Format format = group.getTrackFormat(i);
        if (!group.isTrackSupported(i) || type == C.TRACK_TYPE_TEXT && !showLanguage(format.language)) continue;
        String name = format.label == null ? displayLanguage(format.language) : format.label;
        labels.add((group.isTrackSelected(i) ? "✓ " : "") + name);
        int index = i;
        selection.add(() -> {
          if (type == C.TRACK_TYPE_TEXT) clearSubtitle();
          player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
              .setTrackTypeDisabled(type, false)
              .setOverrideForType(new TrackSelectionOverride(group.getMediaTrackGroup(), index))
              .build());
        });
      }
    }
  }

  private void subtitles() {
    if (!ready) return;
    handler.removeCallbacks(hide);
    ExoPlayer current = player;
    List<String> labels = new ArrayList<>();
    List<Runnable> selection = new ArrayList<>();
    labels.add(I18n.get(this, "Desactivar"));
    selection.add(this::disableText);
    addTracks(C.TRACK_TYPE_TEXT, labels, selection);
    JSONArray list = stream.optJSONArray("subtitles");
    if (list != null)
      for (int i = 0; i < list.length(); i++) {
        JSONObject sub = list.optJSONObject(i);
        if (sub == null || !PlaybackRoutes.isWeb(sub.optString("url")) || !showLanguage(sub.optString("lang"))) continue;
        labels.add(I18n.get(this, "Externo") + " · " + displayLanguage(sub.optString("lang")));
        selection.add(() -> loadSubtitle(sub));
      }
    if (downloadedSubtitleOptions != null) {
      for (int i = 0; i < downloadedSubtitleOptions.length(); i++) {
        JSONObject sub = downloadedSubtitleOptions.optJSONObject(i);
        if (sub == null || !PlaybackRoutes.isWeb(sub.optString("url")) || !showLanguage(sub.optString("lang"))) continue;
        labels.add("OpenSubtitles · " + displayLanguage(sub.optString("lang")));
        selection.add(() -> loadSubtitle(sub));
      }
    } else if (Store.contains(store.enabledAddons(), AddonDirectory.SUBTITLES)
        && getIntent().getStringExtra("subtitleId") != null
        && !getIntent().getStringExtra("subtitleId").isEmpty()) {
      labels.add(Ui.tr(this, "Buscar en OpenSubtitles", "Buscar no OpenSubtitles", "Search OpenSubtitles"));
      selection.add(this::findOpenSubtitles);
    }
    new AlertDialog.Builder(this)
        .setTitle(I18n.get(this, "Subtítulos"))
        .setItems(labels.toArray(new String[0]), (dialog, index) -> {
          if (!ready || player != current) return;
          selection.get(index).run();
        })
        .setOnDismissListener(dialog -> showControls())
        .show();
  }

  private void findOpenSubtitles() {
    if (lookingUpSubtitles) return;
    lookingUpSubtitles = true;
    String id = getIntent().getStringExtra("subtitleId");
    String type = getIntent().getStringExtra("subtitleType");
    if (EpisodeData.isSeries(type)) type = "series";
    String request = Api.path(AddonDirectory.SUBTITLES, "subtitles", type, id, null);
    Ui.toast(this, "Comprobando…");
    Api.asyncSource(() -> Api.fastGet(request).optJSONArray("subtitles"), (list, failure) -> {
      lookingUpSubtitles = false;
      if (isFinishing() || isDestroyed() || !ready || !hasWindowFocus()) return;
      if (failure != null) {
        Ui.dialog(this, "OpenSubtitles", I18n.get(this, Api.error(failure)));
      } else if (list == null || list.length() == 0) {
        Ui.dialog(this, "OpenSubtitles", Ui.tr(this, "No hay subtítulos para este vídeo.",
            "Não há legendas para este vídeo.", "No subtitles are available for this video."));
      } else {
        downloadedSubtitleOptions = list;
        subtitles();
      }
    });
  }

  private boolean showLanguage(String lang) {
    String primary = store.value("subPrimary", ""), secondary = store.value("subSecondary", "");
    return !store.flag("preferredOnly", false) || primary.isEmpty() && secondary.isEmpty()
        || matches(lang, primary) || matches(lang, secondary);
  }

  private String displayLanguage(String language) {
    if (language == null || language.isEmpty() || "und".equals(language)) return "—";
    return Locale.forLanguageTag(language.replace('_', '-')).getDisplayLanguage(I18n.locale(this));
  }

  private static boolean matches(String actual, String desired) {
    if (actual == null || desired.isEmpty()) return false;
    String language = Locale.forLanguageTag(actual.replace('_', '-')).getLanguage();
    if (desired.equals(language)) return true;
    if (("fr".equals(desired) && "fre".equals(language)) || ("de".equals(desired) && "ger".equals(language))) return true;
    return Locale.forLanguageTag(desired).getISO3Language().equals(language);
  }

  private void setTrackPreferences() {
    String[] audio = languagePreferences("audioPrimary", "audioSecondary");
    String[] text = languagePreferences("subPrimary", "subSecondary");
    player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
        .setPreferredAudioLanguages(audio)
        .setPreferredTextLanguages(text)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !store.flag("subAuto", true) || text.length == 0)
        .build());
  }

  private String[] languagePreferences(String primary, String secondary) {
    List<String> languages = new ArrayList<>();
    for (String key : new String[] {primary, secondary}) {
      String value = store.value(key, "");
      if (!value.isEmpty() && !languages.contains(value)) languages.add(value);
    }
    return languages.toArray(new String[0]);
  }

  private void selectPreferredExternalSubtitle() {
    JSONArray list = stream.optJSONArray("subtitles");
    if (list == null) return;
    for (String preferred : languagePreferences("subPrimary", "subSecondary"))
      for (int i = 0; i < list.length(); i++) {
        JSONObject sub = list.optJSONObject(i);
        if (sub != null && PlaybackRoutes.isWeb(sub.optString("url")) && matches(sub.optString("lang"), preferred)) {
          loadSubtitle(sub);
          return;
        }
      }
  }

  private void clearSubtitle() {
    subtitleRequest++;
    cues = null;
    handler.removeCallbacks(subtitleTick);
    drawSubtitle("");
  }

  private void disableText() {
    clearSubtitle();
    if (player != null)
      player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
          .clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
  }

  private void loadSubtitle(JSONObject sub) {
    disableText();
    int request = subtitleRequest;
    ExoPlayer current = player;
    String address = sub.optString("url");
    Api.async(
        () -> {
          byte[] bytes = Api.bytes(address, 3 * 1024 * 1024, null);
          SubtitleCues parsed = SubtitleCues.parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
          if (parsed.isEmpty()) throw new IOException();
          return parsed;
        },
        (parsed, error) -> {
          if (!ready || player != current || request != subtitleRequest) return;
          if (error != null) {
            Ui.toast(this, "No se pudo cargar el subtítulo");
            return;
          }
          cues = parsed;
          handler.post(subtitleTick);
        });
  }

  private void drawSubtitle(String text) {
    if (subtitle == null) return;
    if (!text.contentEquals(subtitle.getText())) subtitle.setText(text);
    subtitle.setBackgroundColor(color("subBg", "transparent"));
    subtitle.setVisibility(text.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    positionSubtitles();
  }

  private void positionSubtitles() {
    if (subtitle == null || controls == null || frame.getHeight() == 0) return;
    FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) subtitle.getLayoutParams();
    int margin = frame.getHeight() * store.number("subHeight", 5) / 100;
    if (controls.getVisibility() == View.VISIBLE) margin = Math.max(margin, controls.getHeight() + d(8));
    if (params.bottomMargin != margin) {
      params.bottomMargin = margin;
      subtitle.setMaxWidth((int) (frame.getWidth() * .90f));
      subtitle.setLayoutParams(params);
    }
  }

  private int color(String key, String fallback) {
    switch (store.value(key, fallback)) {
      case "black": return Color.BLACK;
      case "yellow": return Color.YELLOW;
      case "cyan": return Color.CYAN;
      case "transparent": return Color.TRANSPARENT;
      default: return Color.WHITE;
    }
  }

  private long startupTimeout() {
    if (linear && getIntent().getBooleanExtra("tryBackup", false)) return 15000L;
    return torrent ? TorrentEndpoint.timeoutMillis(store.value("torrentProfile", "standard")) : 30000;
  }

  private void showBuffering() {
    String message = I18n.get(this, "Almacenando en búfer…");
    if (store.flag("stats", true)) message += "  " + bufferedPercent + "%";
    state.setText(message);
    state.setVisibility(View.VISIBLE);
  }

  private void showLoading(String message) {
    loadingPhase = message;
    boolean changing = loading.getVisibility() != View.VISIBLE;
    loading.setVisibility(View.VISIBLE);
    if (controls != null) controls.setVisibility(View.GONE);
    if (changing) loading.focusCancel();
    updateLoading();
  }

  private void updateLoading() {
    String details = "";
    if (store.flag("stats", true)) {
      TorrentStream.Stats stats = torrentStream == null ? null : torrentStream.stats();
      if (embeddedTorrent) {
        if (stats != null) {
          details = Ui.tr(this, "Pares", "Pares", "Peers") + " " + stats.peers + "   ·   "
              + Ui.tr(this, "Velocidad", "Velocidade", "Speed") + " " + PlaybackLoading.amount(this, stats.bytesPerSecond) + "/s"
              + "   ·   " + Ui.tr(this, "Descargado", "Baixado", "Downloaded") + " " + PlaybackLoading.amount(this, stats.downloaded);
          if (stats.fileSize > 0) details += "   ·   " + Ui.tr(this, "Archivo", "Arquivo", "File") + " "
              + String.format(I18n.locale(this), "%.2f%%", stats.downloaded * 100.0 / stats.fileSize);
        }
        if (initialBufferTarget > 0 && url == null) details += "\n"
            + Ui.tr(this, "Búfer inicial", "Buffer inicial", "Startup buffer") + " "
            + initialBuffer * 100 / initialBufferTarget + "%";
      } else if (network != null && url != null && PlaybackRoutes.isWeb(url)) {
        long bytes = network.bytes.get();
        long now = SystemClock.elapsedRealtime(), interval = now - lastSampleTime;
        if (interval >= 750) {
          networkRate = (bytes - lastNetworkBytes) * 1000 / interval;
          lastNetworkBytes = bytes;
          lastSampleTime = now;
        }
        if (network.connected) details = Ui.tr(this, "Velocidad", "Velocidade", "Speed") + " "
            + PlaybackLoading.amount(this, networkRate) + "/s   ·   "
            + Ui.tr(this, "Recibido", "Recebido", "Received") + " " + PlaybackLoading.amount(this, bytes);
      }
    }
    String stage = loadingPhase;
    if (network != null && url != null && PlaybackRoutes.isWeb(url) && !embeddedTorrent)
      stage = !network.connected
          ? Ui.tr(this, "Conectando con el servidor…", "Conectando ao servidor…", "Connecting to server…")
          : Ui.tr(this, "Servidor conectado · Preparando vídeo…", "Servidor conectado · Preparando vídeo…",
              "Server connected · Preparing video…");
    loading.update(stage, details.isEmpty() ? loading.duration() : details + "   ·   " + loading.duration());
  }

  private static final class NetworkMeter implements TransferListener {
    final java.util.concurrent.atomic.AtomicLong bytes = new java.util.concurrent.atomic.AtomicLong();
    volatile boolean connected;
    @Override public void onTransferInitializing(DataSource source, DataSpec spec, boolean isNetwork) {}
    @Override public void onTransferStart(DataSource source, DataSpec spec, boolean isNetwork) {
      if (isNetwork) connected = true;
    }
    @Override public void onBytesTransferred(DataSource source, DataSpec spec, boolean isNetwork, int count) {
      if (isNetwork) bytes.addAndGet(count);
    }
    @Override public void onTransferEnd(DataSource source, DataSpec spec, boolean isNetwork) {}
  }

  private void applyPreferredFrameRate() {
    if (store.flag("matchRate", false)) {
      Format video = player == null ? null : player.getVideoFormat();
      setFrameRate(stream.optDouble("fps", video == null ? 0 : video.frameRate));
    }
  }

  private void setFrameRate(double fps) {
    if (Build.VERSION.SDK_INT < 30 || holder == null || fps < 12 || fps > 120) return;
    Surface output = holder.getSurface();
    if (output.isValid()) {
      try { output.setFrameRate((float) fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE); }
      catch (RuntimeException ignored) { }
    }
  }

  private void nextPrompt() {
    boolean wasPlaying = ready && player != null && player.isPlaying();
    if (wasPlaying) pause();
    new AlertDialog.Builder(this)
        .setTitle(I18n.get(this, "Siguiente episodio") + " · " + nextTitle)
        .setPositiveButton(I18n.get(this, "Reproducir"), (dialog, index) -> advance())
        .setNegativeButton(I18n.get(this, "Quedarme en este episodio"), (dialog, index) -> {
          nextCancelled = true;
          nextButton.setVisibility(View.GONE);
          if (wasPlaying) play();
        })
        .setOnCancelListener(dialog -> { if (wasPlaying) play(); }).show();
  }

  private void advance() {
    setResult(RESULT_OK);
    finish();
  }

  private void external() {
    if (handedOff) return;
    if (url == null) {
      if (embeddedTorrent && failed) {
        failed = false;
        open();
      } else {
        Ui.toast(this, Ui.tr(this, "Esperando datos del torrent.", "Aguardando dados do torrent.",
            "Waiting for torrent data."));
      }
      return;
    }
    if (!headers.isEmpty()) {
      Ui.dialog(this, "Externo", Ui.tr(this, "Esta fuente requiere el reproductor integrado.",
          "Esta fonte usa o player integrado.", "This source uses the built-in player."));
      return;
    }
    if (!PlaybackRoutes.hasVlc(this)) {
      Ui.dialog(this, "Sin reproductor compatible",
          Ui.tr(this, "Instala VLC en la TV para usar este botón.",
              "Instale o VLC na TV para usar este botão.", "Install VLC on the TV to use this button."));
      return;
    }
    handedOff = true;
    releasePlayer();
    if (session != null) session.setActive(false);
    if (audio != null) audio.abandonAudioFocus(focusListener);
    if (PlaybackRoutes.external(this, url, title, "vlc", false)) {
      if (!embeddedTorrent) finish();
    } else {
      handedOff = false;
      if (session != null) session.setActive(true);
      if (!failed) open();
    }
  }

  private void startTorrent() {
    if (torrentStream != null) return;
    if (Build.VERSION.SDK_INT < 28) {
      fail(Ui.tr(this, "El motor integrado necesita Android 9. Usa un servidor externo desde Ajustes.",
          "O motor integrado requer Android 9. Use um servidor externo nas Configurações.",
          "The built-in engine requires Android 9. Use an external server in Settings."));
      return;
    }
    initialBuffer = initialBufferTarget = 0;
    showLoading(Ui.tr(this, "Buscando pares y metadatos…", "Buscando pares e metadados…",
        "Finding peers and metadata…"));
    seek.setEnabled(false);
    String hash = PlaybackRoutes.text(stream, "infoHash");
    if (!hash.matches("(?i)[a-f0-9]{40}")) {
      fail(I18n.get(this, "Fuente no compatible"));
      return;
    }
    TorrentStream.Listener listener = new TorrentStream.Listener() {
      @Override public void buffering(long available, long target) {
        handler.post(() -> {
          if (torrentListener != this || !active || isFinishing()) return;
          initialBuffer = available;
          initialBufferTarget = target;
          showLoading(Ui.tr(PlayerActivity.this, "Preparando el búfer en disco",
              "Preparando o buffer em disco", "Preparing disk buffer"));
        });
      }

      @Override public void ready(String localUrl) {
        handler.post(() -> {
          if (torrentListener != this || isFinishing()) return;
          url = localUrl;
          if (active) launchBufferedTorrent();
        });
      }

      @Override public void failed(TorrentStream.Failure reason) {
        handler.post(() -> {
          if (torrentListener != this || isFinishing()) return;
          stopTorrent();
          if (active) fail(torrentFailure(reason));
          else backgroundTorrentFailure = reason;
        });
      }

      @Override public void expired() {
        handler.post(() -> {
          if (torrentListener == this) stopTorrent();
        });
      }
    };
    torrentListener = listener;
    torrentStream = new TorrentStream(getCacheDir(), PlaybackRoutes.magnet(stream),
        stream.optInt("fileIdx", -1), (int) startupTimeout(), store.value("torrentBufferMiB", "auto"), listener);
    torrentStream.start();
  }

  private void launchBufferedTorrent() {
    if (holder == null || !active || returningFromVlc) return;
    if ("vlc".equals(store.playerMode()) && PlaybackRoutes.hasVlc(this)) external();
    else open();
  }

  private void stopTorrent() {
    if (!embeddedTorrent) return;
    torrentListener = null;
    if (torrentStream != null) torrentStream.close();
    torrentStream = null;
    url = null;
  }

  private String torrentFailure(TorrentStream.Failure reason) {
    switch (reason) {
      case METADATA:
        return Ui.tr(this, "Ningún par entregó los datos del archivo a tiempo. Prueba otra fuente.",
            "Nenhum par enviou os dados do arquivo a tempo. Tente outra fonte.",
            "No peer supplied the file metadata in time. Try another source.");
      case NO_VIDEO:
        return Ui.tr(this, "La fuente no señala un archivo de vídeo válido.",
            "A fonte não indica um arquivo de vídeo válido.", "The source does not identify a valid video file.");
      case STORAGE:
        return Ui.tr(this, "La TV se quedó sin espacio para el búfer del torrent.",
            "A TV ficou sem espaço para o buffer do torrent.", "The TV ran out of space for the torrent buffer.");
      case DATA:
        return Ui.tr(this, "Los pares no entregaron el vídeo a tiempo. Prueba otra fuente.",
            "Os pares não enviaram o vídeo a tempo. Tente outra fonte.",
            "Peers did not supply the video in time. Try another source.");
      default:
        return Ui.tr(this, "No se pudo iniciar el motor de torrent integrado.",
            "Não foi possível iniciar o motor de torrent integrado.", "Could not start the built-in torrent engine.");
    }
  }

  private void releasePlayer() {
    handler.removeCallbacks(openingTimeout);
    handler.removeCallbacks(subtitleTick);
    subtitleRequest++;
    cues = null;
    if (player != null) {
      if (ready && !completed) {
        try {
          resume = position();
          if (!linear) store.progress(videoId, resume);
        } catch (Exception ignored) {
        }
      }
      ready = false;
      ExoPlayer previous = player;
      player = null;
      previous.release();
    }
  }

  @Override
  protected void onStart() {
    super.onStart();
    active = true;
    handler.removeCallbacks(tick);
    handler.post(tick);
    if (backgroundTorrentFailure != null) {
      TorrentStream.Failure reason = backgroundTorrentFailure;
      backgroundTorrentFailure = null;
      fail(torrentFailure(reason));
    } else if (embeddedTorrent && url != null) launchBufferedTorrent();
    else if (holder != null) open();
  }

  @Override protected void onPause() {
    if (embeddedTorrent && handedOff) returningFromVlc = true;
    super.onPause();
  }

  @Override protected void onResume() {
    super.onResume();
    if (returningFromVlc) finish();
  }

  @Override
  protected void onStop() {
    active = false;
    handler.removeCallbacks(tick);
    handler.removeCallbacks(hide);
    releasePlayer();
    // Let a pending disk buffer finish when Home temporarily covers playback.
    if (!handedOff && (!embeddedTorrent || isFinishing())) stopTorrent();
    if (audio != null) audio.abandonAudioFocus(focusListener);
    super.onStop();
  }

  @Override
  protected void onDestroy() {
    releasePlayer();
    stopTorrent();
    if (session != null) session.release();
    if (noisyRegistered) unregisterReceiver(noisy);

    super.onDestroy();
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    if (event.getAction() != KeyEvent.ACTION_DOWN || controls == null) return super.dispatchKeyEvent(event);
    int key = event.getKeyCode();
    if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
      toggle();
      return true;
    }
    if (key == KeyEvent.KEYCODE_MEDIA_PLAY) {
      play();
      return true;
    }
    if (key == KeyEvent.KEYCODE_MEDIA_PAUSE) {
      pause();
      return true;
    }
    if (key == KeyEvent.KEYCODE_MEDIA_NEXT && !nextTitle.isEmpty()) {
      advance();
      return true;
    }
    if(key==KeyEvent.KEYCODE_MEDIA_PREVIOUS&&!previousTitle.isEmpty()){
      setResult(PREVIOUS_ITEM);finish();return true;
    }
    if (key == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) {
      jump(store.jumpMs());
      return true;
    }
    if (key == KeyEvent.KEYCODE_MEDIA_REWIND) {
      jump(-store.jumpMs());
      return true;
    }
    if (loading.getVisibility() == View.VISIBLE) return super.dispatchKeyEvent(event);
    if (controls.getVisibility() != View.VISIBLE) {
      if (key == KeyEvent.KEYCODE_DPAD_LEFT) {
        jump(-store.jumpMs());
        return true;
      }
      if (key == KeyEvent.KEYCODE_DPAD_RIGHT) {
        jump(store.jumpMs());
        return true;
      }
      if (key == KeyEvent.KEYCODE_DPAD_CENTER
          || key == KeyEvent.KEYCODE_DPAD_UP
          || key == KeyEvent.KEYCODE_DPAD_DOWN) {
        showControls();
        toggle.requestFocus();
        return true;
      }
    }
    handler.removeCallbacks(hide);
    handler.postDelayed(hide, 6500);
    return super.dispatchKeyEvent(event);
  }

  @Override
  public void onBackPressed() {
    if (loading != null && loading.getVisibility() == View.VISIBLE) {
      setResult(CHANGE_SOURCE);
      finish();
      return;
    }
    if (controls.getVisibility() != View.VISIBLE) {
      showControls();
      toggle.requestFocus();
    } else finish();
  }

  @Override
  public void onWindowFocusChanged(boolean f) {
    super.onWindowFocusChanged(f);
    if (f) Ui.fullscreen(this);
  }
}
