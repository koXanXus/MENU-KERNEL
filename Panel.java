import android.graphics.*;
import android.view.*;
import java.io.*;
import java.util.regex.*;

public class Panel {
    public static void main(String[] args) throws Exception {
        SurfaceControl sc = new SurfaceControl.Builder()
            .setName("panel").setBufferSize(240, 120)
            .setFormat(PixelFormat.RGBA_8888).build();
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        SurfaceControl.Transaction.class
            .getMethod("setPosition", SurfaceControl.class, float.class, float.class)
            .invoke(t, sc, 24f, 80f);
        t.setLayer(sc, Integer.MAX_VALUE).setVisibility(sc, true).apply();

        Surface s = new Surface(sc);
        Canvas c = s.lockCanvas(null);
        c.drawColor(Color.rgb(15, 15, 20));
        Paint p = new Paint();
        p.setColor(Color.rgb(190, 30, 30));
        c.drawRect(20, 56, 220, 100, p);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(5);
        c.drawLine(108, 66, 132, 90, p);
        c.drawLine(132, 66, 108, 90, p);
        s.unlockCanvasAndPost(c);

        String size = run("wm size"), dev = run("getevent -lp");
        float w = num(size, "(\\d+)x\\d+"), h = num(size, "\\d+x(\\d+)");
        float mx = num(dev, "ABS_MT_POSITION_X.*?max (\\d+)");
        float my = num(dev, "ABS_MT_POSITION_Y.*?max (\\d+)");

        BufferedReader in = reader("getevent -l");
        float x = -1, y = -1;
        String line;
        while ((line = in.readLine()) != null) {
            String[] a = line.trim().split("\\s+");
            String last = a[a.length - 1];
            if (line.contains("ABS_MT_POSITION_X")) x = Long.parseLong(last, 16) * w / mx;
            if (line.contains("ABS_MT_POSITION_Y")) y = Long.parseLong(last, 16) * h / my;
            if (line.contains("SYN_REPORT") && x >= 44 && x < 244 && y >= 136 && y < 180) break;
        }
        System.exit(0);
    }
    static BufferedReader reader(String cmd) throws IOException {
        return new BufferedReader(new InputStreamReader(
            Runtime.getRuntime().exec(cmd).getInputStream()));
    }
    static String run(String cmd) throws IOException {
        StringBuilder b = new StringBuilder();
        BufferedReader r = reader(cmd);
        for (String l; (l = r.readLine()) != null; ) b.append(l).append('\n');
        return b.toString();
    }
    static float num(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        float v = 1;
        while (m.find()) v = Float.parseFloat(m.group(1));
        return v;
    }
}
