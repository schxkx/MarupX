package org.thunderdog.challegram.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import org.thunderdog.challegram.unsorted.AppContext;

/** Scoped Night Black overlay. Preferences are read once, not for every draw. */
public final class MarupXGlass {
  private static final String STORE = "marupx_glass_v1";
  private static volatile Values values;
  private static final Values DEFAULT = new Values(100, 12, 18);
  private MarupXGlass () {}
  public static final class Values {
    public final int neon, transparency, radius;
    Values(int n,int t,int r) { neon=MarupXGlassMath.clamp(n,0,100); transparency=MarupXGlassMath.clamp(t,0,40); radius=MarupXGlassMath.radius(r); }
  }
  public static Values values() {
    Values v=values;
    if(v!=null)return v;
    Context c=AppContext.get();
    if(c==null)return DEFAULT;
    synchronized(MarupXGlass.class) {
      if(values==null) {
        SharedPreferences p=c.getSharedPreferences(STORE,Context.MODE_PRIVATE);
        values=new Values(p.getInt("neon",100),p.getInt("transparency",12),p.getInt("radius",18));
      }
      return values;
    }
  }
  public static synchronized void save(Context c,int neon,int transparency,int radius) {
    Values v=new Values(neon,transparency,radius);
    c.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().putInt("neon",v.neon).putInt("transparency",v.transparency).putInt("radius",v.radius).apply();
    values=v;
  }
  public static int accent() { return MarupXGlassMath.neon(values().neon); }
  public static int color(int themeId,int colorId,int original) {
    if(themeId!=ThemeId.NIGHT_BLACK)return original;
    switch(colorId) {
      case ColorId.filling:
      case ColorId.background:
      case ColorId.headerBackground:
      case ColorId.headerLightBackground: return 0xff111416;
      case ColorId.circleButtonRegular:
      case ColorId.circleButtonNewSecret:
      case ColorId.circleButtonNewChannel:
      case ColorId.circleButtonNewGroup:
      case ColorId.circleButtonNewChat:
      case ColorId.circleButtonActive: return 0xb3111416;
      case ColorId.circleButtonRegularIcon:
      case ColorId.circleButtonNewSecretIcon:
      case ColorId.circleButtonNewChannelIcon:
      case ColorId.circleButtonNewGroupIcon:
      case ColorId.circleButtonActiveIcon: return accent();
      case ColorId.bubbleIn_background:
      case ColorId.bubbleOut_background: return MarupXGlassMath.surface(original,values().transparency);
      case ColorId.bubbleIn_outline:
      case ColorId.bubbleOut_outline: return 0x334a535b;
      case ColorId.bubbleOut_ticksRead:
      case ColorId.ticksRead:
      case ColorId.chatSendButton:
      case ColorId.headerButtonIcon:
      case ColorId.headerLightIcon:
      case ColorId.iconActive:
      case ColorId.textLink:
      case ColorId.bubbleIn_textLink:
      case ColorId.bubbleOut_textLink:
      case ColorId.inputActive:
      case ColorId.checkActive:
      case ColorId.controlActive:
      case ColorId.sliderActive:
      case ColorId.togglerActive:
      case ColorId.togglerPositive:
      case ColorId.circleButtonChatIcon:
      case ColorId.online:
      case ColorId.progress:
      case ColorId.bubbleIn_progress:
      case ColorId.bubbleOut_progress:
      case ColorId.chatListAction:
      case ColorId.chatListVerify:
      case ColorId.badge:
      case ColorId.unreadText:
      case ColorId.headerBadge:
      case ColorId.notificationLink: return accent();
      default:return original;
    }
  }
  public static float property(int themeId,int id,float original) {
    if(themeId!=ThemeId.NIGHT_BLACK)return original;
    switch(id) {
      case PropertyId.BUBBLE_CORNER: return values().radius;
      case PropertyId.BUBBLE_CORNER_MERGED: return Math.min(6,values().radius);
      default:return original;
    }
  }
  public static GradientDrawable surface(float density,float radiusDp,boolean strong) {
    Values v=values();
    GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{
      MarupXGlassMath.surface(0xff183c3a, v.transparency),MarupXGlassMath.surface(0xff060d0e,v.transparency/2)});
    d.setCornerRadius(radiusDp*density);
    d.setStroke(Math.max(1,Math.round(density*(strong?1f:.6f))),MarupXGlassMath.alpha(accent(),strong?190:136));
    return d;
  }
}
