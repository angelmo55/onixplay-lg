package tv.orbita.app;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

public final class Ui {
  public static int BG = Color.rgb(8, 12, 20),
      PANEL = Color.rgb(17, 25, 39),
      TEXT = Color.rgb(239, 244, 250),
      MUTED = Color.rgb(151, 168, 188),
      ACCENT = Color.rgb(102, 242, 209),
      LINE = Color.rgb(41, 57, 76);

  static void theme(Store store) {
    switch (store.value("theme", "orbit")) {
      case "violet":
        BG = 0xff111021;
        PANEL = 0xff231e39;
        ACCENT = 0xffcfb9ff;
        break;
      case "night":
        BG = 0xff050607;
        PANEL = 0xff171a20;
        ACCENT = 0xffffcd83;
        break;
      default:
        BG = 0xff0d0b14;
        PANEL = 0xff1c1827;
        ACCENT = 0xffffaf86;
    }
  }

  static String tr(Context context, String es, String pt, String en) {
    return I18n.choose(context, es, pt, en);
  }

  public static int d(Context c, float x) {
    return (int) (c.getResources().getDisplayMetrics().density * x + .5f);
  }

  public static GradientDrawable bg(int color, int stroke) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(12);
    if (stroke != 0) g.setStroke(2, stroke);
    return g;
  }

  private static int mix(int panel, int accent) {
    return Color.rgb((Color.red(panel) * 4 + Color.red(accent)) / 5,
        (Color.green(panel) * 4 + Color.green(accent)) / 5,
        (Color.blue(panel) * 4 + Color.blue(accent)) / 5);
  }

  public static StateListDrawable focus() {
    StateListDrawable s = new StateListDrawable();
    s.addState(new int[] {android.R.attr.state_focused}, bg(mix(PANEL, ACCENT), ACCENT));
    s.addState(new int[] {android.R.attr.state_pressed}, bg(mix(PANEL, ACCENT), ACCENT));
    s.addState(new int[] {}, bg(PANEL, 0));
    return s;
  }

  static android.graphics.drawable.Drawable buttonStyle(Context c, boolean selected, boolean strong) {
    StateListDrawable states = new StateListDrawable();
    states.addState(new int[] {android.R.attr.state_focused}, rounded(c, TEXT, ACCENT, 9));
    states.addState(new int[] {android.R.attr.state_pressed}, rounded(c, TEXT, ACCENT, 9));
    states.addState(new int[] {}, rounded(c, strong ? ACCENT : selected ? mix(PANEL, ACCENT) : PANEL,
        selected && !strong ? ACCENT : 0, 9));
    return states;
  }

  static GradientDrawable rounded(Context c, int fill, int stroke, int corner) {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(fill);
    drawable.setCornerRadius(d(c, corner));
    if (stroke != 0) drawable.setStroke(d(c, 2), stroke);
    return drawable;
  }

  static void primary(TextView button) {
    Context c = button.getContext();
    button.setBackground(buttonStyle(c, false, true));
    button.setTextColor(BG);
    button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  }

  static void active(TextView button, boolean selected) {
    Context c = button.getContext();
    button.setBackground(buttonStyle(c, selected, false));
    int normal = selected ? ACCENT : TEXT;
    button.setTextColor(button.hasFocus() ? BG : normal);
    button.setOnFocusChangeListener((view, focus) -> button.setTextColor(focus ? BG : normal));
  }

  public static TextView text(Context c, String s, int sp, int color) {
    TextView t = new TextView(c);
    t.setText(I18n.get(c, s == null ? "" : s));
    t.setTextColor(color);
    t.setTextSize(sp);
    t.setFontFeatureSettings("kern");
    return t;
  }

  public static TextView title(Context c, String s, int size) {
    TextView t = text(c, s, size, TEXT);
    t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
    return t;
  }

  public static TextView button(Context c, String s, Runnable action) {
    TextView b = title(c, s, 14);
    b.setGravity(Gravity.CENTER_VERTICAL);
    b.setPadding(d(c, 17), d(c, 11), d(c, 17), d(c, 11));
    b.setFocusable(true);
    b.setClickable(true);
    active(b, false);
    b.setOnClickListener(v -> action.run());
    b.setMinimumHeight(d(c, 44));
    return b;
  }

  public static LinearLayout column(Context c) {
    LinearLayout l = new LinearLayout(c);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  public static LinearLayout row(Context c) {
    LinearLayout l = new LinearLayout(c);
    l.setOrientation(LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  public static void space(LinearLayout l, int dp) {
    View v = new View(l.getContext());
    l.addView(v, new LinearLayout.LayoutParams(d(l.getContext(), dp), d(l.getContext(), dp)));
  }

  public static void fullscreen(Activity a) {
    a.getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
  }

  public static void toast(Context c, String s) {
    Toast.makeText(c, I18n.get(c, s), Toast.LENGTH_LONG).show();
  }

  public static void dialog(Activity a, String title, String message) {
    new AlertDialog.Builder(a)
        .setTitle(I18n.get(a, title))
        .setMessage(I18n.get(a, message))
        .setPositiveButton(I18n.get(a, "Entendido"), null)
        .show();
  }

  public static class Brand extends View {
    Paint p = new Paint(3);

    public Brand(Context c) {
      super(c);
      setContentDescription("Órbita TV");
    }

    protected void onDraw(Canvas c) {
      float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * .59f;
      p.setColor(ACCENT);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(d(getContext(), 2));
      c.drawCircle(x, y, r, p);
      c.save();
      c.rotate(-23, x, y);
      p.setColor(Color.rgb(215, 183, 134));
      c.drawOval(x - r * 1.5f, y - r * .43f, x + r * 1.5f, y + r * .43f, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(ACCENT);
      c.drawCircle(x + r * 1.5f, y, d(getContext(), 3), p);
      c.restore();
    }
  }
}
