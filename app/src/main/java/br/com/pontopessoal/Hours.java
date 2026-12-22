package br.com.pontopessoal;
import java.util.Locale;
public final class Hours {
    public static final int EMPTY = -1;
    public static final String[] LABELS = {"Entrada", "Saída para almoço", "Retorno do almoço", "Saída"};
    private Hours() {}
    public static boolean valid(int[] p) {
        if (p == null || p.length != 4) return false;
        int prev = -1;
        for (int v : p) { if (v == EMPTY) continue; if (v < 0 || v >= 1440 || v < prev) return false; prev = v; }
        return true;
    }
    public static boolean complete(int[] p) { if (!valid(p)) return false; for(int v:p) if(v==EMPTY)return false; return true; }
    public static int worked(int[] p) { if (!complete(p)) return EMPTY; return p[1]-p[0]+p[3]-p[2]; }
    public static int partial(int[] p, int now) {
        if (!valid(p)) return 0;
        int sum = 0;
        for(int i=0;i<4;i+=2) if(p[i]!=EMPTY) {
            if(p[i+1]!=EMPTY) sum += Math.max(0,p[i+1]-p[i]);
            else { boolean later=false; for(int j=i+2;j<4;j++) if(p[j]!=EMPTY) later=true; if(!later) sum += Math.max(0,now-p[i]); }
        }
        return sum;
    }
    public static int expectedReturn(int[] p, int interval) {
        if(!valid(p)||p[1]<0||interval<=0||interval>=1440)return EMPTY;
        int end=p[1]+interval;
        return end<1440?end:EMPTY;
    }
    public static boolean lunchActive(int[] p) { return valid(p)&&p[1]>=0&&p[2]<0&&p[3]<0; }
    public static int expectedExit(int[] p, int target) { if(!valid(p)||p[0]<0||p[1]<0||p[2]<0)return EMPTY; int exit=p[2]+Math.max(0,target-(p[1]-p[0])); return exit<1440?exit:EMPTY; }
    public static String clock(int n) { return n<0?"--:--":String.format(Locale.ROOT,"%02d:%02d", n/60,n%60); }
    public static String duration(int n) { long v=Math.abs((long)n); return String.format(Locale.ROOT,"%s%02dh %02dm",n<0?"−":"",v/60,v%60); }
    public static String balance(int n) { return (n>0?"+":"")+duration(n); }
}
