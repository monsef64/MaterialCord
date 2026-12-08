package com.monsef64.materialcord;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.Log;

import java.util.Hashtable;
import java.util.Vector;

import cc.nnproject.json.JSONObject;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.FutureTarget;

import com.monsef64.materialcord.core.model.Channel;
import com.monsef64.materialcord.core.model.DMChannel;
import com.monsef64.materialcord.core.model.Embed;
import com.monsef64.materialcord.core.model.Guild;
import com.monsef64.materialcord.core.model.Message;

public class Notifications {
    private static final String TAG = "Notifications";
    private static final int MAX_TEXT_LENGTH = 120;

    public static Context context;
    private static final Hashtable<Long, Integer> messageCounts = new Hashtable<>();
    private static volatile long openChannelId;

    public static void setOpenChannel(long channelId) {
        openChannelId = channelId;
    }

    public static void clearOpenChannel(long channelId) {
        if (openChannelId == channelId) openChannelId = 0;
    }

    public static synchronized void onMessageCreate(Account account, JSONObject data,
        boolean mentioned) {

        if (!Settings.notifications || context == null) {
            Log.d(TAG, "Notifications disabled or context missing, skipping");
            return;
        }

        try {
            JSONObject author = data.getObject("author", null);
            if (author == null) return;

            String authorId = author.getString("id", null);
            if (authorId == null || Long.parseLong(authorId) == account.getUserID()) return;

            long channelId = Long.parseLong(data.getString("channel_id"));

            // Don't notify about messages that are already being read
            if (channelId == openChannelId) {
                Log.d(TAG, "Channel " + channelId + " is open, not notifying");
                return;
            }

            String guildIdString = data.getString("guild_id", null);
            boolean isDM = (guildIdString == null);

            if (!shouldNotify(isDM, mentioned)) {
                Log.d(TAG, "Notification settings suppress message in channel " + channelId);
                return;
            }

            long guildId = isDM ? 0 : Long.parseLong(guildIdString);
            Message message = new Message(data);

            Log.d(TAG, "Posting notification for channel " + channelId + " (DM=" + isDM +
                ", mentioned=" + mentioned + ")");
            send(account, message, guildId, isDM, channelId);
        }
        catch (Exception e) {
            Log.e(TAG, "Failed to handle incoming message notification", e);
        }
    }

    private static boolean shouldNotify(boolean isDM, boolean mentioned) {
        if (Settings.notifyAllMessages) return true;
        if (isDM) return Settings.notifyDirectMessages;
        return mentioned && Settings.notifyMentions;
    }

    private static void send(Account account, Message message, long guildId, boolean isDM,
        long channelId) {
        String authorName = (message.author != null) ?
            message.author.name : "(unknown)";

        int avatarSize = Settings.clientConfig.getAvatarDownloadSize();

        String authorAvatar = (message.author != null) ?
            message.author.getAvatarUrl(account.getCdnUrl(), avatarSize) : null;

        String content = getMessageText(context, message);

        DMChannel dm = isDM ? getDMChannel(account, channelId) : null;
        boolean isGroupDM = dm != null && dm.isGroup;

        String icon = null;
        String location;
        String channelName;
        String title;
        String text;
        String ticker;

        if (isDM) {
            int dmIconSize = Settings.clientConfig.getDmIconDownloadSize();

            if (isGroupDM) {
                String name = dm.getNameForNotification();
                icon = dm.getIconUrl(account.getCdnUrl(), dmIconSize);
                location = name;
                channelName = name;
                title = name;
                text = authorName + ": " + content;
                ticker =
                    context.getString(R.string.notification_guild, authorName, location, content);
            }
            else {
                icon = (dm != null) ?
                    dm.getIconUrl(account.getCdnUrl(), dmIconSize) : authorAvatar;

                channelName = title = (dm != null) ?
                    dm.getNameForNotification() : ("@" + authorName);

                text = content;
                ticker = context.getString(R.string.notification_dm, authorName, content);
            }
        }
        else {
            String guildName = null;
            try {
                int guildIconSize = Settings.clientConfig.getGuildIconDownloadSize();

                Guild guild = account.getGuild(guildId);
                guildName = guild.name;
                icon = guild.getIconUrl(account.getCdnUrl(), guildIconSize);
            }
            catch (Exception e) {
                Log.w(TAG, "Failed to resolve guild " + guildId + " for notification", e);
                guildName = context.getString(R.string.unknown);
            }

            Channel channel = account.channelCache.getChannelByID(guildId, channelId);
            channelName = channel.getNameForNotification();

            location = guildName + " " + channelName;
            title = location;
            text = authorName + ": " + content;
            ticker = context.getString(R.string.notification_guild, authorName, location, content);
        }

        long when = (message.id >> 22) + DiscordUtil.DISCORD_EPOCH;
        int id = getNotificationId(channelId);
        int count = addMessageCount(channelId);

        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("fromNotification", true);
        intent.putExtra("guildId", guildId);
        intent.putExtra("channelId", channelId);
        intent.putExtra("channelName", channelName);
        intent.putExtra("messageId", message.id);

        PendingIntent pendingIntent =
            PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_CANCEL_CURRENT);

