package app.freeclip.console;

import android.bluetooth.*;
import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Dual-channel SPP controller: Huawei 5A (hardware config) + Doubao A5 (voice/VUI). */
public final class BluetoothController {
 public interface Listener {
  void onStateChanged();
  void onLog(String line);
  void onA5LongPressTrigger();
 }

 public static final class DeviceState {
  public boolean hw5aConnected = false;
  public boolean a5Connected = false;
  public String deviceName = "FreeClip 2";
  public String modelCode = "--";
  public String fwVersion = "--";
  public String languages = "--";

  // Battery (0-100, -1 unknown)
  public int batLeft = -1, batRight = -1, batCase = -1;
  public int chgLeft = 0, chgRight = 0, chgCase = 0;
  public int inBoxLeft = -1, inBoxRight = -1;
  public int wearLeft = -1, wearRight = -1;

  // Gestures
  public int dblLeft = 1, dblRight = 1, dblInCall = 0;
  public int triLeft = 2, triRight = 2;
  public int longLeft = 0, longRight = 0;
  public boolean longPressToSpeak = false; // false=continuous, true=press-to-speak
  public int slideLeft = 0, slideRight = 0;

  // Switches
  public boolean wearDetect = true;
  public boolean dropDetect = false;
  public boolean oneShotWake = false;
  public boolean voiceWake = false;
  public int headGesture = 0; // 0=off, 1=call, 2=control
  public int aiAgent = 1; // 0=system, 1=doubao, 2=other

  // Acoustics / EQ
  public int eqCurrentId = 1;
  public String eqCustomName = "我的音效1";
  public byte[] eqGains = new byte[10];
  public boolean spatialAudio = false;
  public boolean adaptiveAudio = false;
  public boolean windNoise = false;

  // Dual-device
  public boolean doubleConnect = true;
  public final List<Hw5aProtocol.PairedDevice> pairedDevices = new ArrayList<>();

  // A5 Voice Monitor & Bridge
  public String a5Status = "未连接";
  public int a5Packets = 0;
  public double a5Dbfs = Double.NEGATIVE_INFINITY;
  public boolean bridgeEnabled = true;
  public int bridgeTarget = 0; // 0=ChatGPT, 1=Gemini, 2=MonitorOnly
 }

 public final DeviceState state = new DeviceState();
 private final Context ctx;
 private final List<Listener> listeners = new CopyOnWriteArrayList<>();
 private final ExecutorService tx5aExec = Executors.newSingleThreadExecutor();
 private final ExecutorService txA5Exec = Executors.newSingleThreadExecutor();

 private volatile BluetoothSocket sock5a;
 private volatile BluetoothSocket sockA5;
 private volatile boolean run5a, runA5;
 private int a5Nid = 1;
 private long lastTriggerAt = 0;
 private final AacMeter aacMeter = new AacMeter();

 public BluetoothController(Context ctx, Listener listener) {
  this.ctx = ctx.getApplicationContext();
  if (listener != null) listeners.add(listener);
 }

 /** Extra listeners (UI + foreground service) receive the same callbacks. */
 public void addListener(Listener l) { if (l != null && !listeners.contains(l)) listeners.add(l); }
 public boolean hasListeners() { return !listeners.isEmpty(); }
 public void removeListener(Listener l) { listeners.remove(l); }

 private BluetoothDevice findFreeClip() throws IOException {
  BluetoothManager bm = ctx.getSystemService(BluetoothManager.class);
  BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
  if (adapter == null || !adapter.isEnabled()) throw new IOException("蓝牙未开启");
  for (BluetoothDevice d : adapter.getBondedDevices()) {
   if (d.getName() != null && d.getName().contains("FreeClip")) {
    state.deviceName = d.getName();
    return d;
   }
  }
  throw new IOException("未找到已配对的 FreeClip 耳机");
 }

