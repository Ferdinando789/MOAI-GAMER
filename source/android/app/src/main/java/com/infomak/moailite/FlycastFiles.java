package com.infomak.moailite;

import android.content.Context;
import java.io.File;
import java.io.IOException;

/** Flycast files are isolated from the existing FBNeo ROMs and saves. */
final class FlycastFiles {
    static File roms(Context c){return new File(c.getFilesDir(),"flycast/roms");}
    static void validateName(String name) throws IOException {
        // Los nombres habituales de dumps incluyen espacios, paréntesis, comas y acentos.
        // La ruta canónica se comprueba en rom() para impedir salir de la carpeta asignada.
        if(name==null||name.length()>204||name.indexOf('/')>=0||name.indexOf('\\')>=0
                ||name.chars().anyMatch(Character::isISOControl)
                ||!name.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(chd|cdi|zip|gdi)"))
            throw new IOException("Formato no admitido. Usá CHD, CDI, ZIP o GDI completo.");
    }
    static File rom(Context c,String name) throws IOException {
        validateName(name);File root=roms(c),file=new File(root,name);
        if(!file.getCanonicalFile().getParentFile().equals(root.getCanonicalFile()))throw new IOException("Nombre de juego inválido");
        return file;
    }
}
