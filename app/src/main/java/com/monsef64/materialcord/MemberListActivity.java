package com.monsef64.materialcord;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Vector;

import com.monsef64.materialcord.core.model.GuildMember;
import com.monsef64.materialcord.core.model.User;

/** Displays the members of a server or recipients of a group DM. */
public class MemberListActivity extends AppCompatActivity {
    private static final String TAG = "MemberList";

    private Account account;
    private long guildId;
    private long channelId;
    private Vector members = new Vector();
    private ListView memberList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_member_list);

        account = Accounts.getActive();
        guildId = getIntent().getLongExtra("guildId", 0);
        channelId = getIntent().getLongExtra("channelId", 0);
        String name = getIntent().getStringExtra("channelName");
        setTitle(getString(R.string.members) + (name == null ? "" : " · " + name));
        if (account == null) {
            finish();
            return;
        }

        memberList = (ListView) findViewById(R.id.memberList);
        memberList.setEmptyView(findViewById(R.id.memberEmpty));
        memberList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openProfile((User) members.elementAt(position));
            }
        });
        loadMembers();
    }

    private void loadMembers() {
        new Thread() {
            @Override
            public void run() {
                try {
                    final Vector result = guildId != 0 ? account.getGuildMembers(guildId) :
                        account.getGroupDMRecipients(channelId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            members = result;
                            ArrayList<String> labels = new ArrayList<String>();
                            ArrayList<String> avatars = new ArrayList<String>();
                            int avatarSize = Settings.clientConfig.getAvatarDownloadSize();
                            for (int i = 0; i < result.size(); i++) {
                                User user = (User) result.elementAt(i);
                                String label = user.name == null ? user.username : user.name;
                                if (user instanceof GuildMember &&
                                    ((GuildMember) user).nickname != null) {
                                    label = ((GuildMember) user).nickname;
                                }
                                labels.add(label == null ? "(unknown)" : label);
                                avatars.add(account.getCdnAssetUrl(
                                    user.getAvatarUrl(account.getCdnUrl(), avatarSize)));
                            }
                            memberList.setAdapter(new IconArrayAdapter(
                                MemberListActivity.this, labels, avatars));
                        }
                    });
                }
                catch (final DiscordException e) {
                    Log.e(TAG, "Failed to load members", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) e.show(MemberListActivity.this);
                        }
                    });
                }
            }
        }.start();
    }

    private void openProfile(User user) {
        Intent intent = new Intent(this, UserProfileActivity.class);
        intent.putExtra("userId", user.id);
        intent.putExtra("displayName", user.name);
        intent.putExtra("username", user.username);
        intent.putExtra("avatarHash", user.iconHash);
        intent.putExtra("guildId", guildId);
        startActivity(intent);
    }
}
