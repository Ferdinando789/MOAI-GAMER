"""Configure an isolated Android build tree. ARM32 keeps the v112 channel and cache."""
from pathlib import Path
import sys

root,arch=Path(sys.argv[1]),sys.argv[2]
abi={'arm32':'armeabi-v7a','arm64':'arm64-v8a'}[arch]
app=root/'app'
module=root/'flycast-src/shell/android-studio/flycast'
java=app/'src/main/java/com/infomak/moailite'
tests=app/'src/test/java/com/infomak/moailite'
runtime=module/'src/main/java/com/flycast/emulator/MoaiFlycastRuntime.java'

def patch(path, changes):
    text=path.read_text()
    for old,new in changes.items():
        if old not in text:
            raise ValueError(f'Missing {old} in {path}')
        text=text.replace(old,new)
    path.write_text(text)

for path in [app/'build.gradle',module/'build.gradle']:
    patch(path,{"abiFilters 'armeabi-v7a'":f"abiFilters '{abi}'"})
# A dual-ABI TV can run an ARM32 process even when the OS prefers ARM64.
patch(java/'ArcadeStore.java',{'for(String a:Build.SUPPORTED_ABIS)for(String supported:ABIS)if(a.equals(supported))return a;return null;':f'return "{abi}";'})
if arch=='arm64':
    patch(runtime,{
      'flycast-vulkan-arm32-r1':'flycast-2.7-arm64-r1',
      '416632,120305756':'575296,18607224',
      'fb56220098683101c5e63d179acea2d0a49312317c1323f5d1a6a0410b50cfb1':'41011170e991692fab55278b225e7a2cc276ba93560e5eb32bd15adfa8201907',
      'a7a538970c48c2e3005635f2ba968d30a2192782186c1505b548af022418aa14':'e8ab863f9705c55911bdb7ea4b6c0d99cc8bf3a16b27dc649ff835467f48dd09',
      '9080fb182d2e23a895bdf0e8d1d565b5f98d7f01eb4620490c6ebc421239c522':'1ac54d77b8283f6d58d077396d0916ec12c15b7e4ada9d957836a64590756c00',
      '39477743':'36280670','175000000L':'70000000L','175 MB':'70 MB','armeabi-v7a':abi})
    patch(java/'MoaiFlycastCoreInstaller.java',{'Ferdinando789/MOAI-Flycast-Catalogo/releases/download/flycast-vulkan-arm32-r1/flycast_core_arm32.apk':'flyinghead/flycast/releases/download/v2.7/flycast-2.7.apk'})
    patch(java/'MoaiFlycastNativeActivity.java',{'39,5 MB':'36,3 MB'})
    patch(tests/'FlycastPersistenceTest.java',{'flycast-vulkan-arm32-r1':'flycast-2.7-arm64-r1','flycast_core_arm32.apk':'flycast_core_arm64.apk'})
    patch(java/'AppRelease.java',{'latest.json':'latest-arm64.json','-arm32-test':'-arm64-test','-FULL.apk':'-ARM64.apk'})
    patch(tests/'AppUpdatesTest.java',{'-arm32-test':'-arm64-test','-FULL.apk':'-ARM64.apk'})
patch(java/'AppUpdateActivity.java',{'Versión instalada: ':f'Versión instalada ({arch.upper()}): '})
