package tv.orbita.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.Locale;

final class PlaybackLoading extends FrameLayout {
  private final TextView phase, metrics;
  private TextView cancelButton;
  private final LinearLayout content;
  private final long started = SystemClock.elapsedRealtime();

  PlaybackLoading(Context context, String title, String art, String logo, String name) {
    super(context);
    setBackgroundColor(0xff14101e);
    ImageView background = new ImageView(context);
    background.setScaleType(ImageView.ScaleType.CENTER_CROP);
    addView(background, new LayoutParams(-1, -1));
    Api.image(art, background);
    FrameLayout shade = new FrameLayout(context);
    shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0x70100c1b, 0xb3100c1b, 0xe7100c1b}));
    addView(shade, new LayoutParams(-1, -1));
    content = Ui.column(context);
    content.setGravity(Gravity.CENTER);
    content.setPadding(Ui.d(context, 26), Ui.d(context, 15), Ui.d(context, 26), Ui.d(context, 15));
    addView(content, new LayoutParams(-1, -2, Gravity.CENTER));
    boolean hasLogo = PlaybackRoutes.isWeb(logo);
    if (hasLogo) {
      ImageView mark = new ImageView(context);
      mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
      content.addView(mark, new LinearLayout.LayoutParams(Ui.d(context, 330), Ui.d(context, 76)));
      Api.image(logo, mark);
    }
    TextView heading = Ui.title(context, title, hasLogo ? 24 : 38);
    heading.setMaxLines(2);
    heading.setGravity(Gravity.CENTER);
    heading.setTextColor(Color.WHITE);
    content.addView(heading);
    Ui.space(content, 12);
    text(name, 14, 0xffffc388);
    ProgressBar progress = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
    progress.setIndeterminate(true);
    progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xffffc388));
    LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(Ui.d(context, 140), Ui.d(context, 5));
    line.topMargin = Ui.d(context, 10);
    line.bottomMargin = Ui.d(context, 10);
    content.addView(progress, line);
    phase = text("", 18, Color.WHITE);
    metrics = text("", 14, 0xffe2d9e8);
  }

  private TextView text(String value, int size, int color) {
    TextView item = Ui.text(getContext(), value, size, color);
    item.setGravity(Gravity.CENTER);
    content.addView(item);
    return item;
  }

  void update(String message, String details) {
    phase.setText(message);
    metrics.setText(details);
  }

  void addCancel(Runnable cancel) {
    Ui.space(content, 16);
    cancelButton = Ui.button(getContext(), "Cancelar", cancel);
    content.addView(cancelButton);
    focusCancel();
  }

  void focusCancel() { if (cancelButton != null) cancelButton.requestFocus(); }

  String duration() {
    long seconds = (SystemClock.elapsedRealtime() - started) / 1000;
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
  }

  static String amount(Context context, long bytes) {
    Locale locale = I18n.locale(context);
    if (bytes >= 1024 * 1024)
      return String.format(locale, "%.2f MiB", bytes / (1024.0 * 1024));
    if (bytes >= 1024) return String.format(locale, "%.1f KiB", bytes / 1024.0);
    return bytes + " B";
  }
}
