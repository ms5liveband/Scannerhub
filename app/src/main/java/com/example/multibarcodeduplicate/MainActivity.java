package com.example.multibarcodeduplicate;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import android.widget.FrameLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.*;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
 private static final int REQ=10;
 private PreviewView preview; private TextView status; private LinearLayout results; private Button scan;
 private ExecutorService executor; private BarcodeScanner scanner; private volatile boolean scanning=false;
 private final Handler captureHandler=new Handler(Looper.getMainLooper());
 private final Handler previewFlashHandler=new Handler(Looper.getMainLooper());
 private View previewFlash; private Runnable clearPreviewFlash;
 private Runnable finishCapture; private boolean duplicateAlertShown;
 private final Map<String,Integer> counts=new LinkedHashMap<>();
 private final Map<String,Integer> current=new HashMap<>();

 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
  FrameLayout previewContainer=new FrameLayout(this);
  preview=new PreviewView(this); previewContainer.addView(preview,new FrameLayout.LayoutParams(-1,-1));
  previewFlash=new View(this); previewFlash.setClickable(false); previewFlash.setVisibility(View.GONE);
  previewContainer.addView(previewFlash,new FrameLayout.LayoutParams(-1,-1));
  root.addView(previewContainer,new LinearLayout.LayoutParams(-1,0,1));
  status=new TextView(this); status.setText("Ready. Press SCAN."); status.setTextSize(16); status.setPadding(16,10,16,10); root.addView(status);
  LinearLayout controls=new LinearLayout(this);
  scan=new Button(this); scan.setText("SCAN"); scan.setOnClickListener(v->startCapture());
  Button clear=new Button(this); clear.setText("CLEAR"); clear.setOnClickListener(v->{counts.clear();render();});
  Button copy=new Button(this); copy.setText("COPY"); copy.setOnClickListener(v->copyResults());
  controls.addView(scan,new LinearLayout.LayoutParams(0,-2,1)); controls.addView(clear,new LinearLayout.LayoutParams(0,-2,1)); controls.addView(copy,new LinearLayout.LayoutParams(0,-2,1)); root.addView(controls);
  ScrollView sv=new ScrollView(this); results=new LinearLayout(this); results.setOrientation(LinearLayout.VERTICAL); sv.addView(results); root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  setContentView(root);
  executor=Executors.newSingleThreadExecutor();
  scanner=BarcodeScanning.getClient(new BarcodeScannerOptions.Builder().setBarcodeFormats(
   Barcode.FORMAT_CODE_128,Barcode.FORMAT_CODE_39,Barcode.FORMAT_CODE_93,Barcode.FORMAT_CODABAR,
   Barcode.FORMAT_DATA_MATRIX,Barcode.FORMAT_EAN_13,Barcode.FORMAT_EAN_8,Barcode.FORMAT_ITF,
   Barcode.FORMAT_QR_CODE,Barcode.FORMAT_UPC_A,Barcode.FORMAT_UPC_E,Barcode.FORMAT_PDF417,Barcode.FORMAT_AZTEC).build());
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startCamera();
  else ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.CAMERA},REQ);
 }
 private void startCamera(){
  ListenableFuture<ProcessCameraProvider> f=ProcessCameraProvider.getInstance(this);
  f.addListener(()->{try{
   ProcessCameraProvider p=f.get(); Preview pr=new Preview.Builder().build(); pr.setSurfaceProvider(preview.getSurfaceProvider());
   ImageAnalysis a=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
   a.setAnalyzer(executor,ip->{ if(ip.getImage()==null||!scanning){ip.close();return;}
    InputImage im=InputImage.fromMediaImage(ip.getImage(),ip.getImageInfo().getRotationDegrees());
    scanner.process(im).addOnSuccessListener(this,bs->{
     if(!scanning||duplicateAlertShown)return;
     Map<String,Integer> frameCounts=new HashMap<>();
     for(Barcode b:bs){String v=b.getRawValue(); if(v==null)continue; v=v.trim(); if(!v.startsWith("F03"))continue;
      frameCounts.put(v,frameCounts.getOrDefault(v,0)+1);
     }
     boolean changed=false;
     String duplicateValue=null;
     boolean sawDifferentValue;
     boolean sawRepeatedValue=false;
     synchronized(current){sawDifferentValue=false;
      if(!current.isEmpty())for(String value:frameCounts.keySet()){
       if(!current.containsKey(value)){sawDifferentValue=true;break;}
      }
      if(frameCounts.size()>1)sawDifferentValue=true;
      for(Map.Entry<String,Integer> e:frameCounts.entrySet()){
       int previous=current.getOrDefault(e.getKey(),0);
       if(e.getValue()>1||(previous>0&&e.getValue()>previous)){sawRepeatedValue=true;break;}
      }
     }
     synchronized(current){for(Map.Entry<String,Integer> e:frameCounts.entrySet()){
      int previous=current.getOrDefault(e.getKey(),0);
      if(e.getValue()>previous){
       int additional=e.getValue()-previous;
       current.put(e.getKey(),e.getValue());
       synchronized(counts){counts.put(e.getKey(),counts.getOrDefault(e.getKey(),0)+additional);}
       changed=true;
       if(e.getValue()>1&&!duplicateAlertShown){duplicateAlertShown=true;duplicateValue=e.getKey();}
      }
     }}
     if(changed)runOnUiThread(this::render);
     if(sawDifferentValue)runOnUiThread(()->flashPreview(Color.RED));
     else if(sawRepeatedValue)runOnUiThread(()->flashPreview(Color.GREEN));
     if(duplicateValue!=null)showDuplicateAlert(duplicateValue);
    }).addOnCompleteListener(t->ip.close());
   });
   p.unbindAll(); p.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,pr,a);
  }catch(Exception e){runOnUiThread(()->status.setText("Camera error: "+e.getMessage()));}},ContextCompat.getMainExecutor(this));
 }
 private void startCapture(){
  synchronized(current){current.clear();}
  duplicateAlertShown=false;
  scanning=true; scan.setEnabled(false); scan.setText("SCANNING..."); status.setText("Scanning multiple barcodes... hold steady.");
  finishCapture=()->{scanning=false;finishCapture=null;scan.setEnabled(true);scan.setText("SCAN");render();Toast.makeText(this,"Scan complete",Toast.LENGTH_SHORT).show();};
  captureHandler.postDelayed(finishCapture,2500);
 }
 private void showDuplicateAlert(String value){
  new AlertDialog.Builder(this)
   .setTitle("Duplicate barcode detected")
   .setMessage("Barcode \""+value+"\" was detected more than once.")
   .setPositiveButton("Alert Pass",(dialog,which)->stopCapture())
   .setCancelable(false)
   .show();
 }
 private void stopCapture(){
  scanning=false;
  if(finishCapture!=null){captureHandler.removeCallbacks(finishCapture);finishCapture=null;}
  scan.setEnabled(true);scan.setText("SCAN");
  render();
  status.setText("Scan stopped. Results kept.");
 }
 private void flashPreview(int color){
  if(clearPreviewFlash!=null)previewFlashHandler.removeCallbacks(clearPreviewFlash);
  previewFlash.setBackgroundColor(Color.argb(150,Color.red(color),Color.green(color),Color.blue(color)));
  previewFlash.setVisibility(View.VISIBLE);
  clearPreviewFlash=()->{previewFlash.setVisibility(View.GONE);clearPreviewFlash=null;};
  previewFlashHandler.postDelayed(clearPreviewFlash,250);
 }
 private void render(){
  results.removeAllViews(); int total=0,dups=0;
  synchronized(counts){for(Map.Entry<String,Integer> e:counts.entrySet()){int q=e.getValue();total+=q;if(q>1)dups++;
   LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(16,12,16,12);
   TextView v=new TextView(this);v.setText(e.getKey());v.setTextSize(17);v.setTextColor(Color.BLACK);
   TextView qv=new TextView(this);qv.setText(q>1?"x"+q+"  DUPLICATE":"x1  UNIQUE");qv.setTextSize(16);qv.setTextColor(q>1?Color.RED:Color.DKGRAY);
   row.addView(v,new LinearLayout.LayoutParams(0,-2,1));row.addView(qv);results.addView(row);}}
  status.setText("Total: "+total+"   Unique: "+counts.size()+"   Duplicate values: "+dups);
 }
 private void copyResults(){StringBuilder s=new StringBuilder("Barcode,Quantity,Status\n");synchronized(counts){for(Map.Entry<String,Integer>e:counts.entrySet())s.append(e.getKey()).append(",").append(e.getValue()).append(",").append(e.getValue()>1?"DUPLICATE":"UNIQUE").append("\n");}
  ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("Barcode Results",s.toString()));Toast.makeText(this,"Results copied",Toast.LENGTH_SHORT).show();}
 @Override public void onRequestPermissionsResult(int r,@NonNull String[]p,@NonNull int[]g){super.onRequestPermissionsResult(r,p,g);if(r==REQ&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startCamera();else status.setText("Camera permission is required.");}
 @Override protected void onDestroy(){super.onDestroy();captureHandler.removeCallbacksAndMessages(null);previewFlashHandler.removeCallbacksAndMessages(null);if(executor!=null)executor.shutdown();if(scanner!=null)scanner.close();}
}