package app.automed;
import android.app.Notification;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.webkit.CookieManager;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

// Lê só as notificações dos bancos da lista e envia ao site as de Pix recebido.
public class Avisos extends NotificationListenerService {
  private static final List<String> BANCOS = Arrays.asList("com.nu.production", "br.com.intermedium", "com.itau", "com.bradesco",
    "com.santander.app", "br.com.bb.android", "br.gov.caixa.tem", "br.com.gabba.Caixa", "com.picpay", "com.mercadopago.wallet",
    "com.c6bank.app", "br.com.uol.ps.myaccount");
  private final ExecutorService fila = Executors.newSingleThreadExecutor();
  private final Handler relogio = new Handler(Looper.getMainLooper());
  private final Runnable vivo = new Runnable() {
    @Override public void run() { enviar(new JSONObject()); relogio.postDelayed(this, 60000); }
  };
  @Override public void onListenerConnected() { relogio.removeCallbacks(vivo); vivo.run(); }
  @Override public void onListenerDisconnected() { relogio.removeCallbacks(vivo); }
  @Override public void onNotificationPosted(StatusBarNotification n) {
    if (!BANCOS.contains(n.getPackageName())) return;
    android.os.Bundle e = n.getNotification().extras;
    CharSequence titulo = e.getCharSequence(Notification.EXTRA_TITLE), texto = e.getCharSequence(Notification.EXTRA_BIG_TEXT);
    if (texto == null) texto = e.getCharSequence(Notification.EXTRA_TEXT);
    String tudo = (titulo == null ? "" : titulo + " ") + (texto == null ? "" : texto);
    if (!tudo.toLowerCase().contains("receb") || !tudo.contains("R$")) return;
    try { enviar(new JSONObject().put("pacote", n.getPackageName()).put("texto", tudo).put("quando", n.getPostTime())); }
    catch (org.json.JSONException ignorado) { }
  }
  private void enviar(final JSONObject corpo) {
    final String cookie = CookieManager.getInstance().getCookie(Main.SITE);
    if (cookie == null) return;   // sem login, nada sai do aparelho
    fila.execute(() -> {
      for (int tentativa = 0; tentativa < 3; tentativa++) {
        try {
          HttpURLConnection c = (HttpURLConnection) new URL(Main.SITE + "/api/app/notificacao").openConnection();
          c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setDoOutput(true);
          c.setRequestProperty("Content-Type", "application/json");
          c.setRequestProperty("x-k7", "1");
          c.setRequestProperty("Cookie", cookie);
          c.getOutputStream().write(corpo.toString().getBytes("UTF-8"));
          int status = c.getResponseCode(); c.disconnect();
          if (status < 500) return;
        } catch (java.io.IOException ignorado) { }
        try { Thread.sleep(2000); } catch (InterruptedException x) { return; }
      }
    });
  }
}
