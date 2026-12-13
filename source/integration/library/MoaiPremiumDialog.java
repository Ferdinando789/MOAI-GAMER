package com.infomak.moailite;
import android.app.AlertDialog;
import android.content.Context;
import android.view.*;
/** Retains Android dialog actions, list adapters, and existing show listeners. */
public final class MoaiPremiumDialog {
 public static class Builder extends AlertDialog.Builder {
  public Builder(Context c){super(c,android.R.style.Theme_Material_Dialog_Alert);}
  @Override public AlertDialog create(){AlertDialog d=super.create();d.getWindow().getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){v.post(()->MoaiSettingsStyle.dialog(d));}public void onViewDetachedFromWindow(View v){}});return d;}
 }
}
