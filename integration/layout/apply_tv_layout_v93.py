#!/usr/bin/env python3
"""TV 16:9 layout refinement: 46/54 video/sidebar, compact filter chips."""
from pathlib import Path
import re,sys
root=Path(sys.argv[1])
layout=root/'app/src/main/res/layout/activity_main.xml'
s=layout.read_text(encoding='utf-8')
for name,old,new in [('preview width','android:layout_weight="42" android:layout_height="match_parent"','android:layout_weight="46" android:layout_height="match_parent"'),('sidebar width','android:layout_weight="58" android:layout_height="match_parent"','android:layout_weight="54" android:layout_height="match_parent"'),('title','android:text="▣  TV EN VIVO"','android:text="▣  TV en vivo"')]:
    assert s.count(old)==1,name
    s=s.replace(old,new,1)
# Reduce redundant vertical whitespace inside the two filter rows. Leave
# minimum 36 dp controls for usable D-pad focus targets from the sofa.
for view_id in ('navigationList','categoryStrip'):
    pattern=r'(android:id="(?:@\\+id|@id)/'+view_id+r'"[^>]*?android:layout_height=")42dp'
    s,n=re.subn(pattern,r'\\g<1>36dp',s,count=1,flags=re.S)
    assert n==1,'Missing '+view_id+' filter row'
layout.write_text(s,encoding='utf-8')

strip=root/'app/src/main/java/com/infomak/moailite/BrowseStrip.java'
s=strip.read_text(encoding='utf-8')
# Compact pill height is controlled by host; retain clear contrasting D-pad
# borders, three visible countries and exactly four categories.
old='cp.setMargins(0,dp(3),dp(6),dp(3));'
assert s.count(old)==1
s=s.replace(old,'cp.setMargins(0,dp(2),dp(4),dp(2));',1)
strip.write_text(s,encoding='utf-8')

events=root/'app/src/main/java/com/infomak/moailite/MainActivity.java'
# The events banner lives in activity_main.xml after the v83 patch.
s=layout.read_text(encoding='utf-8')
s=s.replace('EVENTOS EN VIVO  ·  Agenda actualizable','Eventos en vivo  ·  Agenda actualizable')
layout.write_text(s,encoding='utf-8')

installer=root/'app/src/main/java/com/infomak/moailite/MoaiFlycastCoreInstaller.java'
s=installer.read_text(encoding='utf-8')
assert 'v0.1.92-arm32-test' in s
s=s.replace('v0.1.92-arm32-test','v0.1.93-arm32-test')
s=s.replace('flycast-vulkan-arm32-v92.json','flycast-vulkan-arm32-v93.json')
s=s.replace('MOAI v0.1.92','MOAI v0.1.93')
installer.write_text(s,encoding='utf-8')
build=root/'app/build.gradle'
s=build.read_text(encoding='utf-8')
s,n=re.subn(r'versionCode\\s+\\d+','versionCode 93',s);assert n==1
s,n=re.subn(r'versionName\\s+"[^"]+"','versionName "0.1.93"',s);assert n==1
build.write_text(s,encoding='utf-8')
print('MOAI 0.1.93 TV 16:9: 46% preview, 54% filters; title case; compact 36dp chips; Flycast preserved')
