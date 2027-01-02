// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.tensorflow.lite.Interpreter;

/** PrintGuard "Light" weights (AGPL-3.0-only, see assets/licenses) on LiteRT. Runs on this device; no network. */
final class FailureDetector {
    static final String MODEL="model/printguard-light.tflite";
    private static final int N=256;
    private static final float[] MEAN={.485f,.456f,.406f},STD={.229f,.224f,.225f};
    private final Interpreter net;
    private final ByteBuffer in=ByteBuffer.allocateDirect(3*N*N*4).order(ByteOrder.nativeOrder());
    private final ByteBuffer out=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder());
    private final int[] pixels=new int[N*N];
    private final Bitmap half=Bitmap.createBitmap(2*N,2*N,Bitmap.Config.ARGB_8888),small=Bitmap.createBitmap(N,N,Bitmap.Config.ARGB_8888);
    private final Paint smooth=new Paint(Paint.FILTER_BITMAP_FLAG);

    FailureDetector(InputStream model)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(11_000_000);
        byte[] chunk=new byte[65536];int n;while((n=model.read(chunk))!=-1)bytes.write(chunk,0,n);
        ByteBuffer weights=ByteBuffer.allocateDirect(bytes.size()).order(ByteOrder.nativeOrder());
        weights.put(bytes.toByteArray());weights.rewind();
        net=new Interpreter(weights,new Interpreter.Options().setNumThreads(2));
    }
    /** Left or top edge of each square that together cover the picture, overlapping at least 20 %. */
    static int[] squares(int width,int height){
        int side=Math.min(width,height),length=Math.max(width,height);
        int count=side==length?1:(int)Math.ceil((length/(double)side-.2)/.8-1e-9);
        int[] start=new int[Math.max(1,count)];
        for(int i=1;i<start.length;i++)start[i]=(int)((long)(length-side)*i/(start.length-1));
        return start;
    }
    /** Rounding can push a certain failure slightly over 1: that is a 1, not an unusable answer. */
    static double probability(float raw){return raw>=-.01f&&raw<=1.01f?Math.max(0,Math.min(1,raw)):Double.NaN;}
    /** Highest risk of the picture, 0 to 1; NaN when it cannot be judged. */
    double risk(Bitmap image){
        int w=image.getWidth(),h=image.getHeight(),side=Math.min(w,h);
        if(side<128||Math.max(w,h)>4*side)return Double.NaN;
        double best=0;int trim=side*37/(2*293); // the model was trained on the central 256 of 293 pixels
        for(int start:squares(w,h)){
            int x=w>h?start:0,y=h>w?start:0;
            new Canvas(half).drawBitmap(image,new Rect(x+trim,y+trim,x+side-trim,y+side-trim),new Rect(0,0,2*N,2*N),smooth);
            new Canvas(small).drawBitmap(half,null,new Rect(0,0,N,N),smooth);
            double r=probability(score());
            if(Double.isNaN(r))return r;
            best=Math.max(best,r);
        }
        return best;
    }
    private float score(){
        small.getPixels(pixels,0,N,0,0,N,N);in.rewind();
        for(int c=0;c<3;c++)for(int p:pixels)in.putFloat(((p>>(16-8*c)&255)/255f-MEAN[c])/STD[c]);
        in.rewind();out.rewind();net.run(in,out);
        return out.getFloat(0);
    }
    void close(){net.close();half.recycle();small.recycle();}
}
