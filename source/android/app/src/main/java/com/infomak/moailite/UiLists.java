package com.infomak.moailite;
import android.app.*;
import android.text.*;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.util.function.IntConsumer;
public final class UiLists {
    private UiLists(){}
    public static void choose(Activity a,String title,List<String> labels,IntConsumer action){
        if(labels.isEmpty()){new AlertDialog.Builder(a).setTitle(title).setMessage("No hay elementos disponibles").setPositiveButton("Cerrar",null).show();return;}
        LinearLayout panel=new LinearLayout(a);panel.setOrientation(1);EditText search=new EditText(a);MoaiKeyboard.bind(a,search,"Filtrar lista");search.setSingleLine();search.setHint("Filtrar…");panel.addView(search);ListView list=new ListView(a);panel.addView(list,new LinearLayout.LayoutParams(-1,Math.round(250*a.getResources().getDisplayMetrics().density)));
        ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_list_item_1,new ArrayList<>());list.setAdapter(adapter);List<Integer> indices=new ArrayList<>();
        Runnable filter=()->{adapter.clear();indices.clear();String q=CountryCatalog.fold(search.getText().toString());for(int i=0;i<labels.size();i++)if(CountryCatalog.fold(labels.get(i)).contains(q)){indices.add(i);adapter.add(labels.get(i));}};filter.run();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(title).setView(panel).setNegativeButton("Cerrar",null).create();list.setOnItemClickListener((p,v,pos,id)->{int index=indices.get(pos);dialog.dismiss();action.accept(index);});
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){filter.run();}public void afterTextChanged(Editable e){}});
        dialog.setOnShowListener(d->{dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);list.requestFocus();});dialog.show();
    }
}
