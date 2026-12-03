package com.pikifen.android;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.AssetManager;
import android.os.Bundle;
import android.system.Os;
import android.util.Log;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayDeque;
import java.util.HashSet;
import org.liballeg.android.AllegroActivity;

public class MainActivity extends AllegroActivity {
  private static final String TAG = "pikifen";

  private static final StringBuilder libErrors = new StringBuilder();
  private String prepError = "";

  static {
    String[] libs = {"allegro", "allegro_primitives", "allegro_image",
      "allegro_font", "allegro_ttf", "allegro_audio", "allegro_acodec",
      "allegro_color", "allegro_dialog"};
    for (String l : libs) {
      try {
        System.loadLibrary(l);
      } catch (UnsatisfiedLinkError e) {
        Log.e(TAG, "falhou lib " + l + ": " + e);
        libErrors.append("falhou lib ").append(l).append(": ")
          .append(e).append("\n");
      }
    }
  }

  public MainActivity() { super("libnative-lib.so"); }

  @Override
  public void onCreate(Bundle b) {
    try { Os.setenv("ALLEGRO_TRACE_LEVEL", "warn", true); } catch (Exception e) { }
    try {
      prepareData();
    } catch (Throwable e) {
      StringWriter sw = new StringWriter();
      e.printStackTrace(new PrintWriter(sw));
      prepError = sw.toString();
      Log.e(TAG, "erro em prepareData: " + prepError);
    }
    copyLogToClipboard();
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

  // Relatorio oficial do Android para um crash nativo (formato binario):
  // aqui so tiramos os textos legiveis, como nomes de funcao.
  private String traceStrings(android.app.ApplicationExitInfo e) {
    try {
      InputStream in = e.getTraceInputStream();
      if (in == null) return "  [sem relatorio de trace]\n";
      ByteArrayOutputStream bo = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0 && bo.size() < 400000) bo.write(buf, 0, n);
      in.close();
      byte[] d = bo.toByteArray();
      StringBuilder out = new StringBuilder("  [trace: " + d.length + " bytes]\n");
      StringBuilder cur = new StringBuilder();
      HashSet<String> seen = new HashSet<>();
      int shown = 0;
      for (int i = 0; i <= d.length && shown < 140; i++) {
        int c = i < d.length ? (d[i] & 0xff) : 0;
        if (c >= 32 && c < 127) {
          cur.append((char) c);
        } else {
          if (cur.length() >= 6) {
            String s = cur.length() > 150 ? cur.substring(0, 150) : cur.toString();
            if (seen.add(s)) {
              out.append("  ").append(s).append('\n');
              shown++;
            }
          }
          cur.setLength(0);
        }
      }
      return out.toString();
    } catch (Throwable t) {
      return "  [erro ao ler trace: " + t + "]\n";
    }
  }

  private String exitInfo() {
    try {
      if (android.os.Build.VERSION.SDK_INT < 30) return "";
      android.app.ActivityManager am =
        (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
      java.util.List<android.app.ApplicationExitInfo> l =
        am.getHistoricalProcessExitReasons(getPackageName(), 0, 4);
      StringBuilder sb = new StringBuilder("=== motivos das ultimas saidas do app ===\n");
      boolean traced = false;
      for (android.app.ApplicationExitInfo e : l) {
        sb.append("motivo=").append(e.getReason())
          .append(" status=").append(e.getStatus())
          .append(" ram_kb=").append(e.getRss())
          .append(" hora=").append(e.getTimestamp())
          .append(" desc=").append(e.getDescription()).append("\n");
        if (!traced && e.getReason() == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE) {
          sb.append(traceStrings(e));
          traced = true;
        }
      }
      return sb.toString();
    } catch (Throwable t) { return ""; }
  }

  private String dataInfo() {
    File gd = new File(getFilesDir(), "game_data");
    StringBuilder sb = new StringBuilder("=== game_data ===\n");
    sb.append("caminho=").append(gd.getAbsolutePath()).append("\n");
    sb.append("existe=").append(gd.exists()).append("\n");
    File[] top = gd.listFiles();
    if (top != null) {
      for (File f : top) {
        sb.append(f.getName()).append(" arquivos=").append(count(f)).append("\n");
        File[] sub = f.listFiles();
        if (sub != null) {
          for (File s : sub) {
            sb.append("  ").append(s.getName()).append(" arquivos=")
              .append(count(s)).append("\n");
          }
        }
      }
    }
    return sb.toString();
  }

  private int count(File f) {
    if (f.isFile()) return 1;
    File[] c = f.listFiles();
    int n = 0;
    if (c != null) for (File x : c) n += count(x);
    return n;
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
      if (libErrors.length() > 0) {
        sb.append("=== erros ao carregar libs ===\n").append(libErrors);
      }
      if (prepError.length() > 0) {
        sb.append("=== erro ao copiar game_data ===\n").append(prepError).append("\n");
      }
      sb.append(dataInfo());
      sb.append("=== logcat (allegro, pikifen, libc, DEBUG, erros) ===\n");
      Process p = Runtime.getRuntime().exec(new String[]{
        "logcat", "-d", "-t", "3000", "-s",
        "allegro:V", "pikifen:V", "libc:V", "DEBUG:V",
        "AndroidRuntime:E", "*:F"});
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      ArrayDeque<String> last = new ArrayDeque<>();
      String line;
      while ((line = r.readLine()) != null) {
        if (line.contains("libMEOW") || line.contains("QT ")) continue;
        last.add(line);
        if (last.size() > 60) last.removeFirst();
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
