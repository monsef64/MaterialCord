package com.monsef64.materialcord;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Vector;

import com.monsef64.materialcord.core.model.Channel;

/** Lists active threads in a text or forum channel and creates new ones. */
public class ThreadListActivity extends AppCompatActivity {
    private static final String TAG = "ThreadList";

    private Account account;
    private long guildId;
    private long parentChannelId;
    private String parentName;
    private boolean forum;
    private ListView threadList;
    private Vector threads = new Vector();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_thread_list);

        account = Accounts.getActive();
        guildId = getIntent().getLongExtra("guildId", 0);
        parentChannelId = getIntent().getLongExtra("channelId", 0);
        parentName = getIntent().getStringExtra("channelName");
        forum = getIntent().getBooleanExtra("forum", false);
        setTitle(parentName == null ? getString(R.string.threads) :
            getString(forum ? R.string.new_forum_post : R.string.threads) + " · " + parentName);

        if (account == null) {
            finish();
            return;
        }

        threadList = (ListView) findViewById(R.id.threadList);
        threadList.setEmptyView(findViewById(R.id.threadEmpty));
        findViewById(R.id.createThreadButton).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreateDialog();
            }
        });
        if (forum) {
            findViewById(R.id.createThreadButton).setContentDescription(
                getString(R.string.new_forum_post));
            ((com.google.android.material.button.MaterialButton)
                findViewById(R.id.createThreadButton)).setText(R.string.new_forum_post);
        }
        loadThreads();
    }

    private void loadThreads() {
        new Thread() {
            @Override
            public void run() {
                try {
                    final Vector result = account.getActiveThreads(guildId, parentChannelId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            threads = result;
                            ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                                ThreadListActivity.this, android.R.layout.simple_list_item_1,
                                getThreadNames(result));
                            threadList.setAdapter(adapter);
                            threadList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                                @Override
                                public void onItemClick(AdapterView<?> parent, View view,
                                    int position, long id) {
                                    openThread((Channel) threads.elementAt(position));
                                }
                            });
                        }
                    });
                }
                catch (final DiscordException e) {
                    Log.e(TAG, "Failed to load threads for channel " + parentChannelId, e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) e.show(ThreadListActivity.this);
                        }
                    });
                }
            }
        }.start();
    }

    private java.util.ArrayList<String> getThreadNames(Vector source) {
        java.util.ArrayList<String> names = new java.util.ArrayList<String>();
        for (int i = 0; i < source.size(); i++) {
            names.add(((Channel) source.elementAt(i)).getRawName());
        }
        return names;
    }

    private void showCreateDialog() {
        final EditText title = new EditText(this);
        title.setSingleLine(true);
        title.setHint(R.string.thread_title_hint);

        final EditText content = new EditText(this);
        content.setHint(R.string.forum_post_hint);
        content.setMinLines(3);
        content.setVisibility(forum ? View.VISIBLE : View.GONE);

        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        fields.setPadding(pad, pad / 2, pad, 0);
        fields.addView(title);
        if (forum) fields.addView(content);

        new AlertDialog.Builder(this).setTitle(forum ? R.string.new_forum_post : R.string.new_thread)
            .setView(fields)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                String threadName = title.getText().toString().trim();
                String initialContent = content.getText().toString().trim();
                if (threadName.length() == 0 || (forum && initialContent.length() == 0)) {
                    Toast.makeText(this, R.string.thread_title_hint, Toast.LENGTH_SHORT).show();
                    return;
                }
                createThread(threadName, initialContent);
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void createThread(final String name, final String content) {
        new Thread() {
            @Override
            public void run() {
                try {
                    final Channel created = account.createThread(parentChannelId, name, content,
                        forum);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) openThread(created);
                        }
                    });
                }
                catch (final DiscordException e) {
                    Log.e(TAG, "Failed to create thread under channel " + parentChannelId, e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) e.show(ThreadListActivity.this);
                        }
                    });
                }
            }
        }.start();
    }

    private void openThread(Channel thread) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("guildId", guildId);
        intent.putExtra("channelId", thread.id);
        intent.putExtra("channelName", thread.getRawName());
        startActivity(intent);
    }
}
