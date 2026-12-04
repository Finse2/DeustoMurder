package ui.tutorial;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** A cylindrical paper mesh: each strip retains its own front/back texture. */
public final class PageCurlRenderer {
    private static final int STRIPS=48, W=600, H=675, SPINE=720, TOP=115;
    private final double[] x=new double[STRIPS+1], z=new double[STRIPS+1], y=new double[STRIPS+1], height=new double[STRIPS+1];
    private final int[] order=new int[STRIPS];
    private final AffineTransform transform=new AffineTransform();
    private final Rectangle2D.Double strip=new Rectangle2D.Double();

    public void paint(Graphics2D target,BufferedImage front,BufferedImage back,boolean forward,double progress) {
        if(!Double.isFinite(progress))throw new IllegalArgumentException("Invalid progress");
        if(front.getWidth()!=W||back.getWidth()!=W||front.getHeight()!=H||back.getHeight()!=H)throw new IllegalArgumentException("Invalid page dimensions");
        double t=Math.max(0,Math.min(1,progress));
        if(t==0||t==1){BufferedImage page=t==0?front:back;boolean right=(t==0)==forward;target.drawImage(page,right?SPINE:SPINE-W,TOP,null);return;}
        double theta=Math.PI*t, curl=1.38*Math.sin(theta), dir=forward?1:-1;
        double start=theta-curl*.5;
        for(int i=0;i<=STRIPS;i++){
            double u=i/(double)STRIPS,a=start+curl*u;
            double px=Math.abs(curl)<1e-8?W*u*Math.cos(theta):W*(Math.sin(a)-Math.sin(start))/curl;
            double depth=Math.abs(curl)<1e-8?W*u*Math.sin(theta):W*(Math.cos(start)-Math.cos(a))/curl;
            x[i]=SPINE+dir*px;z[i]=depth;
            y[i]=TOP-depth*.072;height[i]=H+depth*.144;
            if(i<STRIPS)order[i]=i;
        }
        for(int i=1;i<STRIPS;i++){int k=order[i],j=i-1;while(j>=0&&depth(order[j])>depth(k)){order[j+1]=order[j];j--;}order[j+1]=k;}
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Graphics2D shadow=(Graphics2D)g.create();
            try{shadow.clipRect(120,115,1200,675);float opacity=(float)(.28*Math.sin(theta));int min=(int)Math.floor(Math.min(SPINE,x[STRIPS])-30),max=(int)Math.ceil(Math.max(SPINE,x[STRIPS])+30);if(max>min){shadow.setPaint(new LinearGradientPaint(min,0,max,0,new float[]{0,.5f,1},new Color[]{new Color(35,21,14,0),new Color(35,21,14,(int)(opacity*255)),new Color(35,21,14,0)}));shadow.fillRect(min,TOP,max-min,H);}}finally{shadow.dispose();}
            for(int k:order){
                double dx=x[k+1]-x[k];if(Math.abs(dx)<.08)continue;
                boolean face=dx*dir>0;
                BufferedImage image=face?front:back;
                // The reverse uses the opposite source orientation so text is never mirrored.
                boolean sourceForward=face?forward:!forward;
                double a=k*W/(double)STRIPS,b=(k+1)*W/(double)STRIPS;
                double src0=sourceForward?a:W-a,src1=sourceForward?b:W-b;
                double sx=dx/(src1-src0), shear=(y[k+1]-y[k])/(src1-src0), sy=(height[k]+height[k+1])/(2*H);
                transform.setTransform(sx,shear,0,sy,x[k]-sx*src0,y[k]-shear*src0);
                Graphics2D leaf=(Graphics2D)g.create();
                try{
                    leaf.transform(transform);
                    double left=Math.max(0,Math.min(src0,src1)-.6),right=Math.min(W,Math.max(src0,src1)+.6);
                    strip.setRect(left,0,right-left,H);leaf.clip(strip);leaf.drawImage(image,0,0,null);
                    strip.setRect(Math.min(src0,src1),0,Math.abs(src1-src0),H);leaf.clip(strip);
                    double angle=start+curl*(k+.5)/STRIPS;
                    int shade=(int)(105*(1-Math.abs(Math.cos(angle))));
                    leaf.setColor(new Color(55,33,19,shade));leaf.fill(strip);
                    int light=(int)(34*Math.max(0,Math.sin(angle))*Math.abs(Math.cos(angle)));
                    leaf.setColor(new Color(255,235,184,light));leaf.fill(strip);
                }finally{leaf.dispose();}
            }
            g.setPaint(new GradientPaint(SPINE-12,0,new Color(29,15,10,0),SPINE,0,new Color(29,15,10,95),true));g.fillRect(SPINE-12,TOP,24,H);
        }finally{g.dispose();}
    }
    private double depth(int i){return (z[i]+z[i+1])*.5;}
}
