package app.automed;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;

public class Main extends Activity {
  static final String SITE = "https://visionautomed.camposcloud.app";
  private WebView web;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setStatusBarColor(0xFF060606);
    getWindow().setNavigationBarColor(0xFF060606);
    web = new WebView(this);
    web.setBackgroundColor(0xFF060606);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setMediaPlaybackRequiresUserGesture(false);
    web.setWebChromeClient(new WebChromeClient() {   // alert/confirm, escolha de anexo e microfone da call
      @Override public void onPermissionRequest(PermissionRequest r) {
        boolean soAudio = r.getResources().length == 1 && PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r.getResources()[0]);
        if (!soAudio || !SITE.equals("https://" + r.getOrigin().getHost())) { r.deny(); return; }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) { r.grant(r.getResources()); return; }
        if (pedidoMic != null) pedidoMic.deny();
        pedidoMic = r;
        requestPermissions(new String[] { android.Manifest.permission.RECORD_AUDIO }, 2);
      }
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (escolha != null) escolha.onReceiveValue(null);
        escolha = cb;
        Intent i = p.createIntent();
        if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try { startActivityForResult(i, 1); }
        catch (Exception e) { escolha = null; return false; }
        return true;
      }
    });
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        if (!"cdn.discordapp.com".equals(r.getUrl().getHost())) return false;
        startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));   // anexos abrem fora do app
        return true;
      }
      @Override public void onPageFinished(WebView v, String url) {
        CookieManager.getInstance().flush();
        if (url.startsWith(SITE + "/app.html")) pedirAcessos();
        // depois do login o site volta para /#painel; só nesse caso leva para o app
        if (url.startsWith("https://discord.com/")) logando = true;
        else if (logando && url.startsWith(SITE)) { logando = false; v.loadUrl(SITE + "/app.html"); }
      }
    });
    setContentView(web);
    web.loadUrl(SITE + "/app.html");
  }
  private boolean logando = false, pediuAvisos = false, pediuBateria = false;
  // primeiro o acesso às notificações; depois, liberar o app da economia de bateria
  private void pedirAcessos() {
    String ligados = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
    if (ligados == null || !ligados.contains(getPackageName() + "/")) {
      if (pediuAvisos) return;
      pediuAvisos = true;
      perguntar("Confirmar Pix pelas notificações", "O Automed lê as notificações dos apps de banco e envia ao seu site só as de Pix recebido (nome, valor e hora), para confirmar pagamentos. Na próxima tela, ative \"Automed\".",
        new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
      return;
    }
    android.os.PowerManager energia = (android.os.PowerManager) getSystemService(POWER_SERVICE);
    if (pediuBateria || energia.isIgnoringBatteryOptimizations(getPackageName())) return;
    pediuBateria = true;
    perguntar("Manter funcionando em segundo plano", "Permita que o Automed ignore a economia de bateria, para não parar de ler os Pix com a tela apagada.",
      new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
  }
  private void perguntar(String titulo, String texto, final Intent tela) {
    new android.app.AlertDialog.Builder(this).setTitle(titulo).setMessage(texto)
      .setPositiveButton("Permitir", (d, q) -> startActivity(tela)).setNegativeButton("Agora não", null).show();
  }
  @Override protected void onResume() {
    super.onResume();
    if (web != null && web.getUrl() != null && web.getUrl().startsWith(SITE + "/app.html")) pedirAcessos();
  }
  private PermissionRequest pedidoMic;
  @Override public void onRequestPermissionsResult(int pedido, String[] quais, int[] resultado) {
    if (pedido != 2 || pedidoMic == null) return;
    if (resultado.length > 0 && resultado[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) pedidoMic.grant(pedidoMic.getResources());
    else pedidoMic.deny();
    pedidoMic = null;
  }
  private ValueCallback<Uri[]> escolha;
  @Override protected void onActivityResult(int pedido, int resultado, Intent dados) {
    if (pedido != 1 || escolha == null) return;
    Uri[] uris = WebChromeClient.FileChooserParams.parseResult(resultado, dados);
    if (resultado == RESULT_OK && dados != null && dados.getClipData() != null) {   // vários arquivos
      uris = new Uri[dados.getClipData().getItemCount()];
      for (int n = 0; n < uris.length; n++) uris[n] = dados.getClipData().getItemAt(n).getUri();
    }
    escolha.onReceiveValue(uris);
    escolha = null;
  }
  @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
