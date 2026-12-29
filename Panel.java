import android.graphics.*;
import android.view.*;
import java.io.*;
import java.nio.*;
import java.util.regex.*;

public class Panel {
    static Surface surface;
    static float k, sw, sh, px = 24, py = 80;
    static boolean moving = false, moved = false;
    static SurfaceControl sc;
    static boolean open = true, dragging = false;
    static int tab = 0, level = 50;
    static boolean[] on = new boolean[3];
    static Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static void main(String[] args) throws Exception {
        String size = run("wm size");
        float w = num(size, "(\\d+)x\\d+"), h = num(size, "\\d+x(\\d+)");
        k = w / 720f;
        sw = w;
        sh = h;

        String path = null, info = null;
        for (String block : run("getevent -lp").split("add device")) {
            if (!block.contains("ABS_MT_POSITION_X")) continue;
            Matcher m = Pattern.compile("/dev/input/event\\d+").matcher(block);
            if (m.find()) { path = m.group(); info = block; break; }
        }
        if (path == null) { System.out.println("No touchscreen found"); return; }
        float mx = num(info, "ABS_MT_POSITION_X.*?max (\\d+)") + 1;
        float my = num(info, "ABS_MT_POSITION_Y.*?max (\\d+)") + 1;

        sc = new SurfaceControl.Builder()
            .setName("panel").setBufferSize((int) (500 * k), (int) (360 * k))
            .setFormat(PixelFormat.RGBA_8888).build();
        place();
        surface = new Surface(sc);
        draw();

        DataInputStream in = new DataInputStream(new FileInputStream(path));
        byte[] raw = new byte[24];
        float x = 0, y = 0, gx = 0, gy = 0, downX = 0, downY = 0;
        boolean started = false;
        while (true) {
            in.readFully(raw);
            ByteBuffer e = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
            int type = e.getShort(16), code = e.getShort(18), value = e.getInt(20);
            if (type == 3 && code == 53) x = value * w / mx;
            if (type == 3 && code == 54) y = value * h / my;
            if (type == 3 && code == 57) {
                if (value == -1) {
                    if (moving && !moved && !open) {
                        open = true;
                        clamp();
                        place();
                        draw();
                    }
                    dragging = false;
                    moving = false;
                } else started = true;
            }
            if (type == 0 && code == 0) {
                float ux = (x - px) / k, uy = (y - py) / k;
                if (started) {
                    started = false;
                    gx = x - px;
                    gy = y - py;
                    downX = x;
                    downY = y;
                    moved = false;
                    press(ux, uy);
                } else if (moving) {
                    if (Math.hypot(x - downX, y - downY) > 15 * k) moved = true;
                    if (moved) {
                        px = x - gx;
                        py = y - gy;
                        clamp();
                        place();
                    }
                } else if (dragging) slide(ux);
            }
        }
    }

    static void clamp() {
        px = Math.max(0, Math.min(px, sw - (open ? 500 : 70) * k));
        py = Math.max(0, Math.min(py, sh - (open ? 360 : 70) * k));
    }

    static void place() throws Exception {
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        SurfaceControl.Transaction.class
            .getMethod("setPosition", SurfaceControl.class, float.class, float.class)
            .invoke(t, sc, px, py);
        t.setLayer(sc, Integer.MAX_VALUE).setVisibility(sc, true).apply();
    }

    static boolean hit(float x, float y, float l, float t, float w, float h) {
        return x >= l && x < l + w && y >= t && y < t + h;
    }

    static void press(float x, float y) {
        if (!open) {
            if (hit(x, y, 0, 0, 70, 70)) moving = true;
            return;
        }
        if (hit(x, y, 0, 0, 370, 64)) moving = true;
        if (hit(x, y, 440, 8, 50, 46)) System.exit(0);
        if (hit(x, y, 380, 8, 50, 46)) open = false;
        for (int i = 0; i < 4; i++)
            if (hit(x, y, 10 + i * 122, 68, 112, 62)) tab = i;
        if (tab == 0) {
            if (hit(x, y, 30, 165, 440, 60)) on[0] = !on[0];
            if (hit(x, y, 30, 250, 440, 60)) on[1] = !on[1];
        }
        if (tab == 1) {
            if (hit(x, y, 30, 165, 440, 60)) on[2] = !on[2];
            if (hit(x, y, 30, 260, 340, 70)) { dragging = true; slide(x); return; }
        }
        draw();
    }