 // ==================== 5A Hardware Channel ====================
 public void connect5a() {
  if (run5a) return;
  run5a = true;
  new Thread(() -> {
   try {
    BluetoothDevice dev = findFreeClip();
    log("5A 正在连接 " + dev.getName() + "...");
    BluetoothSocket s = dev.createRfcommSocketToServiceRecord(Hw5aProtocol.SPP_UUID);
    s.connect();
    sock5a = s;
    state.hw5aConnected = true;
    log("5A 连接成功，同步耳机配置...");
    notifyChanged();
    refreshAll5a();

    Hw5aProtocol.Stream stream = new Hw5aProtocol.Stream();
    InputStream in = s.getInputStream();
    byte[] buf = new byte[4096];
    while (run5a) {
     int n = in.read(buf);
     if (n < 0) break;
     for (Hw5aProtocol.Frame f : stream.feed(buf, n)) {
      handle5aFrame(f);
     }
    }
   } catch (Exception e) {
    if (run5a) log("5A 断开: " + e.getMessage());
   } finally {
    disconnect5a();
   }
  }, "spp-5a-reader").start();
 }

 public void disconnect5a() {
  run5a = false;
  BluetoothSocket s = sock5a;
  sock5a = null;
  if (s != null) { try { s.close(); } catch (Exception ignored) {} }
  if (state.hw5aConnected) {
   state.hw5aConnected = false;
   notifyChanged();
  }
 }

 public void send5a(final String label, final byte[] frame) {
  tx5aExec.execute(() -> {
   BluetoothSocket s = sock5a;
   if (s == null || !s.isConnected()) {
    log("5A 未连接，忽略: " + label);
    return;
   }
   try {
    s.getOutputStream().write(frame);
    s.getOutputStream().flush();
    log("5A TX -> " + label);
    Thread.sleep(70);
   } catch (Exception e) {
    log("5A TX 失败(" + label + "): " + e.getMessage());
   }
  });
 }

 public void refreshAll5a() {
  synchronized (state.pairedDevices) { state.pairedDevices.clear(); }
  send5a("电量", Hw5aProtocol.queryBattery());
  send5a("型号", Hw5aProtocol.queryModel());
  send5a("固件", Hw5aProtocol.queryDeviceVersion());
  send5a("佩戴状态", Hw5aProtocol.queryWearStatus());
  send5a("佩戴检测", Hw5aProtocol.queryWearDetect());
  send5a("双击", Hw5aProtocol.queryDoubleClick());
  send5a("通话双击", Hw5aProtocol.queryDoubleClickInCall());
  send5a("三击", Hw5aProtocol.queryTripleClick());
  send5a("长按", Hw5aProtocol.queryLongPress());
  send5a("滑动", Hw5aProtocol.querySlide());
  send5a("EQ", Hw5aProtocol.queryEq());
  send5a("双连接", Hw5aProtocol.queryDoubleConnect());
  send5a("AI助手", Hw5aProtocol.queryFeatureSwitch(35));
  send5a("空间音频", Hw5aProtocol.queryFeatureSwitch(24));
  send5a("自适应音频", Hw5aProtocol.queryFeatureSwitch(2));
  send5a("防风噪", Hw5aProtocol.queryFeatureSwitch(29));
  send5a("掉落提醒", Hw5aProtocol.queryFeatureSwitch(7));
  send5a("免唤醒", Hw5aProtocol.queryFeatureSwitch(3));
  send5a("头部手势", Hw5aProtocol.queryFeatureSwitch(11));
  send5a("语言", Hw5aProtocol.queryLanguage());
  send5a("配对设备", Hw5aProtocol.queryBondedDevices());
 }

