package app.freeclip.console;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Complete Huawei 5A SPP protocol codec (CRC16/XMODEM + TLV + FreeClip 2 command builders). */
public final class Hw5aProtocol {
 public static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb");

 public static int crcXmodem(byte[] b, int len) {
  int crc = 0;
  for (int i = 0; i < len; i++) {
   crc ^= (b[i] & 0xFF) << 8;
   for (int j = 0; j < 8; j++) {
    crc = ((crc & 0x8000) != 0) ? (((crc << 1) ^ 0x1021) & 0xFFFF) : ((crc << 1) & 0xFFFF);
   }
  }
  return crc;
 }

 public static byte[] build(int sid, int cid, byte[] payload) {
  int len = 3 + payload.length;
  byte[] b = new byte[len + 5];
  b[0] = 0x5A;
  b[1] = (byte) ((len >>> 8) & 0xFF);
  b[2] = (byte) (len & 0xFF);
  b[3] = 0x00;
  b[4] = (byte) (sid & 0xFF);
  b[5] = (byte) (cid & 0xFF);
  System.arraycopy(payload, 0, b, 6, payload.length);
  int c = crcXmodem(b, len + 3);
  b[len + 3] = (byte) ((c >>> 8) & 0xFF);
  b[len + 4] = (byte) (c & 0xFF);
  return b;
 }

 public static final class Frame {
  public final int sid, cid;
  public final byte[] payload;
  public final Map<Integer, byte[]> tlvs = new LinkedHashMap<>();

  Frame(int sid, int cid, byte[] payload) {
   this.sid = sid;
   this.cid = cid;
   this.payload = payload;
   int p = 0;
   while (p + 2 <= payload.length) {
    int tag = payload[p++] & 0xFF;
    int n = payload[p++] & 0xFF;
    if (n > payload.length - p) break;
    tlvs.put(tag, Arrays.copyOfRange(payload, p, p + n));
    p += n;
   }
  }

  public int u8(int tag, int def) {
   byte[] v = tlvs.get(tag);
   return (v != null && v.length >= 1) ? (v[0] & 0xFF) : def;
  }
 }

 public static final class Stream {
  private final ByteArrayOutputStream pending = new ByteArrayOutputStream();
  public List<Frame> feed(byte[] buf, int n) {
   pending.write(buf, 0, n);
   byte[] a = pending.toByteArray();
   int p = 0;
   List<Frame> out = new ArrayList<>();
   while (p < a.length) {
    if ((a[p] & 0xFF) != 0x5A) { p++; continue; }
    if (a.length - p < 4) break;
    int L = ((a[p + 1] & 0xFF) << 8) | (a[p + 2] & 0xFF);
    int total = L + 5;
    if (total < 8 || total > 2048) { p++; continue; }
    if (a.length - p < total) break;
    byte[] fr = Arrays.copyOfRange(a, p, p + total);
    int expect = ((fr[total - 2] & 0xFF) << 8) | (fr[total - 1] & 0xFF);
    if (crcXmodem(fr, total - 2) != expect) { p++; continue; }
    out.add(new Frame(fr[4] & 0xFF, fr[5] & 0xFF, Arrays.copyOfRange(fr, 6, total - 2)));
    p += total;
   }
   pending.reset();
   if (p < a.length) pending.write(a, p, a.length - p);
   return out;
  }
 }

 // --- Device State Models ---
 public static final class PairedDevice {
  public byte[] macBytes = new byte[6];
  public String mac = "";
  public String name = "";
  public int index;
  public boolean connected;
  public int businessState;
  public int priority;
  public boolean allowAutoSwitch;
  public boolean lockChannel;
 }

 // --- Read Commands ---
 public static byte[] queryBattery() { return build(1, 8, new byte[]{1,0, 2,0, 3,0, 5,0}); }
 public static byte[] queryModel() { return build(43, 10, new byte[]{1,0, 2,0, 3,0, 4,0, 5,0}); }
 public static byte[] queryDeviceVersion() {
  return build(1, 7, new byte[]{1,0, 2,0, 3,0, 7,0, 10,0, 12,0});
 }
 public static byte[] queryWearStatus() { return build(43, 37, new byte[]{1,0}); }
 public static byte[] queryWearDetect() { return build(43, 17, new byte[]{1,0}); }
 public static byte[] queryDoubleClick() { return build(1, 32, new byte[]{1,0, 2,0}); }
 public static byte[] queryDoubleClickInCall() { return build(1, 32, new byte[]{4,0}); }
 public static byte[] queryTripleClick() { return build(1, 38, new byte[]{1,0, 2,0}); }
 public static byte[] queryLongPress() { return build(43, 23, new byte[]{1,0, 2,0}); }
 public static byte[] querySlide() { return build(43, 31, new byte[]{1,0, 2,0}); }
 public static byte[] queryEq() { return build(43, 74, new byte[]{2,0}); }
 public static byte[] queryDoubleConnect() { return build(43, 47, new byte[]{1,0}); }
 public static byte[] queryBondedDevices() { return build(43, 49, new byte[]{1,0}); }
 public static byte[] queryLanguage() { return build(12, 2, new byte[]{1,0, 3,0, 4,0}); }
 public static byte[] queryRingState() { return build(43, 94, new byte[]{3,0}); }
 public static byte[] queryLowLatency() { return build(43, 108, new byte[]{2,0}); }
 public static byte[] queryFeatureSwitch(int featureKey) {
  if (featureKey == 24) return build(43, 180, new byte[]{1, 1, 24, 2, 0, 3, 0});
  if (featureKey == 11) return build(43, 180, new byte[]{1, 1, 11});
  return build(43, 180, new byte[]{1, 1, (byte) featureKey, 2, 0});
 }

