package com.monsef64.materialcord;

import android.os.Bundle;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cc.nnproject.json.JSONObject;
import com.bumptech.glide.Glide;

/** Shows the available public profile details for a Discord user. */
public class UserProfileActivity extends AppCompatActivity {
    private static final String TAG = "UserProfile";

    private Account account;
    private long userId;
    private TextView nameView;
    private TextView usernameView;
    private TextView bioView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);

        account = Accounts.getActive();
        userId = getIntent().getLongExtra("userId", 0);
        String name = getIntent().getStringExtra("displayName");
        String username = getIntent().getStringExtra("username");
        String avatarHash = getIntent().getStringExtra("avatarHash");

        nameView = (TextView) findViewById(R.id.profileName);
        usernameView = (TextView) findViewById(R.id.profileUsername);
        bioView = (TextView) findViewById(R.id.profileBio);
        nameView.setText(name == null ? getString(R.string.user_profile) : name);
        usernameView.setText(username == null ? "" : "@" + username);
        ((TextView) findViewById(R.id.profileId)).setText(Long.toString(userId));
        bioView.setText(R.string.profile_bio_unavailable);

        if (account != null && avatarHash != null) {
            String format = avatarHash.startsWith("a_") ? "gif" : "png";
            String url = account.getCdnUrl() + "/avatars/" + userId + "/" + avatarHash +
                "." + format + "?size=256";
            Glide.with(this).load(account.getCdnAssetUrl(url)).placeholder(R.mipmap.ic_launcher)
                .error(R.mipmap.ic_launcher).into((ImageView) findViewById(R.id.profileAvatar));
        }
        setTitle(R.string.user_profile);
        if (account != null && userId != 0) loadProfile();
    }

    private void loadProfile() {
        new Thread() {
            @Override
            public void run() {
                try {
                    final JSONObject response = account.getPublicUserProfile(userId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) return;
                            JSONObject profile = response.getObject("user_profile", response);
                            String bio = profile.getString("bio", null);
                            if (bio != null && bio.trim().length() > 0) bioView.setText(bio);
                            JSONObject user = response.getObject("user", null);
                            if (user != null) {
                                String globalName = user.getString("global_name", null);
                                if (globalName != null) nameView.setText(globalName);
                                String username = user.getString("username", null);
                                if (username != null) usernameView.setText("@" + username);
                            }
                        }
                    });
                }
                catch (Exception e) {
                    Log.i(TAG, "Public profile details unavailable for user " + userId, e);
                }
            }
        }.start();
    }
}
