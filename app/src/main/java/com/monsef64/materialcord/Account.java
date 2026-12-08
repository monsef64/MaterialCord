package com.monsef64.materialcord;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.util.Hashtable;
import java.util.Vector;

import cc.nnproject.json.AbstractJSON;
import cc.nnproject.json.JSON;
import cc.nnproject.json.JSONArray;
import cc.nnproject.json.JSONException;
import cc.nnproject.json.JSONObject;
import fi.gtrxac.bluewap.http.HTTP;
import fi.gtrxac.bluewap.http.StandardHTTP;
import com.monsef64.materialcord.core.model.Channel;
import com.monsef64.materialcord.core.model.DMChannel;
import com.monsef64.materialcord.core.model.Guild;
import com.monsef64.materialcord.core.model.GuildMember;
import com.monsef64.materialcord.core.model.Message;
import com.monsef64.materialcord.core.model.Role;
import util.Base64;

/**
 * Created by gtrx on 29.8.2026.
 */

public class Account {
    private static final String TAG = "Account";
    public static final String DEFAULT_CDN_PROXY_URL = "http://cdn.gtrxac.fi";
    public final ChannelCache channelCache = new ChannelCache();
    public final GuildMemberCache guildMemberCache = new GuildMemberCache(this);
    public final UnreadManager unreadManager = new UnreadManager(this);
    private final Vector<Guild> guildsUnsorted = new Vector();
    private final Vector<Guild> guilds = new Vector();
    private final Vector<DMChannel> dmChannels = new Vector();
    private final Vector<Message> inbox = new Vector();
    public String token;
    public String username;
    public long userId;
    public boolean useProxy;
    public boolean useGateway = true;
    public String apiUrl;
    public String gatewayUrl;
    public String cdnUrl;
    public String email;
    public String password;
    public GatewayThread gateway;
    public Vector<Long> subscribedGuilds;

    public Account() {
        cdnUrl = DEFAULT_CDN_PROXY_URL;
    }

    public Account(JSONArray data) {
        this();
        token = data.getString(0);
        username = data.getString(1, "");
        useProxy = data.getBoolean(2);
        useGateway = data.getBoolean(3);
        apiUrl = data.getString(4, "");
        gatewayUrl = data.getString(5, "");
        cdnUrl = data.getString(6, "");
        email = data.getString(9, "");
        password = data.getString(10, "");

        if (cdnUrl == null || cdnUrl.trim().length() == 0) {
            cdnUrl = DEFAULT_CDN_PROXY_URL;
        }

        JSONArray guildsJson = data.getArray(7, new JSONArray());

        for (int i = 0; i < guildsJson.size(); i++) {
            JSONArray guildData = guildsJson.getArray(i);
            guilds.add(new Guild(guildData));
        }

        JSONArray dmChannelsJson = data.getArray(8, new JSONArray());

        for (int i = 0; i < dmChannelsJson.size(); i++) {
            JSONArray dmChannelData = dmChannelsJson.getArray(i);
            dmChannels.add(new DMChannel(dmChannelData));
        }

        channelCache.fromJSON(data.getArray(11, new JSONArray()));
        unreadManager.fromJSON(data.getArray(12, new JSONArray()));

        Log.d(TAG, "Loaded saved account with " + guilds.size() + " guilds and " +
            dmChannels.size() + " DM channels");
    }

    public JSONArray toJSON() {
        JSONArray result = new JSONArray();
        result.add(token);
        result.add(username);
        result.add(useProxy);
        result.add(useGateway);
        result.add(apiUrl);
        result.add(gatewayUrl);
        result.add(cdnUrl);

        JSONArray guildsJson = new JSONArray();

        for (int i = 0; i < guilds.size(); i++) {
            Guild g = guilds.elementAt(i);
            guildsJson.add(g.toJSON());
        }

        result.add(guildsJson);

        JSONArray dmChannelsJson = new JSONArray();

        for (int i = 0; i < dmChannels.size(); i++) {
            DMChannel d = dmChannels.elementAt(i);
            dmChannelsJson.add(d.toJSON());
        }

        result.add(dmChannelsJson);

        result.add(email);
        result.add(password);

        result.add(channelCache.toJSON());
        result.add(unreadManager.toJSON());

        return result;
    }

    public String getDisplayTitle() throws DiscordException {
        if (username != null) return username;
        return Long.toString(getUserID());
    }

