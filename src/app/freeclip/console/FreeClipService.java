package app.freeclip.console;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Keeps the 5A / A5 links alive in the background so the home-screen widget and the
 * notification keep showing live battery and streaming levels after the app is closed.
 */
public class FreeClipService extends Service implements BluetoothController.Listener {
 static final String CHANNEL = "freeclip_live";
 static final int NOTIF_ID = 1001;
 static final String ACTION_STOP = "app.freeclip.console.STOP";

 private static BluetoothController ctrl;
 private static boolean running = false;

 private final Handler main = new Handler(Looper.getMainLooper());
 private long lastPushAt = 0;
 private boolean stopped = false;

 static synchronized BluetoothController controller() { return ctrl; }

 static synchronized boolean isRunning() { return running; }

 static void ensure(Context c) {
  try {
   c.startForegroundService(new Intent(c, FreeClipService.class));
  } catch (RuntimeException ignored) {}
 }

 static void shutdown(Context c) {
  c.stopService(new Intent(c, FreeClipService.class));
 }

 @Override public void onCreate() {
  super.onCreate();
  createChannel();
  ctrl = Ctrl.get(this, this);
  synchronized (FreeClipService.class) { running = true; }
  startInForeground();
  main.postDelayed(this::tick, 500);
 }

 private void startInForeground() {
  Notification n = buildNotification();
  try {
   if (Build.VERSION.SDK_INT >= 34) {
    startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
   } else {
    startForeground(NOTIF_ID, n);
   }
  } catch (RuntimeException e) {
   // Bluetooth permission missing → run foreground without the typed declaration.
   try { startForeground(NOTIF_ID, n); } catch (RuntimeException ignored) {}
  }
 }

 private void createChannel() {
  NotificationManager nm = getSystemService(NotificationManager.class);
  if (nm == null) return;
  NotificationChannel ch = new NotificationChannel(CHANNEL, "耳机实时状态",
    NotificationManager.IMPORTANCE_LOW);
  ch.setDescription("保持 5A / A5 连接，桌面组件与通知实时更新");
  ch.setShowBadge(false);
  nm.createNotificationChannel(ch);
 }

 private PendingIntent openApp() {
  Intent i = new Intent(this, MainActivity.class);
  i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(this, 0, i,
    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
 }

 private PendingIntent stopAction() {
  Intent i = new Intent(this, FreeClipService.class).setAction(ACTION_STOP);
  return PendingIntent.getService(this, 1, i,
    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
 }

 private Notification buildNotification() {
  BluetoothController.DeviceState s = ctrl != null ? ctrl.state : new BluetoothController.DeviceState();
  boolean streaming = s.a5Connected && Double.isFinite(s.a5Dbfs);

  String title;
  String text;
  if (!s.hw5aConnected) {
   title = "未连接耳机";
   text = "点按打开并重新连接";
  } else if (streaming) {
   title = "正在收音 " + (int) s.a5Dbfs + " dB";
   text = "左 " + pct(s.batLeft) + " · 右 " + pct(s.batRight) + " · 盒 " + pct(s.batCase);
  } else {
   title = s.deviceName;
   text = "左 " + pct(s.batLeft) + " · 右 " + pct(s.batRight) + " · 盒 " + pct(s.batCase)
     + (s.a5Connected ? " · A5 待触发" : "");
  }

  Notification.Builder b = Build.VERSION.SDK_INT >= 26
    ? new Notification.Builder(this, CHANNEL)
    : new Notification.Builder(this);
  b.setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
   .setContentTitle(title)
   .setContentText(text)
   .setOngoing(true)
   .setOnlyAlertOnce(true)
   .setShowWhen(false)
   .setContentIntent(openApp())
   .addAction(new Notification.Action.Builder(null, "停止后台", stopAction()).build());

  // Live level meter while streaming (same 0-100 mapping as the widget).
  if (streaming) {
   b.setProgress(100, level(s.a5Dbfs), false);
   b.setSubText("正在监听耳机上行音频");
  }
  return b.build();
 }

 private static String pct(int v) { return v >= 0 ? v + "%" : "—"; }

 static int level(double dbfs) {
  if (!Double.isFinite(dbfs)) return 0;
  return (int) Math.max(0, Math.min(100, (dbfs + 80.0) * 1.25));
 }

 /** Periodic freshness tick: re-query 5A battery so the widget never goes stale. */
 private void tick() {
  if (stopped) return;
  try {
   if (ctrl != null && ctrl.state.hw5aConnected) ctrl.send5a("电量", Hw5aProtocol.queryBattery());
  } catch (RuntimeException ignored) {}
  main.postDelayed(this::tick, 5 * 60 * 1000L);
 }

 @Override public int onStartCommand(Intent intent, int flags, int startId) {
  if (intent != null && ACTION_STOP.equals(intent.getAction())) {
   stopped = true;
   shutdown(this);
   return START_NOT_STICKY;
  }
  if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
      == PackageManager.PERMISSION_GRANTED) {
   BluetoothController c = controller();
   if (c != null) {
    c.connect5a();
    if (c.state.bridgeEnabled) c.connectA5();
   }
  }
  return START_STICKY;
 }

 @Override public void onDestroy() {
  stopped = true;
  main.removeCallbacksAndMessages(null);
  synchronized (FreeClipService.class) {
   if (ctrl != null) {
    ctrl.removeListener(this);
    Ctrl.dropIfUnused();
    ctrl = null;
   }
   running = false;
  }
  super.onDestroy();
 }

 @Override public IBinder onBind(Intent intent) { return null; }

 // ==================== BluetoothController.Listener ====================
 @Override public void onStateChanged() {
  long now = SystemClock.elapsedRealtime();
  boolean streaming = ctrl != null && ctrl.state.a5Connected && Double.isFinite(ctrl.state.a5Dbfs);
  // While streaming this fires every ~128 ms; throttle to ~4 Hz for buffer/notification churn.
  if (streaming && now - lastPushAt < 240) return;
  lastPushAt = now;

  NotificationManager nm = getSystemService(NotificationManager.class);
  if (nm != null) {
   try { nm.notify(NOTIF_ID, buildNotification()); } catch (RuntimeException ignored) {}
  }
  if (ctrl != null) {
   FreeClipWidget.save(this, ctrl.state);
   FreeClipWidget.refresh(this);
  }
 }

 @Override public void onLog(String line) { /* log only matters in the app UI */ }

 @Override public void onA5LongPressTrigger() { /* bridge launches the target app from the UI path */ }
}
