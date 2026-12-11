package app.freeclip.console;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.content.SharedPreferences;
import android.util.ArrayMap;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Map;

/** Home-screen widget: illustrated earbud / case gauges + wear state + A5 monitor badge. */
public class FreeClipWidget extends AppWidgetProvider {
 static final String PREFS = "freeclip_widget";

 /** "HUAWEI FreeClip 2" → "FreeClip 2" so the title never fights the status pill for space. */
 static String displayName(String raw) {
  if (raw == null || raw.trim().isEmpty()) return "FreeClip 2";
  return raw.replaceFirst("^(HUAWEI|HONOR|华为|荣耀)\\s+", "").trim();
 }

 static int level(double dbfs) {
  if (!Double.isFinite(dbfs)) return 0;
  return (int) Math.max(0, Math.min(100, (dbfs + 80.0) * 1.25));
 }

 static SharedPreferences prefs(Context c) {
  return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
 }

 /** Snapshot the controller state so the widget (launcher process) can render it. */
 public static void save(Context c, BluetoothController.DeviceState s) {
  boolean streaming = Double.isFinite(s.a5Dbfs) && s.a5Connected;
  prefs(c).edit()
   .putString("name", displayName(s.deviceName))
   .putString("model", s.modelCode)
   .putBoolean("conn", s.hw5aConnected)
   .putBoolean("a5", s.a5Connected)
   .putBoolean("stream", streaming)
   .putInt("dbfs", streaming ? (int) s.a5Dbfs : 0)
   .putInt("live", streaming ? level(s.a5Dbfs) : 0)
   .putInt("bl", s.batLeft).putInt("br", s.batRight).putInt("bc", s.batCase)
   .putInt("cl", s.chgLeft).putInt("cr", s.chgRight).putInt("cc", s.chgCase)
   .putInt("wl", s.wearLeft).putInt("wr", s.wearRight)
   .putInt("il", s.inBoxLeft).putInt("ir", s.inBoxRight)
   .apply();
 }

 /** Push the latest snapshot to every placed widget. */
 public static void refresh(Context c) {
  AppWidgetManager m = AppWidgetManager.getInstance(c);
  int[] ids = m.getAppWidgetIds(new ComponentName(c, FreeClipWidget.class));
  if (ids == null || ids.length == 0) return;
  RemoteViews v = build(c, false);
  for (int id : ids) m.updateAppWidget(id, v);
 }

 private static PendingIntent openIntent(Context c) {
  Intent i = new Intent(c, MainActivity.class);
  i.setAction(Intent.ACTION_MAIN);
  i.addCategory(Intent.CATEGORY_LAUNCHER);
  i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c, 0, i,
    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
 }

 private static String wearLabel(int wear, int inBox) {
  if (wear == 1) return "佩戴中";
  if (inBox == 1) return "在盒";
  if (wear == 0) return "未佩戴";
  return "未知";
 }

 /** One earbud: level gauge + percentage + wear state + charge bolt. */
 private static void bindBud(RemoteViews v, Context c, int gaugeId, int pctId, int stateId, int boltId,
                            int pct, int charging, int wear, int inBox) {
  boolean known = pct >= 0;
  int level = known ? Math.max(0, Math.min(100, pct)) : 0;
  boolean worn = wear == 1;
  v.setImageViewResource(gaugeId, worn ? R.drawable.bud_levels_worn : R.drawable.bud_levels_idle);
  v.setInt(gaugeId, "setImageLevel", level);
  v.setTextViewText(pctId, known ? level + "%" : "—");
  v.setTextViewText(stateId, wearLabel(wear, inBox));
  v.setViewVisibility(boltId, charging == 1 ? View.VISIBLE : View.GONE);
 }

 /** Responsive widget: the launcher picks the layout matching the current cell size. */
 static RemoteViews build(Context c, boolean demo) {
  if (Build.VERSION.SDK_INT < 31) return buildFor(c, demo, R.layout.widget_freeclip_m);
  Map<SizeF, RemoteViews> sizes = new ArrayMap<>();
  // Thresholds are the *minimum* size at which each layout is used; the host picks the
  // largest entry that still fits, so keep them below real cell sizes (2 cells ≈ 120 dp).
  sizes.put(new SizeF(100f, 90f), buildFor(c, demo, R.layout.widget_freeclip_s));   // 2x2
  sizes.put(new SizeF(170f, 95f), buildFor(c, demo, R.layout.widget_freeclip_m));   // 4x2
  sizes.put(new SizeF(170f, 150f), buildFor(c, demo, R.layout.widget_freeclip_l));  // 4x3+
  return new RemoteViews(sizes);
 }

