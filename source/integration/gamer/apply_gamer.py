from pathlib import Path
import re, shutil, sys, os

root, patch = map(Path, sys.argv[1:3])
app = root / 'app/src/main'
java = app / 'java/com/infomak/moailite'
resources = app / 'res'

shutil.copy2(patch / 'moai_gamer_logo.png', resources / 'drawable-nodpi/moai_gamer_logo.png')
shutil.copy2(patch / 'moai_gamer_navidad.mp4', resources / 'raw/moai_intro.mp4')
shutil.copy2(patch / 'BrandTitleView.java', java / 'BrandTitleView.java')
shutil.copy2(patch / 'IntroActivity.java', java / 'IntroActivity.java')
shutil.copy2(patch / 'ChannelCarouselAdapter.java', java / 'ChannelCarouselAdapter.java')

for name in ['MainActivity.java', 'ActivationActivity.java', 'ToolsActivity.java',
             'MoaiSettingsActivity.java', 'MoaiSettingsDialog.java', 'MoaiPremiumDialog.java']:
    file = java / name
    if not file.exists():
        continue
    text = file.read_text(encoding='utf-8')
    text = text.replace('MOAI Lite Deluxe', 'MOAI GAMER')
    text = text.replace('MOAI Deluxe Lite', 'MOAI GAMER')
    text = text.replace('MOAI  /  LITE DELUXE', 'MOAI GAMER')
    text = text.replace('MOAI / LITE DELUXE', 'MOAI GAMER')
    file.write_text(text, encoding='utf-8')

# Use six channel cards across on Full-HD TVs. The legacy compact-layout code
# otherwise forces three oversized cards when running at high display density.
main_java = java / 'MainActivity.java'
main_text = main_java.read_text(encoding='utf-8')
needle = 'configureHeader();compactLayout();'
assert needle in main_text, 'The main layout setup has changed'
main_text = main_text.replace(needle,
    needle + 'grid.setNumColumns(getResources().getConfiguration().screenWidthDp>=800?8:3);', 1)
# Keep the entire channel catalog in ChannelAdapter; the GridView only sees a
# one-row sliding window. No vertical second row can be created.
assert 'private ChannelAdapter channels;' in main_text
main_text = main_text.replace('private ChannelAdapter channels;',
    'private ChannelAdapter channels;\n    private ChannelCarouselAdapter carousel;',1)
assert 'grid.setAdapter(channels);grid.setEmptyView(empty);' in main_text
main_text = main_text.replace('grid.setAdapter(channels);grid.setEmptyView(empty);',
    'carousel=new ChannelCarouselAdapter(channels);grid.setAdapter(carousel);grid.setEmptyView(empty);carousel.setVisible(getResources().getConfiguration().screenWidthDp>=800?8:3);',1)
assert 'channels.getItem(pos),false)' in main_text
main_text = main_text.replace('channels.getItem(pos),false)',
    'channels.getItem(carousel.actual(pos)),false)',1)
assert 'open(channels.getItem(position));' in main_text
main_text = main_text.replace('open(channels.getItem(position));',
    'open(channels.getItem(carousel.actual(position)));',1)
assert 'PluginChannel c=channels.getItem(position);' in main_text
main_text = main_text.replace('PluginChannel c=channels.getItem(position);',
    'PluginChannel c=channels.getItem(carousel.actual(position));',1)
old = '''if(key==KeyEvent.KEYCODE_DPAD_LEFT&&position%columns==0){countries.focusSelected();return true;}
            if(key==KeyEvent.KEYCODE_DPAD_RIGHT&&(position%columns==columns-1||position==grid.getCount()-1)&&previewFavorite.isEnabled()){if(position>=0&&position<channels.getCount())previewChannel(channels.getItem(position),false);previewFavorite.requestFocus();return true;}'''
new = '''if(key==KeyEvent.KEYCODE_DPAD_LEFT&&position<=0){
                if(carousel.shift(-1)){grid.post(()->{grid.requestFocus();grid.setSelection(0);});return true;}
                countries.focusSelected();return true;
            }
            if(key==KeyEvent.KEYCODE_DPAD_RIGHT&&position>=grid.getCount()-1){
                if(carousel.shift(1)){final int last=grid.getCount()-1;grid.post(()->{grid.requestFocus();grid.setSelection(last);});return true;}
                if(previewFavorite.isEnabled()){previewFavorite.requestFocus();return true;}
            }'''
assert old in main_text, 'Channel D-pad navigation has changed'
main_text = main_text.replace(old,new,1)
main_java.write_text(main_text, encoding='utf-8')

manifest = app / 'AndroidManifest.xml'
text = manifest.read_text(encoding='utf-8')
text = text.replace('android:label="MOAI Lite Deluxe · Flycast"', 'android:label="MOAI GAMER"')
text = text.replace('android:label="MOAI Lite Deluxe"', 'android:label="MOAI GAMER"')
manifest.write_text(text, encoding='utf-8')

layout = resources / 'layout/header_navigation.xml'
text = layout.read_text(encoding='utf-8').replace('android:text="MOAI Lite Deluxe"', 'android:text="MOAI GAMER"')
# Reserve visible width for the brand wordmark on 960dp Android TV screens.
for view_id, width in [('homeButton', 72), ('countriesButton', 78),
                       ('favoritesButton', 89), ('searchButton', 78),
                       ('menuButton', 117), ('arcadeButton', 85),
                       ('clockWeather', 108)]:
    text, n = re.subn(r'(android:id="@\+?id/' + view_id +
                      r'"[^>]*?android:layout_width=")\d+dp',
                      lambda m: m.group(1) + str(width) + 'dp', text, count=1)
    assert n == 1, 'Could not size header: ' + view_id
layout.write_text(text, encoding='utf-8')

# The hint is custom-drawn, so replacing only its XML label does not change
# the words visible on the television. Put the small channel caption beside OK.
hint = java / 'BrowseHintView.java'
text = hint.read_text(encoding='utf-8')
needle = 'String left="Pantalla completa",right="Mantener OK · Favoritos";'
assert needle in text
hint.write_text(text.replace(needle,
    'String left="Canales en vivo  ·  Pantalla completa",right="Mantener OK · Favoritos";',1),
    encoding='utf-8')

# The TV-only dashboard preserves every existing widget ID and listener.
# The countries icon remains the app's original @drawable/ic_globe.
shutil.copy2(patch / 'activity_main.xml', resources / 'layout/activity_main.xml')

build = root / 'app/build.gradle'
text = build.read_text(encoding='utf-8')
text, count = re.subn(r'versionCode\s+\d+', 'versionCode 82', text)
assert count == 1
text, count = re.subn(r'versionName\s+"[^"]+"', 'versionName "0.1.82"', text)
assert count == 1
build.write_text(text, encoding='utf-8')

import subprocess, sys
subprocess.run([sys.executable, str(patch / 'launcher_assets.py'), str(root), str(patch)], check=True)
# Integrate the two official Darío Madeira live-TV plugins as independently
# refreshed sources; this does not bundle any channel URLs or plugin .dex.
subprocess.run([sys.executable,str(patch/'apply_tv_sources.py'),str(root)],check=True)
print('MOAI GAMER v0.1.82 branding, launcher and 3-second intro applied')

# TV movies/series entry point; does not touch Flycast or the live-TV catalog.
if os.environ.get('MOAI_INCLUDE_XUPER', '1') == '1':
    subprocess.run([sys.executable,str(patch / 'apply_movies.py'),str(root)],check=True)
else:
    print('MOAI GAMER: XuPER excluded entirely (no activities and no navigation entry)')
