package com.pikifen.android;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.AssetManager;
import android.os.Bundle;
import android.system.Os;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayDeque;
import org.liballeg.android.AllegroActivity;

public class MainActivity extends AllegroActivity {
  static {
    String[] libs = {"allegro", "allegro_primitives", "allegro_image",
      "allegro_font", "allegro_ttf", "allegro_audio", "allegro_acodec",
      "allegro_color", "allegro_dialog"};
    for (String l : libs) {
      try { System.loadLibrary(l); } catch (UnsatisfiedLinkError e) { }
    }
  }

  public MainActivity() { super("libnative-lib.so"); }

  @Override
  public void onCreate(Bundle b) {
    copyLogToClipboard();
    try { Os.setenv("ALLEGRO_TRACE_LEVEL", "warn", true); } catch (Exception e) { }
    try { prepareData(); } catch (Exception e) { e.printStackTrace(); }
    super.onCreate(b);
  }

  private String readTail(File f, int max) {
    try {
      if (!f.exists() || !f.isFile()) return "";
      byte[] data = new byte[(int) f.length()];
      FileInputStream in = new FileInputStream(f);
      int off = 0;
      while (off < data.length) {
        int n = in.read(data, off, data.length - off);
        if (n < 0) break;
        off += n;
      }
      in.close();
      String s = new String(data, 0, off);
      if (s.length() > max) s = s.substring(s.length() - max);
      return "=== " + f.getName() + " ===\n" + s + "\n";
    } catch (Exception e) { return ""; }
  }

  private String exitInfo() {
    try {
      if (android.os.Build.VERSION.SDK_INT < 30) return "";
      android.app.ActivityManager am =
        (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
      java.util.List<android.app.ApplicationExitInfo> l =
        am.getHistoricalProcessExitReasons(getPackageName(), 0, 4);
      StringBuilder sb = new StringBuilder("=== motivos das ultimas saidas do app ===\n");
      for (android.app.ApplicationExitInfo e : l) {
        sb.append("motivo=").append(e.getReason())
          .append(" status=").append(e.getStatus())
          .append(" ram_kb=").append(e.getRss())
          .append(" hora=").append(e.getTimestamp())
          .append(" desc=").append(e.getDescription()).append("\n");
      }
      return sb.toString();
    } catch (Throwable t) { return ""; }
  }

  private void copyLogToClipboard() {
    try {
      StringBuilder sb = new StringBuilder();
      sb.append(exitInfo());
      File base = getFilesDir();
      String[] names = {"pikifen_crash.txt", "pikifen_stdout.txt"};
      for (String n : names) sb.append(readTail(new File(base, n), 4000));
      sb.append(readTail(new File(base, "error_log.txt"), 3000));
      sb.append(readTail(new File(new File(base, "user_data"), "error_log.txt"), 3000));
      sb.append("=== logcat (avisos e erros) ===\n");
      Process p = Runtime.getRuntime().exec(
        new String[]{"logcat", "-d", "-t", "3000", "*:W"});
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      ArrayDeque<String> last = new ArrayDeque<>();
      String line;
      while ((line = r.readLine()) != null) {
        if (line.contains("libMEOW") || line.contains("QT ")) continue;
        last.add(line);
        if (last.size() > 80) last.removeFirst();
      }
      for (String s : last) sb.append(s).append('\n');
      ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
      cm.setPrimaryClip(ClipData.newPlainText("log", sb.toString()));
    } catch (Exception e) { }
  }

  private void prepareData() throws Exception {
    File base = getFilesDir();
    new File(base, "user_data").mkdirs();
    long t = getPackageManager().getPackageInfo(getPackageName(), 0).lastUpdateTime;
    File marker = new File(base, ".copied_" + t);
    if (marker.exists()) return;
    copyAsset("game_data", new File(base, "game_data"));
    marker.createNewFile();
  }

  private void copyAsset(String path, File dest) throws IOException {
    AssetManager am = getAssets();
    String[] list = am.list(path);
    if (list != null && list.length > 0) {
      dest.mkdirs();
      for (String s : list) copyAsset(path + "/" + s, new File(dest, s));
      return;
    }
    try {
      dest.getParentFile().mkdirs();
      InputStream in = am.open(path);
      OutputStream out = new FileOutputStream(dest);
      byte[] buf = new byte[65536];
      int n;
      while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
      out.close();
      in.close();
    } catch (FileNotFoundException e) {
      dest.mkdirs();
    }
  }
      }
