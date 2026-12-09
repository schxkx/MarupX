package org.thunderdog.challegram.ui;

import org.thunderdog.challegram.theme.MarupXGlass;
import org.thunderdog.challegram.theme.MarupXGlassMath;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.io.IOException;
import java.io.InputStream;

/** Decorative, local-only login artwork. Never changes authentication. */
final class MarupXLoginArtwork {
  private MarupXLoginArtwork () {}

  static void styleField (View field) {
    final float density = field.getResources().getDisplayMetrics().density;
    android.graphics.drawable.GradientDrawable glass = MarupXGlass.surface(density, 28f, true);
    // Inset the decoration, not the content: preserve existing field geometry.
    int inset = Math.round(4f * density);
    int left = field.getPaddingLeft(), top = field.getPaddingTop();
    int right = field.getPaddingRight(), bottom = field.getPaddingBottom();
    android.graphics.drawable.Drawable decoration = glass;
    int flags = MarupXGlass.design();
    if ((flags & 24) != 0) {
      final float radius = ((flags & 4) != 0 ? 4f : 28f) * density;
      final int accent = MarupXGlass.accent();
      final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
      android.graphics.drawable.Drawable border = new android.graphics.drawable.Drawable() {
        @Override public void draw(android.graphics.Canvas canvas) {
          android.graphics.RectF rect = new android.graphics.RectF(getBounds());
          rect.inset(3*density,3*density);
          if(rect.width()<=0 || rect.height()<=0)return;
          paint.setStyle(android.graphics.Paint.Style.STROKE);
          if ((flags & 8) != 0) {
            paint.setShader(null);
            for(int i=5;i>=2;i--){
              paint.setStrokeWidth(i*density);
              paint.setColor(MarupXGlassMath.alpha(accent,12+(5-i)*8));
              canvas.drawRoundRect(rect,radius,radius,paint);
            }
          }
          if ((flags & 16) != 0) {
            paint.setColor(0xffffffff);
            paint.setShader(new android.graphics.LinearGradient(rect.left,rect.top,rect.right,rect.bottom,
              new int[]{accent,0xff55434a,0xffe6a4aa},null,android.graphics.Shader.TileMode.CLAMP));
            paint.setStrokeWidth(density);
            canvas.drawRoundRect(rect,radius,radius,paint);
            paint.setShader(null);
          }
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
      };
      decoration = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{glass,border});
    }
    field.setBackground(new android.graphics.drawable.InsetDrawable(decoration, inset));
    field.setPadding(left, top, right, bottom);
  }

  static void styleProfileRow (View row) {
    int left = row.getPaddingLeft(), top = row.getPaddingTop();
    int right = row.getPaddingRight(), bottom = row.getPaddingBottom();
    row.setBackground(new android.graphics.drawable.RippleDrawable(
      android.content.res.ColorStateList.valueOf(0x22ffffff),
      MarupXGlass.surface(row.getResources().getDisplayMetrics().density, 12f, false),
      new android.graphics.drawable.ColorDrawable(0xffffffff)));
    row.setPadding(left, top, right, bottom);
  }

  static boolean apply (ViewGroup root) {
    final Bitmap bitmap;
    try (InputStream stream = root.getContext().getAssets().open("marupx_login.jpg")) {
      bitmap = BitmapFactory.decodeStream(stream);
    } catch (IOException e) {
      return false;
    }
    if (bitmap == null) return false;
    ImageView artwork = new ImageView(root.getContext());
    artwork.setImageBitmap(bitmap);
    artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
    artwork.setAlpha(0.28f);
    artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    artwork.setClickable(false);
    artwork.setFocusable(false);
    root.addView(artwork, 0, new ViewGroup.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    return true;
  }
}
