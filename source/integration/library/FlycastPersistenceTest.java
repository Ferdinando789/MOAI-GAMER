package com.infomak.moailite;
import com.flycast.emulator.MoaiFlycastRuntime;
import java.io.*;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class FlycastPersistenceTest {
    @Rule public TemporaryFolder tmp=new TemporaryFolder();
    @Test public void cacheSurvivesAppChangesAndRejectsDamage() throws Exception {
        File root=tmp.newFolder();
        File archive=new File("/tmp/moai-fast/native/flycast_core_arm32.apk");
        assertFalse(MoaiFlycastRuntime.present(root));
        MoaiFlycastRuntime.ensure(root, dest->Files.copy(archive.toPath(),dest.toPath()));
        assertTrue(MoaiFlycastRuntime.valid(root));
        MoaiFlycastRuntime.ensure(new File(root.getPath()), dest->fail("Second download"));
        File lib=new File(root,"flycast-vulkan-arm32-r1/libswappy.so");
        assertTrue(lib.setWritable(true));
        try(RandomAccessFile f=new RandomAccessFile(lib,"rw")) {f.writeByte(0);}
        assertFalse(MoaiFlycastRuntime.valid(root));
        try {
            MoaiFlycastRuntime.ensure(root,dest->Files.write(dest.toPath(),new byte[10]));
            fail("Accepted partial archive");
        } catch(IOException expected) {assertTrue(expected.getMessage().contains("incompleta"));}
        MoaiFlycastRuntime.ensure(root,dest->Files.copy(archive.toPath(),dest.toPath()));
        assertTrue(MoaiFlycastRuntime.valid(root));
        MoaiFlycastRuntime.remove(root);
        assertFalse(MoaiFlycastRuntime.present(root));
    }
}
