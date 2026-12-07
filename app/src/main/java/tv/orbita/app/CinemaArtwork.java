package tv.orbita.app;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The theme's fallback artwork and the glyphs in the TV navigation rail. */
final class CinemaArtwork {
  private CinemaArtwork() {}

  static final class Orbit extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;

    Orbit(int accent) {
      this.accent = accent;
    }

    @Override public void draw(Canvas canvas) {
      Rect bounds = getBounds();
      float w = bounds.width(), h = bounds.height();
      if (w <= 0 || h <= 0) return;
      canvas.save();
      canvas.translate(bounds.left, bounds.top);
      float x = w * .77f, y = h * .53f, r = Math.min(w, h) * .34f;
      paint.setStyle(Paint.Style.FILL);
      paint.setShader(new RadialGradient(x, y, r * 2.5f,
          new int[] {0xff4e424e, 0xff251f33, 0xff111019, Ui.BG}, null, Shader.TileMode.CLAMP));
      canvas.drawRect(0, 0, w, h, paint);
      paint.setShader(null);
      for (int i = 0; i < 62; i++) {
        float px = ((i * 193 + 37) % 1009) / 1009f * w;
        float py = ((i * 131 + 43) % 499) / 499f * h;
        paint.setColor(i % 9 == 0 ? 0xb0fff4db : 0x45e7dce9);
        canvas.drawCircle(px, py, i % 9 == 0 ? 1.6f : 1f, paint);
      }
      paint.setShader(new RadialGradient(x - r * .5f, y - r * .7f, r * 1.8f,
          new int[] {0xffbd8775, 0xff51364b, 0xff17131f}, null, Shader.TileMode.CLAMP));
      canvas.drawCircle(x, y, r, paint);
      paint.setShader(null);
      paint.setStyle(Paint.Style.STROKE);
      canvas.save();
      canvas.rotate(-22, x, y);
      for (int i = 0; i < 9; i++) {
        float size = r * (1.48f + i * .067f);
        paint.setColor((accent & 0x00ffffff) | ((20 + (8 - i) * 14) << 24));
        paint.setStrokeWidth(i == 1 ? 2 : 1);
        canvas.drawOval(x - size, y - size * .22f, x + size, y + size * .22f, paint);
      }
      canvas.restore();
      canvas.restore();
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
  }

  static final class Glyph extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int index;
    private final int tint;

    Glyph(Context context, int index, int tint) {
      this.index = index;
      this.tint = tint;
      setBounds(0, 0, Ui.d(context, 19), Ui.d(context, 19));
    }

    @Override public void draw(Canvas canvas) {
      Rect bounds = getBounds();
      canvas.save();
      canvas.translate(bounds.left, bounds.top);
      canvas.scale(bounds.width() / 24f, bounds.height() / 24f);
      paint.setColor(tint);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(1.65f);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setStrokeCap(Paint.Cap.ROUND);
      Path path = new Path();
      switch (index) {
        case 0:
          path.moveTo(3, 11); path.lineTo(12, 3); path.lineTo(21, 11);
          path.lineTo(19, 11); path.lineTo(19, 21); path.lineTo(14, 21);
          path.lineTo(14, 15); path.lineTo(10, 15); path.lineTo(10, 21);
          path.lineTo(5, 21); path.lineTo(5, 11); path.close();
          canvas.drawPath(path, paint);
          break;
        case 1:
          canvas.drawCircle(12, 12, 9, paint);
          path.moveTo(8, 16); path.lineTo(10, 10); path.lineTo(16, 8); path.lineTo(14, 14);
          path.close(); canvas.drawPath(path, paint);
          break;
        case 2:
          canvas.drawRoundRect(4, 5, 19, 20, 2, 2, paint);
          canvas.drawLine(8, 9, 15, 9, paint);
          canvas.drawLine(8, 13, 14, 13, paint);
          break;
        case 3:
          canvas.drawRoundRect(3, 5, 21, 21, 3, 3, paint);
          canvas.drawLine(3, 10, 21, 10, paint);
          canvas.drawLine(8, 3, 8, 7, paint); canvas.drawLine(16, 3, 16, 7, paint);
          canvas.drawCircle(12, 15.5f, 1, paint);
          break;
        case 4:
          canvas.drawRoundRect(3, 4, 21, 10, 2, 2, paint);
          canvas.drawRoundRect(3, 14, 21, 20, 2, 2, paint);
          canvas.drawPoint(7, 7, paint); canvas.drawPoint(7, 17, paint);
          break;
        case 5:
          canvas.drawLine(5, 6, 19, 6, paint); canvas.drawLine(5, 12, 19, 12, paint);
          canvas.drawLine(5, 18, 19, 18, paint);
          paint.setStyle(Paint.Style.FILL);
          canvas.drawCircle(10, 6, 2.5f, paint); canvas.drawCircle(15, 12, 2.5f, paint);
          canvas.drawCircle(8, 18, 2.5f, paint);
          break;
        case 7:
          canvas.drawRoundRect(2, 4, 22, 18, 3, 3, paint);
          canvas.drawLine(8, 21, 16, 21, paint);
          break;
        default:
          canvas.drawCircle(10, 10, 6, paint);
          canvas.drawLine(14.5f, 14.5f, 20, 20, paint);
      }
      canvas.restore();
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
  }
}