 /** Build one layout variant. {@code demo} fills sample data so the preview shows every state. */
 static RemoteViews buildFor(Context c, boolean demo, int layoutId) {
  SharedPreferences p = prefs(c);
  RemoteViews v = new RemoteViews(c.getPackageName(), layoutId);

  boolean conn = demo || p.getBoolean("conn", false);
  boolean a5 = p.getBoolean("a5", false);
  boolean stream = p.getBoolean("stream", false);
  String name = demo ? "FreeClip 2" : p.getString("name", "FreeClip 2");
  String model = demo ? "T0022" : p.getString("model", "--");

  int bl = demo ? 78 : p.getInt("bl", -1);
  int br = demo ? 82 : p.getInt("br", -1);
  int bc = demo ? 61 : p.getInt("bc", -1);
  int cl = demo ? 0 : p.getInt("cl", 0);
  int cr = demo ? 0 : p.getInt("cr", 0);
  int cc = demo ? 1 : p.getInt("cc", 0);
  int wl = demo ? 1 : p.getInt("wl", -1);
  int wr = demo ? 1 : p.getInt("wr", -1);
  int il = demo ? 0 : p.getInt("il", -1);
  int ir = demo ? 0 : p.getInt("ir", -1);

  v.setViewVisibility(R.id.wLive, stream ? View.VISIBLE : View.GONE);
  if (stream) v.setProgressBar(R.id.wLive, 100, p.getInt("live", 0), false);

  v.setTextViewText(R.id.w_title, name);
  v.setTextViewText(R.id.w_status, conn ? (a5 ? "● 已连接 · A5" : "● 已连接") : "○ 未连接");
  v.setTextColor(R.id.w_status, c.getColor(conn ? R.color.widget_ok : R.color.widget_muted));

  bindBud(v, c, R.id.wLeftBud, R.id.wLeftPct, R.id.wLeftState, R.id.wLeftBolt, bl, cl, wl, il);
  bindBud(v, c, R.id.wRightBud, R.id.wRightPct, R.id.wRightState, R.id.wRightBolt, br, cr, wr, ir);

  // Case gauge
  boolean caseKnown = bc >= 0;
  int caseLevel = caseKnown ? Math.max(0, Math.min(100, bc)) : 0;
  v.setInt(R.id.wCaseIcon, "setImageLevel", caseLevel);
  v.setTextViewText(R.id.wCasePct, caseKnown ? caseLevel + "%" : "—");
  v.setTextViewText(R.id.wCaseState, cc == 1 ? "盒充电中" : "充电盒");
  v.setViewVisibility(R.id.wCaseBolt, cc == 1 ? View.VISIBLE : View.GONE);

  // Meta line: model + wear summary + A5 monitor
  StringBuilder meta = new StringBuilder();
  if (!conn) {
   meta.append("点击打开并连接");
  } else {
   meta.append("型号 ").append(model);
   int wornCount = (wl == 1 ? 1 : 0) + (wr == 1 ? 1 : 0);
   if (wornCount == 2) meta.append(" · 双耳佩戴");
   else if (wl == 1) meta.append(" · 仅左耳");
   else if (wr == 1) meta.append(" · 仅右耳");
   else if (il == 1 && ir == 1) meta.append(" · 双耳在盒");
   if (stream) meta.append(" · 🎙 ").append(p.getInt("dbfs", 0)).append(" dB");
   else if (a5) meta.append(" · A5 待触发");
  }
  v.setTextViewText(R.id.w_meta, meta.toString());

  v.setOnClickPendingIntent(R.id.w_root, openIntent(c));
  return v;
 }

 @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
  RemoteViews v = build(c, false);
  for (int id : ids) m.updateAppWidget(id, v);
 }

 @Override public void onEnabled(Context c) {
  refresh(c);
 }
}
