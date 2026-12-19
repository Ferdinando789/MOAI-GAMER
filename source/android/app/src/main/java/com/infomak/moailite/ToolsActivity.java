package com.infomak.moailite;
import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import android.view.*;
import com.infomak.moai.contract.PluginChannel;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class ToolsActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout panel;private TextView status;private boolean busy;
    private SourceManager manager(){return ((MoaiLiteApp)getApplication()).getPluginManager();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){Appearance.theme(this);super.onCreate(b);ScreenCalibration.fullscreen(this);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Appearance.background(this));ScreenCalibration.apply(this,scroll);panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(20),dp(12),dp(20),dp(12));scroll.addView(panel);setContentView(scroll);
        status=new TextView(this);status.setTextColor(Appearance.text(this));status.setText("Herramientas y preferencias");panel.addView(status);
        button("Actualizaciones de MOAI",()->startActivity(new Intent(this,AppUpdateActivity.class)));
        Switch start=toggle("Arrancar en el último canal",AppOptions.prefs(this).getBoolean("start_last",false));start.setOnCheckedChangeListener((v,on)->AppOptions.prefs(this).edit().putBoolean("start_last",on).apply());
        button("Ordenar favoritos",this::favorites);
        button("Ocultar canales",()->pickChannel(c->{AppOptions.hide(this,"hidden_channels",c.getId());status.setText("Canal oculto: "+c.getNombre());}));
        button("Ocultar países",()->{List<String> names=new ArrayList<>(CountryCatalog.countries(AppOptions.visible(this,manager().snapshot()),AppOptions.adult(this)).keySet());UiLists.choose(this,"Ocultar país",names,i->{AppOptions.hide(this,"hidden_countries",names.get(i));status.setText("País oculto: "+names.get(i));});});
        button("Mostrar elementos ocultos",this::unhide);
        for(String source:new String[]{"moai_ar","moai_daddylive"}){String name=source.equals("moai_ar")?"Moai Argentina":"DaddyLive";Switch sw=toggle(name,AppOptions.enabled(this,source));sw.setOnCheckedChangeListener((v,on)->AppOptions.prefs(this).edit().putBoolean(source,on).apply());button("Actualizar "+name,()->runJob(()->{manager().refresh(source);return name+" actualizada";}));}
        Switch punto=toggle("Punto Play Plus",AppOptions.enabled(this,PuntoPlayPlugin.ID));
        punto.setOnCheckedChangeListener((v,on)->AppOptions.prefs(this).edit().putBoolean(PuntoPlayPlugin.ID,on).apply());
        button("Punto Play Plus · Importar M3U o JSON",()->launch(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),14));
        button("PIN para adultos",()->PinGate.configure(this));
        button("Exportar copia de seguridad",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"MOAI-copia.json");launch(i,10);});
        button("Restaurar copia de seguridad",()->PinGate.require(this,()->launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),11)));
        button("Guía: configurar URL XMLTV",this::epgUrl);
        button("Guía: actualizar por URL",()->runJob(()->{String url=AppOptions.prefs(this).getString("epg_url","");if(url.isEmpty())return "Primero configurá una URL XMLTV";return "Guía actualizada: "+EpgStore.update(this,url)+" programas próximos";}));
        button("Guía: importar XMLTV o XMLTV.gz",()->launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),12));
        button("Guía: asociar canal",()->pickChannel(this::mapGuide));
        button("Ver guía de programación",()->guide(this,AppOptions.visible(this,manager().snapshot())));
        button("Créditos de la presentación",()->new AlertDialog.Builder(this).setTitle("Presentación de MOAI Lite Deluxe").setMessage("Moái: Moai Head on Easter Island, de Scan-the-World.\nFuente: https://doi.org/10.5281/zenodo.20166141\nLicencia del modelo y de la animación adaptada: CC BY-NC-SA 4.0\nhttps://creativecommons.org/licenses/by-nc-sa/4.0/\n\nAdaptación: orientación, material de piedra, iluminación, giro y composición sobre un paisaje generado para esta presentación.").setPositiveButton("Cerrar",null).show());
        button("Volver",this::finish);
    }
    private void launch(Intent intent,int code){try{startActivityForResult(intent,code);}catch(ActivityNotFoundException e){status.setText("Este dispositivo no tiene selector de archivos. Instalá un proveedor compatible con el selector de Android.");}}
    private void button(String title,Runnable action){Button b=new Button(this);b.setText(title);b.setAllCaps(false);Appearance.control(b);panel.addView(b,new LinearLayout.LayoutParams(-1,dp(52)));b.setOnClickListener(v->{if(busy){status.setText("Esperá a que termine la operación actual");return;}action.run();});}
    private Switch toggle(String title,boolean checked){Switch sw=new Switch(this);sw.setText(title);sw.setChecked(checked);sw.setPadding(dp(12),0,dp(12),0);Appearance.control(sw);panel.addView(sw,new LinearLayout.LayoutParams(-1,dp(56)));return sw;}
    private void pickChannel(java.util.function.Consumer<PluginChannel> action){List<PluginChannel> list=AppOptions.visible(this,manager().snapshot());List<String> labels=new ArrayList<>();for(PluginChannel c:list)labels.add(label(c));UiLists.choose(this,"Elegir canal",labels,i->action.accept(list.get(i)));}
    public static String label(PluginChannel c){return c.getNombre()+" · "+CountryCatalog.country(c)+" · "+(SourceChannels.source(c.getId()).equals("moai_daddylive")?"DaddyLive":"Argentina");}
    private void favorites(){ChannelMemory memory=new ChannelMemory(this);List<PluginChannel> visible=ChannelLists.visible(memory.read("favorites"),AppOptions.visible(this,manager().snapshot()),AppOptions.adult(this));List<String> labels=new ArrayList<>();for(PluginChannel c:visible)labels.add(label(c));UiLists.choose(this,"Ordenar favoritos",labels,i->{PluginChannel chosen=visible.get(i);new AlertDialog.Builder(this).setTitle(chosen.getNombre()).setItems(new String[]{"Subir","Bajar","Mover al principio","Quitar de favoritos"},(d,op)->{List<PluginChannel> all=memory.read("favorites");if(op==3)all.removeIf(c->c.getId().equals(chosen.getId()));else if(op==2){all.removeIf(c->c.getId().equals(chosen.getId()));all.add(0,chosen);}else{int other=i+(op==0?-1:1);if(other>=0&&other<visible.size()){String target=visible.get(other).getId();int from=-1,to=-1;for(int k=0;k<all.size();k++){if(all.get(k).getId().equals(chosen.getId()))from=k;if(all.get(k).getId().equals(target))to=k;}if(from>=0&&to>=0)Collections.swap(all,from,to);}}memory.save("favorites",all);favorites();}).setNegativeButton("Cancelar",null).show();});}
    private void unhide(){List<String> labels=new ArrayList<>(),keys=new ArrayList<>(),values=new ArrayList<>();Map<String,PluginChannel> all=new HashMap<>();for(PluginChannel c:manager().snapshot())all.put(c.getId(),c);
        for(String key:new String[]{"hidden_channels","hidden_countries"})for(String value:new TreeSet<>(AppOptions.prefs(this).getStringSet(key,Collections.emptySet()))){PluginChannel channel=all.get(value);if(channel!=null&&!CountryCatalog.allowed(channel,AppOptions.adult(this)))continue;keys.add(key);values.add(value);labels.add(key.equals("hidden_countries")?"País: "+value:channel==null?"Canal no disponible":label(channel));}
        UiLists.choose(this,"Elegí qué volver a mostrar",labels,i->{Set<String> set=new HashSet<>(AppOptions.prefs(this).getStringSet(keys.get(i),Collections.emptySet()));set.remove(values.get(i));AppOptions.prefs(this).edit().putStringSet(keys.get(i),set).apply();unhide();});
    }
    private void epgUrl(){EditText text=new EditText(this);text.setSingleLine();text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);text.setText(AppOptions.prefs(this).getString("epg_url",""));new AlertDialog.Builder(this).setTitle("URL XMLTV (o .gz)").setMessage("La guía requiere una fuente externa. Dejá vacío para desactivar la actualización por URL.").setView(text).setPositiveButton("Guardar",(d,w)->{String url=text.getText().toString().trim();try{if(!url.isEmpty())EpgStore.checkUrl(url);AppOptions.prefs(this).edit().putString("epg_url",url).apply();status.setText("URL guardada. Usá Actualizar guía para cargarla.");}catch(Exception e){status.setText("URL inválida");}}).setNegativeButton("Cancelar",null).show();}
    private void mapGuide(PluginChannel channel){Map<String,String> channels=EpgStore.channels(this);List<String> ids=new ArrayList<>(channels.keySet()),names=new ArrayList<>();ids.add(0,"");names.add("Automático por nombre exacto");for(int i=1;i<ids.size();i++)names.add(channels.get(ids.get(i))+" · "+ids.get(i));UiLists.choose(this,"Guía para "+channel.getNombre(),names,i->{try{JSONObject map=new JSONObject(AppOptions.prefs(this).getString("epg_mapping","{}"));if(ids.get(i).isEmpty())map.remove(channel.getId());else map.put(channel.getId(),ids.get(i));AppOptions.prefs(this).edit().putString("epg_mapping",map.toString()).apply();status.setText("Asociación guardada");}catch(Exception e){status.setText("No se pudo guardar");}});}
    public static void guide(Activity a,List<PluginChannel> channels){List<String> names=new ArrayList<>();for(PluginChannel c:channels)names.add(label(c));UiLists.choose(a,"Guía · elegir canal",names,i->new AlertDialog.Builder(a).setTitle(channels.get(i).getNombre()).setMessage(EpgStore.summary(a,channels.get(i))).setPositiveButton("Cerrar",null).show());}
    interface Job{String run()throws Exception;}
    private void runJob(Job job){if(busy)return;busy=true;status.setText("Procesando…");worker.execute(()->{String message;try{message=job.run();}catch(Exception e){message="Error: "+e.getMessage();}final String result=message;runOnUiThread(()->{busy=false;if(!isDestroyed())status.setText(result);});});}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        if(req==10)runJob(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Sin acceso al archivo");out.write(BackupData.export(this).getBytes("UTF-8"));}return "Copia guardada";});
        if(req==14){
            new AlertDialog.Builder(this).setTitle("Importar Punto Play Plus")
                .setMessage("La lista reemplazará la anterior de esta fuente. Usá solo canales autorizados con enlaces HTTPS directos.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Importar",(d,w)->runJob(()->{
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new IOException("No se pudo abrir la lista");
                        int count=manager().punto.install(in);
                        return "Punto Play Plus · "+count+" canales. Volvé a Países.";
                    }catch(SecurityException denied){throw new IOException("Sin permiso para leer la lista");}
                })).show();
            return;
        }
        if(req==11)new AlertDialog.Builder(this).setTitle("Restaurar copia").setMessage("Reemplazará favoritos y ajustes. Se conserva el PIN actual y los adultos quedarán desactivados.").setPositiveButton("Restaurar",(d,w)->runJob(()->{try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){if(in==null)throw new IOException("Sin acceso al archivo");byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2*1024*1024)throw new IOException("Copia demasiado grande");out.write(buf,0,n);}BackupData.restore(this,out.toString("UTF-8"));}runOnUiThread(()->{setResult(RESULT_OK);finish();});return "Copia restaurada";})).setNegativeButton("Cancelar",null).show();
        if(req==12)runJob(()->{try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Sin acceso al archivo");return "Guía importada: "+EpgStore.importGuide(this,in)+" programas próximos";}});
    }
    @Override public void onBackPressed(){if(busy){Toast.makeText(this,"Esperá a que termine la operación",Toast.LENGTH_SHORT).show();return;}super.onBackPressed();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
