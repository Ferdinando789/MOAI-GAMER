package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.*;
import java.io.*;
import java.util.Arrays;
import java.util.Comparator;

/** Internal Flycast test screen: local homebrew/content import and separate game library. */
public final class FlycastActivity extends Activity {
    private final Handler main=new Handler(Looper.getMainLooper());
    private LinearLayout gameList;
    private TextView status;
    @Override protected void onCreate(Bundle saved){
        Appearance.theme(this);super.onCreate(saved);ScreenCalibration.fullscreen(this);
        LinearLayout root=new LinearLayout(this);root.setPadding(dp(32),dp(24),dp(32),dp(24));root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Appearance.background(this));setContentView(root);
        TextView title=new TextView(this);title.setText("FLYCAST · Dreamcast / Naomi / Atomiswave");title.setTextSize(28);title.setTextColor(Appearance.text(this));root.addView(title);
        status=new TextView(this);status.setText("Núcleo Flycast interno ARM64 (prueba). Catálogo: MOAI-Flycast-Catalogo.\nProbá primero con un juego CHD o CDI que tengas derecho a utilizar.");status.setTextSize(16);status.setTextColor(Appearance.text(this));root.addView(status);
        Button importGame=button(root,"Importar juego CHD / CDI / ZIP");
        Button back=button(root,"‹ Volver a ARCADE");back.setOnClickListener(v->finish());
        importGame.setOnClickListener(v->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(intent,440);}catch(Exception e){status.setText("No hay explorador de archivos disponible");}});
        ScrollView scroll=new ScrollView(this);gameList=new LinearLayout(this);gameList.setOrientation(LinearLayout.VERTICAL);scroll.addView(gameList);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        refreshGames();importGame.requestFocus();
    }
    private Button button(LinearLayout root,String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(17);Appearance.arcadeControl(b);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(55));p.topMargin=dp(10);root.addView(b,p);return b;}
    private void refreshGames(){
        if(gameList==null)return;gameList.removeAllViews();File root=FlycastFiles.roms(this),files[]=root.listFiles();if(files==null)return;
        Arrays.sort(files,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
        for(File file:files){if(!file.isFile())continue;try{FlycastFiles.validateName(file.getName());}catch(IOException e){continue;}
            Button game=new Button(this);game.setAllCaps(false);game.setText("▶ "+file.getName());game.setTextSize(16);Appearance.arcadeControl(game);gameList.addView(game);
            game.setOnClickListener(v->startActivity(new Intent(this,ArcadeGameActivity.class).putExtra("engine","flycast").putExtra("filename",file.getName()).putExtra("name",file.getName())));
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(request!=440||result!=RESULT_OK||data==null||data.getData()==null)return;
        String name=null;try(Cursor cursor=getContentResolver().query(data.getData(),new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);}catch(Exception ignored){}
        final String filename=name;
        try{FlycastFiles.validateName(filename);if(filename.toLowerCase(java.util.Locale.ROOT).endsWith(".gdi"))throw new IOException("Los juegos GDI necesitan todas sus pistas; por ahora importá una imagen CHD o CDI.");
            File destination=FlycastFiles.rom(this,filename);if(destination.exists())throw new IOException("Ese juego ya existe; no lo voy a reemplazar.");
            status.setText("Importando "+filename+"…");
            final android.net.Uri uri=data.getData();new Thread(()->{
                File part=null;try{
                    File directory=FlycastFiles.roms(this);if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("No se pudo crear carpeta Flycast");
                    part=new File(directory,filename+".part");if(part.exists())throw new IOException("Ya hay una importación pendiente");
                    try(InputStream input=getContentResolver().openInputStream(uri);FileOutputStream output=new FileOutputStream(part)){
                        if(input==null)throw new IOException("No se puede leer el juego");byte[] bytes=new byte[65536];int read;long count=0;
                        while((read=input.read(bytes))!=-1){count+=read;if(count>2L*1024*1024*1024)throw new IOException("Este juego supera el límite de 2 GB");output.write(bytes,0,read);}
                        output.getFD().sync();if(count==0)throw new IOException("El juego está vacío");
                    }
                    if(!part.renameTo(destination))throw new IOException("No se pudo completar la importación");
                    main.post(()->{status.setText("Juego importado: "+filename);refreshGames();});
                }catch(Exception error){if(part!=null)part.delete();String detail=error.getMessage();main.post(()->status.setText("Error al importar: "+detail));}
            },"flycast-import").start();
        }catch(IOException e){new AlertDialog.Builder(this).setTitle("No se pudo importar").setMessage(e.getMessage()).setPositiveButton("Entendido",null).show();}
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
