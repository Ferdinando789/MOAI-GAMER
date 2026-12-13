package com.infomak.moailite;

import java.io.File;
import java.util.Locale;

/** Presentation only: never renames the user's game or changes its launch path. */
public final class MoaiGamePresentation {
    private MoaiGamePresentation() {}
    private static String key(String title) {return title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    public static int artwork(String title) {
        String key=key(title);
        if(key.startsWith("marvelvscapcom")||key.startsWith("marvelversuscapcom")||key.startsWith("mvc"))return 10;
        if(key.startsWith("crazytaxi")&&!key.startsWith("crazytaxi2"))return 0;
        if(key.startsWith("soulcalibur")&&!key.startsWith("soulcalibur2"))return 1;
        if(key.startsWith("virtuastriker2")||key.startsWith("vs2"))return 2;
        if(key.startsWith("virtuatennis2")||key.startsWith("vtenis2")||key.startsWith("vtennis2"))return 3;
        return -1;
    }
    public static String title(String original) {
        switch(artwork(original)) {
            case 10:return "Marvel vs. Capcom";
            case 0:return "Crazy Taxi";
            case 1:return "Soulcalibur";
            case 2:return "Virtua Striker 2";
            case 3:return "Virtua Tennis 2";
            default:
                String title=original.replaceFirst("(?i)\\.(chd|gdi|cdi|cue|zip|7z|lst)$","")
                    .replaceAll("\\([^)]*\\)|\\[[^]]*\\]", " ").replaceAll("[_\\s]+"," ").trim();
                return title.isEmpty()?original:title;
        }
    }
    public static int fbArtwork(String name,String filename) {
        String key=key(name),file=key(filename);
        if(key.equals("wonderboy")||file.startsWith("wboy"))return 6;
        if((key.contains("kingoffighters")&&key.contains("98"))||file.startsWith("kof98"))return 7;
        if(key.startsWith("outrun")||file.startsWith("outrun"))return 8;
        if(key.startsWith("superpinballaction")||file.startsWith("spbactn"))return 9;
        return -1;
    }
    public static String fbTitle(String name,String filename) {
        switch(fbArtwork(name,filename)) {
            case 6:return "Wonder Boy";
            case 7:return "The King of Fighters ’98";
            case 8:return "Out Run";
            case 9:return "Super Pinball Action";
            default:return title(name);
        }
    }
    public static String platform(File file,String declared) {
        if(declared!=null&&!declared.isEmpty()&&!declared.equalsIgnoreCase("Local"))return declared;
        String n=file.getName().toLowerCase(Locale.ROOT);
        if(n.endsWith(".chd")||n.endsWith(".gdi")||n.endsWith(".cdi")||n.endsWith(".cue"))return "Dreamcast";
        if((n.startsWith("vtenis2")||n.startsWith("vtennis2"))&&(n.endsWith(".zip")||n.endsWith(".7z")))return "NAOMI";
        return "Juego local";
    }
}
