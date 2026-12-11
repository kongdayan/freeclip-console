package app.freeclip.console;

import android.content.Context;

/** Single shared BluetoothController instance for the activity and the foreground service. */
final class Ctrl {
 private static BluetoothController inst;

 private Ctrl() {}

 static synchronized BluetoothController get(Context c, BluetoothController.Listener l) {
  if (inst == null) inst = new BluetoothController(c, l);
  else if (l != null) inst.addListener(l);
  return inst;
 }

 static synchronized void dropIfUnused() {
  if (inst == null) return;
  if (inst.hasListeners()) return;
  inst.shutdown();
  inst = null;
 }
}
