#!/usr/bin/env python3
"""Unify FBNeo catalog on Fernando's GitHub and add an image-rich TV browse UI."""
from pathlib import Path
import sys,shutil
root=Path(sys.argv[1]);patch=Path(__file__).resolve().parent
java=root/"app/src/main/java/com/infomak/moailite"
p=java/"ArcadeActivity.java";s=p.read_text(encoding="utf-8")
old='for(String label:new String[]{"Mis juegos","Catálogo de juegos","Catálogo GitHub","Motor"})'
assert s.count(old)==1
s=s.replace(old,'for(String label:new String[]{"Mis juegos","Catálogo GitHub","Motor"})',1)
s=s.replace('private String page="Mis juegos",selected=', 'private String page="Mis juegos",selected=',1)
s=s.replace('if(saved!=null){page=saved.getString("page","Mis juegos");selected=saved.getString("selected","");}',
'''if(saved!=null){page=saved.getString("page","Mis juegos");selected=saved.getString("selected","");}
        if("Catálogo de juegos".equals(page))page="Catálogo GitHub";''',1)
s=s.replace('page.equals("Mis juegos")?store.installed():page.equals("Catálogo GitHub")?shared:store.games()', 'page.equals("Mis juegos")?store.installed():page.equals("Catálogo GitHub")?shared:store.installed()',1)
# Refresh the shared manifest once per launch even if the user starts in Mis juegos.
# This updates both the installed-game screenshots and new catalog images.
s=s.replace('if(page.equals("Catálogo GitHub")&&!sharedLoaded)loadShared(false);}',
            'if(!sharedLoaded)loadShared(true);}',1)
s=s.replace('if(page.equals("Catálogo de juegos")){Button options=MoaiArcadeUi.button(this,"Opciones");options.setOnClickListener(v->options());LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(u(100),u(34));op.leftMargin=u(8);heading.addView(options,op);}', '',1)
s=s.replace('if(page.equals("Motor"))motor();else grid(entries());','if(page.equals("Motor"))motor();else if(page.equals("Catálogo GitHub"))githubGrid(entries());else grid(entries());',1)
s=s.replace('button("Explorar catálogo de juegos",()->selectPage("Catálogo de juegos"))',
            'button("Explorar Catálogo GitHub",()->selectPage("Catálogo GitHub"))',1)
