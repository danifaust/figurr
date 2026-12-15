package br.com.figurinhas.audio;

/** Foreground-weighted local luminance SSIM plus a small color/alpha error penalty. */
final class QualityScore {
    static double compare(int[] source,byte[] rgba){
        double sum=0,weight=0,error=0;long count=0;
        for(int by=0;by<512;by+=16)for(int bx=0;bx<512;bx+=16){
            double x=0,y=0,xx=0,yy=0,xy=0,alpha=0;int n=0;
            for(int dy=0;dy<16;dy+=2)for(int dx=0;dx<16;dx+=2){int i=(by+dy)*512+bx+dx,p=source[i],a=p>>>24,j=i*4,b=rgba[j+3]&255;
                double r=((p>>16)&255)*a/255.0,g=((p>>8)&255)*a/255.0,bl=(p&255)*a/255.0,rr=rgba[j]&255,gg=rgba[j+1]&255,bb=rgba[j+2]&255;
                double l=.2126*r+.7152*g+.0722*bl,m=.2126*rr+.7152*gg+.0722*bb;x+=l;y+=m;xx+=l*l;yy+=m*m;xy+=l*m;alpha+=Math.max(a,b)/255.0;n++;
                error+=(r-rr)*(r-rr)+(g-gg)*(g-gg)+(bl-bb)*(bl-bb)+(a-b)*(a-b);count+=4;
            }
            if(alpha==0)continue;x/=n;y/=n;double vx=Math.max(0,xx/n-x*x),vy=Math.max(0,yy/n-y*y),cov=xy/n-x*y;
            double s=((2*x*y+6.5025)*(2*cov+58.5225))/((x*x+y*y+6.5025)*(vx+vy+58.5225));sum+=s*alpha;weight+=alpha;
        }
        return weight==0?1:.9*sum/weight+.1*Math.max(0,1-4*error/Math.max(1,count)/65025);
    }
}
