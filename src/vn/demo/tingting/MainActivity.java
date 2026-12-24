package vn.demo.tingting;
import android.app.*;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import java.util.Locale;

public class MainActivity extends Activity {
  TextToSpeech tts;
  WebView web;
  @Override protected void onResume() { super.onResume(); web.evaluateJavascript("window.syncBat&&syncBat();window.syncTx&&syncTx()", null); }
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { public void onInit(int s) { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("vi", "VN")); } });
    if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    web = new WebView(this);
    WebView w = web;
    w.getSettings().setJavaScriptEnabled(true);
    w.getSettings().setDomStorageEnabled(true);
    w.getSettings().setMediaPlaybackRequiresUserGesture(false);
    w.addJavascriptInterface(this, "Android");
    w.loadUrl("file:///android_asset/index.html");
    setContentView(w);
  }
  @JavascriptInterface public void speak(String text, float rate, float pitch) {
    tts.setSpeechRate(rate); tts.setPitch(pitch);
    tts.speak(text, TextToSpeech.QUEUE_ADD, null, "t" + System.nanoTime());
  }
  @JavascriptInterface public void stop() { tts.stop(); }
  @JavascriptInterface public void ttsSettings() {
    try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch (Exception e) {}
  }
  @JavascriptInterface public void notify(String text) {
    try {
      NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
      Class<?> C = Class.forName("android.app.NotificationChannel");
      nm.getClass().getMethod("createNotificationChannel", C).invoke(nm,
        C.getConstructor(String.class, CharSequence.class, int.class).newInstance("t", "TingTing", 3));
      Notification.Builder n = new Notification.Builder(this).setSmallIcon(R.drawable.icon).setContentTitle("TingTing").setContentText(text).setAutoCancel(true);
      Notification.Builder.class.getMethod("setChannelId", String.class).invoke(n, "t");
      nm.notify(1, n.build());
    } catch (Exception e) {}
  }
  @JavascriptInterface public boolean batteryFree() {
    return ((android.os.PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName());
  }
  @JavascriptInterface public void battery(boolean free) {
    try {
      if (free) startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", android.net.Uri.parse("package:" + getPackageName())));
      else startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"));
    } catch (Exception e) {}
  }
  @JavascriptInterface public void prefs(String json) { getSharedPreferences("tt", 0).edit().putString("prefs", json).apply(); }
  @JavascriptInterface public String history() { return getSharedPreferences("tt", 0).getString("tx", "[]"); }
  @JavascriptInterface public boolean listening() {
    String s = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
    return s != null && s.contains(getPackageName() + "/");
  }
  @JavascriptInterface public void listenSettings() { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
  @JavascriptInterface public String log() { return getSharedPreferences("tt", 0).getString("log", ""); }
  @JavascriptInterface public String test() {
    if (BankListener.live == null) return "Dịch vụ đọc CHƯA chạy. Hãy tắt quyền đọc thông báo rồi bật lại.";
    BankListener.live.handle("test", "Thử nghiệm", "GD: +" + (10 + System.currentTimeMillis() % 89) + ",000VND");
    return "Đã gửi giao dịch thử. Nếu không nghe tiếng, hãy kiểm tra âm lượng Media và giọng tiếng Việt.";
  }
  @JavascriptInterface public String apps() {
    org.json.JSONArray out = new org.json.JSONArray();
    Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    for (android.content.pm.ResolveInfo r : getPackageManager().queryIntentActivities(i, 0))
      out.put(new org.json.JSONArray().put(r.loadLabel(getPackageManager()).toString()).put(r.activityInfo.packageName));
    return out.toString();
  }
  @Override protected void onDestroy() { tts.shutdown(); super.onDestroy(); }
}