s=s.replace('else if(page.equals("Catálogo de juegos"))store.refresh(store.catalogUrl());','',1)
s=s.replace('else store.load(false);}', 'else store.load(false);}',1)
insert='''    /** Two-column thumbnail catalogue plus large selected-game preview. */
    private FrameLayout githubPreview;
    private void githubGrid(List<ArcadeStore.Game> games){
        if(games.isEmpty()){
            info(sharedLoading?"Cargando juegos desde tu cuenta GitHub…":"No hay juegos en GitHub. Pulsá Actualizar.");
            return;
        }
        LinearLayout columns=new LinearLayout(this);
        columns.setGravity(Gravity.CENTER_VERTICAL);
        columns.setClipChildren(false);
        gameGrid=new GridView(this);
        gameGrid.setId(View.generateViewId());
        gameGrid.setNumColumns(2);
        gameGrid.setHorizontalSpacing(u(9));
        gameGrid.setVerticalSpacing(u(9));
        gameGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        gameGrid.setSelector(android.R.color.transparent);
        gameGrid.setVerticalScrollBarEnabled(false);
        gameGrid.setPadding(u(3),u(3),u(6),u(3));
        gameGrid.setClipToPadding(false);
        gameGrid.setNextFocusUpId(tabId);
        gameGrid.setAdapter(new BaseAdapter(){
            @Override public int getCount(){return games.size();}
            @Override public ArcadeStore.Game getItem(int i){return games.get(i);}
            @Override public long getItemId(int i){return i;}
            @Override public View getView(int i,View recycled,ViewGroup parent){
                ArcadeStore.Game game=games.get(i);
                LinearLayout card=new LinearLayout(ArcadeActivity.this);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(u(5),u(5),u(7),u(5));
                card.setBackground(MoaiArcadeUi.panel(ArcadeActivity.this,MoaiArcadeUi.SURFACE,0xff26425e));
                card.setClipToOutline(true);
                card.setFocusable(false);
                View cover=githubCover(game);
                card.addView(cover,new LinearLayout.LayoutParams(u(106),u(70)));
                LinearLayout text=new LinearLayout(ArcadeActivity.this);
                text.setOrientation(LinearLayout.VERTICAL);
                text.setPadding(u(9),0,0,0);
                TextView title=MoaiArcadeUi.text(ArcadeActivity.this,MoaiGamePresentation.fbTitle(game.name,game.filename),15,MoaiArcadeUi.WHITE);
                title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                text.addView(title);
                TextView tag=MoaiArcadeUi.text(ArcadeActivity.this,"Arcade · GitHub",10,MoaiArcadeUi.MUTED);
                text.addView(tag);
                TextView action=MoaiArcadeUi.text(ArcadeActivity.this,installed(game)?"▶ Jugar":"↓ Instalar",12,MoaiArcadeUi.BLUE);
                text.addView(action);
                card.addView(text,new LinearLayout.LayoutParams(0,-2,1));
                boolean focused=gameGrid.hasFocus()&&gameGrid.getSelectedItemPosition()==i;
                MoaiArcadeUi.focus(card,focused);
                return card;
            }
        });
        gameGrid.setOnItemClickListener((p,v,i,id)->choose(games.get(i)));
        gameGrid.setOnItemLongClickListener((p,v,i,id)->{detailsMenu(games.get(i));return true;});
        gameGrid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> p,View v,int i,long id){
                if(i>=0&&i<games.size()){selected=games.get(i).filename;showGithubPreview(games.get(i));}
                highlight();
            }
            @Override public void onNothingSelected(AdapterView<?> p){highlight();}
        });
        gameGrid.setOnFocusChangeListener((v,f)->highlight());
        columns.addView(gameGrid,new LinearLayout.LayoutParams(0,-1,2));
        githubPreview=new FrameLayout(this);
        githubPreview.setBackground(MoaiArcadeUi.panel(this,0xff0c2540,0xff246da0));
        githubPreview.setClipToOutline(true);
        LinearLayout.LayoutParams pv=new LinearLayout.LayoutParams(0,-1,1);
        pv.leftMargin=u(12);
        columns.addView(githubPreview,pv);
        content.removeAllViews();
        content.addView(columns,new FrameLayout.LayoutParams(-1,-1));
        int selection=0;
        for(int i=0;i<games.size();i++)if(games.get(i).filename.equals(selected)){selection=i;break;}
        gameGrid.setSelection(selection);
        showGithubPreview(games.get(selection));
    }
    private View githubCover(ArcadeStore.Game game){
        return MoaiRealArcadeCovers.cover(this,game.filename);
    }
    private void showGithubPreview(ArcadeStore.Game game){
        if(githubPreview==null)return;
        githubPreview.removeAllViews();
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        View art=githubCover(game);
        layout.addView(art,new LinearLayout.LayoutParams(-1,0,3));
        LinearLayout words=new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(u(13),u(10),u(12),u(6));
        TextView name=MoaiArcadeUi.text(this,MoaiGamePresentation.fbTitle(game.name,game.filename),22,MoaiArcadeUi.WHITE);
        name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(name);
        words.addView(MoaiArcadeUi.text(this,game.system+" · GitHub",12,MoaiArcadeUi.MUTED));
        TextView info=MoaiArcadeUi.text(this,game.description,12,MoaiArcadeUi.WHITE);
        info.setMaxLines(5);info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);
        lp.topMargin=u(9);words.addView(info,lp);
        TextView action=MoaiArcadeUi.text(this,installed(game)?"▶ Jugar · OK":"↓ Instalar · OK",15,MoaiArcadeUi.BLUE);
        words.addView(action);
        layout.addView(words,new LinearLayout.LayoutParams(-1,0,2));
        githubPreview.addView(layout,new FrameLayout.LayoutParams(-1,-1));
    }
'''
needle='    private void highlight(){'
assert s.count(needle)==1
s=s.replace(needle,insert+needle,1)
s=s.replace('if(page.equals("Catálogo GitHub")&&!sharedLoaded)loadShared(false);}', 'if(page.equals("Catálogo GitHub")&&!sharedLoaded)loadShared(false);}',1)
# Replace "Mis juegos" cover artwork too, using the same ROM filename key.
old_card='''                View card=MoaiArcadeUi.gameCard(ArcadeActivity.this,title,game.system,MoaiGamePresentation.fbArtwork(game.name,game.filename),installed(game),0,height,()->{});'''
new_card='''                View card=MoaiArcadeUi.gameCard(ArcadeActivity.this,title,game.system,-1,installed(game),0,height,()->{});
                FrameLayout installedArt=(FrameLayout)((LinearLayout)card).getChildAt(0);
                installedArt.removeAllViews();
                installedArt.addView(MoaiRealArcadeCovers.cover(ArcadeActivity.this,game.filename),
                    new FrameLayout.LayoutParams(-1,-1));'''
assert s.count(old_card)==1, "Mis juegos card source changed"
s=s.replace(old_card,new_card,1)
p.write_text(s,encoding="utf-8")
# Add each game's own generated illustrative cover, retaining existing high-detail atlases.
shutil.copy2(patch/"MoaiRealArcadeCovers.java",java/"MoaiRealArcadeCovers.java")
print("FBNeo: only Fernando's Github catalogue, real screenshots shared with Mis juegos and preview")
