package vn.demo.tingting;
import android.app.Notification;
import android.content.*;
import android.media.*;
import android.service.notification.*;
import android.speech.tts.TextToSpeech;
import java.util.*;
import java.util.regex.*;
import org.json.*;

public class BankListener extends NotificationListenerService {
  static final Pattern BANK = Pattern.compile("bank|ngân hàng|bidv|mbmobile|\\bacb\\b|\\bocb\\b|\\bshb\\b|\\bvib\\b|myvib|\\bmsb\\b|vietin|seamobile|cake by|\\btimo\\b", Pattern.CASE_INSENSITIVE);
  static final Pattern MONEY = Pattern.compile("([+\\-])\\s?(\\d{1,3}(?:[.,]\\d{3})+|\\d+(?=\\s?(?:VND|VNĐ|đ)))");
  static BankListener live;
  void log(String s) {
    String t = new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new Date());
    SharedPreferences sp = getSharedPreferences("tt", 0);
    String[] old = sp.getString("log", "").split("\n");
    StringBuilder b = new StringBuilder(t + " " + s);
    for (int i = 0; i < Math.min(old.length, 14); i++) b.append("\n").append(old[i]);
    sp.edit().putString("log", b.toString()).apply();
  }
  @Override public void onListenerConnected() { live = this; log("Dịch vụ đọc đã kết nối"); }
  public void onListenerDisconnected() { live = null; log("Dịch vụ đọc bị ngắt"); }
  TextToSpeech tts; String last = ""; long lastAt;
  @Override public void onCreate() {
    super.onCreate();
    tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { public void onInit(int s) { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("vi", "VN")); } });
  }
  @Override public void onDestroy() { tts.shutdown(); super.onDestroy(); }
  @Override public void onNotificationPosted(StatusBarNotification sbn) {
    try {
      String pkg = sbn.getPackageName();
      if (pkg.equals(getPackageName())) return;
      String name = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
      if (!BANK.matcher(name + " " + pkg).find() && !pkg.contains("momo") && !pkg.contains("zalopay")) { log("Bỏ qua app: " + name); return; }
      android.os.Bundle x = sbn.getNotification().extras;
      CharSequence body = x.getCharSequence("android.bigText");
      if (body == null) body = x.getCharSequence(Notification.EXTRA_TEXT);
      String text = x.getCharSequence(Notification.EXTRA_TITLE) + " " + body;
      handle(pkg, name, text);
    } catch (Exception e) { log("Lỗi: " + e); }
  }
  void handle(String pkg, String name, String text) {
    try {
      Matcher m = MONEY.matcher(text);
      boolean in; String num;
      if (m.find()) { in = m.group(1).equals("+"); num = m.group(2); }
      else {
        m = Pattern.compile("(\\d{1,3}(?:[.,]\\d{3})+|\\d{4,})\\s?(?:VND|VNĐ|đ)", Pattern.CASE_INSENSITIVE).matcher(text);
        String low = text.toLowerCase();
        boolean got = low.contains("nhận") || low.contains("ghi có"), sent = low.contains("chuyển") || low.contains("thanh toán") || low.contains("ghi nợ");
        if (!(got || sent) || !m.find()) { log(name + ": không tìm thấy số tiền. Mẫu: " + text.replaceAll("\\d", "9").replace('\n', ' ')); return; }
        in = got; num = m.group(1);
      }
      log(name + ": nhận diện được số tiền");
      String key = pkg + text;
      if (key.equals(last) && System.currentTimeMillis() - lastAt < 60000) return;
      last = key; lastAt = System.currentTimeMillis();
      String amount = num.replace(',', '.');
      SharedPreferences sp = getSharedPreferences("tt", 0);
      JSONArray old = new JSONArray(sp.getString("tx", "[]")), tx = new JSONArray();
      tx.put(new JSONObject().put("t", lastAt).put("bank", name).put("amt", (in ? "+" : "-") + amount));
      for (int i = 0; i < Math.min(old.length(), 99); i++) tx.put(old.get(i));
      sp.edit().putString("tx", tx.toString()).apply();
      JSONObject p = new JSONObject(sp.getString("prefs", "{}"));
      if (!p.optBoolean("on", true)) return;
      String type = p.optString("type", "all");
      if (type.equals("in") && !in || type.equals("out") && in) return;
      if (p.optJSONArray("skip") != null && p.getJSONArray("skip").toString().contains("\"" + pkg + "\"")) return;
      if (p.optBoolean("timed")) {
        Calendar c = Calendar.getInstance();
        String now = String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        String a = p.optString("from", "07:00"), b = p.optString("to", "19:00");
        boolean inside = a.compareTo(b) <= 0 ? now.compareTo(a) >= 0 && now.compareTo(b) <= 0 : now.compareTo(a) >= 0 || now.compareTo(b) <= 0;
        if (!inside) return;
      }
      String say = p.optBoolean("full", true) ? "Tài khoản " + name + (in ? " vừa nhận " : " vừa chuyển ") + amount + " đồng"
        : (in ? "Đã nhận " : "Đã chuyển ") + amount + " đồng";
      if (p.optBoolean("chime", true)) { new ToneGenerator(AudioManager.STREAM_MUSIC, 100).startTone(ToneGenerator.TONE_PROP_BEEP2, 300); tts.playSilentUtterance(450, TextToSpeech.QUEUE_ADD, "s"); }
      tts.setSpeechRate((float) p.optDouble("rate", 1));
      for (int i = 0; i < (p.optBoolean("repeat", true) ? 2 : 1); i++) tts.speak(say, TextToSpeech.QUEUE_ADD, null, "n" + i + lastAt);
    } catch (Exception e) { log("Lỗi: " + e); }
  }
}
