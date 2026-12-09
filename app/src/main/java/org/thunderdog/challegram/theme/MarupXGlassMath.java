package org.thunderdog.challegram.theme;

/** Allocation-free color arithmetic; ARGB, not theme-file RGBA. */
public final class MarupXGlassMath {
  private MarupXGlassMath () {}
  public static int clamp(int n,int min,int max) { return Math.max(min,Math.min(max,n)); }
  public static int alpha(int color,int alpha) { return (color & 0x00ffffff) | (clamp(alpha,0,255) << 24); }
  public static int neon(int strength) {
    int n = clamp(strength,0,100);
    // Keep an accessible baseline even at the low end.
    return 0xff000000 | ((120 + 35*n/100)<<16) | ((170 + 35*n/100)<<8) | (205 + 40*n/100);
  }
  public static int surface(int color,int transparency) {
    return alpha(color,255 - clamp(transparency,0,40)*255/100);
  }
  public static int radius(int dp) { return clamp(dp,6,18); }
}
