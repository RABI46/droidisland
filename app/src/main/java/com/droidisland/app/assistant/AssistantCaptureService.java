package com.droidisland.app.assistant;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/** A visible, one-shot capture. No persistence or network access. */
public final class AssistantCaptureService extends Service {
    static final String START="com.droidisland.app.assistant.CAPTURE", STOP="com.droidisland.app.assistant.CANCEL";
    static final String DATA="projection_data", CODE="projection_code";
    private static final String CHANNEL="assistant_capture";
    private static final int CAPTURE_NOTIFICATION=17201, READY_NOTIFICATION=17202;
    private static byte[] pending;
    private static long expires;
    private static String outcome="";
    private static boolean active;
    static synchronized boolean isActive(){return active;}
    static synchronized void clearPending(){if(pending!=null)java.util.Arrays.fill(pending,(byte)0);pending=null;expires=0;outcome="";}
    static synchronized byte[] takeImage(){
        byte[] value=SystemClock.elapsedRealtime()<expires?pending:null;if(value==null&&pending!=null)java.util.Arrays.fill(pending,(byte)0);pending=null;expires=0;return value;
    }
    static synchronized String takeOutcome(){String v=outcome;outcome="";return v;}
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private boolean finished;
    private long readyAt;
    private final Runnable timeout=()->finishCapture(null,"Capture interrompue : aucun écran reçu.");
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){
        @Override public void onStop(){finishCapture(null,"Partage de l’écran arrêté.");}
    };
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||STOP.equals(intent.getAction())){finishCapture(null,"Capture annulée.");return START_NOT_STICKY;}
        if(!START.equals(intent.getAction())||finished){stopSelf();return START_NOT_STICKY;}
        if(isActive())return START_NOT_STICKY;
        try {
            Intent data=Build.VERSION.SDK_INT>=33?intent.getParcelableExtra(DATA,Intent.class):intent.getParcelableExtra(DATA);
            if(!AssistantPolicy.canCapture(intent.getIntExtra(CODE,0)==Activity.RESULT_OK&&data!=null,false)){
                finishCapture(null,"Partage non autorisé.");return START_NOT_STICKY;
            }
            synchronized(AssistantCaptureService.class){active=true;clearPending();}
            AssistantBridge.setCaptureBusy(true);
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Capture Assistant",NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop=PendingIntent.getService(this,17201,new Intent(this,AssistantCaptureService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent open=openAssistant();
            Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Assistant : capture d’écran").setContentText("Capture unique, aucune transmission. Arrêt possible.")
                .setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,"Arrêter",stop).build()).build();
            startForeground(CAPTURE_NOTIFICATION,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            MediaProjectionManager manager=getSystemService(MediaProjectionManager.class);
            projection=manager.getMediaProjection(Activity.RESULT_OK,data);
            if(projection==null)throw new IllegalStateException("Projection absente");
            projection.registerCallback(callback,handler);
            DisplayMetrics metrics=new DisplayMetrics();
            getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(metrics);
            float scale=Math.min(1f,1600f/Math.max(metrics.widthPixels,metrics.heightPixels));
            int width=Math.max(2,Math.round(metrics.widthPixels*scale)),height=Math.max(2,Math.round(metrics.heightPixels*scale));
            reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2);
            readyAt=SystemClock.elapsedRealtime()+1800;
            reader.setOnImageAvailableListener(r->onFrame(r,width,height),handler);
            display=projection.createVirtualDisplay("DroidIsland Assistant",width,height,metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
            handler.postDelayed(timeout,12000);
        } catch(Exception e){finishCapture(null,"Android n’a pas autorisé la capture.");}
        return START_NOT_STICKY;
    }
    private void onFrame(ImageReader r,int width,int height){
        try(Image frame=r.acquireLatestImage()){
            if(frame==null||finished||SystemClock.elapsedRealtime()<readyAt)return;
            Image.Plane plane=frame.getPlanes()[0];ByteBuffer bytes=plane.getBuffer();
            int pixelStride=plane.getPixelStride(),rowStride=plane.getRowStride();
            if(pixelStride!=4||rowStride<width*4)throw new IllegalStateException("Format non pris en charge");
            int base=bytes.position();
            if((long)base+(long)(height-1)*rowStride+(long)width*4>bytes.limit())throw new IllegalStateException("Frame incomplete");
            int[] pixels=new int[width*height];
            for(int y=0;y<height;y++) {
                int offset=base+y*rowStride;
                for(int x=0;x<width;x++) {
                    int i=offset+x*4;
                    pixels[y*width+x]=((bytes.get(i+3)&255)<<24)|((bytes.get(i)&255)<<16)|((bytes.get(i+1)&255)<<8)|(bytes.get(i+2)&255);
                }
            }
            Bitmap cropped=Bitmap.createBitmap(pixels,width,height,Bitmap.Config.ARGB_8888);
            try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
                cropped.compress(Bitmap.CompressFormat.JPEG,75,out);
                byte[] image=out.toByteArray();
                finishCapture(image.length<=AssistantPolicy.MAX_IMAGE_BYTES?image:null,image.length<=AssistantPolicy.MAX_IMAGE_BYTES?"Capture prête. Vérifie l’image avant de la transmettre.":"Image trop volumineuse.");
            }finally{cropped.recycle();java.util.Arrays.fill(pixels,0);}
        }catch(Exception e){finishCapture(null,"Capture indisponible.");}
    }
    private PendingIntent openAssistant(){
        Intent i=new Intent(this,AssistantActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(this,17202,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private void finishCapture(byte[] image,String status){
        if(finished)return;finished=true;AssistantBridge.setCaptureBusy(false);handler.removeCallbacksAndMessages(null);
        synchronized(AssistantCaptureService.class){active=false;pending=image;expires=image==null?0:SystemClock.elapsedRealtime()+120000;outcome=status;}
        closeProjection();
        stopForeground(STOP_FOREGROUND_REMOVE);
        if(image!=null){
            new Handler(Looper.getMainLooper()).postDelayed(()->{
                synchronized(AssistantCaptureService.class) {
                    if(pending==image){clearPending();outcome="Capture expirée."; }
                }
            },120000);
            try {getSystemService(NotificationManager.class).notify(READY_NOTIFICATION,new Notification.Builder(this,CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("Capture prête")
                .setContentText("Ouvre l’assistant pour vérifier l’image.").setContentIntent(openAssistant()).setAutoCancel(true).build());}catch(Exception ignored){}
        }
        stopSelf();
    }
    private void closeProjection(){
        if(reader!=null){try{reader.setOnImageAvailableListener(null,null);}catch(Exception ignored){}}
        if(display!=null){try{display.release();}catch(Exception ignored){}display=null;}
        if(reader!=null){try{reader.close();}catch(Exception ignored){}reader=null;}
        if(projection!=null){try{projection.unregisterCallback(callback);projection.stop();}catch(Exception ignored){}projection=null;}
    }
    @Override public void onDestroy(){
        if(!finished){synchronized(AssistantCaptureService.class){active=false;clearPending();outcome="Capture arrêtée.";}}
        finished=true;AssistantBridge.setCaptureBusy(false);handler.removeCallbacksAndMessages(null);closeProjection();super.onDestroy();
    }
}