 private void handle5aFrame(Hw5aProtocol.Frame f) {
  if (f.sid == 1 && (f.cid == 8 || f.cid == 39)) {
   byte[] arr = f.tlvs.get(2);
   if (arr != null && arr.length >= 3) {
    state.batLeft = arr[0] & 0xFF;
    state.batRight = arr[1] & 0xFF;
    state.batCase = arr[2] & 0xFF;
   }
   byte[] chg = f.tlvs.get(3);
   if (chg != null && chg.length >= 3) {
    state.chgLeft = chg[0] & 0xFF;
    state.chgRight = chg[1] & 0xFF;
    state.chgCase = chg[2] & 0xFF;
   }
   byte[] box = f.tlvs.get(5);
   if (box != null && box.length >= 2) {
    state.inBoxLeft = box[0] & 0xFF;
    state.inBoxRight = box[1] & 0xFF;
   }
  } else if (f.sid == 1 && f.cid == 7) {
   byte[] fw = f.tlvs.get(7);
   if (fw != null) state.fwVersion = new String(fw, StandardCharsets.UTF_8).trim();
   byte[] name = f.tlvs.get(12);
   if (name != null && name.length > 0) state.deviceName = new String(name, StandardCharsets.UTF_8).trim();
  } else if (f.sid == 43 && f.cid == 10) {
   byte[] m = f.tlvs.get(2);
   if (m != null) state.modelCode = new String(m, StandardCharsets.UTF_8).trim();
  } else if (f.sid == 43 && f.cid == 37) {
   state.wearLeft = f.u8(1, state.wearLeft);
   state.wearRight = f.u8(2, state.wearRight);
  } else if (f.sid == 43 && f.cid == 17) {
   state.wearDetect = f.u8(1, 1) == 1;
  } else if (f.sid == 1 && f.cid == 32) {
   state.dblLeft = f.u8(1, state.dblLeft);
   state.dblRight = f.u8(2, state.dblRight);
   state.dblInCall = f.u8(4, state.dblInCall);
  } else if (f.sid == 1 && f.cid == 38) {
   state.triLeft = f.u8(1, state.triLeft);
   state.triRight = f.u8(2, state.triRight);
  } else if (f.sid == 43 && f.cid == 23) {
   state.longLeft = f.u8(1, state.longLeft);
   state.longRight = f.u8(2, state.longRight);
   int t9 = f.u8(9, -1);
   if (t9 >= 0) state.longPressToSpeak = (t9 == 1);
  } else if (f.sid == 43 && f.cid == 31) {
   state.slideLeft = f.u8(1, state.slideLeft);
   state.slideRight = f.u8(2, state.slideRight);
  } else if (f.sid == 43 && f.cid == 74) {
   state.eqCurrentId = f.u8(2, state.eqCurrentId);
   byte[] gains = f.tlvs.get(6);
   if (gains != null && gains.length == 10) System.arraycopy(gains, 0, state.eqGains, 0, 10);
   byte[] nm = f.tlvs.get(7);
   if (nm != null && nm.length > 0) {
    int end = nm.length;
    while (end > 0 && nm[end - 1] == 0) end--;
    if (end > 0) state.eqCustomName = new String(nm, 0, end, StandardCharsets.UTF_8);
   }
  } else if (f.sid == 43 && f.cid == 47) {
   state.doubleConnect = f.u8(1, 1) == 1;
  } else if (f.sid == 43 && f.cid == 49) {
   byte[] mac = f.tlvs.get(4);
   if (mac != null && mac.length == 6) {
    Hw5aProtocol.PairedDevice pd = new Hw5aProtocol.PairedDevice();
    pd.macBytes = mac;
    pd.mac = Hw5aProtocol.formatMac(mac);
    pd.index = f.u8(3, 0);
    int st = f.u8(5, 0);
    pd.connected = (st & 1) == 1;
    pd.businessState = (st & 14) >> 1;
    pd.priority = f.u8(7, 0);
    byte[] nm = f.tlvs.get(9);
    pd.name = (nm != null && nm.length > 0) ? new String(nm, StandardCharsets.UTF_8).trim() : pd.mac;
    pd.allowAutoSwitch = f.u8(10, 0) == 1;
    pd.lockChannel = f.u8(13, 0) == 1;
    synchronized (state.pairedDevices) {
     state.pairedDevices.removeIf(x -> x.mac.equals(pd.mac));
     state.pairedDevices.add(pd);
    }
   }
  } else if (f.sid == 12 && f.cid == 2) {
   byte[] lang = f.tlvs.get(3);
   if (lang != null) state.languages = new String(lang, StandardCharsets.UTF_8).trim();
  } else if (f.sid == 43 && f.cid == 180) {
   int key = f.u8(1, -1);
   int val = f.u8(2, -1);
   if (val < 0) val = f.u8(6, -1);
   if (key == 35 && val >= 0) state.aiAgent = val;
   else if (key == 24 && val >= 0) state.spatialAudio = (val != 0);
   else if (key == 2 && val >= 0) state.adaptiveAudio = (val != 0);
   else if (key == 29 && val >= 0) state.windNoise = (val != 0);
   else if (key == 7 && val >= 0) state.dropDetect = (val != 0);
   else if (key == 3 && val >= 0) state.oneShotWake = (val != 0);
   else if (key == 11 && val >= 0) state.headGesture = val;
  }
  notifyChanged();
 }

