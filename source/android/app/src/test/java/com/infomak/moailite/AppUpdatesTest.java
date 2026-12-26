package com.infomak.moailite;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=34)
public class AppUpdatesTest {
    private final byte[] payload="APK de prueba".getBytes(StandardCharsets.UTF_8);
    private JSONObject metadata()throws Exception{return new JSONObject().put("schemaVersion",1).put("applicationId","com.infomak.moailite").put("versionCode",40).put("versionName","0.1.39").put("minSdk",24).put("url",AppRelease.ROOT+"MOAI-Lite-Deluxe-v0.1.39.apk").put("sizeBytes",payload.length).put("sha256",AppUpdates.hex(MessageDigest.getInstance("SHA-256").digest(payload)));}
    interface Throwing {void run()throws Exception;}
    private void rejected(Throwing action)throws Exception{try{action.run();fail("Debe rechazar datos no válidos");}catch(IOException expected){}}
    private static void await(AppUpdates u)throws Exception{long end=System.nanoTime()+3_000_000_000L;while(u.busy()&&System.nanoTime()<end)Thread.sleep(5);assertFalse("Descarga bloqueada",u.busy());}
    private class Source implements AppUpdates.Transport{
        JSONObject json;byte[] bytes;boolean connected=true;int calls;
        Source(byte[] bytes)throws Exception{this.bytes=bytes;Context c=RuntimeEnvironment.getApplication();int installed=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;json=metadata().put("versionCode",installed+1);}
        public boolean online(){return connected;}
        public InputStream open(String url){calls++;return new ByteArrayInputStream(url.equals(AppRelease.CHANNEL)?json.toString().getBytes(StandardCharsets.UTF_8):bytes);}
    }
    @Test public void gamer111Updates110OnlyOnce() throws Exception {
        AppRelease release = new AppRelease(metadata()
            .put("versionCode",111).put("versionName","0.1.111")
            .put("url","https://github.com/Ferdinando789/MOAI-GAMER/releases/download/v0.1.111-arm32-test/MOAI-GAMER-v0.1.111-FULL.apk"));
        assertTrue(release.newerThan(110));
        assertFalse(release.newerThan(111));
        assertTrue(release.compatible());
    }
    @Test public void onlyNewStableVersionsFromOurPublicChannelAreAccepted()throws Exception{
        AppRelease r=new AppRelease(metadata());assertTrue(r.newerThan(39));assertFalse(r.newerThan(40));assertFalse(r.newerThan(41));
        rejected(()->new AppRelease(metadata().put("url","http://example.com/file.apk")));
        rejected(()->new AppRelease(metadata().put("url",AppRelease.ROOT+"../secret.apk")));
        rejected(()->new AppRelease(metadata().put("applicationId","another.app")));
        rejected(()->new AppRelease(metadata().put("sizeBytes",AppRelease.MAX_APK+1)));
        rejected(()->new AppRelease(metadata().put("versionName","0.1.39-beta")));
    }
    @Test public void downloadIsPublishedOnlyAfterIntegrityAndSignatureVerification()throws Exception{
        Source source=new Source(payload);AtomicInteger verified=new AtomicInteger();
        AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->{assertTrue(f.getName().endsWith(".part.apk"));AppUpdates.verifyBytes(f,r);verified.incrementAndGet();});
        try{u.check(true);await(u);assertNotNull(u.ready);assertArrayEquals(payload,Files.readAllBytes(u.apk().toPath()));assertEquals(1,verified.get());assertEquals(2,source.calls);}finally{u.closeForTests();}
    }
    @Test public void truncatedCorruptAndOversizedDownloadsNeverBecomeInstallable()throws Exception{
        for(byte[] data:new byte[][]{new byte[1],new byte[payload.length],new byte[payload.length+1]}){
            Source source=new Source(data);AtomicInteger verified=new AtomicInteger();AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->verified.incrementAndGet());
            try{u.check(true);await(u);assertNull(u.ready);assertFalse(u.apk().exists());assertEquals(0,verified.get());assertFalse(new File(u.directory(),"download.part.apk").exists());}finally{u.closeForTests();}
        }
    }
    @Test public void differentSignatureCannotLeaveReadyApk()throws Exception{
        Source source=new Source(payload);AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->{throw new IOException("Firma incorrecta");});
        try{u.check(true);await(u);assertNull(u.ready);assertFalse(u.apk().exists());assertFalse(new File(u.directory(),"download.part.apk").exists());}finally{u.closeForTests();}
    }
    @Test public void disabledAutomaticChecksDoNotDownloadButManualCheckWorks()throws Exception{
        Source source=new Source(payload);AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->{});
        try{u.automatic(false);u.check(false);assertEquals(0,source.calls);u.check(true);await(u);assertNotNull(u.ready);}finally{u.closeForTests();}
    }
    @Test public void sameVersionAndOfflineChecksDoNotDownload()throws Exception{
        Source source=new Source(payload);source.json.put("versionCode",1);AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->{});
        try{u.check(true);await(u);assertNull(u.ready);assertEquals(1,source.calls);source.connected=false;u.check(true);await(u);assertEquals(1,source.calls);}finally{u.closeForTests();}
    }
    @Test public void cachedApkIsRevalidatedAfterRestartAndCorruptionCanRecover()throws Exception{
        Source source=new Source(payload);Context c=RuntimeEnvironment.getApplication();AppUpdates first=new AppUpdates(c,source,(f,r)->{});
        first.check(true);await(first);assertNotNull(first.ready);first.closeForTests();
        AppUpdates next=new AppUpdates(c,source,(f,r)->{});
        try{next.check(false);await(next);assertNotNull(next.ready);assertEquals(2,source.calls);}finally{next.closeForTests();}
        Files.write(first.apk().toPath(),new byte[]{1});AppUpdates retry=new AppUpdates(c,source,(f,r)->{});
        try{retry.check(true);await(retry);assertNotNull(retry.ready);assertEquals(4,source.calls);}finally{retry.closeForTests();}
    }
    @Test public void newVersionCanPromptBeforeDownloadCompletes()throws Exception{
        java.util.concurrent.CountDownLatch downloading=new java.util.concurrent.CountDownLatch(1),release=new java.util.concurrent.CountDownLatch(1);
        Source source=new Source(payload){@Override public InputStream open(String url){
            if(!url.equals(AppRelease.CHANNEL)){downloading.countDown();try{if(!release.await(3,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("No se liberó la descarga");}catch(InterruptedException e){throw new AssertionError(e);}}
            return super.open(url);
        }};
        AppUpdates u=new AppUpdates(RuntimeEnvironment.getApplication(),source,(f,r)->{});
        try{u.checkStartup();assertTrue(downloading.await(2,java.util.concurrent.TimeUnit.SECONDS));
            assertNotNull(u.available);assertNull(u.ready);assertFalse(u.readyToInstall());assertTrue(u.claimPrompt());assertFalse(u.claimPrompt());
            assertEquals(0, u.downloadPercent());
            release.countDown();await(u);assertTrue(u.readyToInstall());assertFalse("No repetir el aviso al terminar de descargar",u.claimPrompt());
        }finally{release.countDown();u.closeForTests();}
    }
    @Test public void firstStartupBypassesSixHourCooldownButResumeDoesNot()throws Exception{
        Context c=RuntimeEnvironment.getApplication();Source source=new Source(payload);source.json.put("versionCode",1);
        c.getSharedPreferences("app_updates",0).edit().putLong("last_attempt",System.currentTimeMillis()).apply();
        AppUpdates u=new AppUpdates(c,source,(f,r)->{});
        try{u.check(false);assertEquals(0,source.calls);u.checkStartup();await(u);assertEquals(1,source.calls);
            u.checkStartup();await(u);assertEquals("No consultar por cada retorno a la pantalla",1,source.calls);
        }finally{u.closeForTests();}
        AppUpdates disabled=new AppUpdates(c,source,(f,r)->{});
        try{disabled.automatic(false);disabled.checkStartup();assertFalse(disabled.busy());assertEquals(1,source.calls);}finally{disabled.closeForTests();}
    }
    @Test public void startupFindsNewerReleaseEvenWhenOlderApkIsCached()throws Exception{
        Context c=RuntimeEnvironment.getApplication();Source source=new Source(payload);AppUpdates first=new AppUpdates(c,source,(f,r)->{});
        first.check(true);await(first);int oldCode=first.ready.code;first.closeForTests();
        source.json.put("versionCode",oldCode+1).put("versionName","0.1.40").put("url",AppRelease.ROOT+"MOAI-Lite-Deluxe-v0.1.40.apk");
        AppUpdates next=new AppUpdates(c,source,(f,r)->{});
        try{next.checkStartup();await(next);assertEquals(4,source.calls);assertEquals(oldCode+1,next.ready.code);assertEquals(next.ready.code,next.available.code);assertTrue(next.readyToInstall());
            next.available=new AppRelease(new JSONObject(source.json.toString()).put("versionCode",oldCode+2));
            assertFalse("No instalar un archivo anterior a la versión anunciada",next.readyToInstall());
        }finally{next.closeForTests();}
    }
    @Test public void noticesRespectLaterAndAutomaticSettingBeforeDownload()throws Exception{
        Context c=RuntimeEnvironment.getApplication();Source source=new Source(payload);AppUpdates u=new AppUpdates(c,source,(f,r)->{});
        try{u.available=new AppRelease(source.json);u.automatic(false);assertFalse(u.claimPrompt());u.automatic(true);u.later();assertFalse(u.claimPrompt());
            c.getSharedPreferences("app_updates",0).edit().putLong("later_until",0).apply();assertTrue(u.claimPrompt());assertFalse(u.claimPrompt());
        }finally{u.closeForTests();}
    }
    @Test public void foregroundMainScreenShowsNoticeBeforeApkIsReady()throws Exception{
        Context c=RuntimeEnvironment.getApplication();ActivationState.save(c);ScreenCalibration.save(c,0,0);
        Source source=new Source(payload);source.connected=false;
        AppUpdates u=new AppUpdates(c,source,(f,r)->{});
        java.lang.reflect.Field singleton=AppUpdates.class.getDeclaredField("instance");singleton.setAccessible(true);singleton.set(null,u);
        var controller=org.robolectric.Robolectric.buildActivity(MainActivity.class);
        org.robolectric.util.ReflectionHelpers.setField(controller.get(),"loadStarted",true);
        try{controller.setup();await(u);u.available=new AppRelease(source.json);
            Runnable notice=org.robolectric.util.ReflectionHelpers.getField(controller.get(),"updateReady");notice.run();
            android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(dialog);assertTrue(dialog.isShowing());assertNull(u.ready);
            assertTrue(org.robolectric.Shadows.shadowOf(dialog).getTitle().toString().contains("disponible"));
            assertTrue(org.robolectric.Shadows.shadowOf(dialog).getMessage().toString().contains("segundo plano"));
            controller.pause();assertFalse(dialog.isShowing());
            u.available=new AppRelease(new JSONObject(source.json.toString()).put("versionCode",u.available.code+1));notice.run();assertFalse(dialog.isShowing());
        }finally{controller.destroy();u.closeForTests();singleton.set(null,null);}
    }
    private PackageInfo pkg(int code,String name,String cert){PackageInfo p=new PackageInfo();p.packageName=name;p.versionCode=code;p.versionName="0.1.39";p.signatures=new Signature[]{new Signature(cert.getBytes(StandardCharsets.UTF_8))};return p;}
    @Test public void packageIdentityVersionAndInstalledSignerMustAllMatch()throws Exception{
        AppRelease r=new AppRelease(metadata());PackageInfo old=pkg(39,"com.infomak.moailite","original");
        AppUpdates.validatePackage(old,pkg(40,old.packageName,"original"),r,old.packageName);
        rejected(()->AppUpdates.validatePackage(old,pkg(40,"other.app","original"),r,old.packageName));
        rejected(()->AppUpdates.validatePackage(old,pkg(40,old.packageName,"different"),r,old.packageName));
        rejected(()->AppUpdates.validatePackage(old,pkg(39,old.packageName,"original"),r,old.packageName));
        rejected(()->AppUpdates.validatePackage(old,null,r,old.packageName));
    }
    @Test public void metadataResponsesHaveASmallBound()throws Exception{rejected(()->AppUpdates.readLimited(new ByteArrayInputStream(new byte[65537]),65536));}
}