    public long getUserID() throws DiscordException {
        return DiscordUtil.getUserIDFromToken(token);
    }

    public String getApiUrl() {
        return useProxy ? apiUrl : "https://discord.com";
    }

    public String getCdnUrl() {
        return Settings.useDirectCdn ? "https://cdn.discordapp.com" : cdnUrl;
    }

    public String getCdnDownloadUrl(String url) {
        return rewriteCdnUrl(url, getCdnUrl());
    }

    public String getCdnAssetUrl(String url) {
        if (url == null) return null;

        // Discord's CDN/proxy may return an HTTP URL. This app targets API 28,
        // where Android blocks cleartext by default, so upgrade known media
        // hosts to TLS before asking Glide to load them.
        String[] hosts = {"http://cdn.discordapp.com", "http://media.discordapp.net"};
        for (int i = 0; i < hosts.length; i++) {
            if (url.startsWith(hosts[i])) {
                return "https://" + url.substring(hosts[i].length());
            }
        }

        // The legacy image proxy is HTTP-only. Route its normal Discord CDN
        // paths to the official TLS CDN instead of attempting blocked cleartext
        // requests or assuming the proxy offers HTTPS.
        String legacyProxy = "http://cdn.gtrxac.fi";
        if (url.startsWith(legacyProxy)) {
            return "https://cdn.discordapp.com" + url.substring(legacyProxy.length());
        }
        return url;
    }

    private String rewriteCdnUrl(String url, String newBase) {
        if (url == null) return null;

        String[] hosts = {"https://media.discordapp.net", "http://media.discordapp.net",
            "https://cdn.discordapp.com", "http://cdn.discordapp.com",};

        for (int i = 0; i < hosts.length; i++) {
            if (url.startsWith(hosts[i])) {
                return newBase + url.substring(hosts[i].length());
            }
        }
        return url;
    }

    public HTTP createApiRequest(String method, String route) throws Exception {
        HTTP result = HTTP.createRequest(method, getApiUrl() + "/api/v9" + route);
        if (token != null && token.length() > 0) {
            result.setHeader("Authorization", token);
        }
        byte[] propsBytes = SuperProperties.get().build().getBytes();
        result.setHeader("X-Super-Properties", Base64.encodeToString(propsBytes, false));
        result.setHeader("X-Discord-Locale", "en-US");
        return result;
    }

    public String getApiErrorMessage(int responseCode, String responseText) {
        try {
            JSONObject json = JSON.getObject(responseText);
            return json.getString("message");
        }
        catch (JSONException e) {
            Log.w(TAG, "Could not parse API error response for HTTP " + responseCode, e);
        }

        return "HTTP error " + responseCode;
    }

    public boolean guildsAvailable() {
        return guilds.size() != 0;
    }

    public boolean dmChannelsAvailable() {
        return dmChannels.size() != 0;
    }

    public boolean inboxAvailable() {
        return inbox.size() != 0;
    }

    /**
     * Perform an authenticated GET request and parse the response as JSON.
     */
    public AbstractJSON fetchJSON(String route, Hashtable<String, String> headers)
        throws DiscordException {
        int responseCode;
        String responseText;

        Log.d(TAG, "GET " + route);

        try {
            HTTP h = createApiRequest("GET", route);
            if (headers != null) h.setHeader(headers);
            responseCode = h.getResponseCode();
            responseText = h.getResponseString();
        }
        catch (Exception e) {
            Log.e(TAG, "GET " + route + " failed", e);
            throw new DiscordException(e);
        }

        Log.d(TAG, "GET " + route + " -> HTTP " + responseCode);
        return handleJSONResponse(responseCode, responseText);
    }

    public AbstractJSON fetchJSON(String route) throws DiscordException {
        return fetchJSON(route, null);
    }

    /**
     * Perform an authenticated POST request with a JSON body and parse the response as JSON.
     */
    public AbstractJSON postJSON(String route, JSONObject body, Hashtable<String, String> headers)
        throws DiscordException {
        int responseCode;
        String responseText;

        Log.d(TAG, "POST " + route);

        try {
            HTTP h = createApiRequest("POST", route);
            if (headers != null) h.setHeader(headers);
            h.setData(body.build());
            responseCode = h.getResponseCode();
            responseText = h.getResponseString();
        }
        catch (Exception e) {
            Log.e(TAG, "POST " + route + " failed", e);
            throw new DiscordException(e);
        }

        Log.d(TAG, "POST " + route + " -> HTTP " + responseCode);
        return handleJSONResponse(responseCode, responseText);
    }

