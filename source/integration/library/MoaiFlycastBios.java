package com.infomak.moailite;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/** Uses the user's existing BIOS; never downloads or extracts firmware. */
public final class MoaiFlycastBios {
    private MoaiFlycastBios() {}
    public static boolean isBios(File file) {
        String name=file.getName().toLowerCase(Locale.ROOT);
        if(name.equals("dc_boot.bin")||name.equals("dc_flash.bin"))return true;
        int dot=name.lastIndexOf('.');
        if(dot<0)return false;
        String extension=name.substring(dot);
        if(!extension.equals(".zip")&&!extension.equals(".7z"))return false;
        switch(name.substring(0,dot)) {
            case "naomi": case "naomi2": case "awbios": case "hod2bios":
            case "f355bios": case "f355dlx": case "airlbios": case "segasp": return true;
            default:return false;
        }
    }
    /** Place sibling BIOS archives in Flycast's actual home/data lookup path.
     * Keep all other files, saves and existing firmware when no sibling is present.
     */
    public static int prepare(File game,File data) throws IOException {
        File parent=game.getCanonicalFile().getParentFile();
        File[] files=parent.listFiles();
        if(files==null)throw new IOException("No se puede leer la carpeta del juego");
        int count=0;
        for(File source:files) {
            if(!source.isFile()||!isBios(source))continue;
            if(source.length()==0||source.length()>64L*1024*1024)
                throw new IOException("Tamaño de BIOS inválido: "+source.getName());
            if(!data.isDirectory()&&!data.mkdirs())throw new IOException("No se pudo preparar la carpeta de BIOS");
            File target=new File(data,source.getName().toLowerCase(Locale.ROOT));
            if(source.getCanonicalFile().equals(target.getCanonicalFile()))continue;
            File temp=File.createTempFile("moai-bios-",".tmp",data);
            try {
                Files.copy(source.toPath(),temp.toPath(),StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);
            } finally {temp.delete();}
            count++;
        }
        return count;
    }
}
