package app.freeclip.console;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Pure Android SDK Material Design 3 (Material You) UI component kit. */
public final class UiKit {
 // Material 3 Tonal Color Tokens — light defaults, dark via init()/applyDark().
 public static boolean dark = false;

 public static int BG, SURFACE, SURFACE_TONAL, SURFACE_VARIANT, CARD_STROKE;
 public static int PRIMARY, PRIMARY_CONTAINER, ON_PRIMARY, ON_PRIMARY_CONTAINER;
 public static int TEXT_PRIMARY, TEXT_SECONDARY, OUTLINE, DIVIDER;
 public static int SUCCESS, SUCCESS_BG, WARN, WARN_BG, DANGER, DANGER_BG;
 public static int CHIP_BG, CHEVRON, HANDLE, SEEK_TRACK, HERO_TOP, HERO_BOTTOM, HERO_STROKE;
 public static int SWITCH_TRACK_OFF, SWITCH_TRACK_EDGE, SWITCH_THUMB_OFF;
 public static int RIPPLE_NEUTRAL, RIPPLE_ACCENT, RIPPLE_STRONG, RIPPLE_ON_PRIMARY;

 static { applyDark(false); }

 /** Picks the palette matching the system night mode. Call before building any UI. */
 public static void init(Context c) {
  int mode = c.getResources().getConfiguration().uiMode
    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
  applyDark(mode == android.content.res.Configuration.UI_MODE_NIGHT_YES);
 }

 public static void applyDark(boolean d) {
  dark = d;
  if (!d) {
   BG = 0xFFF7F9FC; SURFACE = 0xFFFFFFFF; SURFACE_TONAL = 0xFFEEF3FB; SURFACE_VARIANT = 0xFFE8EDF5;
   CARD_STROKE = 0xFFEAEFF7;
   PRIMARY = 0xFF2563EB; PRIMARY_CONTAINER = 0xFFDBEAFE;
   ON_PRIMARY = 0xFFFFFFFF; ON_PRIMARY_CONTAINER = 0xFF1E3A8A;
   TEXT_PRIMARY = 0xFF0F172A; TEXT_SECONDARY = 0xFF64748B; OUTLINE = 0xFFCBD5E1; DIVIDER = 0xFFF1F5F9;
   SUCCESS = 0xFF059669; SUCCESS_BG = 0xFFD1FAE5; WARN = 0xFFD97706; WARN_BG = 0xFFFEF3C7;
   DANGER = 0xFFDC2626; DANGER_BG = 0xFFFEE2E2;
   CHIP_BG = 0xFFE2E8F0; CHEVRON = 0xFF94A3B8; HANDLE = 0xFFCBD5E1; SEEK_TRACK = 0xFFE2E8F0;
   HERO_TOP = 0xFFEDF4FF; HERO_BOTTOM = 0xFFFFFFFF; HERO_STROKE = 0xFFDCE7FA;
   SWITCH_TRACK_OFF = 0xFFE2E8F0; SWITCH_TRACK_EDGE = 0xFF94A3B8; SWITCH_THUMB_OFF = 0xFF64748B;
   RIPPLE_NEUTRAL = 0x18000000; RIPPLE_ACCENT = 0x142563EB;
   RIPPLE_STRONG = 0x26000000; RIPPLE_ON_PRIMARY = 0x22FFFFFF;
  } else {
   BG = 0xFF0B1220; SURFACE = 0xFF141E33; SURFACE_TONAL = 0xFF1B2740; SURFACE_VARIANT = 0xFF223050;
   CARD_STROKE = 0xFF1F2C45;
   PRIMARY = 0xFF7FB2FF; PRIMARY_CONTAINER = 0xFF1E3A8A;
   ON_PRIMARY = 0xFF08111F; ON_PRIMARY_CONTAINER = 0xFFCFE3FF;
   TEXT_PRIMARY = 0xFFE8EEF9; TEXT_SECONDARY = 0xFF93A4BF; OUTLINE = 0xFF3A4A66; DIVIDER = 0xFF1F2A40;
   SUCCESS = 0xFF34D399; SUCCESS_BG = 0xFF10392C; WARN = 0xFFFBBF24; WARN_BG = 0xFF3B2C0B;
   DANGER = 0xFFF87171; DANGER_BG = 0xFF451A1A;
   CHIP_BG = 0xFF2B3A55; CHEVRON = 0xFF7E93B2; HANDLE = 0xFF44546F; SEEK_TRACK = 0xFF2B3A55;
   HERO_TOP = 0xFF17223C; HERO_BOTTOM = 0xFF141E33; HERO_STROKE = 0xFF2A3A57;
   SWITCH_TRACK_OFF = 0xFF3B4A68; SWITCH_TRACK_EDGE = 0xFF6A7E9E; SWITCH_THUMB_OFF = 0xFFCBD9EE;
   RIPPLE_NEUTRAL = 0x24FFFFFF; RIPPLE_ACCENT = 0x2279A9FF;
   RIPPLE_STRONG = 0x2EFFFFFF; RIPPLE_ON_PRIMARY = 0x22000000;
  }
 }

