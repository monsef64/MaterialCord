package com.monsef64.materialcord;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

public class SettingsActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                .replace(R.id.settingsContainer, new SettingsFragment())
                .commit();
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat
        implements SharedPreferences.OnSharedPreferenceChangeListener {

        private static final String TAG = "SettingsActivity";

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            PreferenceManager.setDefaultValues(requireContext(), R.xml.preferences, false);
            setPreferencesFromResource(R.xml.preferences, rootKey);

            updateListPreferenceSummary("theme");
            updateListPreferenceSummary("fontSize");
            updateListPreferenceSummary("avatarShape");
            updateListPreferenceSummary("timeFormat");
            updateListPreferenceSummary("useDirectCdn");

            EditTextPreference messageLoadCount = findPreference("messageLoadCount");
            if (messageLoadCount != null) {
                messageLoadCount.setSummary(getString(R.string.message_load_count_summary,
                    messageLoadCount.getText()));
                messageLoadCount.setOnPreferenceChangeListener(
                    new Preference.OnPreferenceChangeListener() {
                        @Override
                        public boolean onPreferenceChange(Preference preference,
                            Object newValue) {
                            try {
                                int value = Integer.parseInt(newValue.toString().trim());
                                if (value >= Settings.MESSAGE_LOAD_COUNT_MIN &&
                                    value <= Settings.MESSAGE_LOAD_COUNT_MAX) {
                                    return true;
                                }
                            }
                            catch (NumberFormatException e) {
                                Log.w(TAG, "Invalid message load count: " + newValue, e);
                            }

                            Toast.makeText(requireContext(), R.string.message_load_count_dialog,
                                Toast.LENGTH_LONG).show();
                            return false;
                        }
                    });
            }
        }

        @Override
        public void onResume() {
            super.onResume();
            PreferenceManager.getDefaultSharedPreferences(requireContext())
                .registerOnSharedPreferenceChangeListener(this);
        }

        @Override
        public void onPause() {
            PreferenceManager.getDefaultSharedPreferences(requireContext())
                .unregisterOnSharedPreferenceChangeListener(this);
            super.onPause();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
            EditTextPreference messageLoadCount = findPreference("messageLoadCount");
            if (messageLoadCount != null) {
                messageLoadCount.setSummary(getString(R.string.message_load_count_summary,
                    messageLoadCount.getText()));
            }
            updateListPreferenceSummary(key);

            Settings.lightTheme = prefs.getString("theme", "dark").equals("light");
            Settings.fontSize = Theme.FontSize.valueOf(
                prefs.getString("fontSize", "MEDIUM").toUpperCase());
            Settings.squareAvatars = prefs.getString("avatarShape", "circle").equals("square");
            Settings.use12hTime = prefs.getString("timeFormat", "24").equals("12");
            Settings.messageLoadCount = Integer.valueOf(prefs.getString("messageLoadCount",
                Integer.toString(Settings.MESSAGE_LOAD_COUNT_DEFAULT)));
            Settings.sendTyping = prefs.getBoolean("sendTyping", true);
            Settings.autoReconnect = prefs.getBoolean("autoReconnect", true);
            Settings.showReplies = prefs.getBoolean("showReplies", true);
            Settings.useMarkdown = prefs.getBoolean("textFormatting", true);
            Settings.showImages = prefs.getBoolean("showImages", true);
            Settings.compactMode = prefs.getBoolean("compactMode", false);
            Settings.useNameColors = prefs.getBoolean("useNameColors", true);
            Settings.useDirectCdn = prefs.getBoolean("useDirectCdn", false);
            Settings.dataSaverMode = prefs.getBoolean("dataSaverMode", false);
            Settings.notifications = prefs.getBoolean("notifications", true);
            Settings.notifyAllMessages = prefs.getBoolean("notifyAllMessages", false);
            Settings.notifyMentions = prefs.getBoolean("notifyMentions", true);
            Settings.notifyDirectMessages = prefs.getBoolean("notifyDirectMessages", true);
            Settings.notificationSound = prefs.getBoolean("notificationSound", true);
            Settings.notificationVibrate = prefs.getBoolean("notificationVibrate", false);

            if ("notifications".equals(key) && !Settings.notifications) {
                Notifications.clearAll();
            }

            if ("theme".equals(key) || "fontSize".equals(key)) {
                getListView().post(new Runnable() {
                    @Override
                    public void run() {
                        Theme.checkAppearanceChanged(requireActivity());
                    }
                });
            }
        }

        private void updateListPreferenceSummary(String key) {
            Preference preference = findPreference(key);
            if (preference instanceof ListPreference) {
                ListPreference listPreference = (ListPreference) preference;
                CharSequence entry = listPreference.getEntry();
                if (entry == null) entry = listPreference.getValue();
                listPreference.setSummary(entry);
            }
        }
    }
}