    public AbstractJSON postJSON(String route, JSONObject body) throws DiscordException {
        return postJSON(route, body, null);
    }

    /**
     * Throw exception if API response is an error, otherwise do nothing
     */
    public void checkApiResponse(int responseCode, String responseText) throws DiscordException {
        if (responseText == null) responseText = "";

        if (responseCode == 400 && responseText.indexOf("captcha") != -1) {
            throw new DiscordException("A CAPTCHA was received");
        }
        if (responseCode < 200 || responseCode >= 300) {
            throw new DiscordException(getApiErrorMessage(responseCode, responseText));
        }
    }

    private AbstractJSON handleJSONResponse(int responseCode, String responseText)
        throws DiscordException {
        checkApiResponse(responseCode, responseText);

        try {
            return JSON.get(responseText);
        }
        catch (JSONException e) {
            Log.e(TAG, "Failed to parse API response (HTTP " + responseCode + ")", e);
            throw e;
        }
    }

    /**
     * Get user's guild (server) list. Returns vector of Guilds.
     * As the list is sorted by user-defined order, this makes up to two HTTP requests; the
     * second one is for the user's settings.
     */
    public Vector getGuilds(boolean refresh) throws DiscordException {
        if (!refresh && guildsAvailable()) {
            Log.d(TAG, "Using cached guild list (" + guilds.size() + " guilds)");
            return guilds;
        }

        if (refresh || guildsUnsorted.size() == 0) {
            JSONArray guildsJson = (JSONArray) fetchJSON("/users/@me/guilds");
            guildsUnsorted.setSize(0);

            for (int i = 0; i < guildsJson.size(); i++) {
                JSONObject guildJson = guildsJson.getObject(i);
                guildsUnsorted.addElement(new Guild(guildJson));
            }
            Log.d(TAG, "Fetched " + guildsUnsorted.size() + " guilds");
        }

        // fetch user's guild folders which we can use to sort guilds by
        // user-defined order like in official clients
        JSONObject userSettings = (JSONObject) fetchJSON("/users/@me/settings");
        JSONArray guildFolders = userSettings.getArray("guild_folders");

        guilds.setSize(0);

        for (int i = 0; i < guildFolders.size(); i++) {
            JSONArray guildIds = guildFolders.getObject(i).getArray("guild_ids");

            for (int j = 0; j < guildIds.size(); j++) {
                long guildId = Long.parseLong(guildIds.getString(j));

                for (int k = 0; k < guildsUnsorted.size(); k++) {
                    Guild guild = (Guild) guildsUnsorted.elementAt(k);

                    if (guild.id == guildId) {
                        guilds.addElement(guild);
                        guildsUnsorted.removeElementAt(k);
                        break;
                    }
                }
            }
        }

        // If the user doesn't have guild folders, some or all of the guilds may have been
        // missed by the above sort, so add them at the end of the list
        for (int i = 0; i < guildsUnsorted.size(); i++) {
            guilds.addElement(guildsUnsorted.elementAt(i));
        }
        guildsUnsorted.setSize(0);

        Log.d(TAG, "Sorted guild list contains " + guilds.size() + " guilds");
        return guilds;
    }

    public Vector getDmChannels(boolean refresh) throws DiscordException {
        if (!refresh && dmChannelsAvailable()) {
            Log.d(TAG, "Using cached DM list (" + dmChannels.size() + " channels)");
            return dmChannels;
        }

        JSONArray dmChannelsJson = (JSONArray) fetchJSON("/users/@me/channels");
        Vector dmChannelsUnsorted = new Vector();

        for (int i = 0; i < dmChannelsJson.size(); i++) {
            JSONObject dmChannelJson = dmChannelsJson.getObject(i);
            dmChannelsUnsorted.addElement(new DMChannel(dmChannelJson));
        }

        dmChannels.setSize(0);
        sortDMChannels(dmChannelsUnsorted);

        Log.d(TAG, "Fetched " + dmChannels.size() + " DM channels");
        return dmChannels;
    }

