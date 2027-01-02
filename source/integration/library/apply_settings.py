from pathlib import Path
import shutil,sys
root,patch=map(Path,sys.argv[1:]);java=root/'app/src/main/java/com/infomak/moailite'
for name in ['MoaiSettingsStyle.java','MoaiSettingsActivity.java','MoaiPremiumDialog.java']:
 shutil.copy2(patch/name,java/name)
# Route every settings dialog, including nested PIN, EPG, favorites and backup flows,
# through the same native theme. Keep all callbacks and adapters intact.
for name in ['AppearanceActivity','WeatherSettingsActivity','ToolsActivity','AppUpdateActivity','CalibrationActivity','UiLists','PinGate','CrashReport','MainActivity']:
 p=java/(name+'.java');s=p.read_text()
 s=s.replace('new AlertDialog.Builder(', 'new MoaiPremiumDialog.Builder(')
 if name in ['AppearanceActivity','WeatherSettingsActivity','ToolsActivity','AppUpdateActivity']:
  s=s.replace('extends Activity','extends MoaiSettingsActivity')
  s=s.replace('Appearance.control(', 'MoaiSettingsStyle.control(').replace('Appearance.arcadeControl(', 'MoaiSettingsStyle.control(')
  s=s.replace('Appearance.text(this)','MoaiSettingsStyle.WHITE')
  s=s.replace('Math.round(n*getResources().getDisplayMetrics().density)','MoaiArcadeUi.u(this,n)')
  s=s.replace('Math.round(v*getResources().getDisplayMetrics().density)','MoaiArcadeUi.u(this,v)')
 # These original forms attach their ScrollView before filling it. Attach after
 # population so shared typography, spacing and duplicate-title removal see all rows.
 if name in ['WeatherSettingsActivity','ToolsActivity','AppUpdateActivity']:
  s=s.replace('setContentView(scroll);','')
  if name=='WeatherSettingsActivity':
   s=s.replace('Typography.apply(panel);changed();','setContentView(scroll);Typography.apply(panel);changed();')
  elif name=='ToolsActivity':
   s=s.replace('button("Volver",this::finish);','button("Volver",this::finish);setContentView(scroll);')
  else:
   s=s.replace('render();search.requestFocus();','setContentView(scroll);render();search.requestFocus();')
 if name=='AppearanceActivity':
  s=s.replace('Button b=new Button(this);boolean active=', 'Button b=new Button(this);b.setTag("moai-color-swatch");boolean active=')
 if name=='WeatherSettingsActivity':
  s=s.replace('add(panel,query);','MoaiSettingsStyle.control(query);add(panel,query);')
  s=s.replace('Typography.apply(panel);changed();','Typography.apply(panel);changed();show.requestFocus();')
  s=s.replace('Typography.apply(results);','Typography.apply(results);if(results.getChildCount()>0)results.getChildAt(0).requestFocus();else search.requestFocus();')
 if name=='ToolsActivity':
  s=s.replace('status.setText("Herramientas y preferencias")','status.setText("Administrá tus canales y preferencias")')
  s=s.replace('panel.addView(status);','panel.addView(status);section("REPRODUCCIÓN Y BIBLIOTECA");')
  s=s.replace('for(String source:new String[]{','section("FUENTES DE CANALES");for(String source:new String[]{',1)
  s=s.replace('button("PIN para adultos"','section("SEGURIDAD Y COPIAS");button("PIN para adultos"',1)
  s=s.replace('button("Guía: configurar URL XMLTV"','section("GUÍA DE PROGRAMACIÓN");button("Guía: configurar URL XMLTV"',1)
  s=s.replace('    private void launch(','''    private void section(String title){TextView label=MoaiSettingsStyle.text(this,title,11,MoaiSettingsStyle.MUTED);label.setPadding(0,dp(18),0,dp(6));panel.addView(label);}
    private void launch(''',1)
 if name=='UiLists':
  s=s.replace('panel.addView(search);','MoaiSettingsStyle.control(search);panel.addView(search);')
  s=s.replace('Math.round(250*a.getResources().getDisplayMetrics().density)','MoaiArcadeUi.u(a,230)')
 if name=='CalibrationActivity':
  s=s.replace('root.setBackgroundColor(Appearance.background(this))','root.setBackgroundColor(0xff06121f)')
  s=s.replace('shape(Appearance.surface(this),Appearance.accent(this))','shape(0xff091a30,0xff294462)')
  start=s.index('        Appearance.texts(panel,Appearance.text(this));')
  end=s.index('        setContentView(root);',start)
  s=s[:start]+'''        MoaiSettingsStyle.control(horizontal);MoaiSettingsStyle.control(vertical);MoaiSettingsStyle.control(save);
'''+s[end:]
  s=s.replace('Math.round(value*getResources().getDisplayMetrics().density)','MoaiArcadeUi.u(this,value)')
 p.write_text(s)
