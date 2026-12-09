package org.thunderdog.challegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;

final class MarupXDocumentViewer {
  private MarupXDocumentViewer() {}
  static boolean open(Context context, File file) {
    if (!file.isFile() || file.length() > 50L * 1024 * 1024) return false;
    ParcelFileDescriptor fd = null;
    PdfRenderer renderer;
    try {
      fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
      renderer = new PdfRenderer(fd);
    } catch (Exception e) {
      if (fd != null) try { fd.close(); } catch (Exception ignored) {}
      return false;
    }
    if (renderer.getPageCount() == 0) { renderer.close(); return false; }
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    ImageView image = new ImageView(context);
    image.setAdjustViewBounds(true);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    int height = context.getResources().getDisplayMetrics().heightPixels / 2;
    panel.addView(image, new LinearLayout.LayoutParams(-1, height));
    TextView label = new TextView(context);
    panel.addView(label);
    LinearLayout controls = new LinearLayout(context);
    Button prev = new Button(context), next = new Button(context);
    prev.setText("Previous"); next.setText("Next");
    controls.addView(prev,new LinearLayout.LayoutParams(0,-2,1));
    controls.addView(next,new LinearLayout.LayoutParams(0,-2,1));
    panel.addView(controls);
    int[] index = {0};
    Bitmap[] current = {null};
    Runnable render = () -> {
      try (PdfRenderer.Page page = renderer.openPage(index[0])) {
        float scale = Math.min(1400f / Math.max(1,page.getWidth()), 1800f / Math.max(1,page.getHeight()));
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1,Math.round(page.getWidth()*scale)),Math.max(1,Math.round(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        try { page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); }
        catch (RuntimeException | OutOfMemoryError e) { bitmap.recycle(); throw e; }
        image.setImageBitmap(bitmap);
        if (current[0] != null) current[0].recycle();
        current[0] = bitmap;
        label.setText((index[0]+1)+" / "+renderer.getPageCount());
      } catch (RuntimeException | OutOfMemoryError e) {
        image.setImageDrawable(null);
        if (current[0] != null) { current[0].recycle(); current[0] = null; }
        label.setText("Unable to render page " + (index[0] + 1));
      }
      prev.setEnabled(index[0]>0); next.setEnabled(index[0]+1<renderer.getPageCount());
    };
    prev.setOnClickListener(v -> { if(index[0]>0){index[0]--;render.run();} });
    next.setOnClickListener(v -> { if(index[0]+1<renderer.getPageCount()){index[0]++;render.run();} });
    AlertDialog dialog = new AlertDialog.Builder(context).setTitle(file.getName()).setView(panel).setPositiveButton("Close",null).create();
    dialog.setOnDismissListener(d -> { image.setImageDrawable(null); if(current[0]!=null)current[0].recycle(); renderer.close(); });
    dialog.show();
    render.run();
    return true;
  }
}