    private void sortDMChannels(Vector dmChannelsUnsorted) {
        while (dmChannelsUnsorted.size() > 0) {
            int highestIndex = 0;
            DMChannel highest = (DMChannel) dmChannelsUnsorted.elementAt(0);

            for (int i = 1; i < dmChannelsUnsorted.size(); i++) {
                DMChannel ch = (DMChannel) dmChannelsUnsorted.elementAt(i);

                if (ch.lastMessageID > highest.lastMessageID) {
                    highest = ch;
                    highestIndex = i;
                }
            }

            dmChannels.addElement(highest);
            dmChannelsUnsorted.removeElementAt(highestIndex);
        }
    }

    public Vector getInbox(boolean refresh) throws DiscordException {
        if (!refresh && inboxAvailable()) {
            Log.d(TAG, "Using cached inbox (" + inbox.size() + " messages)");
            return inbox;
        }

        Object response = fetchJSON("/users/@me/mentions?limit=25&roles=true&everyone=true");
        if (!(response instanceof JSONArray)) {
            throw new DiscordException("The inbox response was not a message list");
        }
        JSONArray inboxJson = (JSONArray) response;

        inbox.setSize(0);

        for (int i = 0; i < inboxJson.size(); i++) {
            try {
                JSONObject mentionJson = inboxJson.getObject(i);
                inbox.addElement(new Message(mentionJson));
            }
            catch (Exception e) {
                Log.w(TAG, "Skipping malformed inbox message at index " + i, e);
            }
        }

        Log.d(TAG, "Fetched " + inbox.size() + " inbox messages");
        return inbox;
    }

    public Guild getGuild(long guildId) throws DiscordException {
        if (guildsAvailable()) {
            for (int i = 0; i < guilds.size(); i++) {
                Guild guild = guilds.elementAt(i);
                if (guild.id == guildId) return guild;
            }
        }
        return null;
    }

    /**
     * Get a guild's channels grouped into sorted categories.
     * Returns a Vector of ChannelCategory.
     */
    public Vector getGuildChannels(long guildId) throws DiscordException {
        JSONArray channelsJson = (JSONArray) fetchJSON("/guilds/" + guildId + "/channels");
        Vector categories = Channel.parseChannels(channelsJson);
        Log.d(TAG, "Parsed " + channelsJson.size() + " channels into " + categories.size() +
            " categories for guild " + guildId);
        return categories;
    }

    /**
     * Get a guild's roles. Returns a Vector of Role.
     */
    /** Return active threads whose parent is the requested text or forum channel. */
    public Vector getActiveThreads(long guildId, long parentChannelId) throws DiscordException {
        JSONObject response =
            (JSONObject) fetchJSON("/guilds/" + guildId + "/threads/active");
        JSONArray threadArray = response.getArray("threads", new JSONArray());
        Vector result = new Vector();
        String expectedParent = Long.toString(parentChannelId);
        for (int i = 0; i < threadArray.size(); i++) {
            try {
                JSONObject threadJson = threadArray.getObject(i);
                if (!expectedParent.equals(threadJson.getString("parent_id", null))) continue;
                result.addElement(new Channel(threadJson));
            }
            catch (Exception e) {
                Log.w(TAG, "Skipping malformed active thread", e);
            }
        }
        return result;
    }

    /** Create a public thread, or a forum post with its initial message. */
    public Channel createThread(long parentChannelId, String name, String content,
        boolean forumPost) throws DiscordException {
        JSONObject body = new JSONObject();
        body.put("name", name);
        body.put("auto_archive_duration", 1440);
        if (!forumPost) body.put("type", Channel.TYPE_GUILD_PUBLIC_THREAD);
        if (forumPost) {
            JSONObject message = new JSONObject();
            message.put("content", content == null ? "" : content);
            body.put("message", message);
        }

        JSONObject response = (JSONObject) postJSON("/channels/" + parentChannelId + "/threads",
            body);
        JSONObject thread = response.getObject("channel",
            response.getObject("thread", response));
        return new Channel(thread);
    }

    public Vector getGuildMembers(long guildId) throws DiscordException {
        Vector roles = getGuildRoles(guildId);
        Vector result = new Vector();
        String after = "0";
        while (true) {
            JSONArray page = (JSONArray) fetchJSON("/guilds/" + guildId +
                "/members?limit=1000&after=" + after);
            for (int i = 0; i < page.size(); i++) {
                JSONObject memberJson = page.getObject(i);
                GuildMember member = new GuildMember(memberJson, roles);
                result.addElement(member);
                after = Long.toString(member.id);
            }
            if (page.size() < 1000) break;
        }
        return result;
    }

