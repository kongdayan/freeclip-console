package app.freeclip.console;

import java.io.ByteArrayOutputStream;
import java.util.*;

/** Complete Doubao A5 SPP protocol codec (CRC16/ARC + 7-bit varint TLV + VUI control). */
public final class DoubaoA5Protocol {
 public static final UUID SPP_UUID = UUID.fromString("00101020-4c42-0065-636e-614465747942");

 public static int crcArc(byte[] b, int n) {
  int c = 0;
  for (int i = 0; i < n; i++) {
   c ^= b[i] & 0xFF;
   for (int j = 0; j < 8; j++) c = (c >>> 1) ^ ((c & 1) != 0 ? 0xA001 : 0);
  }
  return c;
 }

 public static byte[] build(int nid, int sid, int cid, byte[] payload) {
  int len = 5 + payload.length;
  byte[] b = new byte[len + 5];
  b[0] = (byte) 0xA5;
  b[1] = (byte) ((len >>> 8) & 0xFF);
  b[2] = (byte) (len & 0xFF);
  b[3] = 0x20;
  b[4] = (byte) (nid & 0xFF);
  b[5] = (byte) ((nid >>> 8) & 0xFF);
  b[6] = (byte) (sid & 0xFF);
  b[7] = (byte) (cid & 0xFF);
  System.arraycopy(payload, 0, b, 8, payload.length);
  int c = crcArc(b, len + 3);
  b[len + 3] = (byte) ((c >>> 8) & 0xFF);
  b[len + 4] = (byte) (c & 0xFF);
  return b;
 }

 public static byte[] stopVui(int nid) { return build(nid, 2, 5, new byte[]{3, 2, 3, (byte) 200}); }
 public static byte[] ttsStart(int nid) { return build(nid, 2, 5, new byte[]{1, 1, 2}); }
 public static byte[] ttsEnd(int nid) { return build(nid, 2, 5, new byte[]{1, 1, 1}); }

 public static final class Frame {
  public final int sid, cid;
  public final Map<Integer, byte[]> fields = new LinkedHashMap<>();

  Frame(byte[] b) {
   int p = (b[3] & 0x20) != 0 ? 6 : 4;
   sid = b[p++] & 0xFF;
   cid = b[p++] & 0xFF;
   while (p < b.length - 2) {
    int tag = b[p++] & 0xFF;
    int n = 0, k = 0, x;
    do {
     if (p >= b.length - 2 || ++k > 4) return;
     x = b[p++] & 0xFF;
     n = (n << 7) | (x & 0x7F);
    } while ((x & 0x80) != 0);
    if (n < 0 || n > b.length - 2 - p) return;
    fields.put(tag, Arrays.copyOfRange(b, p, p + n));
    p += n;
   }
  }

  public int u8(int tag) {
   byte[] v = fields.get(tag);
   return (v != null && v.length == 1) ? (v[0] & 0xFF) : -1;
  }

  public long seq() {
   byte[] v = fields.get(1);
   if (v == null || v.length != 4) return -1;
   long n = 0;
   for (byte x : v) n = (n << 8) | (x & 0xFF);
   return n;
  }
 }

 public static final class Stream {
  private final ByteArrayOutputStream pending = new ByteArrayOutputStream();
  public List<Frame> feed(byte[] b, int n) {
   pending.write(b, 0, n);
   byte[] a = pending.toByteArray();
   int p = 0;
   List<Frame> out = new ArrayList<>();
   while (p < a.length) {
    if ((a[p] & 0xFF) != 0xA5) { p++; continue; }
    if (a.length - p < 3) break;
    int size = ((a[p + 1] & 0xFF) << 8) + (a[p + 2] & 0xFF) + 5;
    if (size < 8 || size > 4096) { p++; continue; }
    if (a.length - p < size) break;
    byte[] f = Arrays.copyOfRange(a, p, p + size);
    int expect = ((f[size - 2] & 0xFF) << 8) | (f[size - 1] & 0xFF);
    if (crcArc(f, size - 2) != expect) { p++; continue; }
    out.add(new Frame(f));
    p += size;
   }
   pending.reset();
   if (p < a.length) pending.write(a, p, a.length - p);
   return out;
  }
 }
}
