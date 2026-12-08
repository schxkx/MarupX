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

  static void styleField (View field) {
    final float density = field.getResources().getDisplayMetrics().density;
    android.graphics.drawable.GradientDrawable glass = new android.graphics.drawable.GradientDrawable(
      android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
      new int[] {0xd0254055, 0xd0091725});
    glass.setCornerRadius(20f * density);
    glass.setStroke(Math.max(1, Math.round(density)), 0x9979d9ff);
    // Inset the decoration, not the content: preserve existing field geometry.
    int inset = Math.round(4f * density);
    int left = field.getPaddingLeft(), top = field.getPaddingTop();
    int right = field.getPaddingRight(), bottom = field.getPaddingBottom();
    field.setBackground(new android.graphics.drawable.InsetDrawable(glass, inset));
    field.setPadding(left, top, right, bottom);
  }

  static void styleProfileRow (View row) {
    final float density = row.getResources().getDisplayMetrics().density;
    android.graphics.drawable.GradientDrawable glass = new android.graphics.drawable.GradientDrawable(
      android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
      new int[] {0xff20394c, 0xff101f2c});
    glass.setCornerRadius(18f * density);
    glass.setStroke(Math.max(1, Math.round(density * 0.6f)), 0x6679d9ff);
    android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
    mask.setColor(0xffffffff);
    mask.setCornerRadius(18f * density);
    android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
      android.content.res.ColorStateList.valueOf(0x3379d9ff), glass, mask);
    int left = row.getPaddingLeft(), top = row.getPaddingTop();
    int right = row.getPaddingRight(), bottom = row.getPaddingBottom();
    row.setBackground(new android.graphics.drawable.InsetDrawable(ripple,
      Math.round(8f * density), Math.round(3f * density),
      Math.round(8f * density), Math.round(3f * density)));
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
