package com.monsef64.materialcord;

import android.content.Context;
import android.content.Intent;
import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.EditText;
import com.google.android.material.tabs.TabLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Vector;

import cc.nnproject.json.JSONObject;
import com.monsef64.materialcord.core.model.Channel;
import com.monsef64.materialcord.core.model.DMChannel;
import com.monsef64.materialcord.core.model.Guild;
import com.monsef64.materialcord.core.model.Message;

public class MainActivity extends androidx.appcompat.app.AppCompatActivity implements GatewayListener {
    private static final String TAG = "MainActivity";
    private static final int TAB_GUILDS = 0;
    private static final int TAB_DMS = 1;
    private static final int TAB_INBOX = 2;

    private ListView guildList;
    private ListView dmChannelList;
    private ListView inboxList;
    private TabLayout mainTabs;
    private boolean dmChannelsLoaded = false;
    private boolean inboxLoaded = false;

    private Vector<Guild> guilds = new Vector<>();
    private Vector<DMChannel> dmChannels = new Vector<>();
    private Vector<Message> inbox = new Vector<>();
    private final ArrayList<Boolean> guildUnread = new ArrayList<>();
    private final ArrayList<Boolean> dmChannelUnread = new ArrayList<>();
    private final ArrayList<Integer> guildMentions = new ArrayList<>();
    private final ArrayList<Integer> dmChannelMentions = new ArrayList<>();