    public Vector getGroupDMRecipients(long channelId) throws DiscordException {
        JSONObject channel = (JSONObject) fetchJSON("/channels/" + channelId);
        JSONArray recipients = channel.getArray("recipients", new JSONArray());
        Vector result = new Vector();
        for (int i = 0; i < recipients.size(); i++) {
            result.addElement(new com.monsef64.materialcord.core.model.User(recipients.getObject(i)));
        }
        return result;
    }

    public JSONObject getPublicUserProfile(long userId) throws DiscordException {
        return (JSONObject) fetchJSON("/users/" + userId + "/profile");
    }

    public void setCustomStatus(String text) throws DiscordException {
        try {
            JSONObject status = new JSONObject();
            status.put("text", text == null ? "" : text);
            JSONObject body = new JSONObject();
            body.put("custom_status", status);
            HTTP request = createApiRequest("PATCH", "/users/@me/settings");
            request.setData(body.build());
            int responseCode = request.getResponseCode();
            String responseText = request.getResponseString();
            checkApiResponse(responseCode, responseText);
        }
        catch (Exception e) {
            if (e instanceof DiscordException) throw (DiscordException) e;
            throw new DiscordException(e);
        }
    }

    public Vector getGuildRoles(long guildId) throws DiscordException {
        JSONArray rolesJson = (JSONArray) fetchJSON("/guilds/" + guildId + "/roles");
        return Role.parseRoles(rolesJson);
    }

    /**
     * Fetch guild-specific information of a user. Returns a GuildMember.
     */
    public GuildMember getGuildMember(long userId, long guildId, Vector guildRoles)
        throws DiscordException {
        JSONObject guildMemberJson =
            (JSONObject) fetchJSON("/guilds/" + guildId + "/members/" + userId);
        return new GuildMember(guildMemberJson, guildRoles);
    }

    public GuildMember getGuildMember(long userId, Guild guild) throws DiscordException {
        Vector roles = guild.roles;
        if (roles == null) {
            roles = getGuildRoles(guild.id);
        }
        return getGuildMember(userId, guild.id, roles);
    }

    public GuildMember getMyGuildMember(long guildId, Vector guildRoles) throws DiscordException {
        JSONObject guildMemberJson =
            (JSONObject) fetchJSON("/users/@me/guilds/" + guildId + "/member");
        return new GuildMember(guildMemberJson, guildRoles);
    }

    public GuildMember getMyGuildMember(Guild guild) throws DiscordException {
        Vector roles = guild.roles;
        if (roles == null) {
            roles = getGuildRoles(guild.id);
        }
        return getMyGuildMember(guild.id, roles);
    }

    /**
     * Fetch messages from a channel. The returned Vector is ordered oldest
     * first, regardless of the order the API returned them in.
     */
    public Vector getMessages(long channelId, long before, long after, long around, int limit)
        throws DiscordException {
        StringBuffer url =
            new StringBuffer("/channels/").append(channelId).append("/messages?limit=")
                .append(limit);

        if (useProxy) url.append("&droidcord=1");
        if (before != 0) {
            url.append("&before=").append(before);
        }
        else if (after != 0) {
            url.append("&after=").append(after);
        }
        else if (around != 0) {
            url.append("&around=").append(around);
        }

        JSONArray messagesJson = (JSONArray) fetchJSON(url.toString());
        Vector result = new Vector();

        // The API returns messages newest first; insert at the front to get
        // oldest-first order (works for both initial load and prepending).
        for (int i = 0; i < messagesJson.size(); i++) {
            result.insertElementAt(new Message(messagesJson.getObject(i)), 0);
        }

        Log.d(TAG, "Loaded " + result.size() + " messages from channel " + channelId +
            " (before=" + before + ", after=" + after + ", around=" + around + ")");
        return result;
    }

