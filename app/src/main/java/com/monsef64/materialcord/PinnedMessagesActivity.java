package com.monsef64.materialcord;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Vector;

import com.monsef64.materialcord.core.model.Message;

/** Displays and navigates to the pinned messages in one channel. */
public class PinnedMessagesActivity extends AppCompatActivity {
    private static final String TAG = "PinnedMessages";

    private Account account;
    private long guildId;
    private long channelId;
    private String channelName;
    private ListView pinnedList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pinned_messages);

        account = Accounts.getActive();
        guildId = getIntent().getLongExtra("guildId", 0);
        channelId = getIntent().getLongExtra("channelId", 0);
        channelName = getIntent().getStringExtra("channelName");
        setTitle(channelName == null ? getString(R.string.pinned_messages) :
            getString(R.string.pinned_messages) + " — " + channelName);

        if (account == null) {
            finish();
            return;
        }

        pinnedList = (ListView) findViewById(R.id.pinnedList);
        pinnedList.setEmptyView(findViewById(R.id.pinnedEmpty));
        pinnedList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Message message = (Message) parent.getItemAtPosition(position);
                Intent intent = new Intent(PinnedMessagesActivity.this, ChatActivity.class);
                intent.putExtra("guildId", guildId);
                intent.putExtra("channelId", channelId);
                intent.putExtra("channelName", channelName);
                intent.putExtra("messageId", message.id);
                startActivity(intent);
            }
        });
        loadPins();
    }

    private void loadPins() {
        new Thread() {
            @Override
            public void run() {
                try {
                    final Vector pins = account.getPinnedMessages(channelId);
                    final Vector roles = guildId == 0 ? null : account.getGuildRoles(guildId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            MessageListAdapter adapter = new MessageListAdapter(
                                PinnedMessagesActivity.this, pins, account, guildId, roles, false);
                            pinnedList.setAdapter(adapter);
                        }
                    });
                }
                catch (final DiscordException e) {
                    Log.e(TAG, "Failed to load pins for channel " + channelId, e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                Toast.makeText(PinnedMessagesActivity.this,
                                    e.getDisplayMessage(), Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                }
            }
        }.start();
    }
}
