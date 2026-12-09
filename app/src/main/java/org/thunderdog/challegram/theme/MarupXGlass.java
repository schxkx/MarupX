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
  private static volatile int design = -1;
  public static int design() {
    int v=design;
    if(v>=0)return v;
    Context c=AppContext.get();
    return c==null?0:(design=c.getSharedPreferences(STORE,Context.MODE_PRIVATE).getInt("design",0)&31);
  }
  public static void saveDesign(Context c,int flags) {
    design=flags&31;
    c.getSharedPreferences(STORE,Context.MODE_PRIVATE).edit().putInt("design",design).apply();
  }
  public static int accent() { return MarupXGlassMath.neon(values().neon); }
  public static int color(int themeId,int colorId,int original) {
    if(themeId!=ThemeId.NIGHT_BLACK)return original;
    switch(colorId) {
      case ColorId.filling:
      case ColorId.background: return (design()&2)!=0?0xff20242b:0xff0b0e13;
      case ColorId.headerBackground:
      case ColorId.headerLightBackground: return (design()&1)!=0?0xff35171c:0xff0b0e13;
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
      case ColorId.circleButtonNewChatIcon:
      case ColorId.circleButtonActiveIcon: return accent();
      case ColorId.bubbleIn_background:
      case ColorId.bubbleOut_background: return MarupXGlassMath.surface(original,values().transparency);
      case ColorId.bubbleIn_outline:
      case ColorId.bubbleOut_outline: return (design()&8)!=0?MarupXGlassMath.alpha(accent(),180):0x558a5960;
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
      case ColorId.progress:
      case ColorId.bubbleIn_progress:
      case ColorId.bubbleOut_progress:
      case ColorId.chatListAction:
      case ColorId.chatListVerify:
      case ColorId.badge:
      case ColorId.unreadText:
      case ColorId.headerBadge:
      case ColorId.notificationLink: return accent();
      case ColorId.online: return original;
      default:return original;
    }
  }
  public static float property(int themeId,int id,float original) {
    if(themeId!=ThemeId.NIGHT_BLACK)return original;
    switch(id) {
      case PropertyId.BUBBLE_CORNER: return (design()&4)!=0?6:values().radius;
      case PropertyId.BUBBLE_CORNER_MERGED: return (design()&4)!=0?2:Math.min(6,values().radius);
      default:return original;
    }
  }
  public static GradientDrawable surface(float density,float radiusDp,boolean strong) {
    Values v=values();
    GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{
      MarupXGlassMath.surface((design()&16)!=0?0xff591b24:0xff20242b, v.transparency),MarupXGlassMath.surface(0xff0b0e13,v.transparency/2)});
    d.setCornerRadius(((design()&4)!=0?4f:radiusDp)*density);
    d.setStroke(Math.max(1,Math.round(density*(strong?1f:.6f))),(design()&8)!=0?MarupXGlassMath.alpha(accent(),190):0x558a5960);
    return d;
  }
}