    /**
     * Send a message to a channel. Returns the created message.
     */
    public Message sendMessage(long channelId, String content, Message recipientMessage,
        boolean mention) throws DiscordException {
        JSONObject body = new JSONObject();
        body.put("content", content);
        body.put("flags", 0);
        body.put("mobile_network_type", "unknown");
        body.put("tts", false);

        // Reply
        if (recipientMessage != null) {
            JSONObject ref = new JSONObject();

            ref.put("message_id", Long.toString(recipientMessage.id));
            body.put("message_reference", ref);

            if (!mention) {
                JSONObject ping = new JSONObject();
                ping.put("replied_user", false);
                body.put("allowed_mentions", ping);
            }
        }

        Log.d(TAG, "Sending message to channel " + channelId + " (" + content.length() +
            " chars, reply=" + (recipientMessage != null) + ", mention=" + mention + ")");

        JSONObject created = (JSONObject) postJSON("/channels/" + channelId + "/messages", body);
        Log.d(TAG, "Message sent, ID " + created.getString("id", "?"));
        return new Message(created);
    }

    /** Add or remove the current user's reaction on a message. */
    public void setReaction(Message message, String emoji, boolean add) throws DiscordException {
        try {
            String encodedEmoji = URLEncoder.encode(emoji, "UTF-8").replace("+", "%20");
            String route = "/channels/" + message.channelId + "/messages/" + message.id +
                "/reactions/" + encodedEmoji + "/@me";
            HTTP request = createApiRequest(add ? "PUT" : "DELETE", route);
            int responseCode = request.getResponseCode();
            String responseText = request.getResponseString();
            checkApiResponse(responseCode, responseText);
        }
        catch (Exception e) {
            if (e == StandardHTTP.requestMethodException) {
                Vector tips = new Vector();
                tips.addElement("use a different connection mode");
                throw new DiscordException("Reactions are not supported",
                    "Your connection does not support this HTTP method", tips);
            }
            if (e instanceof DiscordException) throw (DiscordException) e;
            throw new DiscordException(e);
        }
    }

    public Vector getPinnedMessages(long channelId) throws DiscordException {
        JSONArray response = (JSONArray) fetchJSON("/channels/" + channelId + "/pins");
        Vector result = new Vector();
        for (int i = 0; i < response.size(); i++) {
            try {
                result.addElement(new Message(response.getObject(i)));
            }
            catch (Exception e) {
                Log.w(TAG, "Skipping malformed pinned message", e);
            }
        }
        return result;
    }

    public void setPinned(Message message, boolean pinned) throws DiscordException {
        String route = "/channels/" + message.channelId + "/pins/" + message.id;
        try {
            HTTP request = createApiRequest(pinned ? "PUT" : "DELETE", route);
            int responseCode = request.getResponseCode();
            String responseText = request.getResponseString();
            checkApiResponse(responseCode, responseText);
        }
        catch (Exception e) {
            if (e == StandardHTTP.requestMethodException) {
                Vector tips = new Vector();
                tips.addElement("use a different connection mode");
                throw new DiscordException("Pinning messages is not supported",
                    "Your connection does not support this HTTP method", tips);
            }
            if (e instanceof DiscordException) throw (DiscordException) e;
            throw new DiscordException(e);
        }
    }

    /** Send one file as a Discord multipart message attachment. */
    public Message sendAttachment(long channelId, String content, String filename, byte[] bytes)
        throws DiscordException {
        try {
            String safeFilename = filename == null ? "attachment" : filename;
            safeFilename = safeFilename.replace("\"", "_").replace("\r", "_")
                .replace("\n", "_");
            String boundary = "MaterialCord-" + System.currentTimeMillis();

            JSONObject body = new JSONObject();
            body.put("content", content == null ? "" : content);
            body.put("flags", 0);
            body.put("mobile_network_type", "unknown");
            body.put("tts", false);
            JSONArray uploadInfo = new JSONArray();
            JSONObject fileInfo = new JSONObject();
            fileInfo.put("id", 0);
            fileInfo.put("filename", safeFilename);
            uploadInfo.add(fileInfo);
            body.put("attachments", uploadInfo);

            ByteArrayOutputStream multipart = new ByteArrayOutputStream();
            writeUtf8(multipart, "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"payload_json\"\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n\r\n" + body.build() +
                "\r\n--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"files[0]\"; filename=\"" +
                safeFilename + "\"\r\n" +
                "Content-Type: application/octet-stream\r\n\r\n");
            multipart.write(bytes);
            writeUtf8(multipart, "\r\n--" + boundary + "--\r\n");

            HTTP request = createApiRequest("POST", "/channels/" + channelId + "/messages");
            request.setHeader("Content-Type", "multipart/form-data; boundary=" + boundary);
            request.setData(multipart.toByteArray());
            int responseCode = request.getResponseCode();
            String responseText = request.getResponseString();
            checkApiResponse(responseCode, responseText);
            return new Message(JSON.getObject(responseText));
        }
        catch (Exception e) {
            if (e instanceof DiscordException) throw (DiscordException) e;
            throw new DiscordException(e);
        }
    }

