package com.infomak.moailite;
import android.app.Activity;
import android.view.View;
/** Wraps original settings forms without changing their data or actions. */
public class MoaiSettingsActivity extends Activity {
 @Override public void setContentView(View view){String type=getClass().getSimpleName(),title="Configuración",hint="Personalizá tu experiencia en MOAI";
  if(type.equals("AppearanceActivity")){title="Pantalla y apariencia";hint="Diseño, colores y ajuste de pantalla";}
  if(type.equals("WeatherSettingsActivity")){title="Hora y clima";hint="Reloj, ciudad y pronóstico";}
  if(type.equals("ToolsActivity")){title="Canales, extensiones y copias";hint="Fuentes, favoritos, guía y seguridad";}
  if(type.equals("AppUpdateActivity")){title="Actualizaciones de MOAI GAMER";hint="Descargas y novedades de versión";}
  super.setContentView(MoaiSettingsStyle.screen(this,view,title,hint));
 }
}