 // ==================== A5 Voice Channel ====================
 public void connectA5() {
  if (runA5) return;
  runA5 = true;
  state.a5Status = "连接中...";
  notifyChanged();
  new Thread(() -> {
   try {
    BluetoothDevice dev = findFreeClip();
    BluetoothSocket s = dev.createRfcommSocketToServiceRecord(DoubaoA5Protocol.SPP_UUID);
    s.connect();
    sockA5 = s;
    state.a5Connected = true;
    state.a5Status = "已就绪，等待长按触发";
    log("A5 语音通道连接成功");
    notifyChanged();

    DoubaoA5Protocol.Stream stream = new DoubaoA5Protocol.Stream();
    InputStream in = s.getInputStream();
    byte[] buf = new byte[4096];
    while (runA5) {
     int n = in.read(buf);
     if (n < 0) break;
     for (DoubaoA5Protocol.Frame f : stream.feed(buf, n)) {
      if (f.sid == 2 && f.cid == 4) {
       int q = f.u8(3), r = f.u8(1);
       if (q == 2) {
        state.a5Packets = 0;
        state.a5Status = "触发已收到，正在收音...";
        log("A5 RX -> 开始收音 (mode=" + f.u8(2) + ")");
        long now = System.currentTimeMillis();
        if (state.bridgeEnabled && state.bridgeTarget != 2 && now - lastTriggerAt > 1500) {
         lastTriggerAt = now;
         log("A5 桥接 -> 释放耳机麦并唤起外部助手");
         sendA5("stopVUI(释放麦)", DoubaoA5Protocol.stopVui(nextA5Nid()));
         for (Listener l : listeners) {
          try { l.onA5LongPressTrigger(); } catch (RuntimeException ignored) {}
         }
        }
       } else if (q == 1) {
        state.a5Status = "收音已结束 (reason=" + r + ")";
        state.a5Dbfs = Double.NEGATIVE_INFINITY;
        log("A5 RX -> 结束收音 (reason=" + r + ", pkts=" + state.a5Packets + ")");
       }
       notifyChanged();
      } else if (f.sid == 2 && f.cid == 2) {
       byte[] adts = f.fields.get(3);
       if (adts != null) {
        state.a5Packets++;
        aacMeter.feed(adts);
        state.a5Dbfs = aacMeter.dbfs;
        state.a5Status = "正在收音 (" + state.a5Packets + " 包)";
        notifyChanged();
       }
      } else if (f.sid == 0 && f.cid == 1) {
       log("A5 RX -> ACK OK");
      }
     }
    }
   } catch (Exception e) {
    if (runA5) log("A5 断开: " + e.getMessage());
   } finally {
    disconnectA5();
   }
  }, "spp-a5-reader").start();
 }

 public void disconnectA5() {
  runA5 = false;
  BluetoothSocket s = sockA5;
  sockA5 = null;
  if (s != null) { try { s.close(); } catch (Exception ignored) {} }
  aacMeter.close();
  state.a5Connected = false;
  state.a5Status = "未连接";
  state.a5Dbfs = Double.NEGATIVE_INFINITY;
  notifyChanged();
 }

 public void sendA5(final String label, final byte[] frame) {
  txA5Exec.execute(() -> {
   BluetoothSocket s = sockA5;
   if (s == null || !s.isConnected()) {
    log("A5 未连接，忽略: " + label);
    return;
   }
   try {
    s.getOutputStream().write(frame);
    s.getOutputStream().flush();
    log("A5 TX -> " + label);
   } catch (Exception e) {
    log("A5 TX 失败(" + label + "): " + e.getMessage());
   }
  });
 }

 public int nextA5Nid() { return a5Nid++; }

 public void shutdown() {
  disconnect5a();
  disconnectA5();
 }

 private void notifyChanged() {
  for (Listener l : listeners) {
   try { l.onStateChanged(); } catch (RuntimeException ignored) {}
  }
 }

 private void log(String s) {
  for (Listener l : listeners) {
   try { l.onLog(s); } catch (RuntimeException ignored) {}
  }
 }
}