print('Unified settings screens, nested dialogs, calibration and dynamic controls')


# Plugin diagnostics: observe existing Media3 loads, without changing transport,
# authentication, retry policy or plugin refresh behavior.
diagnostics=r'''package com.infomak.moailite;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.SystemClock;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.source.LoadEventInfo;
import androidx.media3.exoplayer.source.MediaLoadData;
import com.infomak.moai.contract.ResolveResult;
import java.io.IOException;
import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.List;

public final class MoaiPluginDiagnostics {
 private static final String PREF="moai_plugin_diagnostics", KEY="history";
 private static final int LIMIT=24000;
 private MoaiPluginDiagnostics(){}
 private static SharedPreferences prefs(Context c){return c.getApplicationContext().getSharedPreferences(PREF,Context.MODE_PRIVATE);}
 private static String now(){return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z",Locale.ROOT).format(new Date());}
 private static String host(Uri uri){
  if(uri==null)return "(sin dominio)";
  String h=uri.getHost();
  if(h==null||h.length()>253||!h.matches("[A-Za-z0-9.:-]+"))return "(sin dominio)";
  return h;
 }
 private static String source(String id){
  if(id==null)return "TV en vivo";
  String s=SourceChannels.source(id);
  return "moai_ar".equals(s)?"MOAI Argentina":SourceChannels.isInternational(s)?SourceChannels.INTERNATIONAL_NAME:"TV en vivo";
 }
 private static synchronized void append(Context c,String entry){
  try{
   SharedPreferences p=prefs(c);
   String text=p.getString(KEY,"")+now()+" | "+entry+"\n";
   if(text.length()>LIMIT){int cut=text.indexOf('\n',text.length()-LIMIT);text=cut<0?"":text.substring(cut+1);}
   p.edit().putString(KEY,text).apply();
  }catch(RuntimeException ignored){}
 }
 public static synchronized void clear(Context c){prefs(c).edit().remove(KEY).apply();}
 private static String network(Context c){
  try{
   ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
   Network n=cm.getActiveNetwork();if(n==null)return "Red: sin conexión activa";
   LinkProperties p=cm.getLinkProperties(n);NetworkCapabilities caps=cm.getNetworkCapabilities(n);
   StringBuilder s=new StringBuilder("Red: ");
   if(caps!=null){s.append(caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?"VPN":caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Otra");s.append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?" · validada":" · no validada");}
   if(p!=null){
    boolean v4=false,v6=false;
    for(android.net.LinkAddress a:p.getLinkAddresses()){if(a.getAddress() instanceof java.net.Inet4Address)v4=true;else if(!a.getAddress().isLinkLocalAddress())v6=true;}
    s.append("\nDirecciones locales: ").append(v4?"IPv4 ":"").append(v6?"IPv6":"");
    s.append("\nDNS: ");for(InetAddress a:p.getDnsServers())s.append(a.getHostAddress()).append(" ");
    if(android.os.Build.VERSION.SDK_INT>=28)s.append("\nDNS privado activo: ").append(p.isPrivateDnsActive()?"Sí":"No");
   }
   return s.toString();
  }catch(RuntimeException e){return "Red: información no disponible";}
 }
 public static String report(Context c){
  String h=prefs(c).getString(KEY,"");
  return "MOAI GAMER · Diagnóstico de plugins\n"+now()+"\n"+network(c)
   +"\n\nMOAI Argentina: "+(AppOptions.enabled(c,"moai_ar")?"habilitado":"deshabilitado")
   +"\n"+SourceChannels.INTERNATIONAL_NAME+": "+(AppOptions.enabled(c,SourceChannels.INTERNATIONAL)?"habilitado":"deshabilitado")
   +"\nEstado de carga observado; no es un test de disponibilidad global."
   +"\nNo se guardan rutas URL, parámetros, cookies, tokens ni credenciales."
   +"\nIP del servidor y protocolo de conexión real: no expuestos por Media3."
   +"\n\nHISTORIAL\n"+(h.isEmpty()?"Sin eventos registrados. Reproducí un canal para generar datos.":h);
 }
 private static String headers(Map<String,List<String>> h){
  if(h==null)return "";
  StringBuilder s=new StringBuilder();
  for(Map.Entry<String,List<String>> e:h.entrySet()){
   String k=e.getKey();if(k==null||e.getValue()==null||e.getValue().isEmpty())continue;
   String v=e.getValue().get(0);if(v==null)continue;
   if(k.equalsIgnoreCase("CF-Ray")&&v.matches("[a-fA-F0-9]{8,32}-[A-Z]{3}"))s.append(" | CF-Ray=").append(v);
   if(k.equalsIgnoreCase("Server")){
    String low=v.toLowerCase(Locale.ROOT);
    for(String known:new String[]{"cloudflare","nginx","apache","akamai","varnish","envoy","caddy"})if(low.contains(known)){s.append(" | Server=").append(known);break;}
   }
  }
  return s.toString();
 }
 public static ExoPlayer create(Activity a,ResolveResult result)throws Exception{
  return create(a,result,false);
 }
 public static ExoPlayer create(Activity a,ResolveResult result,boolean preview)throws Exception{
  return create(a,result,preview,preview?null:a.getIntent().getStringExtra("channelId"));
 }
 public static ExoPlayer create(Activity a,ResolveResult result,boolean preview,String id)throws Exception{
  ExoPlayer p=PlaybackFactory.create(a,result,preview);
  final Context c=a.getApplicationContext();
  final String label=preview?source(id):"TV en vivo / pantalla completa";
  p.addAnalyticsListener(new AnalyticsListener(){
   private long last=-60000;
   private String previous="";
   private boolean failed=false;
   @Override public void onLoadCompleted(EventTime t,LoadEventInfo info,MediaLoadData data){
    try{
     String h=host(info.uri);long now=SystemClock.elapsedRealtime();
     if(!failed&&h.equals(previous)&&now-last<60000)return;
     last=now;previous=h;failed=false;
     append(c,label+" | "+h+" | carga correcta | "+info.loadDurationMs+" ms"+headers(info.responseHeaders));
    }catch(RuntimeException ignored){}
   }
   @Override public void onLoadError(EventTime t,LoadEventInfo info,MediaLoadData data,IOException error,boolean canceled){
    try{
     if(canceled)return;
     failed=true;String details=error.getClass().getSimpleName();
     Throwable cause=error;
     for(int i=0;cause!=null&&i<8;i++,cause=cause.getCause()){
      if(cause instanceof HttpDataSource.InvalidResponseCodeException){
       HttpDataSource.InvalidResponseCodeException http=(HttpDataSource.InvalidResponseCodeException)cause;
       details="HTTP "+http.responseCode+headers(http.headerFields);break;
      }
     }
     append(c,label+" | "+host(info.uri)+" | "+details+" | "+info.loadDurationMs+" ms");
    }catch(RuntimeException ignored){}
   }
  });
  return p;
 }
}
'''
(java/'MoaiPluginDiagnostics.java').write_text(diagnostics,encoding='utf-8')
p=java/'ToolsActivity.java';s=p.read_text()
needle='section("SEGURIDAD Y COPIAS");'
assert needle in s,'Diagnostics placement anchor missing'
s=s.replace(needle,'button("Diagnóstico de plugins",this::pluginDiagnostics);'+needle,1)
needle='    private void launch('
assert needle in s
s=s.replace(needle,'''    private void pluginDiagnostics(){
        ReportScroll.attach(new MoaiPremiumDialog.Builder(this).setTitle("Diagnóstico de plugins · ↑ ↓ Desplazar"),
          MoaiPluginDiagnostics.report(this))
          .setNeutralButton("Limpiar historial",(d,w)->new MoaiPremiumDialog.Builder(this)
            .setTitle("¿Limpiar historial?").setMessage("Se borrarán los registros locales de diagnóstico.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Limpiar",(dd,ww)->{MoaiPluginDiagnostics.clear(this);pluginDiagnostics();}).show())
          .setNegativeButton("Cerrar",null)
          .setPositiveButton("Exportar TXT",(d,w)->launch(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("text/plain").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE,"MOAI-diagnostico.txt"),13)).show();
    }
'''+needle,1)
needle='Uri uri=data.getData();'
assert needle in s,'Export result anchor missing'
s=s.replace(needle,needle+'''
        if(req==13){runJob(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Sin acceso al archivo");out.write(MoaiPluginDiagnostics.report(this).getBytes("UTF-8"));}return "Diagnóstico guardado";});return;}
''',1)
p.write_text(s)
p=java/'PreviewPlayback.java';s=p.read_text()
needle='PlaybackFactory.create(activity,result,true)'
assert needle in s,'Preview playback anchor missing'
p.write_text(s.replace(needle,'MoaiPluginDiagnostics.create(activity,result,true,channel.getId())',1))
# The original full-screen player is reconstructed from the source archive.
p=java/'PlayerActivity.java';s=p.read_text()
if 'PlaybackFactory.create(' in s:
 s=s.replace('PlaybackFactory.create(','MoaiPluginDiagnostics.create(')
 p.write_text(s)
else:
 print('Full-screen factory not found; diagnostics available in preview')
print('Plugin diagnostics: native settings menu, passive Media3 history and local TXT export')
