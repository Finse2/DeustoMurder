package ui.tutorial;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/** Cylindrical paper mesh with cached pixels and a reusable raster layer; drawing is EDT confined. */
public final class PageCurlRenderer {
    /** Strips stored as <code>int</code>. */
    private static final int STRIPS=48,W=600,H=675,SPINE=720,TOP=115;
    /** X stored as <code>double[]</code>. */
    private final double[] x=new double[STRIPS+1],z=new double[STRIPS+1],y=new double[STRIPS+1],height=new double[STRIPS+1];
    /** Order stored as <code>int[]</code>. */
    private final int[] order=new int[STRIPS];
    /** Bounds stored as <code>int[]</code>. */
    private final int[] bounds=new int[STRIPS+1];
    /** Frame w stored as <code>int</code>. */
    private static final int FRAME_W=1440,FRAME_H=900;
    /** Pixels stored as <code>Map&lt;BufferedImage, int[]&gt;</code>. */
    private final Map<BufferedImage,int[]> pixels=new IdentityHashMap<>();
    /** Frame stored as <code>BufferedImage</code>. */
    private final BufferedImage frame=new BufferedImage(FRAME_W,FRAME_H,BufferedImage.TYPE_INT_ARGB);
    /** Raster stored as <code>int[]</code>. */
    private final int[] raster=((DataBufferInt)frame.getRaster().getDataBuffer()).getData();
    /**
     * Creates a new <code>PageCurlRenderer</code>.
     */
    public PageCurlRenderer(){for(int i=0;i<=STRIPS;i++)bounds[i]=(int)Math.round(i*W/(double)STRIPS);}
    /**
     * Returns the result of the texture operation.
     *
     * @param image image (<code>BufferedImage</code>)
     * @return the resulting <code>int[]</code> value
     */
    private int[] texture(BufferedImage image){
        int[] cached=pixels.get(image);if(cached!=null)return cached;
        if(pixels.size()>=24)pixels.clear();
        int[] data=image.getRGB(0,0,W,H,null,0,W);pixels.put(image,data);return data;
    }
    /**
     * Paints the value or state handled by this method.
     *
     * @param target target (<code>Graphics2D</code>)
     * @param front front (<code>BufferedImage</code>)
     * @param back back (<code>BufferedImage</code>)
     * @param forward forward (<code>boolean</code>)
     * @param progress progress (<code>double</code>)
     */
    public void paint(Graphics2D target,BufferedImage front,BufferedImage back,boolean forward,double progress){
        if(!Double.isFinite(progress))throw new IllegalArgumentException("Invalid progress");
        if(front.getWidth()!=W||back.getWidth()!=W||front.getHeight()!=H||back.getHeight()!=H)throw new IllegalArgumentException("Invalid page dimensions");
        double t=Math.max(0,Math.min(1,progress));
        if(t==0||t==1){BufferedImage page=t==0?front:back;boolean right=(t==0)==forward;target.drawImage(page,right?SPINE:SPINE-W,TOP,null);return;}
        double theta=Math.PI*t,curl=1.38*Math.sin(theta),dir=forward?1:-1,start=theta-curl*.5;
        double sinStart=Math.sin(start),cosStart=Math.cos(start);
        for(int i=0;i<=STRIPS;i++){
            double u=bounds[i]/(double)W,a=start+curl*u;
            double px=Math.abs(curl)<1e-8?W*u*Math.cos(theta):W*(Math.sin(a)-sinStart)/curl;
            double depth=Math.abs(curl)<1e-8?W*u*Math.sin(theta):W*(cosStart-Math.cos(a))/curl;
            x[i]=SPINE+dir*px;z[i]=depth;y[i]=TOP-depth*.072;height[i]=H+depth*.144;
            if(i<STRIPS)order[i]=i;
        }
        for(int i=1;i<STRIPS;i++){int k=order[i],j=i-1;while(j>=0&&depth(order[j])>depth(k)){order[j+1]=order[j];j--;}order[j+1]=k;}
        int[] frontPixels=texture(front),backPixels=texture(back);
        Arrays.fill(raster,0);
        // Rasterize the same 48-strip mesh directly into a reusable transparent layer.
        // No per-strip transformed graphics, antialiased clipping or temporary images.
        for(int k:order){
            double dx=x[k+1]-x[k];if(Math.abs(dx)<.08)continue;
            boolean face=dx*dir>0,sourceForward=face?forward:!forward;
            int[] source=face?frontPixels:backPixels;
            double sy=(height[k]+height[k+1])/(2*H),angle=start+curl*(bounds[k]+bounds[k+1])/(2.0*W);
            int shade=(int)(105*(1-Math.abs(Math.cos(angle)))),light=(int)(34*Math.max(0,Math.sin(angle))*Math.abs(Math.cos(angle)));
            double dark=(255-shade)/255.0,bright=(255-light)/255.0;
            int factor=(int)Math.round(256*dark*bright);
            int red=(int)Math.round(256*(55*(1-dark)*bright+255*(1-bright)));
            int green=(int)Math.round(256*(33*(1-dark)*bright+235*(1-bright)));
            int blue=(int)Math.round(256*(19*(1-dark)*bright+184*(1-bright)));
            int left=Math.max(0,(int)Math.ceil(Math.min(x[k],x[k+1])-.5)),right=Math.min(FRAME_W,(int)Math.ceil(Math.max(x[k],x[k+1])-.5));
            double span=bounds[k+1]-bounds[k];
            int step=(int)Math.round(65536/sy);
            for(int col=left;col<right;col++){
                double u=(col+.5-x[k])/dx;
                double sourceX=bounds[k]+u*span;if(!sourceForward)sourceX=W-sourceX;
                int sx=Math.max(0,Math.min(W-1,(int)sourceX));
                double top=y[k]+(y[k+1]-y[k])*u;
                int first=Math.max(0,(int)Math.ceil(top-.5)),last=Math.min(FRAME_H,(int)Math.ceil(top+H*sy-.5));
                int v=(int)((first+.5-top)/sy*65536);
                for(int row=first,index=first*FRAME_W+col;row<last;row++,index+=FRAME_W,v+=step){
                    int srcY=Math.min(H-1,Math.max(0,v>>>16));
                    int rgb=source[srcY*W+sx];
                    int r=(((rgb>>>16)&255)*factor+red)>>>8,gr=(((rgb>>>8)&255)*factor+green)>>>8,b=( (rgb&255)*factor+blue)>>>8;
                    raster[index]=0xff000000|(Math.min(r,255)<<16)|(Math.min(gr,255)<<8)|Math.min(b,255);
                }
            }
        }
        Graphics2D g=(Graphics2D)target.create();
        try{
            int min=Math.max(120,(int)Math.floor(Math.min(SPINE,x[STRIPS])-30)),max=Math.min(1320,(int)Math.ceil(Math.max(SPINE,x[STRIPS])+30));
            if(max>min){g.setPaint(new LinearGradientPaint(min,0,max,0,new float[]{0,.5f,1},new Color[]{new Color(35,21,14,0),new Color(35,21,14,(int)(71*Math.sin(theta))),new Color(35,21,14,0)}));g.fillRect(min,TOP,max-min,H);}
            g.drawImage(frame,0,0,null);
            g.setPaint(new GradientPaint(SPINE-12,0,new Color(29,15,10,0),SPINE,0,new Color(29,15,10,95),true));g.fillRect(SPINE-12,TOP,24,H);
        }finally{g.dispose();}
    }
    /**
     * Returns the result of the depth operation.
     *
     * @param i i (<code>int</code>)
     * @return the resulting <code>double</code> value
     */
    private double depth(int i){return (z[i]+z[i+1])*.5;}
}