 // --- Write Commands ---
 public static byte[] setDoubleClick(int targetTag, int val) { return build(1, 31, new byte[]{(byte) targetTag, 1, (byte) val}); }
 public static byte[] setTripleClick(int targetTag, int val) { return build(1, 37, new byte[]{(byte) targetTag, 1, (byte) val}); }
 public static byte[] setLongPress(int targetTag, int val) { return build(43, 22, new byte[]{(byte) targetTag, 1, (byte) val}); }
 public static byte[] setLongPressMode(boolean pressToSpeak) {
  byte v = pressToSpeak ? (byte) 1 : (byte) 0;
  return build(43, 22, new byte[]{1, 1, (byte) 0xFF, 2, 1, (byte) 0xFE, 9, 1, v, 10, 1, v});
 }
 public static byte[] setSlide(int targetTag, int val) { return build(43, 30, new byte[]{(byte) targetTag, 1, (byte) val}); }
 public static byte[] setWearDetect(boolean on) { return build(43, 16, new byte[]{1, 1, on ? (byte) 1 : (byte) 0}); }
 public static byte[] setVoiceWakeup(boolean on) { return build(43, 1, new byte[]{1, 1, on ? (byte) 1 : (byte) 0}); }
 public static byte[] setFeatureSwitch1B(int featureKey, int val) {
  return build(43, 180, new byte[]{1, 1, (byte) featureKey, 2, 1, (byte) val});
 }
 public static byte[] setAiAgent(int agent) {
  // 0=system assistant, 1=Doubao, 2=other
  return build(43, 180, new byte[]{1, 1, 35, 2, 4, (byte) agent, 0, 0, 0});
 }
 public static byte[] setEqPreset(int modeId) {
  return build(43, 73, new byte[]{1, 1, (byte) modeId});
 }
 public static byte[] setCustomEq(int id, byte[] gains10, String name) {
  byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
  ByteArrayOutputStream out = new ByteArrayOutputStream();
  out.write(1); out.write(1); out.write(id & 0xFF);
  out.write(2); out.write(1); out.write(gains10.length & 0xFF);
  out.write(5); out.write(1); out.write(1);
  out.write(3); out.write(gains10.length & 0xFF); out.write(gains10, 0, gains10.length);
  out.write(4); out.write(nameBytes.length & 0xFF); out.write(nameBytes, 0, nameBytes.length);
  return build(43, 73, out.toByteArray());
 }
 public static byte[] setDoubleConnect(boolean on) { return build(43, 46, new byte[]{1, 1, on ? (byte) 1 : (byte) 0}); }
 public static byte[] setPrimaryDevice(byte[] mac6) {
  byte[] p = new byte[8];
  p[0] = 1; p[1] = 6;
  System.arraycopy(mac6, 0, p, 2, 6);
  return build(43, 50, p);
 }
 public static byte[] setSingleDeviceOp(int opType, byte[] mac6) {
  byte[] p = new byte[8];
  p[0] = (byte) opType; p[1] = 6;
  System.arraycopy(mac6, 0, p, 2, 6);
  return build(43, 51, p);
 }
 public static byte[] setRing(int leftState, int rightState) {
  // 0=stop, 1=ring
  return build(43, 93, new byte[]{1, 2, (byte) leftState, (byte) rightState});
 }

 public static String formatMac(byte[] b) {
  if (b == null || b.length != 6) return "";
  return String.format(Locale.ROOT, "%02X:%02X:%02X:%02X:%02X:%02X",
   b[0]&0xFF, b[1]&0xFF, b[2]&0xFF, b[3]&0xFF, b[4]&0xFF, b[5]&0xFF);
 }
}