    public void onCreate(Bundle savedInstanceState) {
        final Context context = this;

        Settings.load(this);
        Theme.load(this);

        super.onCreate(savedInstanceState);
        this.requestWindowFeature(Window.FEATURE_PROGRESS);
        setContentView(R.layout.activity_main);

        final Account acc = Accounts.getActive();

        if (acc == null) {
            Log.i(TAG, "No active account, going to account list");
            goToLoginScreen();
            return;
        }

        Log.d(TAG, "Active account: user " + acc.userId + ", gateway active=" +
            acc.gatewayActive());

        if (!acc.gatewayActive()) {
            acc.startGateway();
        }

        try {
            setTitle(acc.getDisplayTitle());
        }
        catch (DiscordException e) {
            Log.e(TAG, "Failed to get account display title", e);
        }

        mainTabs = (TabLayout) findViewById(R.id.mainTabs);
        mainTabs.addTab(mainTabs.newTab().setText(R.string.guilds));
        mainTabs.addTab(mainTabs.newTab().setText(R.string.dms));
        mainTabs.addTab(mainTabs.newTab().setText(R.string.inbox));
        mainTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showMainPage(tab.getPosition());
                if (tab.getPosition() == TAB_DMS && !dmChannelsLoaded) {
                    loadDmChannels(context, acc);
                }
                else if (tab.getPosition() == TAB_INBOX && !inboxLoaded) {
                    loadInbox(context, acc);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) { }

            @Override
            public void onTabReselected(TabLayout.Tab tab) { }
        });
        mainTabs.selectTab(mainTabs.getTabAt(TAB_GUILDS));

        guildList = (ListView) findViewById(R.id.guildList);
        dmChannelList = (ListView) findViewById(R.id.dmList);
        inboxList = (ListView) findViewById(R.id.inboxList);

        guildList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Guild guild = guilds.elementAt(position);

                Intent intent = new Intent(context, ChannelListActivity.class);
                intent.putExtra("guildId", guild.id);
                intent.putExtra("guildName", guild.name);
                startActivity(intent);
            }
        });

        dmChannelList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                DMChannel dm = dmChannels.elementAt(position);

                Account acc = Accounts.getActive();
                if (acc != null) {
                    acc.unreadManager.markRead(dm);
                    Settings.save(context);
                }

                if (position < dmChannelUnread.size()) {
                    dmChannelUnread.set(position, false);
                }
                if (position < dmChannelMentions.size()) {
                    dmChannelMentions.set(position, 0);
                }
                ((IconArrayAdapter) dmChannelList.getAdapter()).notifyDataSetChanged();

                Intent intent = new Intent(context, ChatActivity.class);
                intent.putExtra("channelId", dm.id);
                intent.putExtra("channelName", dm.getNameForTitle());
                startActivity(intent);
            }
        });

        inboxList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= inbox.size()) return;
                Message message = inbox.elementAt(position);
                if (message == null) return;

                Account activeAccount = Accounts.getActive();
                if (activeAccount == null) return;
                Channel channel = activeAccount.channelCache.getChannelByID(0, message.channelId);

                // Inbox mentions may belong to servers whose channel list has not
                // been cached yet (for example when gateway is disabled).
                if (channel == null) {
                    Toast.makeText(MainActivity.this,
                        R.string.inbox_channel_not_cached, Toast.LENGTH_SHORT).show();
                    return;
                }

                try {
                    activeAccount.unreadManager.markRead(channel.id, message.id);
                    Settings.save(context);
                    Intent intent = new Intent(context, ChatActivity.class);
                    intent.putExtra("guildId", activeAccount.channelCache.getGuildIDByChannel(channel));
                    intent.putExtra("channelId", channel.id);
                    intent.putExtra("channelName", channel.getNameForTitle());
                    intent.putExtra("messageId", message.id);
                    startActivity(intent);
                }
                catch (RuntimeException e) {
                    Log.e(TAG, "Unable to open inbox message " + message.id, e);
                    Toast.makeText(MainActivity.this,
                        R.string.inbox_open_failed, Toast.LENGTH_SHORT).show();
                }
            }
        });

        loadGuilds(context, acc);
        openNotificationChannel(getIntent());
    }

    private void showMainPage(int selected) {
        findViewById(R.id.guildsTab).setVisibility(selected == TAB_GUILDS ? View.VISIBLE : View.GONE);
        findViewById(R.id.dmsTab).setVisibility(selected == TAB_DMS ? View.VISIBLE : View.GONE);
        findViewById(R.id.inboxTab).setVisibility(selected == TAB_INBOX ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openNotificationChannel(intent);
    }

    private void openNotificationChannel(Intent intent) {
        if (intent == null || !intent.getBooleanExtra("fromNotification", false)) {
            return;
        }

        Log.d(TAG, "Opening channel from notification");

        // Avoid opening the channel again if this activity is recreated
        intent.removeExtra("fromNotification");

        long channelId = intent.getLongExtra("channelId", 0);
        if (channelId == 0) return;

        Account acc = Accounts.getActive();
        if (acc == null) return;

        long guildId = intent.getLongExtra("guildId", 0);
        long messageId = intent.getLongExtra("messageId", 0);
        String channelName = intent.getStringExtra("channelName");

        if (messageId != 0) {
            acc.unreadManager.markRead(channelId, messageId);
        }
        Notifications.clear(channelId);

        Intent chatIntent = new Intent(this, ChatActivity.class);
        chatIntent.putExtra("guildId", guildId);
        chatIntent.putExtra("channelId", channelId);
        chatIntent.putExtra("channelName", channelName);
        if (messageId != 0) chatIntent.putExtra("messageId", messageId);
        startActivity(chatIntent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        GatewayThread.addListener(this);

        if (Theme.checkAppearanceChanged(this)) return;

        // Settings may have changed while the settings screen was open.
        refreshUnreadIndicators();
        if (guildList != null) guildList.invalidateViews();
        if (dmChannelList != null) dmChannelList.invalidateViews();
        if (inboxList != null) inboxList.invalidateViews();
    }

    @Override
    protected void onPause() {
        GatewayThread.removeListener(this);
        super.onPause();
    }

    private void refreshUnreadIndicators() {
        Account acc = Accounts.getActive();
        if (acc == null) return;

        if (guildList != null && guildList.getAdapter() != null &&
            guildUnread.size() == guilds.size() && guildMentions.size() == guilds.size()) {
            for (int i = 0; i < guilds.size(); i++) {
                Guild guild = guilds.elementAt(i);
                guildUnread.set(i, acc.unreadManager.hasUnreads(guild));
                guildMentions.set(i, acc.unreadManager.getMentionCount(guild));
            }
            ((IconArrayAdapter) guildList.getAdapter()).notifyDataSetChanged();
        }

        if (dmChannelList != null && dmChannelList.getAdapter() != null &&
            dmChannelUnread.size() == dmChannels.size() &&
            dmChannelMentions.size() == dmChannels.size()) {
            for (int i = 0; i < dmChannels.size(); i++) {
                DMChannel dm = dmChannels.elementAt(i);
                dmChannelUnread.set(i, acc.unreadManager.hasUnreads(dm));
                dmChannelMentions.set(i, acc.unreadManager.getMentionCount(dm.id));
            }
            ((IconArrayAdapter) dmChannelList.getAdapter()).notifyDataSetChanged();
        }
    }

    private void loadGuilds(final Context context, final Account acc) {
        Log.d(TAG, "Loading guilds (cached=" + acc.guildsAvailable() + ")");

        if (acc.guildsAvailable()) {
            try {
                guildsCallback(context, acc.getGuilds(false));
            }
            catch (DiscordException e) {
                Log.e(TAG, "Failed to load cached guilds", e);
                e.show(context);
            }
        }
        else {
            showProgress(true);

            new Thread() {
                @Override
                public void run() {
                    fetchGuilds(context, acc, false);
                }
            }.start();
        }
    }

    private void loadDmChannels(final Context context, final Account acc) {
        Log.d(TAG, "Loading DM channels (cached=" + acc.dmChannelsAvailable() + ")");

        if (acc.dmChannelsAvailable()) {
            try {
                dmChannelsCallback(context, acc.getDmChannels(false));
            }
            catch (DiscordException e) {
                Log.e(TAG, "Failed to load cached DM channels", e);
                e.show(context);
            }
        }
        else {
            showProgress(true);

            new Thread() {
                @Override
                public void run() {
                    fetchDmChannels(context, acc, false);
                }
            }.start();
        }
    }

    private void loadInbox(final Context context, final Account acc) {
        Log.d(TAG, "Loading inbox (cached=" + acc.inboxAvailable() + ")");

        if (acc.inboxAvailable()) {
            try {
                inboxCallback(context, acc.getInbox(false));
            }
            catch (Exception e) {
                Log.e(TAG, "Failed to load cached inbox", e);
                if (e instanceof DiscordException) {
                    ((DiscordException) e).show(context);
                }
                else {
                    Toast.makeText(context, R.string.inbox_load_failed, Toast.LENGTH_LONG).show();
                }
                inboxLoaded = false;
            }
        }
        else {
            showProgress(true);

            new Thread() {
                @Override
                public void run() {
                    fetchInbox(context, acc, false);
                }
            }.start();
        }
    }

    private void fetchGuilds(final Context context, final Account acc, final boolean refresh) {
        Log.d(TAG, "Fetching guilds (refresh=" + refresh + ")");
        try {
            final Vector<Guild> guilds = acc.getGuilds(refresh);

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    guildsCallback(context, guilds);
                }
            });
        }
        catch (final DiscordException e) {
            Log.e(TAG, "Failed to fetch guilds", e);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showProgress(false);
                    e.show(context);
                }
            });
        }
    }

    private void fetchDmChannels(final Context context, final Account acc, final boolean refresh) {
        Log.d(TAG, "Fetching DM channels (refresh=" + refresh + ")");
        try {
            final Vector<DMChannel> dmChannels = acc.getDmChannels(refresh);

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    dmChannelsCallback(context, dmChannels);
                }
            });
        }
        catch (final DiscordException e) {
            Log.e(TAG, "Failed to fetch DM channels", e);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showProgress(false);
                    e.show(context);
                }
            });
        }
    }

    private void fetchInbox(final Context context, final Account acc, final boolean refresh) {
        Log.d(TAG, "Fetching inbox (refresh=" + refresh + ")");
        try {
            final Vector<Message> inbox = acc.getInbox(refresh);

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    inboxCallback(context, inbox);
                }
            });
        }
        catch (final Exception e) {
            Log.e(TAG, "Failed to fetch inbox", e);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showProgress(false);
                    inboxLoaded = false;
                    if (e instanceof DiscordException) {
                        ((DiscordException) e).show(context);
                    }
                    else {
                        Toast.makeText(context, R.string.inbox_load_failed,
                            Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
    }

    public void guildsCallback(Context c, Vector<Guild> guilds) {
        Log.d(TAG, "Guild list callback: " + guilds.size() + " guilds");
        this.guilds = guilds;
        Account acc = Accounts.getActive();

        ArrayList<String> guildItems = new ArrayList<>();
        ArrayList<String> guildIcons = new ArrayList<>();
        guildUnread.clear();
        guildMentions.clear();

        int guildIconSize = Settings.clientConfig.getGuildIconDownloadSize();

        for (int i = 0; i < guilds.size(); i++) {
            Guild g = guilds.elementAt(i);
            guildItems.add(g.name);
            guildIcons.add(acc.getCdnAssetUrl(g.getIconUrl(acc.getCdnUrl(), guildIconSize)));
            guildUnread.add(acc.unreadManager.hasUnreads(g));
            guildMentions.add(acc.unreadManager.getMentionCount(g));
        }

        ArrayAdapter<String> adapter =
            new IconArrayAdapter(c, guildItems, guildIcons, guildUnread, guildMentions);

        guildList.setAdapter(adapter);

        showProgress(false);
        Settings.save(c);
    }

    public void dmChannelsCallback(Context c, Vector<DMChannel> dmChannels) {
        Log.d(TAG, "DM channel list callback: " + dmChannels.size() + " channels");
        this.dmChannels = dmChannels;
        Account acc = Accounts.getActive();

        ArrayList<String> dmChannelItems = new ArrayList<>();
        ArrayList<String> dmChannelIcons = new ArrayList<>();
        dmChannelUnread.clear();
        dmChannelMentions.clear();

        int dmIconSize = Settings.clientConfig.getDmIconDownloadSize();

        for (int i = 0; i < dmChannels.size(); i++) {
            DMChannel dm = dmChannels.elementAt(i);
            dmChannelItems.add(dm.getNameForList());
            dmChannelIcons.add(acc.getCdnAssetUrl(dm.getIconUrl(acc.getCdnUrl(), dmIconSize)));
            dmChannelUnread.add(acc.unreadManager.hasUnreads(dm));
            dmChannelMentions.add(acc.unreadManager.getMentionCount(dm.id));
        }

        ArrayAdapter<String> adapter =
            new IconArrayAdapter(c, dmChannelItems, dmChannelIcons, dmChannelUnread,
                dmChannelMentions);

        dmChannelList.setAdapter(adapter);

        showProgress(false);
        Settings.save(c);
        dmChannelsLoaded = true;
    }

    public void inboxCallback(Context c, Vector<Message> inbox) {
        if (inbox == null) inbox = new Vector<>();
        Log.d(TAG, "Inbox callback: " + inbox.size() + " messages");
        this.inbox = new Vector<Message>(inbox);
        inbox = this.inbox;

        TextView inboxEmptyText = (TextView) findViewById(R.id.inboxEmptyText);
        inboxEmptyText.setVisibility(inbox.isEmpty() ? View.VISIBLE : View.GONE);
        if (inbox.isEmpty()) {
            inboxList.setAdapter(null);
        }
        else {
            for (int i = 0; i < inbox.size(); i++) {
                Message message = inbox.elementAt(i);
                if (message != null) message.showAuthor = true;
            }
            // Inbox messages can span guilds; use a safe guild-independent renderer context.
            inboxList.setAdapter(new InboxMessageAdapter(c, Accounts.getActive(), inbox));
        }

        showProgress(false);
        inboxLoaded = true;
    }

    private void goToLoginScreen() {
        Log.i(TAG, "Logging out / returning to account list");
        final Account acc = Accounts.getActive();
        if (acc != null) acc.gateway.stop = true;
        Notifications.clearAll();
        Intent intent = new Intent(this, AccountListActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.mainRefresh:
                refreshCurrentTab();
                return true;
            case R.id.mainCustomStatus:
                editCustomStatus();
                return true;
            case R.id.mainSettings:
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            case R.id.mainLogout:
                goToLoginScreen();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void editCustomStatus() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.custom_status_hint);
        input.setFilters(new android.text.InputFilter[]{
            new android.text.InputFilter.LengthFilter(128)});
        new AlertDialog.Builder(this).setTitle(R.string.custom_status).setView(input)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                final Account account = Accounts.getActive();
                final String status = input.getText().toString().trim();
                if (account == null) return;
                new Thread() {
                    @Override
                    public void run() {
                        try {
                            account.setCustomStatus(status);
                            runOnUiThread(() -> Toast.makeText(MainActivity.this,
                                R.string.status_saved, Toast.LENGTH_SHORT).show());
                        }
                        catch (final DiscordException e) {
                            runOnUiThread(() -> e.show(MainActivity.this));
                        }
                    }
                }.start();
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void refreshCurrentTab() {
        final Account acc = Accounts.getActive();
        if (acc == null) {
            goToLoginScreen();
            return;
        }
        final Context context = this;
        final int selectedTab = mainTabs.getSelectedTabPosition();
        Log.d(TAG, "Refreshing tab " + selectedTab);
        showProgress(true);

        new Thread() {
            @Override
            public void run() {
                switch (selectedTab) {
                    case TAB_GUILDS:
                        fetchGuilds(context, acc, true);
                        break;
                    case TAB_DMS:
                        fetchDmChannels(context, acc, true);
                        break;
                    case TAB_INBOX:
                        fetchInbox(context, acc, true);
                        break;
                }
            }
        }.start();
    }

    private void showProgress(final boolean show) {
        this.setProgressBarVisibility(show);
        this.setProgressBarIndeterminate(show);
    }

    public void onGatewayConnected() {
    }

    public void onGatewayDisconnected(String reason) {
    }

    public void onGatewayReady(JSONObject data) {
    }

    public void onMessageCreate(JSONObject message) {
        Log.d(TAG, "Gateway MESSAGE_CREATE, refreshing unread indicators");
        runOnUiThread(new Runnable() {
            public void run() {
                refreshUnreadIndicators();
            }
        });
    }

    public void onMessageUpdate(JSONObject message) {
    }

    public void onMessageDelete(JSONObject message) {
    }

    public void onMessageAck(JSONObject data) {
        Log.d(TAG, "Gateway MESSAGE_ACK, refreshing unread indicators");
        runOnUiThread(new Runnable() {
            public void run() {
                refreshUnreadIndicators();
            }
        });
    }

    public void onTypingStart(JSONObject data) {
    }

    public void onGuildMembersChunk(JSONObject data) {
    }

    public void onPresenceUpdate(JSONObject data) {
    }

    public void onChannelUnread(JSONObject data) {
        runOnUiThread(new Runnable() {
            public void run() {
                refreshUnreadIndicators();
            }
        });
    }

    public void onPassiveUpdateV1(JSONObject data) {
        runOnUiThread(new Runnable() {
            public void run() {
                refreshUnreadIndicators();
            }
        });
    }

    public void onPassiveUpdateV2(JSONObject data) {
        runOnUiThread(new Runnable() {
            public void run() {
                refreshUnreadIndicators();
            }
        });
    }
}
