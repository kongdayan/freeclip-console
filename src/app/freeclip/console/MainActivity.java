package app.freeclip.console;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Material Design 3 Huawei FreeClip 2 Console (5A Hardware Config + A5 Voice Monitor). */
public class MainActivity extends Activity implements BluetoothController.Listener {
 private BluetoothController ctrl;
 private final Handler main = new Handler(Looper.getMainLooper());
 private boolean updatingUi = false;

 // Navigation
 private final LinearLayout[] tabViews = new LinearLayout[5];
 private final UiKit.NavIconView[] navIcons = new UiKit.NavIconView[5];
 private final TextView[] navLabels = new TextView[5];

 // Overview views
 private TextView tvDeviceTitle, tvDeviceMeta, tvConnPill, tvWearBadge, btnConn5a;
 private UiKit.BatteryRingView ringL, ringR, ringC;
 private UiKit.ChipGroupRow chipAiAgent, chipBridgeTarget;
 private UiKit.M3Switch swBridgeEnable;

 // Gesture views
 private UiKit.PickerItem pkDblL, pkDblR, pkDblCall, pkTriL, pkTriR, pkLongL, pkLongR, pkSlideL, pkSlideR, pkHeadGesture;
 private UiKit.ChipGroupRow chipLongMode;
 private UiKit.M3Switch swWearDetect, swDropDetect, swVoiceWake, swOneShot;

 // Acoustics views
 private UiKit.ChipGroupRow chipEqPreset;
 private TextView tvEqCustomTitle;
 private final SeekBar[] eqBars = new SeekBar[10];
 private final TextView[] eqVals = new TextView[10];
 private UiKit.M3Switch swSpatial, swAdaptive, swWindNoise;

 // Dual-device views
 private UiKit.M3Switch swDoubleConnect;
 private LinearLayout bondedListContainer;

 // Tools & A5 views
 private TextView tvBatteryStatus;
 private TextView tvLangInfo, tvA5Status, tvA5Meter, tvLog, btnConnA5;
 private ProgressBar pbA5Level;
 private final ArrayDeque<String> logLines = new ArrayDeque<>();

 // Option tables
 private static final String[] DBL_LABELS = {"唤醒语音助手", "播放 / 暂停", "下一首", "上一首", "无功能"};
 private static final int[] DBL_VALS = {0, 1, 2, 7, 255};
 private static final String[] CALL_LABELS = {"接听 / 挂断电话", "无功能"};
 private static final int[] CALL_VALS = {0, 255};
 private static final String[] TRI_LABELS = {"下一首", "上一首", "随心听", "无功能"};
 private static final int[] TRI_VALS = {2, 7, 5, 255};
 private static final String[] LONG_LABELS = {"唤醒 AI 助手", "无功能"};
 private static final int[] LONG_VALS = {0, 255};
 private static final String[] LONG_MODE_LABELS = {"连续对话", "按住说话"};
 private static final String[] SLIDE_LABELS = {"音量调节", "上一首 / 下一首", "无功能"};
 private static final int[] SLIDE_VALS = {0, 1, 255};
 private static final String[] HEAD_LABELS = {"关闭", "点头接听 / 摇头拒接", "播报与交互控制"};
 private static final int[] HEAD_VALS = {0, 1, 2};
 private static final String[] AGENT_LABELS = {"系统助理", "豆包 AI", "其他助手"};
 private static final int[] AGENT_VALS = {0, 1, 2};
 private static final String[] BRIDGE_LABELS = {"ChatGPT 语音", "Gemini", "仅监控"};
 private static final String[] EQ_LABELS = {"默认", "低音", "高音", "人声", "自定义"};
 private static final int[] EQ_VALS = {1, 3, 9, 10, 100};
 private static final String[] EQ_BANDS = {"31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"};

 private int dp(int v) { return UiKit.dp(this, v); }

