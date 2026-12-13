package com.infomak.moailite;

import org.junit.Test;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import static org.junit.Assert.*;

public class MoaiFlycastLibraryTest {
    @Test public void gameFilesStayUnderTheirOwnFolder() throws Exception {
        File root=Files.createTempDirectory("moai-games").toFile();
        assertEquals(new File(root,"disc/track01.bin").getCanonicalFile(),MoaiFlycastLibrary.safeChild(root,"disc/track01.bin").getCanonicalFile());
        for(String path:new String[]{"../secret","disc/../../secret","/data/file","disc\\file","disc//file","disc/./file","moai\u0000file"}) {
            try { MoaiFlycastLibrary.safeChild(root,path);fail("Accepted unsafe path: "+path); }
            catch(IOException expected) {}
        }
    }
    @Test public void symlinkCannotEscapeGameFolder() throws Exception {
        File root=Files.createTempDirectory("moai-games").toFile();
        File other=Files.createTempDirectory("moai-outside").toFile();
        Files.createSymbolicLink(new File(root,"outside").toPath(),other.toPath());
        try {MoaiFlycastLibrary.safeChild(root,"outside/file.chd");fail("Followed outside symlink");}catch(IOException expected){}
    }
    @Test public void tracksAndPartialDownloadsAreNotLaunchEntries() {
        assertTrue(MoaiFlycastLibrary.playable(new File("game.CHD")));
        assertTrue(MoaiFlycastLibrary.playable(new File("game.gdi")));
        assertFalse(MoaiFlycastLibrary.playable(new File("track01.bin")));
        assertFalse(MoaiFlycastLibrary.playable(new File("game.chd.part")));
        assertFalse(MoaiFlycastLibrary.playable(new File("game.txt")));
    }
    @Test public void biosArchivesAreNeverGameEntries() {
        for(String n:new String[]{"naomi.zip","NAOMI.7Z","naomi2.zip","awbios.zip","dc_boot.bin","hod2bios.zip"}) {
            assertTrue(n,MoaiFlycastBios.isBios(new File(n)));
            assertFalse(n,MoaiFlycastLibrary.playable(new File(n)));
        }
        assertTrue(MoaiFlycastLibrary.playable(new File("vtennis2.zip")));
        assertTrue(MoaiFlycastLibrary.playable(new File("naomi-game.zip")));
    }
    @Test public void siblingBiosIsAvailableInNativeDataDirectory() throws Exception {
        File games=Files.createTempDirectory("moai-tennis").toFile();
        File data=Files.createTempDirectory("moai-flycast-data").toFile();
        File game=new File(games,"vtennis2.zip");Files.write(game.toPath(),new byte[]{1});
        File bios=new File(games,"NAOMI.ZIP");byte[] firmware={8,4,2,1};
        Files.write(bios.toPath(),firmware);
        File save=new File(data,"save.nvmem");Files.write(save.toPath(),new byte[]{99});
        assertEquals(1,MoaiFlycastBios.prepare(game,data));
        assertArrayEquals(firmware,Files.readAllBytes(new File(data,"naomi.zip").toPath()));
        assertArrayEquals(firmware,Files.readAllBytes(bios.toPath()));
        assertArrayEquals(new byte[]{99},Files.readAllBytes(save.toPath()));
        Files.write(bios.toPath(),new byte[]{6,6});
        MoaiFlycastBios.prepare(game,data);
        assertArrayEquals(new byte[]{6,6},Files.readAllBytes(new File(data,"naomi.zip").toPath()));
        bios.delete();MoaiFlycastBios.prepare(game,data);
        assertArrayEquals(new byte[]{6,6},Files.readAllBytes(new File(data,"naomi.zip").toPath()));
    }
    @Test public void spanishPreferencePreservesRendererRegionAndGameSettings() throws Exception {
        String original="[config]\nDreamcast.Language = 1\nDreamcast.Region = 3\npvr.rend = 4\n\n[vtennis2]\nDreamcast.Region = 1\n";
        String updated=com.flycast.emulator.MoaiFlycastPreferences.preferSpanish(original);
        assertTrue(updated.contains("Dreamcast.Language = 4"));
        assertFalse(updated.contains("Dreamcast.Language = 1"));
        assertTrue(updated.contains("Dreamcast.Region = 3\npvr.rend = 4"));
        assertTrue(updated.contains("[vtennis2]\nDreamcast.Region = 1"));
        assertEquals(updated,com.flycast.emulator.MoaiFlycastPreferences.preferSpanish(updated));
        assertTrue(com.flycast.emulator.MoaiFlycastPreferences.preferSpanish("[config]\npvr.rend = 4\n[game]\nx = 2")
            .contains("Dreamcast.Language = 4\n[game]"));
        File home=Files.createTempDirectory("moai-language").toFile();
        com.flycast.emulator.MoaiFlycastPreferences.prepare(home);
        String saved=new String(Files.readAllBytes(new File(home,"emu.cfg").toPath()),java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(saved.contains("[config]\nDreamcast.Language = 4"));
    }
    @Test public void cleanNamesNeverChangeGameIdentityOrConfusePlatforms() {
        assertEquals("Virtua Tennis 2",MoaiGamePresentation.title("vtenis2c.zip"));
        assertEquals("NAOMI",MoaiGamePresentation.platform(new File("vtenis2c.zip"),"Local"));
        assertEquals("Dreamcast",MoaiGamePresentation.platform(new File("Virtua Striker 2 (Japan).chd"),"Local"));
        assertEquals("Atomiswave",MoaiGamePresentation.platform(new File("unknown.zip"),"Atomiswave"));
        assertEquals("Puzzle Quest",MoaiGamePresentation.title("Puzzle_Quest (Europe) [v1].chd"));
        assertEquals(-1,MoaiGamePresentation.artwork("Puzzle_Quest.chd"));
        assertEquals("Juego local",MoaiGamePresentation.platform(new File("unknown.zip"),"Local"));
    }
    @Test public void finalBurnCoverMappingKeepsUnknownTitles() {
        assertEquals(6,MoaiGamePresentation.fbArtwork("Wonder Boy","wboy.zip"));
        assertEquals(7,MoaiGamePresentation.fbArtwork("KOF 98","kof98.zip"));
        assertEquals(8,MoaiGamePresentation.fbArtwork("Out Run","outrun.zip"));
        assertEquals(9,MoaiGamePresentation.fbArtwork("Super Pinball Action","spbactn.zip"));
        assertEquals(-1,MoaiGamePresentation.fbArtwork("Wonder Boy in Monster Land","wbml.zip"));
        assertEquals("Puzzle Bobble",MoaiGamePresentation.fbTitle("Puzzle Bobble","pbobble.zip"));
    }
}
