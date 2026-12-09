package org.thunderdog.challegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.graphics.drawable.GradientDrawable;
import org.thunderdog.challegram.theme.MarupXGlass;
import org.thunderdog.challegram.theme.MarupXGlassMath;
import org.thunderdog.challegram.theme.ThemeManager;

final class MarupXGlassControls {
  private MarupXGlassControls() {}
  static void show(Context c,Runnable refresh) {
    final float density=c.getResources().getDisplayMetrics().density;
    final int pad=Math.round(16*density);
    MarupXGlass.Values initial=MarupXGlass.values();
    final int[] values={initial.neon,initial.transparency,initial.radius};
    LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(pad,pad,pad,pad);
    TextView sample=new TextView(c);sample.setText("MarupX · Liquid Neon Glass  ✓✓");sample.setPadding(pad,pad,pad,pad);
    Runnable preview=()->{
      int accent=MarupXGlassMath.neon(values[0]);
      GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{MarupXGlassMath.surface(0xff183c3a,values[1]),0xff060d0e});
      d.setCornerRadius(values[2]*density);d.setStroke(Math.max(1,Math.round(density)),accent);
      sample.setTextColor(accent);sample.setBackground(d);
    };
    TextView notice=new TextView(c);notice.setText("Night Black theme · Other themes stay unchanged. Reopen chats or restart the app to rebuild cached layouts.");panel.addView(notice);
    panel.addView(sample);
    String[] names={"Neon intensity","Glass transparency","Chat bubble radius"};int[] mins={0,0,6},maxs={100,40,18};
    for(int i=0;i<3;i++) {
      final int index=i;
      TextView label=new TextView(c);label.setText(names[i]+": "+values[i]+(i==2?" dp":"%"));panel.addView(label);
      SeekBar bar=new SeekBar(c);bar.setMax(maxs[i]-mins[i]);bar.setProgress(values[i]-mins[i]);panel.addView(bar);
      bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
        public void onProgressChanged(SeekBar b,int p,boolean fromUser){values[index]=p+mins[index];label.setText(names[index]+": "+values[index]+(index==2?" dp":"%"));preview.run();}
        public void onStartTrackingTouch(SeekBar b){}
        public void onStopTrackingTouch(SeekBar b){}
      });
    }
    final int[] flags={MarupXGlass.design()};
    String[] options={"Blue-grey top bar","Lighter charcoal background","Retro corners","Bright blue outlines","Gradient glass surfaces"};
    for(int i=0;i<options.length;i++){
      final int bit=1<<i;
      android.widget.Switch toggle=new android.widget.Switch(c);
      toggle.setText(options[i]);toggle.setChecked((flags[0]&bit)!=0);
      toggle.setOnCheckedChangeListener((v,checked)->{if(checked)flags[0]|=bit;else flags[0]&=~bit;});
      panel.addView(toggle);
    }
    android.widget.ScrollView scroll=new android.widget.ScrollView(c);scroll.addView(panel);
    preview.run();
    new AlertDialog.Builder(c).setTitle("Liquid Neon Glass").setView(scroll).setNegativeButton("Cancel",null)
      .setNeutralButton("Reset",(d,w)->{MarupXGlass.saveDesign(c,0);MarupXGlass.save(c,100,12,18);ThemeManager.instance().refreshMarupXGlass();refresh.run();})
      .setPositiveButton("Apply",(d,w)->{MarupXGlass.saveDesign(c,flags[0]);MarupXGlass.save(c,values[0],values[1],values[2]);ThemeManager.instance().refreshMarupXGlass();refresh.run();}).show();
  }
}