    private static void writeUtf8(ByteArrayOutputStream stream, String value) throws Exception {
        stream.write(value.getBytes("UTF-8"));
    }

    public void deleteMessage(Message message) throws DiscordException {
        Log.d(TAG, "Deleting message " + message.id + " in channel " + message.channelId);

        try {
            HTTP h = createApiRequest("DELETE",
                "/channels/" + message.channelId + "/messages/" + message.id);

            int responseCode = h.getResponseCode();
            String responseText = h.getResponseString();
            checkApiResponse(responseCode, responseText);
            Log.d(TAG, "Deleted message " + message.id + " (HTTP " + responseCode + ")");
        }
        catch (Exception e) {
            if (e == StandardHTTP.requestMethodException) {
                Vector tips = new Vector();
                tips.addElement("use a different connection mode");

                throw new DiscordException("Deleting messages is not supported",
                    "Your device does not support the HTTP DELETE method", tips);
            }
            throw new DiscordException(e);
        }
    }

    public Message editMessage(Message message, String content) throws DiscordException {
        Log.d(TAG, "Editing message " + message.id + " in channel " + message.channelId +
            " (" + content.length() + " chars)");

        try {
            HTTP h = createApiRequest("PATCH",
                "/channels/" + message.channelId + "/messages/" + message.id);

            JSONObject editData = new JSONObject();
            editData.put("content", content);

            h.setData(editData.build());

            int responseCode = h.getResponseCode();
            String responseText = h.getResponseString();
            return new Message((JSONObject) handleJSONResponse(responseCode, responseText));
        }
        catch (Exception e) {
            if (e == StandardHTTP.requestMethodException) {
                Vector tips = new Vector();
                tips.addElement("use a different connection mode");

                throw new DiscordException("Editing messages is not supported",
                    "Your device does not support the HTTP PATCH method", tips);
            }
            throw new DiscordException(e);
        }
    }

    public void startGateway() {
        Log.i(TAG, "Starting gateway");
        gateway = new GatewayThread(this);
        gateway.start();
    }

    public boolean gatewayActive() {
        return gateway != null && gateway.isAlive();
    }

    /**
     * Tell the API that the user is typing in a channel. Discord clears the
     * indicator automatically after about ten seconds.
     */
    public void sendTyping(long channelId) {
        try {
            Log.d(TAG, "Sending typing indicator for channel " + channelId);
            HTTP h = createApiRequest("POST", "/channels/" + channelId + "/typing");
            h.setData("");
            int responseCode = h.getResponseCode();
            Log.d(TAG, "Typing indicator response: HTTP " + responseCode);
            h.close();
        }
        catch (Exception e) {
            Log.w(TAG, "Failed to send typing indicator for channel " + channelId, e);
        }
    }

    /**
     * Tell Discord that a channel has been read up to the given message.
     */
    public void ackMessage(long channelId, long messageId) {
        try {
            Log.d(TAG, "Acknowledging message " + messageId + " in channel " + channelId);
            HTTP h = createApiRequest("POST",
                "/channels/" + channelId + "/messages/" + messageId + "/ack");

            JSONObject body = new JSONObject();
            body.put("manual", false);
            h.setData(body.build());

            int responseCode = h.getResponseCode();
            Log.d(TAG, "Ack response: HTTP " + responseCode);
            h.close();
        }
        catch (Exception e) {
            Log.w(TAG, "Failed to acknowledge message " + messageId + " in channel " + channelId,
                e);
        }
    }

    /**
     * Fetch the logged in user's profile and cache the username on this account.
     */
    public void fetchUserProfile() throws DiscordException {
        Log.d(TAG, "Fetching logged in user profile");
        JSONObject me = (JSONObject) fetchJSON("/users/@me");

        userId = Long.parseLong(me.getString("id", null));
        String globalName = me.getString("global_name", null);
        username = globalName != null ? globalName : me.getString("username", null);

        Log.d(TAG, "Logged in as user " + userId);
    }
}
