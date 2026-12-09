package org.thunderdog.challegram.ui;

import android.content.Context;
import android.app.AlertDialog;
import android.media.*;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.util.concurrent.TimeUnit;

/** Local audio editor. No network or microphone permissions required. */
final class MarupXVoiceTools {
  interface Send { void accept(File file, int duration); }
  private static final long LIMIT = 60L * 1024 * 1024;
  static void open(Context context, Uri uri, Send send) {
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    int pad = (int)(16 * context.getResources().getDisplayMetrics().density);
    panel.setPadding(pad,pad,pad,pad);
    Spinner effect = new Spinner(context);
    effect.setAdapter(new ArrayAdapter<String>(context, android.R.layout.simple_spinner_dropdown_item,
      new String[]{"Original","Deep voice","Chipmunk","Robot"}));
    panel.addView(effect);
    EditText start = new EditText(context), end = new EditText(context);
    start.setHint("Start (seconds)"); end.setHint("End (seconds, blank = full)");
    start.setInputType(8194); end.setInputType(8194); panel.addView(start); panel.addView(end);
    Button preview = new Button(context); preview.setText("Render and preview"); panel.addView(preview);
    Button stop = new Button(context); stop.setText("Stop preview"); panel.addView(stop);
    TextView status = new TextView(context); panel.addView(status);
    final MediaPlayer[] player = {null};
    final File[] rendered = {null};
    final int[] duration = {0};
    final boolean[] closed = {false}, busy = {false};
    final Thread[] worker = {null};
    Runnable release = () -> { if(player[0]!=null){player[0].release();player[0]=null;} };
    AlertDialog dialog = new AlertDialog.Builder(context).setTitle("MarupX Audio Tools")
      .setView(panel).setNegativeButton("Cancel",null).setPositiveButton("Send voice",null).create();
    dialog.setOnDismissListener(d -> {closed[0]=true;if(worker[0]!=null)worker[0].interrupt();release.run();if(rendered[0]!=null)rendered[0].delete();});
    stop.setOnClickListener(v -> release.run());
    dialog.show();
    Button submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
    Runnable render = () -> {
      if(busy[0])return;
      final double from,to;
      try {from=start.length()==0?0:Double.parseDouble(start.getText().toString());
        to=end.length()==0?Double.POSITIVE_INFINITY:Double.parseDouble(end.getText().toString());
        if(Double.isNaN(from)||Double.isInfinite(from)||Double.isNaN(to)||from<0||to<=from)throw new IllegalArgumentException();
      }catch(Exception e){status.setText("Invalid trim range");return;}
      int mode=effect.getSelectedItemPosition();
      busy[0]=true;preview.setEnabled(false);submit.setEnabled(false);effect.setEnabled(false);start.setEnabled(false);end.setEnabled(false);stop.setEnabled(false);release.run();
      if(rendered[0]!=null){rendered[0].delete();rendered[0]=null;}
      status.setText("Processing locally...");
      worker[0] = new Thread(() -> {
        File result=null;
        try {
          Result value=convert(context,uri,from,to,mode);
          result=value.file;
          new Handler(Looper.getMainLooper()).post(() -> {
            busy[0]=false;worker[0]=null;if(closed[0]){value.file.delete();return;}
            effect.setEnabled(true);start.setEnabled(true);end.setEnabled(true);stop.setEnabled(true);
            rendered[0]=value.file;duration[0]=value.seconds;preview.setEnabled(true);submit.setEnabled(true);
            status.setText("Ready: "+value.seconds+" seconds");
            try {player[0]=new MediaPlayer();player[0].setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
              player[0].setDataSource(value.file.getAbsolutePath());player[0].setOnPreparedListener(p -> {if(player[0]==p&&!closed[0])p.start();});player[0].setOnErrorListener((p,what,extra) -> {if(player[0]==p){release.run();status.setText("Preview playback failed");}return true;});player[0].prepareAsync();
            }catch(Exception e){release.run();status.setText("Preview unavailable; rendered file ready");}
          });
        }catch(Exception | OutOfMemoryError e){if(result!=null)result.delete();new Handler(Looper.getMainLooper()).post(() -> {busy[0]=false;worker[0]=null;if(!closed[0]){effect.setEnabled(true);start.setEnabled(true);end.setEnabled(true);stop.setEnabled(true);preview.setEnabled(true);status.setText("Audio error: "+e.getMessage());}});}
      },"MarupXVoice");
      worker[0].start();
    };
    Runnable invalidate = () -> {
      if(busy[0] || rendered[0]==null)return;
      release.run();rendered[0].delete();rendered[0]=null;submit.setEnabled(false);
      status.setText("Settings changed. Render again.");
    };
    android.text.TextWatcher watcher = new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s,int start,int count,int after){}
      public void onTextChanged(CharSequence s,int start,int before,int count){invalidate.run();}
      public void afterTextChanged(android.text.Editable e){}
    };
    start.addTextChangedListener(watcher);end.addTextChangedListener(watcher);
    effect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
      public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View view,int position,long id){invalidate.run();}
      public void onNothingSelected(android.widget.AdapterView<?> parent){}
    });
    preview.setOnClickListener(v -> render.run());
    submit.setEnabled(false);
    submit.setOnClickListener(v -> {if(rendered[0]==null||busy[0])return;File file=rendered[0];rendered[0]=null;dialog.dismiss();try {send.accept(file,duration[0]);} catch (RuntimeException e) {file.delete();Toast.makeText(context,"Unable to send voice message",Toast.LENGTH_LONG).show();}});
  }
  private static final class PcmBuffer extends ByteArrayOutputStream {
    ByteBuffer buffer(){return ByteBuffer.wrap(buf,0,count).slice().order(ByteOrder.LITTLE_ENDIAN);}
  }
  private static final class Result {final File file;final int seconds;Result(File f,int s){file=f;seconds=s;}}
  private static Result convert(Context context,Uri uri,double from,double to,int mode)throws Exception{
    MediaExtractor ex=new MediaExtractor();MediaCodec dec=null,enc=null;MediaMuxer mux=null;File file=null;
    boolean success=false, muxStarted=false;
    try{
      ex.setDataSource(context,uri,null);MediaFormat fmt=null;
      for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){fmt=f;ex.selectTrack(i);break;}}
      if(fmt==null)throw new IOException("No audio track");
      dec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));dec.configure(fmt,null,null,0);dec.start();
      PcmBuffer pcm=new PcmBuffer();MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
      boolean inputEnd=false,outputEnd=false;int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
      long deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(3);
      while(!outputEnd){
        if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new IOException("Decode timeout");
        if(!inputEnd){int i=dec.dequeueInputBuffer(10000);if(i>=0){ByteBuffer b=dec.getInputBuffer(i);b.clear();int n=ex.readSampleData(b,0);if(n<0){dec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{dec.queueInputBuffer(i,0,n,ex.getSampleTime(),0);ex.advance();}}}
        int o=dec.dequeueOutputBuffer(info,10000);
        if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=dec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);if(f.containsKey("pcm-encoding")&&f.getInteger("pcm-encoding")!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Unsupported PCM format");}
        else if(o>=0){ByteBuffer b=dec.getOutputBuffer(o);if(info.size>0){if(b==null||info.offset<0||info.size>b.capacity()-info.offset)throw new IOException("Invalid decoder output");if((long)pcm.size()+info.size>LIMIT)throw new IOException("Audio too long");byte[] bytes=new byte[info.size];b.position(info.offset);b.limit(info.offset+info.size);b.get(bytes);pcm.write(bytes);}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;dec.releaseOutputBuffer(o,false);}
      }
      if(rate<8000||rate>192000||channels<1||channels>8)throw new IOException("Unsupported audio layout");
      dec.release();dec=null;
      ByteBuffer samples=pcm.buffer();
      int frames=samples.remaining()/(2*channels),first=(int)Math.min(frames,from*rate),last=(int)Math.min(frames,to*rate);
      if(last<=first)throw new IOException("Empty trim");
      double speed=mode==1?0.78:mode==2?1.32:1;
      int count=(int)((last-first)/speed);if(count<1||count*2L>LIMIT)throw new IOException("Output too long");
      byte[] mono=new byte[count*2];ByteBuffer dst=ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN);
      for(int i=0;i<count;i++){if((i&4095)==0&&Thread.currentThread().isInterrupted())throw new IOException("Cancelled");int frame=Math.min(last-1,first+(int)(i*speed));int sum=0;for(int ch=0;ch<channels;ch++)sum+=samples.getShort((frame*channels+ch)*2);double val=sum/(double)channels;if(mode==3)val*=Math.sin(2*Math.PI*85*i/rate);dst.putShort((short)Math.max(-32768,Math.min(32767,val)));}
      MediaFormat target=MediaFormat.createAudioFormat("audio/mp4a-latm",rate,1);target.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);target.setInteger(MediaFormat.KEY_BIT_RATE,64000);
      enc=MediaCodec.createEncoderByType("audio/mp4a-latm");enc.configure(target,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);enc.start();
      file=File.createTempFile("marupx_voice_",".m4a",context.getCacheDir());mux=new MediaMuxer(file.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
      int pos=0,track=-1;inputEnd=false;outputEnd=false;deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(3);
      while(!outputEnd){
        if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new IOException("Encode timeout");
        if(!inputEnd){int i=enc.dequeueInputBuffer(10000);if(i>=0){ByteBuffer b=enc.getInputBuffer(i);b.clear();int n=Math.min(b.remaining()&~1,mono.length-pos);if(n==0&&pos<mono.length)throw new IOException("Encoder input buffer too small");long pts=pos/2L*1000000L/rate;if(n>0){b.put(mono,pos,n);enc.queueInputBuffer(i,0,n,pts,0);pos+=n;}else{enc.queueInputBuffer(i,0,0,pts,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}}}
        int o=enc.dequeueOutputBuffer(info,10000);if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(enc.getOutputFormat());mux.start();muxStarted=true;}
        else if(o>=0){if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){if(!muxStarted)throw new IOException("Encoder format unavailable");ByteBuffer b=enc.getOutputBuffer(o);b.position(info.offset);b.limit(info.offset+info.size);mux.writeSampleData(track,b,info);}outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;enc.releaseOutputBuffer(o,false);}
      }
      if(!muxStarted||pos!=mono.length)throw new IOException("Incomplete encoding");mux.stop();muxStarted=false;success=true;return new Result(file,Math.max(1,(int)Math.ceil(count/(double)rate)));
    }finally{ex.release();if(dec!=null)try{dec.release();}catch(Exception ignored){}if(enc!=null)try{enc.release();}catch(Exception ignored){}if(mux!=null)try{mux.release();}catch(Exception ignored){}if(!success&&file!=null)file.delete();}
  }
}