    static void slide(float x) {
        int v = Math.max(0, Math.min(100, Math.round((x - 50) / 3f)));
        if (v != level) { level = v; draw(); }
    }

    static void box(Canvas c, float l, float t, float w, float h, int color) {
        p.setColor(color);
        c.drawRoundRect(l, t, l + w, t + h, 10, 10, p);
    }

    static void line(Canvas c, float x1, float y1, float x2, float y2, int color) {
        p.setColor(color);
        p.setStrokeWidth(5);
        c.drawLine(x1, y1, x2, y2, p);
    }

    static void digit(Canvas c, int n, float x, float y) {
        int[] seg = {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};
        float[][] s = {{0,0,18,0}, {18,0,18,16}, {18,16,18,32}, {0,32,18,32},
                       {0,16,0,32}, {0,0,0,16}, {0,16,18,16}};
        for (int i = 0; i < 7; i++)
            if ((seg[n] >> i & 1) == 1)
                line(c, x + s[i][0], y + s[i][1], x + s[i][2], y + s[i][3], Color.WHITE);
    }

    static void row(Canvas c, float y, boolean checked) {
        box(c, 30, y, 56, 56, Color.WHITE);
        box(c, 34, y + 4, 48, 48, checked ? Color.rgb(40, 170, 90) : Color.rgb(30, 30, 40));
        if (checked) {
            line(c, 44, y + 30, 54, y + 40, Color.WHITE);
            line(c, 54, y + 40, 72, y + 18, Color.WHITE);
        }
        line(c, 110, y + 18, 400, y + 18, Color.LTGRAY);
        line(c, 110, y + 38, 340, y + 38, Color.GRAY);
    }

    static void draw() {
        Canvas c = surface.lockCanvas(null);
        c.drawColor(0, PorterDuff.Mode.CLEAR);
        c.scale(k, k);
        if (!open) {
            box(c, 0, 0, 70, 70, Color.rgb(40, 120, 220));
            for (int i = 0; i < 3; i++)
                line(c, 18, 22 + i * 13, 52, 22 + i * 13, Color.WHITE);
        } else {
            box(c, 0, 0, 500, 360, Color.argb(235, 18, 18, 26));
            box(c, 380, 8, 50, 46, Color.rgb(70, 70, 90));
            line(c, 392, 31, 418, 31, Color.WHITE);
            box(c, 440, 8, 50, 46, Color.rgb(190, 30, 30));
            line(c, 454, 20, 476, 42, Color.WHITE);
            line(c, 476, 20, 454, 42, Color.WHITE);
            for (int i = 0; i < 4; i++) {
                box(c, 10 + i * 122, 68, 112, 62,
                    i == tab ? Color.rgb(40, 120, 220) : Color.rgb(50, 50, 65));
                digit(c, i + 1, 57 + i * 122, 83);
            }
            box(c, 10, 145, 480, 205, Color.rgb(30, 30, 40));
            if (tab == 0) {
                row(c, 165, on[0]);
                row(c, 250, on[1]);
            }
            if (tab == 1) {
                row(c, 165, on[2]);
                line(c, 50, 295, 350, 295, Color.GRAY);
                line(c, 50, 295, 50 + level * 3, 295, Color.rgb(40, 120, 220));
                p.setColor(Color.WHITE);
                c.drawCircle(50 + level * 3, 295, 16, p);
                String s = String.valueOf(level);
                for (int i = 0; i < s.length(); i++)
                    digit(c, s.charAt(i) - '0', 390 + i * 28, 279);
            }
        }
        surface.unlockCanvasAndPost(c);
    }

    static String run(String cmd) throws IOException {
        StringBuilder b = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(
            Runtime.getRuntime().exec(cmd).getInputStream()));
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