        Notification notification =
            buildNotification(context, icon, ticker, when, title, text, pendingIntent, count,
                Long.toString(channelId));

        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notifChannel =
                new NotificationChannel(Long.toString(channelId), channelName,
                    NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(notifChannel);
        }

        manager.notify(id, notification);
    }

    private static Notification buildNotification(Context context, String icon, String ticker,
        long when, String title, String text, PendingIntent pendingIntent, int count,
        String notifChannelId) {
        int defaults = 0;
        if (Settings.notificationSound) defaults |= Notification.DEFAULT_SOUND;
        if (Settings.notificationVibrate) defaults |= Notification.DEFAULT_VIBRATE;

        try {
            final Notification.Builder builder =
                new Notification.Builder(context).setSmallIcon(R.drawable.ic_stat_discofi)
                    .setTicker(ticker).setWhen(when).setContentTitle(title).setContentText(text)
                    .setContentIntent(pendingIntent).setAutoCancel(true).setDefaults(defaults);

            if (count > 1) builder.setNumber(count);

            if (icon != null) {
                int width = context.getResources()
                    .getDimensionPixelSize(android.R.dimen.notification_large_icon_width);
                int height = context.getResources()
                    .getDimensionPixelSize(android.R.dimen.notification_large_icon_height);
                FutureTarget<Bitmap> target =
                    Glide.with(context).load(icon).asBitmap().into(width, height);
                builder.setLargeIcon(target.get());
                Glide.clear(target);
            }

            // Required on Android 8.0 and later
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setChannelId(notifChannelId);
            }

            return builder.getNotification();
        }
        catch (Exception e) {
            Log.e(TAG, "Failed to build notification for channel " + notifChannelId, e);
        }

        return null;
    }

    private static String getMessageText(Context context, Message message) {
        String content = message.content == null ? "" : message.content.trim();
        content = content.replace('\n', ' ').replace('\r', ' ');
        StringBuffer attachments = new StringBuffer();

        if (message.attachments != null && message.attachments.size() > 0) {
            int attachmentsSize = message.attachments.size();
            attachments.append(context.getString(
                attachmentsSize == 1 ? R.string.notification_attachments_single
                    : R.string.notification_attachments_multiple, new Integer(attachmentsSize)));
        }

        if (attachments.length() > 0) {
            if (content.length() > 0) content += " ";
            content += attachments.toString();
        }

        if (content == null || content.length() == 0) {
            content = context.getString(R.string.no_content);
        }

        return truncate(content);
    }

    private static String truncate(String text) {
        if (text.length() <= MAX_TEXT_LENGTH) return text;

        int end = MAX_TEXT_LENGTH;
        char last = text.charAt(end - 1);

        // Don't split a surrogate pair (emoji)
        if (last >= 0xD800 && last <= 0xDBFF) end--;

        return text.substring(0, end) + "...";
    }

    private static DMChannel getDMChannel(Account account, long channelId) {
        if (!account.dmChannelsAvailable()) return null;

        try {
            Vector dmChannels = account.getDmChannels(false);

            for (int i = 0; i < dmChannels.size(); i++) {
                DMChannel dm = (DMChannel) dmChannels.elementAt(i);
                if (dm.id == channelId) return dm;
            }
        }
        catch (Exception e) {
            Log.w(TAG, "Failed to resolve DM channel " + channelId + " for notification", e);
        }
        return null;
    }

    private static int getNotificationId(long channelId) {
        int id = (int) (channelId ^ (channelId >>> 32)) & 0x7fffffff;
        return id == 0 ? 1 : id;
    }

    private static int addMessageCount(long channelId) {
        Long key = new Long(channelId);
        Integer oldCount = messageCounts.get(key);
        int result = (oldCount == null ? 0 : oldCount.intValue()) + 1;
        messageCounts.put(key, new Integer(result));
        return result;
    }

    /**
     * Remove the notification for a channel, e.g. when it was opened.
     */
    public static synchronized void clear(long channelId) {
        Log.d(TAG, "Clearing notification for channel " + channelId);
        messageCounts.remove(new Long(channelId));

        if (context == null) return;

        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancel(getNotificationId(channelId));
    }

    /**
     * Remove all notifications, e.g. when logging out.
     */
    public static synchronized void clearAll() {
        Log.d(TAG, "Clearing all notifications");
        messageCounts.clear();
        openChannelId = 0;

        if (context == null) return;

        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancelAll();
    }
}
