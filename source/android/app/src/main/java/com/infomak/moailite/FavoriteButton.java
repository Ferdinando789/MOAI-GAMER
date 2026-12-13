package com.infomak.moailite;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.widget.Button;

/** A crisp scalable icon: no font glyph or bitmap at television sizes. */
public final class FavoriteButton extends Button {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heart=new Path();
    public FavoriteButton(Context c,AttributeSet attrs){super(c,attrs);init();}
    public FavoriteButton(Context c){super(c);init();}
    private void init(){
        heart.moveTo(12,20.5f);heart.cubicTo(10,18.9f,3,13.9f,3,8.7f);
        heart.cubicTo(3,3.8f,8.5f,2.5f,12,6.5f);heart.cubicTo(15.5f,2.5f,21,3.8f,21,8.7f);
        heart.cubicTo(21,13.9f,14,18.9f,12,20.5f);heart.close();
        ink.setStrokeJoin(Paint.Join.ROUND);ink.setStrokeCap(Paint.Cap.ROUND);
    }
    private boolean onSelectedCard(){
        android.view.ViewParent parent=getParent();while(parent instanceof android.view.View&&!(parent instanceof android.widget.AdapterView)){android.view.View view=(android.view.View)parent;if(view.isSelected()||view.isFocused()||view.isPressed())return true;parent=view.getParent();}return false;
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);boolean saved="♥".contentEquals(getText());
        boolean bright=Appearance.dark(getContext())&&onSelectedCard();
        int color=bright?(saved?0xffb40d43:Appearance.onAccent(getContext())):saved?0xffff526d:(isFocused()||isPressed()?Appearance.selection(getContext()):(Appearance.dark(getContext())||getId()==R.id.favoriteButton)?0xffc9d4e3:0xff304e78);
        ink.setColor(color);ink.setAlpha(isEnabled()?255:95);ink.setStyle(saved?Paint.Style.FILL:Paint.Style.STROKE);ink.setStrokeWidth(1.5f);
        float size=24*getResources().getDisplayMetrics().density;
        canvas.save();canvas.translate((getWidth()-size)/2,(getHeight()-size)/2);canvas.scale(size/24,size/24);canvas.drawPath(heart,ink);canvas.restore();
    }
}