 @Override protected void onCreate(Bundle savedInstanceState) {
  super.onCreate(savedInstanceState);
  UiKit.init(this);
  FreeClipService.ensure(this);
  ctrl = Ctrl.get(this, this);

  // Status / navigation bars follow the resolved palette (light or dark)
  Window w = getWindow();
  w.setStatusBarColor(UiKit.BG);
  w.setNavigationBarColor(UiKit.SURFACE);

  LinearLayout root = new LinearLayout(this);
  root.setOrientation(LinearLayout.VERTICAL);
  root.setBackgroundColor(UiKit.BG);
  root.setFitsSystemWindows(true);

  // Clean M3 Top App Bar
  LinearLayout topBar = new LinearLayout(this);
  topBar.setOrientation(LinearLayout.HORIZONTAL);
  topBar.setGravity(Gravity.CENTER_VERTICAL);
  topBar.setPadding(dp(20), dp(14), dp(16), dp(10));
  topBar.setBackgroundColor(UiKit.BG);

  TextView appTitle = new TextView(this);
  appTitle.setText("FreeClip 控制台");
  appTitle.setTextSize(22);
  appTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  appTitle.setTextColor(UiKit.TEXT_PRIMARY);
  appTitle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

  tvConnPill = UiKit.chip(this, "未连接", UiKit.CHIP_BG, UiKit.TEXT_SECONDARY);
  topBar.addView(appTitle);
  topBar.addView(tvConnPill);
  root.addView(topBar);

  // Scrollable content area
  ScrollView scroll = new ScrollView(this);
  scroll.setVerticalScrollBarEnabled(false);
  scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
  FrameLayout host = new FrameLayout(this);
  host.setPadding(dp(16), dp(4), dp(16), dp(20));
  scroll.addView(host);
  root.addView(scroll);

  for (int i = 0; i < 5; i++) {
   tabViews[i] = new LinearLayout(this);
   tabViews[i].setOrientation(LinearLayout.VERTICAL);
   host.addView(tabViews[i]);
  }

  buildOverviewTab(tabViews[0]);
  buildGestureTab(tabViews[1]);
  buildAcousticTab(tabViews[2]);
  buildDualDeviceTab(tabViews[3]);
  buildToolsTab(tabViews[4]);

  // M3 Bottom Navigation Bar
  View navBorder = new View(this);
  navBorder.setBackgroundColor(UiKit.CARD_STROKE);
  navBorder.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
  root.addView(navBorder);

  LinearLayout bottomNav = new LinearLayout(this);
  bottomNav.setOrientation(LinearLayout.HORIZONTAL);
  bottomNav.setBackgroundColor(UiKit.SURFACE);
  bottomNav.setPadding(dp(6), dp(10), dp(6), dp(12));
  String[] names = {"设备", "手势", "声学", "双设备", "工具"};
  for (int i = 0; i < 5; i++) {
   final int idx = i;
   LinearLayout item = new LinearLayout(this);
   item.setOrientation(LinearLayout.VERTICAL);
   item.setGravity(Gravity.CENTER);
   item.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
   item.setClickable(true);
   item.setFocusable(true);
   item.setOnClickListener(v -> selectTab(idx));

   UiKit.NavIconView icon = new UiKit.NavIconView(this, i);
   TextView lbl = new TextView(this);
   lbl.setText(names[i]);
   lbl.setGravity(Gravity.CENTER);
   lbl.setTextSize(11.5f);
   lbl.setPadding(0, dp(4), 0, 0);
   navIcons[i] = icon;
   navLabels[i] = lbl;

   item.addView(icon);
   item.addView(lbl);
   bottomNav.addView(item);
  }
  root.addView(bottomNav);

  selectTab(0);
  setContentView(root);
  WindowInsetsController ic = getWindow().getInsetsController();
  if (ic != null) {
   int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
     | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
   ic.setSystemBarsAppearance(UiKit.dark ? 0 : mask, mask);
  }

  if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
   requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 102);
  }
  if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
   requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 101);
  } else {
   ctrl.connect5a();
   if (ctrl.state.bridgeEnabled) main.postDelayed(() -> ctrl.connectA5(), 500);
  }
 }

 @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
  if (req == 101 && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
   ctrl.connect5a();
   if (ctrl.state.bridgeEnabled) main.postDelayed(() -> ctrl.connectA5(), 500);
  }
 }

 private void selectTab(int idx) {
  for (int i = 0; i < 5; i++) {
   boolean active = (i == idx);
   tabViews[i].setVisibility(active ? View.VISIBLE : View.GONE);
   navIcons[i].setActive(active);
   navLabels[i].setTextColor(active ? UiKit.ON_PRIMARY_CONTAINER : UiKit.TEXT_SECONDARY);
   navLabels[i].setTypeface(active ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.DEFAULT);
  }
 }

 // ==================== Tab 0: Overview ====================
 private void buildOverviewTab(LinearLayout p) {
  // Hero Earbud Card (tonal gradient)
  LinearLayout hero = new LinearLayout(this);
  hero.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable heroBg = new GradientDrawable(
   GradientDrawable.Orientation.TL_BR,
   new int[]{UiKit.HERO_TOP, UiKit.HERO_BOTTOM}
  );
  heroBg.setCornerRadius(dp(24));
  heroBg.setStroke(dp(1), UiKit.HERO_STROKE);
  hero.setBackground(heroBg);
  hero.setPadding(dp(20), dp(18), dp(20), dp(18));
  LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
  hlp.setMargins(0, 0, 0, dp(14));
  hero.setLayoutParams(hlp);

  tvDeviceTitle = new TextView(this);
  tvDeviceTitle.setText("HUAWEI FreeClip 2");
  tvDeviceTitle.setTextSize(20);
  tvDeviceTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  tvDeviceTitle.setTextColor(UiKit.TEXT_PRIMARY);
  hero.addView(tvDeviceTitle);

  tvDeviceMeta = new TextView(this);
  tvDeviceMeta.setText("型号 --  ·  固件 --");
  tvDeviceMeta.setTextSize(12.5f);
  tvDeviceMeta.setTextColor(UiKit.TEXT_SECONDARY);
  tvDeviceMeta.setPadding(0, dp(4), 0, dp(12));
  hero.addView(tvDeviceMeta);

  // Battery Ring Trio
  LinearLayout rings = new LinearLayout(this);
  rings.setOrientation(LinearLayout.HORIZONTAL);
  ringL = new UiKit.BatteryRingView(this, "左耳");
  ringR = new UiKit.BatteryRingView(this, "右耳");
  ringC = new UiKit.BatteryRingView(this, "充电盒");
  for (View r : new View[]{ringL, ringR, ringC}) {
   r.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
   rings.addView(r);
  }
  hero.addView(rings);

  tvWearBadge = new TextView(this);
  tvWearBadge.setText("佩戴状态：等待同步");
  tvWearBadge.setTextSize(12.5f);
  tvWearBadge.setTextColor(UiKit.TEXT_SECONDARY);
  tvWearBadge.setGravity(Gravity.CENTER);
  tvWearBadge.setPadding(0, dp(4), 0, dp(14));
  hero.addView(tvWearBadge);

  LinearLayout actions = new LinearLayout(this);
  actions.setOrientation(LinearLayout.HORIZONTAL);
  btnConn5a = UiKit.pillButton(this, "连接耳机", UiKit.PRIMARY, UiKit.ON_PRIMARY, v -> {
   if (ctrl.state.hw5aConnected) ctrl.disconnect5a(); else ctrl.connect5a();
  });
  TextView btnRef = UiKit.pillButton(this, "刷新状态", UiKit.PRIMARY_CONTAINER, UiKit.ON_PRIMARY_CONTAINER, v -> ctrl.refreshAll5a());
  LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
  lp1.setMarginEnd(dp(10));
  btnConn5a.setLayoutParams(lp1);
  btnRef.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
  actions.addView(btnConn5a);
  actions.addView(btnRef);
  hero.addView(actions);
  p.addView(hero);

  // AI Agent Segmented Card
  LinearLayout agentCard = UiKit.card(this, "AI 语音助手通道");
  chipAiAgent = new UiKit.ChipGroupRow(this, AGENT_LABELS, idx -> {
   ctrl.state.aiAgent = AGENT_VALS[idx];
   ctrl.send5a("AI助手=" + AGENT_LABELS[idx], Hw5aProtocol.setAiAgent(AGENT_VALS[idx]));
  });
  agentCard.addView(chipAiAgent);
  TextView agentHint = new TextView(this);
  agentHint.setText("切换为「豆包 AI」后，耳机长按手势会绕过系统 YOYO，直接走独立 A5 通道上报给本 App。");
  agentHint.setTextSize(12);
  agentHint.setTextColor(UiKit.TEXT_SECONDARY);
  agentHint.setPadding(0, dp(10), 0, 0);
  agentCard.addView(agentHint);
  p.addView(agentCard);

  // A5 -> ChatGPT / Gemini Bridge Card
  LinearLayout bridgeCard = UiKit.card(this, "长按耳机直唤第三方 AI（A5 桥接）");
  swBridgeEnable = UiKit.addSwitchItem(bridgeCard, this, "启用长按桥接", "长按耳机自动释放私麦并拉起所选 AI 语音", on -> {
   ctrl.state.bridgeEnabled = on;
   if (on && !ctrl.state.a5Connected) ctrl.connectA5();
  });
  swBridgeEnable.setCheckedSilent(ctrl.state.bridgeEnabled);

  TextView btLbl = new TextView(this);
  btLbl.setText("唤起目标");
  btLbl.setTextSize(12.5f);
  btLbl.setTextColor(UiKit.TEXT_SECONDARY);
  btLbl.setPadding(0, dp(8), 0, dp(8));
  bridgeCard.addView(btLbl);

  chipBridgeTarget = new UiKit.ChipGroupRow(this, BRIDGE_LABELS, idx -> {
   ctrl.state.bridgeTarget = idx;
   onLog("桥接目标 -> " + BRIDGE_LABELS[idx]);
  });
  bridgeCard.addView(chipBridgeTarget);

  TextView btnTestCall = UiKit.pillButton(this, "测试立即唤起所选 AI", UiKit.PRIMARY_CONTAINER, UiKit.ON_PRIMARY_CONTAINER, v -> launchBridgeTarget());
  LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
  tlp.setMargins(0, dp(12), 0, 0);
  btnTestCall.setLayoutParams(tlp);
  bridgeCard.addView(btnTestCall);
  p.addView(bridgeCard);
 }

 // ==================== Tab 1: Gestures ====================
 private void buildGestureTab(LinearLayout p) {
  LinearLayout c1 = UiKit.card(this, "触控手势自定义");
  pkDblL = new UiKit.PickerItem(c1, this, "双击左耳", DBL_LABELS, i -> ctrl.send5a("双击左耳", Hw5aProtocol.setDoubleClick(1, DBL_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkDblR = new UiKit.PickerItem(c1, this, "双击右耳", DBL_LABELS, i -> ctrl.send5a("双击右耳", Hw5aProtocol.setDoubleClick(2, DBL_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkDblCall = new UiKit.PickerItem(c1, this, "通话中双击", CALL_LABELS, i -> ctrl.send5a("通话双击", Hw5aProtocol.setDoubleClick(4, CALL_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkTriL = new UiKit.PickerItem(c1, this, "三击左耳", TRI_LABELS, i -> ctrl.send5a("三击左耳", Hw5aProtocol.setTripleClick(1, TRI_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkTriR = new UiKit.PickerItem(c1, this, "三击右耳", TRI_LABELS, i -> ctrl.send5a("三击右耳", Hw5aProtocol.setTripleClick(2, TRI_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkSlideL = new UiKit.PickerItem(c1, this, "上下滑动左耳", SLIDE_LABELS, i -> ctrl.send5a("滑动左耳", Hw5aProtocol.setSlide(1, SLIDE_VALS[i])));
  c1.addView(UiKit.divider(this));
  pkSlideR = new UiKit.PickerItem(c1, this, "上下滑动右耳", SLIDE_LABELS, i -> ctrl.send5a("滑动右耳", Hw5aProtocol.setSlide(2, SLIDE_VALS[i])));
  p.addView(c1);

  LinearLayout cLong = UiKit.card(this, "长按 AI 键与语音模式");
  pkLongL = new UiKit.PickerItem(cLong, this, "长按左耳", LONG_LABELS, i -> ctrl.send5a("长按左耳", Hw5aProtocol.setLongPress(1, LONG_VALS[i])));
  cLong.addView(UiKit.divider(this));
  pkLongR = new UiKit.PickerItem(cLong, this, "长按右耳", LONG_LABELS, i -> ctrl.send5a("长按右耳", Hw5aProtocol.setLongPress(2, LONG_VALS[i])));
  TextView lmTitle = new TextView(this);
  lmTitle.setText("长按交互方式");
  lmTitle.setTextSize(13);
  lmTitle.setTextColor(UiKit.TEXT_SECONDARY);
  lmTitle.setPadding(0, dp(10), 0, dp(8));
  cLong.addView(lmTitle);
  chipLongMode = new UiKit.ChipGroupRow(this, LONG_MODE_LABELS, idx ->
   ctrl.send5a("长按模式=" + LONG_MODE_LABELS[idx], Hw5aProtocol.setLongPressMode(idx == 1))
  );
  cLong.addView(chipLongMode);
  p.addView(cLong);

  LinearLayout c2 = UiKit.card(this, "佩戴、唤醒与头部手势");
  swWearDetect = UiKit.addSwitchItem(c2, this, "智能佩戴检测", "摘下耳机自动暂停播放", on -> ctrl.send5a("佩戴检测=" + on, Hw5aProtocol.setWearDetect(on)));
  c2.addView(UiKit.divider(this));
  swDropDetect = UiKit.addSwitchItem(c2, this, "掉落提醒", "耳机意外滑落时提醒", on -> ctrl.send5a("掉落提醒=" + on, Hw5aProtocol.setFeatureSwitch1B(7, on ? 1 : 0)));
  c2.addView(UiKit.divider(this));
  swVoiceWake = UiKit.addSwitchItem(c2, this, "语音唤醒总开关", "控制耳机本地语音唤醒监听", on -> ctrl.send5a("语音唤醒=" + on, Hw5aProtocol.setVoiceWakeup(on)));
  c2.addView(UiKit.divider(this));
  swOneShot = UiKit.addSwitchItem(c2, this, "一句话免唤醒", "支持唤醒词连说指令", on -> ctrl.send5a("免唤醒=" + on, Hw5aProtocol.setFeatureSwitch1B(3, on ? 1 : 0)));
  c2.addView(UiKit.divider(this));
  pkHeadGesture = new UiKit.PickerItem(c2, this, "头部手势（点头 / 摇头）", HEAD_LABELS, i -> ctrl.send5a("头部手势", Hw5aProtocol.setFeatureSwitch1B(11, HEAD_VALS[i])));
  p.addView(c2);
 }

 // ==================== Tab 2: Acoustics & EQ ====================
 private void buildAcousticTab(LinearLayout p) {
  LinearLayout c1 = UiKit.card(this, "声学增强");
  swSpatial = UiKit.addSwitchItem(c1, this, "独立空间音频", "沉浸式声场渲染", on -> ctrl.send5a("空间音频=" + on, Hw5aProtocol.setFeatureSwitch1B(24, on ? 1 : 0)));
  c1.addView(UiKit.divider(this));
  swAdaptive = UiKit.addSwitchItem(c1, this, "自适应音量", "根据环境噪声自动补偿音量", on -> ctrl.send5a("自适应音频=" + on, Hw5aProtocol.setFeatureSwitch1B(2, on ? 1 : 0)));
  c1.addView(UiKit.divider(this));
  swWindNoise = UiKit.addSwitchItem(c1, this, "防风噪", "降低骑行与大风环境通话风噪", on -> ctrl.send5a("防风噪=" + on, Hw5aProtocol.setFeatureSwitch1B(29, on ? 1 : 0)));
  p.addView(c1);

  LinearLayout c2 = UiKit.card(this, "EQ 音效与 10 段均衡器");
  chipEqPreset = new UiKit.ChipGroupRow(this, EQ_LABELS, idx -> ctrl.send5a("切换EQ=" + EQ_LABELS[idx], Hw5aProtocol.setEqPreset(EQ_VALS[idx])));
  c2.addView(chipEqPreset);

  tvEqCustomTitle = new TextView(this);
  tvEqCustomTitle.setText("当前自定义配置：我的音效1");
  tvEqCustomTitle.setTextSize(12.5f);
  tvEqCustomTitle.setTextColor(UiKit.TEXT_SECONDARY);
  tvEqCustomTitle.setPadding(0, dp(12), 0, dp(8));
  c2.addView(tvEqCustomTitle);

  for (int i = 0; i < 10; i++) {
   final int band = i;
   LinearLayout row = new LinearLayout(this);
   row.setOrientation(LinearLayout.HORIZONTAL);
   row.setGravity(Gravity.CENTER_VERTICAL);
   row.setPadding(0, dp(3), 0, dp(3));

   TextView lb = new TextView(this);
   lb.setText(EQ_BANDS[i]);
   lb.setTextSize(12);
   lb.setTextColor(UiKit.TEXT_SECONDARY);
   lb.setWidth(dp(36));

   SeekBar sb = new SeekBar(this);
   sb.setMax(120);
   sb.setProgressTintList(ColorStateList.valueOf(UiKit.PRIMARY));
   sb.setThumbTintList(ColorStateList.valueOf(UiKit.PRIMARY));
   sb.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

   TextView val = new TextView(this);
   val.setText("0");
   val.setTextSize(12);
   val.setTextColor(UiKit.TEXT_PRIMARY);
   val.setTypeface(Typeface.MONOSPACE);
   val.setWidth(dp(32));
   val.setGravity(Gravity.END);

   sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
    @Override public void onProgressChanged(SeekBar s, int prog, boolean fromUser) {
     val.setText(String.valueOf(prog));
     if (fromUser) ctrl.state.eqGains[band] = (byte) prog;
    }
    @Override public void onStartTrackingTouch(SeekBar s) {}
    @Override public void onStopTrackingTouch(SeekBar s) {}
   });
   eqBars[i] = sb;
   eqVals[i] = val;
   row.addView(lb);
   row.addView(sb);
   row.addView(val);
   c2.addView(row);
  }

  TextView btnSave = UiKit.pillButton(this, "保存 10 段自定义 EQ 到耳机", UiKit.PRIMARY, UiKit.ON_PRIMARY, v ->
   ctrl.send5a("写入自定义EQ", Hw5aProtocol.setCustomEq(100, ctrl.state.eqGains, ctrl.state.eqCustomName))
  );
  LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
  slp.setMargins(0, dp(12), 0, 0);
  btnSave.setLayoutParams(slp);
  c2.addView(btnSave);
  p.addView(c2);
 }

 // ==================== Tab 3: Dual Device ====================
 private void buildDualDeviceTab(LinearLayout p) {
  LinearLayout c1 = UiKit.card(this, "多设备连接");
  swDoubleConnect = UiKit.addSwitchItem(c1, this, "双设备同时连接", "允许同时连接两台蓝牙设备并自动切换音频", on -> ctrl.send5a("双连接=" + on, Hw5aProtocol.setDoubleConnect(on)));
  TextView btnRef = UiKit.pillButton(this, "刷新已配对设备", UiKit.PRIMARY_CONTAINER, UiKit.ON_PRIMARY_CONTAINER, v -> {
   synchronized (ctrl.state.pairedDevices) { ctrl.state.pairedDevices.clear(); }
   ctrl.send5a("查询已配对设备", Hw5aProtocol.queryBondedDevices());
  });
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.setMargins(0, dp(10), 0, 0);
  btnRef.setLayoutParams(lp);
  c1.addView(btnRef);
  p.addView(c1);

  bondedListContainer = new LinearLayout(this);
  bondedListContainer.setOrientation(LinearLayout.VERTICAL);
  p.addView(bondedListContainer);
 }

 // ==================== Tab 4: Tools & A5 ====================
 private void buildToolsTab(LinearLayout p) {
  LinearLayout c1 = UiKit.card(this, "查找耳机（近场响铃）");
  LinearLayout row = new LinearLayout(this);
  row.setOrientation(LinearLayout.HORIZONTAL);
  TextView bL = UiKit.pillButton(this, "左耳响铃", UiKit.WARN_BG, UiKit.WARN, v -> ctrl.send5a("左耳响铃", Hw5aProtocol.setRing(1, 0)));
  TextView bR = UiKit.pillButton(this, "右耳响铃", UiKit.WARN_BG, UiKit.WARN, v -> ctrl.send5a("右耳响铃", Hw5aProtocol.setRing(0, 1)));
  TextView bOff = UiKit.pillButton(this, "停止响铃", UiKit.SURFACE_TONAL, UiKit.TEXT_PRIMARY, v -> ctrl.send5a("停止响铃", Hw5aProtocol.setRing(0, 0)));
  for (View b : new View[]{bL, bR, bOff}) {
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
   lp.setMargins(dp(3), 0, dp(3), 0);
   b.setLayoutParams(lp);
   row.addView(b);
  }
  c1.addView(row);
  tvLangInfo = new TextView(this);
  tvLangInfo.setText("提示音语言：--");
  tvLangInfo.setTextSize(12.5f);
  tvLangInfo.setTextColor(UiKit.TEXT_SECONDARY);
  tvLangInfo.setPadding(0, dp(12), 0, 0);
  c1.addView(tvLangInfo);
  p.addView(c1);

  LinearLayout c2 = UiKit.card(this, "A5 语音控制通道（独立监控）");
  btnConnA5 = UiKit.pillButton(this, "连接 A5 语音通道", UiKit.PRIMARY, UiKit.ON_PRIMARY, v -> {
   if (ctrl.state.a5Connected) ctrl.disconnectA5(); else ctrl.connectA5();
  });
  c2.addView(btnConnA5);

  tvA5Status = new TextView(this);
  tvA5Status.setText("状态：未连接");
  tvA5Status.setTextSize(13.5f);
  tvA5Status.setTextColor(UiKit.TEXT_PRIMARY);
  tvA5Status.setPadding(0, dp(12), 0, dp(4));
  c2.addView(tvA5Status);

  tvA5Meter = new TextView(this);
  tvA5Meter.setText("实时音量：静音");
  tvA5Meter.setTextSize(12.5f);
  tvA5Meter.setTextColor(UiKit.TEXT_SECONDARY);
  tvA5Meter.setPadding(0, 0, 0, dp(6));
  c2.addView(tvA5Meter);

  pbA5Level = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
  pbA5Level.setMax(100);
  pbA5Level.setProgressTintList(ColorStateList.valueOf(UiKit.PRIMARY));
  c2.addView(pbA5Level);

  LinearLayout a5Btns = new LinearLayout(this);
  a5Btns.setOrientation(LinearLayout.HORIZONTAL);
  a5Btns.setPadding(0, dp(12), 0, 0);
  TextView bStop = UiKit.pillButton(this, "主动停麦", UiKit.DANGER_BG, UiKit.DANGER, v -> ctrl.sendA5("stopVUI(3,200)", DoubaoA5Protocol.stopVui(ctrl.nextA5Nid())));
  TextView bTts1 = UiKit.pillButton(this, "TTS 开始", UiKit.PRIMARY_CONTAINER, UiKit.ON_PRIMARY_CONTAINER, v -> ctrl.sendA5("TTS_START", DoubaoA5Protocol.ttsStart(ctrl.nextA5Nid())));
  TextView bTts0 = UiKit.pillButton(this, "TTS 结束", UiKit.SURFACE_TONAL, UiKit.TEXT_PRIMARY, v -> ctrl.sendA5("TTS_END", DoubaoA5Protocol.ttsEnd(ctrl.nextA5Nid())));
  for (View b : new View[]{bStop, bTts1, bTts0}) {
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
   lp.setMargins(dp(3), 0, dp(3), 0);
   b.setLayoutParams(lp);
   a5Btns.addView(b);
  }
  c2.addView(a5Btns);
  p.addView(c2);

  // --- Background keep-alive ---
  LinearLayout ck = UiKit.card(this, "后台保活");
  TextView kHint = new TextView(this);
  kHint.setText("前台服务要在电池优化白名单里，熄屏后才不会被系统冻结；加入白名单不会明显增加耗电。"
    + "荣耀/华为还需要在“应用启动管理”里把本应用改为手动管理并允许后台活动。");
  kHint.setTextSize(12.5f);
  kHint.setTextColor(UiKit.TEXT_SECONDARY);
  kHint.setLineSpacing(dp(3), 1f);
  ck.addView(kHint);

  tvBatteryStatus = new TextView(this);
  tvBatteryStatus.setTextSize(12.5f);
  tvBatteryStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
  tvBatteryStatus.setPadding(0, dp(10), 0, 0);
  ck.addView(tvBatteryStatus);

  LinearLayout kRow = new LinearLayout(this);
  kRow.setOrientation(LinearLayout.HORIZONTAL);
  kRow.setPadding(0, dp(12), 0, 0);
  TextView bWhitelist = UiKit.pillButton(this, "加入白名单", UiKit.PRIMARY, UiKit.ON_PRIMARY,
    v -> requestBatteryWhitelist());
  TextView bAutostart = UiKit.pillButton(this, "启动管理", UiKit.SURFACE_TONAL, UiKit.TEXT_PRIMARY,
    v -> openAutoStartSettings());
  for (int i = 0; i < 2; i++) {
   TextView b = i == 0 ? bWhitelist : bAutostart;
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
   lp.setMargins(i == 0 ? 0 : dp(4), 0, i == 0 ? dp(4) : 0, 0);
   b.setLayoutParams(lp);
   kRow.addView(b);
  }
  ck.addView(kRow);
  p.addView(ck);
  refreshBatteryStatus();

  LinearLayout cw = UiKit.card(this, "桌面组件");
  TextView wHint = new TextView(this);
  wHint.setText("三档尺寸自适应：2×2（仅电量）/ 4×2（标准）/ 4×3+（大号，含佩戴态与收音电平）。拖动边缘即可缩放，跟随系统深色。");
  wHint.setTextSize(12.5f);
  wHint.setTextColor(UiKit.TEXT_SECONDARY);
  wHint.setLineSpacing(dp(3), 1f);
  cw.addView(wHint);
  LinearLayout wRow = new LinearLayout(this);
  wRow.setOrientation(LinearLayout.HORIZONTAL);
  wRow.setPadding(0, dp(12), 0, 0);
  TextView bPin = UiKit.pillButton(this, "添加桌面组件", UiKit.PRIMARY, UiKit.ON_PRIMARY, v -> pinWidget());
  bPin.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
  wRow.addView(bPin);
  cw.addView(wRow);

  UiKit.addSwitchItem(cw, this, "后台常驻监控",
    "前台服务保持 5A/A5 连接，桌面组件与通知实时刷新（关掉后仅在 App 打开时更新）",
    on -> {
     if (on) FreeClipService.ensure(this);
     else FreeClipService.shutdown(this);
    }).setCheckedSilent(FreeClipService.isRunning());

  // Live preview of the exact RemoteViews the launcher will inflate.
  FrameLayout preview = new FrameLayout(this);
  LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, dp(132));
  plp.setMargins(0, dp(12), 0, 0);
  preview.setLayoutParams(plp);
  TextView wCap = new TextView(this);
  wCap.setText("尺寸预览（示例数据）：拖拽桌面组件边缘即可在 2×2 / 4×2 / 4×3 之间切换");
  wCap.setTextSize(10.5f);
  wCap.setTextColor(UiKit.TEXT_SECONDARY);
  wCap.setPadding(0, dp(10), 0, dp(8));
  cw.addView(wCap);

  final int[] cells = {2, 3};       // cols, rows per preset
  final int[][] presets = {{2, 2}, {4, 2}, {4, 3}};
  final int[] presetLayouts = {
    app.freeclip.console.R.layout.widget_freeclip_s,
    app.freeclip.console.R.layout.widget_freeclip_m,
    app.freeclip.console.R.layout.widget_freeclip_l
  };
  final LinearLayout.LayoutParams[] holder = new LinearLayout.LayoutParams[1];
  final FrameLayout frame = new FrameLayout(this);
  holder[0] = new LinearLayout.LayoutParams(cellDp(presets[1][0]), cellDp(presets[1][1]));
  frame.setLayoutParams(holder[0]);
  frame.setForegroundGravity(Gravity.CENTER);
  cw.addView(frame);

  UiKit.ChipGroupRow sizeChips = new UiKit.ChipGroupRow(this, new String[]{"2×2", "4×2", "4×3"}, idx -> {
   holder[0] = new LinearLayout.LayoutParams(cellDp(presets[idx][0]), cellDp(presets[idx][1]));
   frame.setLayoutParams(holder[0]);
   inflateWidgetPreview(frame, presetLayouts[idx]);
  });
  sizeChips.setSelected(1, true);
  LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
  clp.setMargins(0, 0, 0, dp(10));
  sizeChips.setLayoutParams(clp);
  cw.addView(sizeChips);
  inflateWidgetPreview(frame, presetLayouts[1]);
  p.addView(cw);

  LinearLayout c3 = UiKit.card(this, "协议日志");
  tvLog = new TextView(this);
  tvLog.setTextSize(11);
  tvLog.setTypeface(Typeface.MONOSPACE);
  tvLog.setTextColor(UiKit.TEXT_SECONDARY);
  tvLog.setLineSpacing(dp(3), 1f);
  c3.addView(tvLog);
  p.addView(c3);
 }

 /** True when the system already lets us run outside battery optimisation. */
 private boolean ignoringBatteryOptimizations() {
  PowerManager pm = getSystemService(PowerManager.class);
  return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
 }

 private void refreshBatteryStatus() {
  if (tvBatteryStatus == null) return;
  boolean ok = ignoringBatteryOptimizations();
  tvBatteryStatus.setText(ok
    ? "● 已在电池优化白名单中"
    : "○ 未加入白名单 — 熄屏后可能被系统冻结");
  tvBatteryStatus.setTextColor(ok ? UiKit.SUCCESS : UiKit.WARN);
 }

 private void requestBatteryWhitelist() {
  try {
   startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
     Uri.parse("package:" + getPackageName())));
  } catch (RuntimeException e) {
   try {
    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
    Toast.makeText(this, "请在列表中把本应用设为“不限制”", Toast.LENGTH_LONG).show();
   } catch (RuntimeException e2) {
    Toast.makeText(this, "无法打开电池优化设置，请手动前往系统设置", Toast.LENGTH_LONG).show();
   }
  }
 }

 /** Honor / Huawei startup manager first, then the generic app-info page. */
 private void openAutoStartSettings() {
  String[][] candidates = {
    {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
    {"com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"},
    {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
  };
  for (String[] c : candidates) {
   try {
    Intent i = new Intent().setComponent(new ComponentName(c[0], c[1]));
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    startActivity(i);
    return;
   } catch (RuntimeException ignored) { /* try the next one */ }
  }
  try {
   startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
     Uri.parse("package:" + getPackageName())));
   Toast.makeText(this, "请在“耗电管理”里允许后台活动", Toast.LENGTH_LONG).show();
  } catch (RuntimeException e) {
   Toast.makeText(this, "无法打开系统设置", Toast.LENGTH_LONG).show();
  }
 }

 private int cellDp(int cells) { return dp(cells * 66); }

 private void inflateWidgetPreview(FrameLayout frame, int layoutId) {
  frame.removeAllViews();
  try {
   frame.addView(FreeClipWidget.buildFor(this, true, layoutId).apply(this, frame));
  } catch (RuntimeException e) {
   TextView err = new TextView(this);
   err.setText("组件预览失败：" + e);
   err.setTextColor(UiKit.DANGER);
   err.setTextSize(11);
   frame.addView(err);
  }
 }

 private void pinWidget() {
  AppWidgetManager awm = AppWidgetManager.getInstance(this);
  ComponentName cn = new ComponentName(this, FreeClipWidget.class);
  FreeClipWidget.refresh(this);
  if (awm.isRequestPinAppWidgetSupported()) {
   awm.requestPinAppWidget(cn, null, null);
   Toast.makeText(this, "请在系统弹窗中确认添加", Toast.LENGTH_SHORT).show();
  } else {
   Toast.makeText(this, "长按桌面空白处 → 小组件 → FreeClip 控制台", Toast.LENGTH_LONG).show();
  }
 }

 // ==================== State Rendering ====================
 private static int indexOf(int[] arr, int val) {
  for (int i = 0; i < arr.length; i++) if (arr[i] == val) return i;
  return 0;
 }

 @Override protected void onResume() {
  super.onResume();
  refreshBatteryStatus();
  // The service may have been toggled while we were away; re-adopt the shared controller.
  ctrl = Ctrl.get(this, this);
  renderState();
 }

 @Override public void onBackPressed() {
  moveTaskToBack(true);
 }

 @Override public void onStateChanged() { main.post(this::renderState); }

 @Override public void onA5LongPressTrigger() {
  main.postDelayed(this::launchBridgeTarget, 90);
 }

 private void launchBridgeTarget() {
  int target = ctrl.state.bridgeTarget;
  if (target == 2) return;
  String pkg = (target == 0) ? "com.openai.chatgpt" : "com.google.android.googlequicksearchbox";
  String name = BRIDGE_LABELS[target];
  try {
   Intent intent;
   if (target == 0) {
    intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/voice"));
    intent.setPackage(pkg);
   } else {
    intent = new Intent(Intent.ACTION_VOICE_COMMAND);
    intent.setPackage(pkg);
   }
   intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   startActivity(intent);
   onLog("已唤起 " + name);
   Toast.makeText(this, "已唤起 " + name, Toast.LENGTH_SHORT).show();
  } catch (Exception e1) {
   try {
    Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
    if (launch != null) {
     launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
     startActivity(launch);
     onLog("已打开 " + name + " 主界面");
     return;
    }
   } catch (Exception ignored) {}
   onLog("唤起失败(" + name + "): " + e1.getMessage());
   Toast.makeText(this, "未找到 " + name, Toast.LENGTH_SHORT).show();
  }
 }

 @Override public void onLog(String line) {
  String ts = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
  main.post(() -> {
   logLines.addFirst(ts + "  " + line);
   while (logLines.size() > 20) logLines.removeLast();
   StringBuilder sb = new StringBuilder();
   for (String l : logLines) sb.append(l).append('\n');
   if (tvLog != null) tvLog.setText(sb.toString());
  });
 }

 private void renderState() {
  updatingUi = true;
  try {
   BluetoothController.DeviceState s = ctrl.state;
   tvDeviceTitle.setText(s.deviceName);
   tvDeviceMeta.setText("型号 " + s.modelCode + "  ·  固件 " + s.fwVersion);

   tvConnPill.setText(s.hw5aConnected ? "● 已连接" : "○ 未连接");
   tvConnPill.setBackground(UiKit.rounded(s.hw5aConnected ? UiKit.SUCCESS_BG : UiKit.CHIP_BG, 14, this));
   tvConnPill.setTextColor(s.hw5aConnected ? UiKit.SUCCESS : UiKit.TEXT_SECONDARY);

   btnConn5a.setText(s.hw5aConnected ? "断开连接" : "连接耳机");
   btnConn5a.setBackground(UiKit.rippleRounded(s.hw5aConnected ? UiKit.SURFACE_TONAL : UiKit.PRIMARY, UiKit.RIPPLE_STRONG, 22, this));
   btnConn5a.setTextColor(s.hw5aConnected ? UiKit.TEXT_PRIMARY : UiKit.ON_PRIMARY);

   ringL.setBattery(s.batLeft, s.chgLeft == 1);
   ringR.setBattery(s.batRight, s.chgRight == 1);
   ringC.setBattery(s.batCase, s.chgCase == 1);

   String wL = s.wearLeft == 1 ? "左耳佩戴" : (s.inBoxLeft == 1 ? "左耳在盒" : "左耳取出");
   String wR = s.wearRight == 1 ? "右耳佩戴" : (s.inBoxRight == 1 ? "右耳在盒" : "右耳取出");
   tvWearBadge.setText(wL + "  ·  " + wR);

   chipAiAgent.setSelected(indexOf(AGENT_VALS, s.aiAgent), true);

   pkDblL.setSelectedIndex(indexOf(DBL_VALS, s.dblLeft));
   pkDblR.setSelectedIndex(indexOf(DBL_VALS, s.dblRight));
   pkDblCall.setSelectedIndex(indexOf(CALL_VALS, s.dblInCall));
   pkTriL.setSelectedIndex(indexOf(TRI_VALS, s.triLeft));
   pkTriR.setSelectedIndex(indexOf(TRI_VALS, s.triRight));
   pkLongL.setSelectedIndex(indexOf(LONG_VALS, s.longLeft));
   pkLongR.setSelectedIndex(indexOf(LONG_VALS, s.longRight));
   chipLongMode.setSelected(s.longPressToSpeak ? 1 : 0, true);
   pkSlideL.setSelectedIndex(indexOf(SLIDE_VALS, s.slideLeft));
   pkSlideR.setSelectedIndex(indexOf(SLIDE_VALS, s.slideRight));

   swWearDetect.setCheckedSilent(s.wearDetect);
   swDropDetect.setCheckedSilent(s.dropDetect);
   swVoiceWake.setCheckedSilent(s.voiceWake);
   swOneShot.setCheckedSilent(s.oneShotWake);
   pkHeadGesture.setSelectedIndex(indexOf(HEAD_VALS, s.headGesture));

   swSpatial.setCheckedSilent(s.spatialAudio);
   swAdaptive.setCheckedSilent(s.adaptiveAudio);
   swWindNoise.setCheckedSilent(s.windNoise);
   chipEqPreset.setSelected(indexOf(EQ_VALS, s.eqCurrentId), true);
   tvEqCustomTitle.setText("当前自定义配置：" + s.eqCustomName);
   for (int i = 0; i < 10; i++) {
    int v = s.eqGains[i] & 0xFF;
    eqBars[i].setProgress(Math.min(120, v));
    eqVals[i].setText(String.valueOf(v));
   }

   swDoubleConnect.setCheckedSilent(s.doubleConnect);
   renderBondedDevices();

   tvLangInfo.setText("支持提示音语言：" + s.languages);
   btnConnA5.setText(s.a5Connected ? "断开 A5 语音通道" : "连接 A5 语音通道");
   btnConnA5.setBackground(UiKit.rippleRounded(s.a5Connected ? UiKit.SURFACE_TONAL : UiKit.PRIMARY, UiKit.RIPPLE_STRONG, 22, this));
   btnConnA5.setTextColor(s.a5Connected ? UiKit.TEXT_PRIMARY : UiKit.ON_PRIMARY);

   tvA5Status.setText("状态：" + s.a5Status);
   if (Double.isInfinite(s.a5Dbfs)) {
    tvA5Meter.setText("实时音量：静音");
    pbA5Level.setProgress(0);
   } else {
    tvA5Meter.setText(String.format(Locale.ROOT, "实时音量：%.1f dBFS", s.a5Dbfs));
    pbA5Level.setProgress((int) Math.max(0, Math.min(100, (s.a5Dbfs + 80.0) * 1.25)));
   }

   FreeClipWidget.save(this, s);
   FreeClipWidget.refresh(this);
  } finally {
   updatingUi = false;
  }
 }

 private void renderBondedDevices() {
  bondedListContainer.removeAllViews();
  List<Hw5aProtocol.PairedDevice> copy;
  synchronized (ctrl.state.pairedDevices) { copy = new ArrayList<>(ctrl.state.pairedDevices); }
  for (final Hw5aProtocol.PairedDevice d : copy) {
   LinearLayout card = UiKit.card(this, null);
   LinearLayout top = new LinearLayout(this);
   top.setOrientation(LinearLayout.HORIZONTAL);
   top.setGravity(Gravity.CENTER_VERTICAL);

   TextView name = new TextView(this);
   name.setText(d.name);
   name.setTextSize(15);
   name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
   name.setTextColor(UiKit.TEXT_PRIMARY);
   name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));

   TextView badge = UiKit.chip(this, d.connected ? "已连接" : "未连接",
    d.connected ? UiKit.SUCCESS_BG : UiKit.SURFACE_TONAL,
    d.connected ? UiKit.SUCCESS : UiKit.TEXT_SECONDARY);
   top.addView(name);
   top.addView(badge);
   card.addView(top);

   TextView sub = new TextView(this);
   sub.setText("自动切音 " + (d.allowAutoSwitch ? "开" : "关") + "  ·  通道锁定 " + (d.lockChannel ? "开" : "关"));
   sub.setTextSize(12);
   sub.setTextColor(UiKit.TEXT_SECONDARY);
   sub.setPadding(0, dp(4), 0, dp(12));
   card.addView(sub);

   LinearLayout actions = new LinearLayout(this);
   actions.setOrientation(LinearLayout.HORIZONTAL);
   TextView bPri = UiKit.pillButton(this, "设为主设备", UiKit.PRIMARY_CONTAINER, UiKit.ON_PRIMARY_CONTAINER,
    v -> ctrl.send5a("设为主设备:" + d.name, Hw5aProtocol.setPrimaryDevice(d.macBytes)));
   TextView bConn = UiKit.pillButton(this, d.connected ? "断开连接" : "立即连接", UiKit.SURFACE_TONAL, UiKit.TEXT_PRIMARY,
    v -> ctrl.send5a((d.connected ? "断开:" : "连接:") + d.name, Hw5aProtocol.setSingleDeviceOp(d.connected ? 2 : 1, d.macBytes)));
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
   lp.setMarginEnd(dp(8));
   bPri.setLayoutParams(lp);
   bConn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
   actions.addView(bPri);
   actions.addView(bConn);
   card.addView(actions);
   bondedListContainer.addView(card);
  }
 }

 @Override protected void onDestroy() {
  if (ctrl != null) ctrl.removeListener(this);
  super.onDestroy();
 }
}
