package com.monsef64.materialcord;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.monsef64.materialcord.core.model.Message;
import com.monsef64.materialcord.core.model.User;

import java.util.Vector;

/** A small, defensive row renderer for the inbox mention list. */
public class InboxMessageAdapter extends BaseAdapter {
    private final Context context;
    private final Account account;
    private final Vector<Message> messages;
    private final LayoutInflater inflater;

    public InboxMessageAdapter(Context context, Account account, Vector<Message> messages) {
        this.context = context;
        this.account = account;
        this.messages = messages;
        this.inflater = LayoutInflater.from(context);
    }

    @Override
    public int getCount() {
        return messages == null ? 0 : messages.size();
    }

    @Override
    public Message getItem(int position) {
        return messages.elementAt(position);
    }

    @Override
    public long getItemId(int position) {
        Message message = getItem(position);
        return message == null ? position : message.id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) row = inflater.inflate(R.layout.inbox_message, parent, false);

        ImageView avatar = (ImageView) row.findViewById(R.id.inboxAvatar);
        TextView authorView = (TextView) row.findViewById(R.id.inboxAuthor);
        TextView contentView = (TextView) row.findViewById(R.id.inboxContent);
        TextView timestampView = (TextView) row.findViewById(R.id.inboxTimestamp);
        Message message = getItem(position);
        User author = message == null ? null : message.author;

        Glide.clear(avatar);
        avatar.setImageResource(R.mipmap.ic_launcher);
        if (author != null) {
            String authorName = author.name;
            if (authorName == null || authorName.length() == 0) authorName = author.username;
            authorView.setText(authorName == null ? context.getString(R.string.unknown) : authorName);

            if (account != null) {
                String url = account.getCdnAssetUrl(author.getAvatarUrl(account.getCdnUrl(),
                    Settings.clientConfig.getAvatarDownloadSize()));
                if (url != null) {
                    Glide.with(context).load(url).placeholder(R.mipmap.ic_launcher)
                        .error(R.mipmap.ic_launcher).into(avatar);
                }
            }
        }
        else {
            authorView.setText(R.string.unknown);
        }

        String content = message == null ? "" : message.content;
        if (content == null || content.trim().length() == 0) {
            content = context.getString(R.string.no_content);
        }
        contentView.setText(content);
        timestampView.setText(message == null ? "" : message.getTimestamp(Settings.use12hTime));
        return row;
    }
}
