package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import com.infomak.moai.contract.PluginChannel;
import java.util.*;

/** A bounded horizontal page: never creates a view for the entire catalog. */
final class FavoritesStrip {
    interface Listener {void preview(PluginChannel channel);void open(PluginChannel channel,List<PluginChannel> queue);void changed();}
    static final int PAGE_SIZE=3;
    private final Activity activity;
    private final ImageLoader images;
    private final Listener listener;
    private final LinearLayout host,row;
    private final Button heading;
    private final HorizontalScrollView scroll;
    private List<PluginChannel> favorites=Collections.emptyList();
    private List<PluginChannel> shown=Collections.emptyList();
    private String group=null;
    private int page;
    FavoritesStrip(Activity activity,LinearLayout host,ImageLoader images,Listener listener){
        this.activity=activity;this.host=host;this.images=images;this.listener=listener;
        host.setBackground(Appearance.shape(activity,Appearance.background(activity),Appearance.background(activity)));host.setPadding(dp(8),0,dp(8),dp(4));
        heading=new Button(activity);heading.setId(View.generateViewId());heading.setSingleLine(true);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);heading.setTextSize(16);heading.setAllCaps(false);heading.setTypeface(Typography.face(activity,true,true));heading.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);heading.setPadding(dp(8),0,0,0);heading.setMinHeight(0);
        heading.setNextFocusUpId(R.id.channelGrid);Typography.apply(heading);heading.setTextColor(Appearance.colors(activity));
        android.graphics.drawable.StateListDrawable headingStates=new android.graphics.drawable.StateListDrawable();
        headingStates.addState(new int[]{android.R.attr.state_focused},Appearance.shape(activity,Appearance.selection(activity),Appearance.selection(activity)));
        headingStates.addState(new int[]{android.R.attr.state_pressed},Appearance.shape(activity,Appearance.selection(activity),Appearance.selection(activity)));
        headingStates.addState(new int[]{},new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));heading.setBackground(headingStates);
        host.addView(heading,new LinearLayout.LayoutParams(-1,dp(activity.getResources().getConfiguration().screenHeightDp<480?24:24)));
        heading.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&key==KeyEvent.KEYCODE_DPAD_DOWN){focusFirst();return true;}return false;});
        heading.setOnClickListener(v->chooseGroup());heading.setOnLongClickListener(v->{editGroup();return true;});
        scroll=new HorizontalScrollView(activity);scroll.setHorizontalScrollBarEnabled(false);
        row=new LinearLayout(activity);row.setOrientation(LinearLayout.HORIZONTAL);scroll.addView(row);
        host.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));render();
    }
    void setChannels(List<PluginChannel> channels){favorites=new ArrayList<>(channels);render();}
    void focusFirst(){for(int i=0;i<row.getChildCount();i++){View v=row.getChildAt(i);if(v.isFocusable()&&v.isEnabled()){v.requestFocus();return;}}heading.requestFocus();}
    private void render(){
        boolean hadFocus=host.hasFocus();View oldFocus=host.findFocus();Object oldTag=oldFocus==null?null:oldFocus.getTag();FavoriteGroups groups=new FavoriteGroups(activity);
        if(group!=null&&!groups.names().contains(group))group=null;
        shown=new ArrayList<>(favorites);if(group!=null){Set<String> ids=groups.ids(group);shown.removeIf(c->!ids.contains(c.getId()));}
        page=Math.max(0,Math.min(page,Math.max(0,(shown.size()-1)/PAGE_SIZE)));
        ViewGroup.LayoutParams size=host.getLayoutParams();if(size!=null){boolean compact=activity.getResources().getConfiguration().screenHeightDp<480;size.height=dp(shown.isEmpty()?44:100);host.setLayoutParams(size);}
        heading.setText((group==null?"Tus favoritos":group)+" · "+shown.size()+"  ▾");row.removeAllViews();
        int start=page*PAGE_SIZE,end=Math.min(shown.size(),start+PAGE_SIZE);
        if(page>0)action("‹\nAnteriores",()->{page--;render();focusFirst();});
        for(int i=start;i<end;i++){
            PluginChannel channel=shown.get(i);LinearLayout tile=new LinearLayout(activity);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(6),dp(4),dp(6),dp(4));tile.setFocusable(true);tile.setClickable(true);
            FrameLayout top=new FrameLayout(activity);tile.addView(top,new LinearLayout.LayoutParams(-1,dp(28)));
            ImageView logo=new ImageView(activity);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);lp.setMargins(dp(8),0,dp(26),0);top.addView(logo,lp);images.load(channel.getLogo(),logo);
            FavoriteButton heart=new FavoriteButton(activity);heart.setText("♥");heart.setPadding(0,0,0,0);heart.setMinWidth(0);heart.setMinHeight(0);heart.setFocusable(false);heart.setContentDescription("Quitar de Favoritos: "+channel.getNombre());
            FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.TOP|Gravity.END);top.addView(heart,hp);heart.setOnClickListener(v->{new ChannelMemory(activity).toggle(channel);listener.changed();});
            TextView name=new TextView(activity);name.setText(channel.getNombre());name.setTextSize(12);name.setMaxLines(1);name.setGravity(Gravity.START);name.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(name,new LinearLayout.LayoutParams(-1,-2));
            TextView detail=new TextView(activity);detail.setText(CountryCatalog.country(channel)+" · "+CountryCatalog.category(channel));detail.setTextSize(10);detail.setMaxLines(1);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(detail,new LinearLayout.LayoutParams(-1,-2));Appearance.card(tile);Appearance.heart(heart);heart.setDuplicateParentStateEnabled(false);heart.setTextColor(android.graphics.Color.TRANSPARENT);detail.setTextColor(Appearance.dark(activity)?Appearance.colors(activity):android.content.res.ColorStateList.valueOf(Appearance.secondary(activity)));
            tile.setTag(channel.getId());tile.setContentDescription(channel.getNombre()+", favorito");add(tile);
            tile.setOnFocusChangeListener((v,focus)->{if(focus)listener.preview(channel);});
            tile.setOnClickListener(v->listener.open(channel,new ArrayList<>(shown)));
            tile.setOnLongClickListener(v->{new AlertDialog.Builder(activity).setTitle(channel.getNombre()).setItems(new String[]{group==null?"Quitar de Favoritos":"Quitar del grupo"},(d,w)->{
                if(group==null)new ChannelMemory(activity).toggle(channel);
                else{Set<String> ids=groups.ids(group);ids.remove(channel.getId());groups.save(group,ids);render();}
                listener.changed();
            }).setNegativeButton("Cancelar",null).show();return true;});
        }
        if(end<shown.size())action("›\nSiguientes",()->{page++;render();focusFirst();});
        if(shown.isEmpty()){TextView empty=new TextView(activity);empty.setText("Usá el corazón para agregar favoritos");empty.setTextSize(11);empty.setSingleLine(true);empty.setEllipsize(android.text.TextUtils.TruncateAt.END);empty.setGravity(Gravity.CENTER);empty.setTextColor(Appearance.text(activity));row.addView(empty,new LinearLayout.LayoutParams(dp(280),-1));}

        boolean foundFocusable=false;
        for(int i=0;i<row.getChildCount();i++){
            View child=row.getChildAt(i);final boolean first=!foundFocusable&&child.isFocusable()&&child.isEnabled();if(first)foundFocusable=true;
            child.setNextFocusUpId(heading.getId());
            child.setOnKeyListener((v,key,event)->{
                if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
                if(key==KeyEvent.KEYCODE_DPAD_LEFT&&first){activity.findViewById(R.id.channelGrid).requestFocus();return true;}
                return false;
            });
        }
        scroll.scrollTo(0,0);if(hadFocus){boolean restored=false;for(int i=0;i<row.getChildCount();i++){View child=row.getChildAt(i);if(oldTag!=null&&oldTag.equals(child.getTag())&&child.isEnabled()){restored=child.requestFocus();break;}}if(!restored)focusFirst();}
    }
    private void add(View view){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(host.getWidth()>0?Math.max(dp(100),(host.getWidth()-dp(28))/PAGE_SIZE):dp(100),-1);p.setMargins(0,dp(4),dp(6),0);row.addView(view,p);}
    private Button action(String text,Runnable task){Button b=new Button(activity);b.setTag("action:"+text);b.setText(text);b.setTextSize(13);b.setAllCaps(false);b.setPadding(dp(4),0,dp(4),0);Appearance.control(b);add(b);b.setOnClickListener(v->task.run());return b;}
    private void chooseGroup(){
        List<String> names=new ArrayList<>();names.add("Todos los favoritos");names.addAll(new FavoriteGroups(activity).names());
        final int create=names.size();names.add("Crear grupo");final int edit=names.size();names.add("Editar grupo actual");final int clear=names.size();names.add(group==null?"Borrar todos los favoritos":"Vaciar grupo");
        new AlertDialog.Builder(activity).setTitle("Favoritos y grupos").setItems(names.toArray(new String[0]),(d,w)->{if(w==create){createGroup();return;}if(w==edit){editGroup();return;}if(w==clear){clear();return;}group=w==0?null:names.get(w);page=0;render();}).setNegativeButton("Cerrar",null).show();
    }
    private void createGroup(){
        FavoriteGroups groups=new FavoriteGroups(activity);
        if(groups.names().size()>=40){Toast.makeText(activity,"Podés guardar hasta 40 grupos",Toast.LENGTH_SHORT).show();return;}
        if(favorites.isEmpty()){Toast.makeText(activity,"Agregá canales con el corazón antes de crear un grupo",Toast.LENGTH_LONG).show();return;}
        EditText name=new EditText(activity);MoaiKeyboard.bind(activity,name,"Nombre del grupo");name.setSingleLine();name.setHint("Por ejemplo: Deportes");name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Crear grupo de favoritos").setView(name).setPositiveButton("Elegir canales",null).setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=name.getText().toString().trim();if(value.isEmpty()||groups.names().contains(value)){name.setError("Escribí un nombre nuevo");return;}
            dialog.dismiss();pickMembers(value,Collections.emptySet());
        }));dialog.show();
    }
    private void editGroup(){
        if(group==null){chooseGroup();return;}String selected=group;
        new AlertDialog.Builder(activity).setTitle(selected).setItems(new String[]{"Editar canales","Eliminar grupo"},(d,w)->{
            if(w==0)pickMembers(selected,new FavoriteGroups(activity).ids(selected));
            else new AlertDialog.Builder(activity).setMessage("¿Eliminar el grupo "+selected+"? Tus favoritos se conservan.").setPositiveButton("Eliminar",(x,y)->{new FavoriteGroups(activity).delete(selected);group=null;render();}).setNegativeButton("Cancelar",null).show();
        }).setNegativeButton("Cerrar",null).show();
    }
    private void pickMembers(String name,Set<String> initial){
        List<PluginChannel> candidates=new ArrayList<>(favorites);String[] labels=new String[candidates.size()];boolean[] checked=new boolean[labels.length];Set<String> selected=new LinkedHashSet<>(initial);
        for(int i=0;i<labels.length;i++){labels[i]=candidates.get(i).getNombre();checked[i]=initial.contains(candidates.get(i).getId());}
        new AlertDialog.Builder(activity).setTitle(name).setMultiChoiceItems(labels,checked,(d,w,on)->{if(on)selected.add(candidates.get(w).getId());else selected.remove(candidates.get(w).getId());})
            .setPositiveButton("Guardar",(d,w)->{new FavoriteGroups(activity).save(name,selected);group=name;page=0;render();})
            .setNegativeButton("Cancelar",null).show();
    }
    private void clear(){
        final String selected=group;
        new AlertDialog.Builder(activity).setTitle(selected==null?"¿Borrar todos los favoritos?":"¿Vaciar "+selected+"?")
            .setMessage(selected==null?"Se quitarán todos los canales de Favoritos, incluidos los ocultos. Las listas de canales se conservan.":"Se quitarán los canales de este grupo. Tus favoritos se conservan.")
            .setPositiveButton("Borrar",(d,w)->{if(selected==null)new ChannelMemory(activity).save("favorites",Collections.emptyList());else new FavoriteGroups(activity).save(selected,Collections.emptyList());listener.changed();if(selected!=null)render();})
            .setNegativeButton("Cancelar",null).show();
    }
    private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
}
