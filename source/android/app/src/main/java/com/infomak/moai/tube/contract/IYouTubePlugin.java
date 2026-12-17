package com.infomak.moai.tube.contract;
import android.content.Context;
import java.io.File;
import java.util.List;

/** Binary bridge to dariomadeira/moai_tube contract v1, including Kotlin's default method. */
public interface IYouTubePlugin {
    int contractVersion();
    String pluginVersion();
    void init(Context context, File directory);
    String home(List<String> fallback);
    String search(String query);
    String resolve(String videoId);
    String suggestions(String videoId);
    String channelFeed(List<String> ids, boolean filterShorts);
    String channelVideos(String channelId);
    void shutdown();
    final class DefaultImpls {
        public static int contractVersion(IYouTubePlugin instance) { return 1; }
    }
}