 public static int dp(Context c, int v) {
  return Math.round(v * c.getResources().getDisplayMetrics().density);
 }

 public static GradientDrawable rounded(int color, int radiusDp, Context c) {
  GradientDrawable d = new GradientDrawable();
  d.setColor(color);
  d.setCornerRadius(dp(c, radiusDp));
  return d;
 }

 public static GradientDrawable outlinedRounded(int bg, int stroke, int strokeDp, int radiusDp, Context c) {
  GradientDrawable d = rounded(bg, radiusDp, c);
  d.setStroke(dp(c, strokeDp), stroke);
  return d;
 }

 public static Drawable rippleRounded(int bg, int rippleColor, int radiusDp, Context c) {
  return new RippleDrawable(ColorStateList.valueOf(rippleColor), rounded(bg, radiusDp, c), rounded(0xFFFFFFFF, radiusDp, c));
 }

 // --- M3 Elevated Card ---
 public static LinearLayout card(Context c, String sectionTitle) {
  LinearLayout card = new LinearLayout(c);
  card.setOrientation(LinearLayout.VERTICAL);
  card.setBackground(outlinedRounded(SURFACE, CARD_STROKE, 1, 20, c));
  card.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16));
  card.setElevation(dp(c, 1));
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.setMargins(0, 0, 0, dp(c, 14));
  card.setLayoutParams(lp);
  if (sectionTitle != null) {
   TextView t = new TextView(c);
   t.setText(sectionTitle);
   t.setTextSize(13);
   t.setLetterSpacing(0.03f);
   t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
   t.setTextColor(PRIMARY);
   t.setPadding(0, 0, 0, dp(c, 10));
   card.addView(t);
  }
  return card;
 }

 public static View divider(Context c) {
  View v = new View(c);
  v.setBackgroundColor(DIVIDER);
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 1)));
  lp.setMargins(0, dp(c, 4), 0, dp(c, 4));
  v.setLayoutParams(lp);
  return v;
 }

 // --- M3 Pill Button (Filled / Tonal / Outlined) ---
 public static TextView pillButton(Context c, String text, int bg, int fg, View.OnClickListener l) {
  TextView b = new TextView(c);
  b.setText(text);
  b.setGravity(Gravity.CENTER);
  b.setTextSize(13.5f);
  b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
  b.setTextColor(fg);
  b.setBackground(rippleRounded(bg, RIPPLE_STRONG, 22, c));
  b.setPadding(dp(c, 16), dp(c, 11), dp(c, 16), dp(c, 11));
  b.setClickable(true);
  b.setFocusable(true);
  b.setOnClickListener(l);
  return b;
 }

 // --- M3 Status Chip ---
 public static TextView chip(Context c, String text, int bg, int fg) {
  TextView tv = new TextView(c);
  tv.setText(text);
  tv.setTextSize(12);
  tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
  tv.setTextColor(fg);
  tv.setBackground(rounded(bg, 14, c));
  tv.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
  return tv;
 }

 // --- M3 Segmented Chip Group (Horizontal single-select) ---
 public static final class ChipGroupRow extends LinearLayout {
  private final TextView[] chips;
  private int selected = 0;
  private boolean suppress = false;

  public ChipGroupRow(Context c, String[] labels, IntConsumer onPick) {
   super(c);
   setOrientation(HORIZONTAL);
   chips = new TextView[labels.length];
   for (int i = 0; i < labels.length; i++) {
    final int idx = i;
    TextView ch = new TextView(c);
    ch.setText(labels[i]);
    ch.setGravity(Gravity.CENTER);
    ch.setTextSize(12.5f);
    ch.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    ch.setPadding(dp(c, 8), dp(c, 9), dp(c, 8), dp(c, 9));
    ch.setClickable(true);
    ch.setFocusable(true);
    LayoutParams lp = new LayoutParams(0, -2, 1f);
    if (i > 0) lp.setMarginStart(dp(c, 6));
    ch.setLayoutParams(lp);
    ch.setOnClickListener(v -> {
     setSelected(idx, false);
     if (!suppress) onPick.accept(idx);
    });
    chips[i] = ch;
    addView(ch);
   }
   refreshStyles();
  }

  public void setSelected(int idx, boolean silent) {
   if (idx < 0 || idx >= chips.length) idx = 0;
   suppress = silent;
   selected = idx;
   refreshStyles();
   suppress = false;
  }

  private void refreshStyles() {
   for (int i = 0; i < chips.length; i++) {
    boolean active = (i == selected);
    chips[i].setBackground(active
     ? rippleRounded(PRIMARY_CONTAINER, RIPPLE_ACCENT, 14, getContext())
     : rippleRounded(SURFACE_TONAL, RIPPLE_NEUTRAL, 14, getContext()));
    chips[i].setTextColor(active ? ON_PRIMARY_CONTAINER : TEXT_SECONDARY);
   }
  }
 }

 // --- M3 Custom Animated Switch ---
 public static final class M3Switch extends View {
  public interface OnToggle { void onToggle(boolean checked); }
  private boolean checked = false;
  private float anim = 0f;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();
  private OnToggle listener;
  private boolean suppress = false;

  public M3Switch(Context c) {
   super(c);
   setClickable(true);
   setFocusable(true);
   setOnClickListener(v -> {
    setChecked(!checked, true);
    if (!suppress && listener != null) listener.onToggle(checked);
   });
  }

  public void setOnToggle(OnToggle l) { this.listener = l; }

  public void setChecked(boolean v, boolean animate) {
   if (checked == v) { anim = v ? 1f : 0f; invalidate(); return; }
   checked = v;
   if (!animate) {
    anim = v ? 1f : 0f;
    invalidate();
    return;
   }
   ValueAnimator va = ValueAnimator.ofFloat(anim, v ? 1f : 0f);
   va.setDuration(180);
   va.addUpdateListener(a -> { anim = (float) a.getAnimatedValue(); invalidate(); });
   va.start();
  }

  public void setCheckedSilent(boolean v) {
   suppress = true;
   setChecked(v, false);
   suppress = false;
  }

  @Override protected void onMeasure(int wSpec, int hSpec) {
   setMeasuredDimension(dp(getContext(), 52), dp(getContext(), 32));
  }

  @Override protected void onDraw(Canvas canvas) {
   float w = getWidth(), h = getHeight(), r = h / 2f;
   float stroke = dp(getContext(), 2);
   // Track
   paint.setStyle(Paint.Style.FILL);
   paint.setColor(blendColor(SWITCH_TRACK_OFF, PRIMARY, anim));
   rect.set(0, 0, w, h);
   canvas.drawRoundRect(rect, r, r, paint);

   if (anim < 0.99f) {
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(stroke);
    paint.setColor(blendColor(SWITCH_TRACK_EDGE, PRIMARY, anim));
    rect.set(stroke / 2f, stroke / 2f, w - stroke / 2f, h - stroke / 2f);
    canvas.drawRoundRect(rect, r, r, paint);
   }

   // Thumb (16dp off -> 24dp on)
   float thumbR = dp(getContext(), 8) + dp(getContext(), 4) * anim;
   float cxOff = r;
   float cxOn = w - r;
   float cx = cxOff + (cxOn - cxOff) * anim;
   paint.setStyle(Paint.Style.FILL);
   paint.setColor(blendColor(SWITCH_THUMB_OFF, ON_PRIMARY, anim));
   canvas.drawCircle(cx, r, thumbR, paint);
  }

  private static int blendColor(int c1, int c2, float t) {
   int a = (int) (((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
   int r = (int) (((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
   int g = (int) (((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
   int b = (int) ((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
   return (a << 24) | (r << 16) | (g << 8) | b;
  }
 }

 // --- M3 Setting Row with Switch ---
 public static M3Switch addSwitchItem(LinearLayout parent, Context c, String title, String subtitle, M3Switch.OnToggle onToggle) {
  LinearLayout row = new LinearLayout(c);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER_VERTICAL);
  row.setPadding(0, dp(c, 8), 0, dp(c, 8));

  LinearLayout col = new LinearLayout(c);
  col.setOrientation(LinearLayout.VERTICAL);
  col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
  TextView t = new TextView(c);
  t.setText(title);
  t.setTextSize(15);
  t.setTextColor(TEXT_PRIMARY);
  col.addView(t);
  if (subtitle != null) {
   TextView s = new TextView(c);
   s.setText(subtitle);
   s.setTextSize(12.5f);
   s.setTextColor(TEXT_SECONDARY);
   col.addView(s);
  }

  M3Switch sw = new M3Switch(c);
  sw.setOnToggle(onToggle);
  row.addView(col);
  row.addView(sw);
  parent.addView(row);
  return sw;
 }

 // --- M3 Setting Row with Bottom-Sheet Picker (Replaces ugly Spinner!) ---
 public static final class PickerItem {
  public final TextView valueView;
  private final String[] labels;
  private int selectedIdx = 0;

  public PickerItem(LinearLayout parent, Context c, String title, String[] labels, IntConsumer onPick) {
   this.labels = labels;
   LinearLayout row = new LinearLayout(c);
   row.setOrientation(LinearLayout.HORIZONTAL);
   row.setGravity(Gravity.CENTER_VERTICAL);
   row.setBackground(rippleRounded(SURFACE, RIPPLE_ACCENT, 12, c));
   row.setPadding(dp(c, 4), dp(c, 10), dp(c, 4), dp(c, 10));
   row.setClickable(true);
   row.setFocusable(true);

   LinearLayout col = new LinearLayout(c);
   col.setOrientation(LinearLayout.VERTICAL);
   col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

   TextView t = new TextView(c);
   t.setText(title);
   t.setTextSize(15);
   t.setTextColor(TEXT_PRIMARY);

   valueView = new TextView(c);
   valueView.setText(labels[0]);
   valueView.setTextSize(13);
   valueView.setTextColor(PRIMARY);
   valueView.setPadding(0, dp(c, 2), 0, 0);

   col.addView(t);
   col.addView(valueView);

   TextView chev = new TextView(c);
   chev.setText("›");
   chev.setTextSize(22);
   chev.setTextColor(CHEVRON);
   chev.setPadding(dp(c, 8), 0, dp(c, 4), 0);

   row.addView(col);
   row.addView(chev);
   row.setOnClickListener(v -> showBottomSheet(c, title, labels, selectedIdx, idx -> {
    setSelectedIndex(idx);
    onPick.accept(idx);
   }));
   parent.addView(row);
  }

  public void setSelectedIndex(int idx) {
   if (idx < 0 || idx >= labels.length) idx = 0;
   selectedIdx = idx;
   valueView.setText(labels[idx]);
  }
 }

 public static void showBottomSheet(Context c, String title, String[] options, int currentIdx, IntConsumer onPick) {
  Dialog dlg = new Dialog(c);
  dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

  LinearLayout sheet = new LinearLayout(c);
  sheet.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable bg = new GradientDrawable();
  bg.setColor(SURFACE);
  float r = dp(c, 28);
  bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
  sheet.setBackground(bg);
  sheet.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 28));

  // M3 Drag handle
  View handle = new View(c);
  handle.setBackground(rounded(HANDLE, 3, c));
  LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 4));
  hlp.gravity = Gravity.CENTER_HORIZONTAL;
  hlp.setMargins(0, 0, 0, dp(c, 16));
  handle.setLayoutParams(hlp);
  sheet.addView(handle);

  TextView t = new TextView(c);
  t.setText(title);
  t.setTextSize(17);
  t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  t.setTextColor(TEXT_PRIMARY);
  t.setPadding(dp(c, 4), 0, 0, dp(c, 12));
  sheet.addView(t);

  for (int i = 0; i < options.length; i++) {
   final int idx = i;
   boolean active = (i == currentIdx);
   LinearLayout item = new LinearLayout(c);
   item.setOrientation(LinearLayout.HORIZONTAL);
   item.setGravity(Gravity.CENTER_VERTICAL);
   item.setBackground(active
    ? rippleRounded(PRIMARY_CONTAINER, RIPPLE_ACCENT, 16, c)
    : rippleRounded(SURFACE, RIPPLE_ACCENT, 16, c));
   item.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
   LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
   ilp.setMargins(0, dp(c, 3), 0, dp(c, 3));
   item.setLayoutParams(ilp);

   TextView tv = new TextView(c);
   tv.setText(options[i]);
   tv.setTextSize(15);
   tv.setTextColor(active ? ON_PRIMARY_CONTAINER : TEXT_PRIMARY);
   tv.setTypeface(active ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.DEFAULT);
   tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
   item.addView(tv);

   if (active) {
    TextView chk = new TextView(c);
    chk.setText("✓");
    chk.setTextSize(16);
    chk.setTypeface(null, Typeface.BOLD);
    chk.setTextColor(PRIMARY);
    item.addView(chk);
   }
   item.setOnClickListener(v -> {
    dlg.dismiss();
    onPick.accept(idx);
   });
   sheet.addView(item);
  }

  dlg.setContentView(sheet);
  Window w = dlg.getWindow();
  if (w != null) {
   w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   w.setGravity(Gravity.BOTTOM);
   w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  }
  dlg.show();
 }

 // --- M3 Circular Battery Gauge ---
 public static final class BatteryRingView extends View {
  private String label;
  private int percent = -1;
  private boolean charging = false;
  private final Paint pTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint pArc = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint pSub = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF oval = new RectF();

  public BatteryRingView(Context c, String label) {
   super(c);
   this.label = label;
   pTrack.setStyle(Paint.Style.STROKE);
   pTrack.setStrokeWidth(dp(c, 6));
   pTrack.setStrokeCap(Paint.Cap.ROUND);
   pTrack.setColor(SEEK_TRACK);

   pArc.setStyle(Paint.Style.STROKE);
   pArc.setStrokeWidth(dp(c, 6));
   pArc.setStrokeCap(Paint.Cap.ROUND);

   pText.setTextAlign(Paint.Align.CENTER);
   pText.setTextSize(dp(c, 16));
   pText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
   pText.setColor(TEXT_PRIMARY);

   pSub.setTextAlign(Paint.Align.CENTER);
   pSub.setTextSize(dp(c, 12));
   pSub.setColor(TEXT_SECONDARY);
  }

  public void setBattery(int pct, boolean chg) {
   this.percent = pct;
   this.charging = chg;
   invalidate();
  }

  @Override protected void onMeasure(int wSpec, int hSpec) {
   setMeasuredDimension(MeasureSpec.getSize(wSpec), dp(getContext(), 108));
  }

  @Override protected void onDraw(Canvas canvas) {
   float w = getWidth();
   float ringSize = dp(getContext(), 68);
   float left = (w - ringSize) / 2f;
   float top = dp(getContext(), 8);
   oval.set(left, top, left + ringSize, top + ringSize);

   canvas.drawArc(oval, -90, 360, false, pTrack);
   if (percent >= 0) {
    int col = percent <= 20 ? DANGER : (percent <= 40 ? WARN : SUCCESS);
    pArc.setColor(col);
    canvas.drawArc(oval, -90, 360f * Math.min(100, percent) / 100f, false, pArc);
   }
   String pctStr = percent >= 0 ? (percent + "%") : "--";
   Paint.FontMetrics fm = pText.getFontMetrics();
   float cy = top + ringSize / 2f - (fm.ascent + fm.descent) / 2f;
   canvas.drawText(pctStr, w / 2f, cy, pText);
   canvas.drawText(label + (charging ? " ⚡" : ""), w / 2f, top + ringSize + dp(getContext(), 20), pSub);
  }
 }

 // --- M3 Vector-drawn Bottom Navigation Bar Icon ---
 public static final class NavIconView extends View {
  private final int type; // 0=earbud, 1=touch, 2=eq, 3=devices, 4=tools
  private boolean active;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  public NavIconView(Context c, int type) {
   super(c);
   this.type = type;
   p.setStrokeWidth(dp(c, 2));
   p.setStrokeCap(Paint.Cap.ROUND);
   p.setStrokeJoin(Paint.Join.ROUND);
  }

  public void setActive(boolean a) { this.active = a; invalidate(); }

  @Override protected void onMeasure(int wSpec, int hSpec) {
   setMeasuredDimension(dp(getContext(), 56), dp(getContext(), 32));
  }

  @Override protected void onDraw(Canvas canvas) {
   float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
   if (active) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(PRIMARY_CONTAINER);
    canvas.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p);
   }
   p.setStyle(Paint.Style.STROKE);
   p.setColor(active ? ON_PRIMARY_CONTAINER : TEXT_SECONDARY);
   float s = dp(getContext(), 8);
   if (type == 0) {
    // Headphone / Earbud arc
    canvas.drawArc(new RectF(cx - s, cy - s, cx + s, cy + s), 180, 180, false, p);
    canvas.drawRoundRect(new RectF(cx - s, cy - 1, cx - s / 2f, cy + s * 0.85f), 4, 4, p);
    canvas.drawRoundRect(new RectF(cx + s / 2f, cy - 1, cx + s, cy + s * 0.85f), 4, 4, p);
   } else if (type == 1) {
    // Touch concentric ripples
    canvas.drawCircle(cx, cy, s * 0.35f, p);
    canvas.drawCircle(cx, cy, s * 0.85f, p);
   } else if (type == 2) {
    // 3 vertical EQ sliders
    float x1 = cx - s * 0.7f, x2 = cx, x3 = cx + s * 0.7f;
    canvas.drawLine(x1, cy - s * 0.8f, x1, cy + s * 0.8f, p);
    canvas.drawLine(x2, cy - s * 0.8f, x2, cy + s * 0.8f, p);
    canvas.drawLine(x3, cy - s * 0.8f, x3, cy + s * 0.8f, p);
    p.setStyle(Paint.Style.FILL);
    float kr = dp(getContext(), 3);
    canvas.drawCircle(x1, cy - s * 0.2f, kr, p);
    canvas.drawCircle(x2, cy + s * 0.3f, kr, p);
    canvas.drawCircle(x3, cy - s * 0.4f, kr, p);
   } else if (type == 3) {
    // Dual devices (overlapping rectangles)
    canvas.drawRoundRect(new RectF(cx - s, cy - s * 0.6f, cx + s * 0.35f, cy + s * 0.6f), 4, 4, p);
    canvas.drawRoundRect(new RectF(cx - s * 0.1f, cy - s * 0.25f, cx + s, cy + s * 0.85f), 4, 4, p);
   } else {
    // Tools / Mic wave
    canvas.drawLine(cx - s * 0.8f, cy, cx - s * 0.8f, cy + 1, p);
    canvas.drawLine(cx - s * 0.4f, cy - s * 0.5f, cx - s * 0.4f, cy + s * 0.5f, p);
    canvas.drawLine(cx, cy - s * 0.85f, cx, cy + s * 0.85f, p);
    canvas.drawLine(cx + s * 0.4f, cy - s * 0.5f, cx + s * 0.4f, cy + s * 0.5f, p);
    canvas.drawLine(cx + s * 0.8f, cy - s * 0.2f, cx + s * 0.8f, cy + s * 0.2f, p);
   }
  }
 }
}
