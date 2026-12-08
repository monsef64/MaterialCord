package com.monsef64.materialcord;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

import fi.gtrxac.bluewap.Util;

/**
 * Created by gtrx on 29.8.2026.
 */

public class AccountListActivity extends androidx.appcompat.app.AppCompatActivity {
    private static final String TAG = "AccountList";
    private ListView accountList;

    public void onCreate(Bundle savedInstanceState) {
        final Context context = this;
        Theme.load(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accounts);

        Accounts.setActive(-1);
        Settings.save(this);

        accountList = (ListView) findViewById(R.id.accountList);

        registerForContextMenu(accountList);

        // Account selected -> login to that account and go to main menu
        accountList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Log.d(TAG, "Selected account at position " + position);
                Accounts.setActive(position);
                Settings.save(view.getContext());

                Intent intent = new Intent(view.getContext(), MainActivity.class);
                startActivity(intent);
                finish();
            }
        });

        accountList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position,
                long id) {
                return false;
            }
        });

        updateAccountList();

        Button addAccountButton = (Button) findViewById(R.id.addAccountButton);

        addAccountButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Adding a new account");
                App.pendingAccount = new Account();
                Intent intent = new Intent(v.getContext(), ConnectionModeActivity.class);
                startActivity(intent);
            }
        });
    }

    private void updateAccountList() {
        Log.d(TAG, "Updating account list (" + Accounts.list.size() + " accounts)");
        View noAccountsText = findViewById(R.id.noAccountsText);

        if (Accounts.list.size() == 0) {
            accountList.setVisibility(View.GONE);
            noAccountsText.setVisibility(View.VISIBLE);
        }
        else {
            accountList.setVisibility(View.VISIBLE);
            noAccountsText.setVisibility(View.GONE);

            ArrayList<String> items = new ArrayList<>();

            for (int i = 0; i < Accounts.list.size(); i++) {
                Account acc = Accounts.list.elementAt(i);

                try {
                    items.add(acc.getDisplayTitle());
                }
                catch (DiscordException e) {
                    Log.e(TAG, "Failed to get account display title", e);
                    items.add("(unknown)");
                }
            }

            ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, items);

            accountList.setAdapter(adapter);
        }
    }

    public void onCreateContextMenu(ContextMenu menu, View v,
        ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        MenuInflater inflater = getMenuInflater();
        inflater.inflate(R.menu.account_list, menu);
    }

    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info =
            (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();

        switch (item.getItemId()) {
            case R.id.accountEdit:
                App.pendingAccount = Accounts.list.elementAt(info.position);
                startActivity(new Intent(this, ConnectionModeActivity.class));
                return true;
            case R.id.accountDelete:
                promptDelete(info.position);
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }

    private void promptDelete(final int position) {
        final Account acc = Accounts.list.elementAt(position);

        String name;
        try {
            name = acc.getDisplayTitle();
        }
        catch (DiscordException e) {
            Log.e(TAG, "Failed to get account name for delete dialog", e);
            name = "(unknown)";
        }

        new AlertDialog.Builder(this).setTitle(R.string.delete_account)
            .setMessage(getResources().getString(R.string.account_delete_warning, name))
            .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    Log.i(TAG, "Deleting account at position " + position);
                    Accounts.list.removeElement(acc);
                    Settings.save(AccountListActivity.this);
                    updateAccountList();
                }
            }).setNegativeButton(android.R.string.no, null).show();
    }
}
