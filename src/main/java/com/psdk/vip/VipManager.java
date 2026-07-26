package com.psdk.vip;

import com.psdk.PSDK;
import com.psdk.vip.integrations.LuckPermsHook;
import com.psdk.vip.util.VipAnnouncementPublisher;

public class VipManager {

    private final LuckPermsHook luckPermsHook;
    private final VipAnnouncementPublisher announcementPublisher;

    public VipManager(PSDK plugin) {
        this.luckPermsHook = new LuckPermsHook(plugin);
        this.announcementPublisher = new VipAnnouncementPublisher(plugin);
    }

    public LuckPermsHook getLuckPermsHook() { return luckPermsHook; }
    public boolean publishAnnouncement(String player, String category, String rank, String prefix, String suffix, String duration) {
        return announcementPublisher.publish(player, category, rank, prefix, suffix, duration);
    }

    public void shutdown() {
        announcementPublisher.close();
    }
}
