package org.thunderdog.challegram.ui;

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
