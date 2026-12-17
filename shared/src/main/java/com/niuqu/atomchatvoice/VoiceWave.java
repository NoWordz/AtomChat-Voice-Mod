package com.niuqu.atomchatvoice;

import io.github.humbleui.skija.*;
import io.github.humbleui.types.Rect;

final class VoiceWave {
    private static final Typeface FACE=face();
    private static Typeface face(){
        for(String name:new String[]{"Arial","Segoe UI","Helvetica","DejaVu Sans","Noto Sans",null}){
            Typeface face=FontMgr.getDefault().matchFamilyStyle(name,FontStyle.NORMAL);
            if(face!=null)return face;
        }
        return FontMgr.getDefault().matchFamilyStyleCharacter(null,FontStyle.NORMAL,null,48);
    }
    private static final Path PLAY=Path.makeFromSVGString("M5 3 L21 12 L5 21 Z");
    private static final Path PAUSE=Path.makeFromSVGString("M5 3 H10 V21 H5 Z M14 3 H19 V21 H14 Z");
    static void draw(Canvas canvas,float x,float y,float w,float h,int color,byte[] levels,float offsetBars,
                     String label,boolean recording,boolean running,float progress){
        paint(canvas,x,y,w,h,color,levels,offsetBars,label,recording,running,progress,!recording);
    }
    static void banner(Canvas canvas,float x,float y,float w,float h,int color,byte[] levels,String duration){
        paint(canvas,x,y,w,h,color,levels,0,duration,false,false,-1,false);
    }
    private static void paint(Canvas canvas,float x,float y,float w,float h,int color,byte[] levels,float offsetBars,
                              String label,boolean recording,boolean running,float progress,boolean controls){
        if(w<=0 || h<=0)return;
        float cy=y+h/2, icon=Math.min(w*.2f,h*.73f);
        int save=canvas.save();
        try(Paint p=new Paint().setColor(color).setAntiAlias(true);
            Font font=new Font(FACE,Math.min(h*.50f,w/(label.length()*2f)))){
            canvas.clipRect(Rect.makeXYWH(x,y,w,h));
            if(controls){
                canvas.save();
                canvas.translate(x,cy-icon/2);
                canvas.scale(icon/24,icon/24);
                canvas.drawPath(running?PAUSE:PLAY,p);
                canvas.restore();
                x+=icon*1.12f;w-=icon*1.12f;
            }
            float labelW=font.measureTextWidth(label);
            var metrics=font.getMetrics();
            canvas.drawString(label,x+w-labelW,cy-(metrics.getAscent()+metrics.getDescent())/2,font,p);
            w-=labelW+icon*.32f;
            if(w<=0)return;
            int n=Math.max(1,Math.min(Codec.BINS,(int)(w/4.25f)));
            float step=w/n;
            int muted=(color&0xffffff)|(Math.round((color>>>24)*.4f)<<24);
            p.setMode(PaintMode.STROKE).setStrokeCap(PaintStrokeCap.ROUND).setStrokeWidth(Math.min(2f,step*.5f));
            canvas.clipRect(Rect.makeXYWH(x,y,w,h));
            if(progress>=0){
                float edge=x+w*progress;
                float feather=Math.min(step,Math.min(edge-x,x+w-edge));
                if(feather<=0)p.setColor(progress<=0?muted:color);
                else try(Shader shader=Shader.makeLinearGradient(edge-feather,cy,edge+feather,cy,new int[]{color,muted})){
                    p.setColor(0xffffffff).setShader(shader);
                }
            }
            for(int i=0;i<(recording?levels.length:n);i++){
                float cx=recording?x+w+(i-levels.length+.5f+offsetBars)*step:x+(i+.5f)*step;
                if(cx<x-1 || cx>x+w+1)continue;
                int from=recording?i:i*levels.length/n,to=recording?i+1:Math.max(from+1,(i+1)*levels.length/n);
                int value=0;
                for(int k=from;k<to;k++)value=Math.max(value,levels[k]);
                float size=Math.max(.02f,h*.34f*value/127f);
                canvas.drawLine(cx,cy-size,cx,cy+size,p);
            }
        }finally{canvas.restoreToCount(save);}
    }
}
