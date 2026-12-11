package app.freeclip.console;

import android.media.*;
import java.nio.ByteBuffer;

/** Real-time ADTS AAC-LC (16kHz mono) decoder & dBFS meter using Android MediaCodec. */
public final class AacMeter {
 private MediaCodec codec;
 private long pts;
 public volatile double dbfs = Double.NEGATIVE_INFINITY;
 public volatile String error = "";

 private void open() throws Exception {
  if (codec != null) return;
  MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", 16000, 1);
  f.setInteger(MediaFormat.KEY_IS_ADTS, 1);
  f.setByteBuffer("csd-0", ByteBuffer.wrap(new byte[]{0x14, 0x08})); // AAC-LC 16kHz mono
  codec = MediaCodec.createDecoderByType("audio/mp4a-latm");
  codec.configure(f, null, null, 0);
  codec.start();
 }

 public synchronized void feed(byte[] adtsChunk) {
  try {
   open();
   int pos = 0;
   while (pos + 7 <= adtsChunk.length) {
    if ((adtsChunk[pos] & 0xFF) != 0xFF || (adtsChunk[pos + 1] & 0xF6) != 0xF0) break;
    int len = ((adtsChunk[pos + 3] & 3) << 11) | ((adtsChunk[pos + 4] & 0xFF) << 3) | ((adtsChunk[pos + 5] & 0xE0) >>> 5);
    if (len < 7 || pos + len > adtsChunk.length) break;
    int inIdx = codec.dequeueInputBuffer(5000);
    if (inIdx >= 0) {
     ByteBuffer inBuf = codec.getInputBuffer(inIdx);
     inBuf.clear();
     inBuf.put(adtsChunk, pos, len);
     codec.queueInputBuffer(inIdx, 0, len, pts, 0);
     pts += 64000;
    }
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    int outIdx;
    while ((outIdx = codec.dequeueOutputBuffer(info, 0)) >= 0) {
     ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
     if (outBuf != null && info.size >= 2) {
      outBuf.position(info.offset);
      int count = info.size / 2;
      double sum = 0;
      for (int i = 0; i < count; i++) {
       int lo = outBuf.get() & 0xFF;
       int hi = outBuf.get();
       double s = (short) ((hi << 8) | lo);
       sum += s * s;
      }
      double rms = Math.sqrt(sum / count);
      dbfs = rms > 0 ? 20.0 * Math.log10(rms / 32768.0) : Double.NEGATIVE_INFINITY;
     }
     codec.releaseOutputBuffer(outIdx, false);
    }
    pos += len;
   }
  } catch (Exception e) {
   error = e.getClass().getSimpleName();
  }
 }

 public synchronized void close() {
  if (codec != null) {
   try { codec.stop(); } catch (Exception ignored) {}
   try { codec.release(); } catch (Exception ignored) {}
   codec = null;
  }
  dbfs = Double.NEGATIVE_INFINITY;
 }
}
