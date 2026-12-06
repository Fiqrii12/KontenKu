package com.fiqrialwan.kontenku;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.text.DateFormat;
import java.util.Objects;

public class ContentAdapter
        extends ListAdapter<ContentItem, ContentAdapter.ContentHolder> {

    private static final int[] STATUS_COLORS = {
            R.color.studio_yellow,
            R.color.studio_coral,
            R.color.studio_blue,
            R.color.studio_mint
    };

    private static final DiffUtil.ItemCallback<ContentItem> DIFF =
            new DiffUtil.ItemCallback<ContentItem>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull ContentItem oldItem,
                        @NonNull ContentItem newItem
                ) {
                    return Objects.equals(oldItem.id, newItem.id);
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull ContentItem oldItem,
                        @NonNull ContentItem newItem
                ) {
                    return Objects.equals(oldItem.title, newItem.title)
                            && Objects.equals(oldItem.platform, newItem.platform)
                            && Objects.equals(oldItem.category, newItem.category)
                            && Objects.equals(oldItem.status, newItem.status)
                            && Objects.equals(oldItem.notes, newItem.notes)
                            && Objects.equals(oldItem.scheduledAt, newItem.scheduledAt);
                }
            };

    public ContentAdapter() {
        super(DIFF);
        setStateRestorationPolicy(
                RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        );
    }

    @NonNull
    @Override
    public ContentHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_content, parent, false);

        ContentHolder holder = new ContentHolder(itemView);

        itemView.setOnClickListener(view -> {
            int position = holder.getBindingAdapterPosition();

            if (position == RecyclerView.NO_POSITION) {
                return;
            }

            ContentItem content = getItem(position);
            Context context = view.getContext();

            Intent intent = new Intent(context, ContentDetailActivity.class);
            intent.putExtra(ContentDetailActivity.EXTRA_CONTENT_ID, content.id);
            context.startActivity(intent);
        });

        return holder;
    }

    @Override
    public void onBindViewHolder(
            @NonNull ContentHolder holder,
            int position
    ) {
        ContentItem content = getItem(position);
        Context context = holder.itemView.getContext();

        holder.title.setText(content.title);
        holder.meta.setText(context.getString(
                R.string.content_meta,
                content.platform,
                content.category
        ));

        String notes = content.notes == null ? "" : content.notes.trim();
        holder.notes.setText(notes);
        holder.notes.setVisibility(notes.isEmpty() ? View.GONE : View.VISIBLE);

        holder.status.setText(context.getString(
                R.string.content_status_display,
                content.status
        ));

        String date = content.scheduledAt == null
                ? context.getString(R.string.content_date_missing)
                : DateFormat.getDateInstance(DateFormat.LONG, java.util.Locale.forLanguageTag("id-ID"))
                .format(content.scheduledAt.toDate());

        holder.date.setText(context.getString(R.string.content_date_display, date));

        int colorResource = R.color.studio_surface;
        for (int i = 0; i < holder.statusNames.length && i < STATUS_COLORS.length; i++) {
            if (holder.statusNames[i].equals(content.status)) {
                colorResource = STATUS_COLORS[i];
                break;
            }
        }

        holder.cardFace.setColor(ContextCompat.getColor(context, colorResource));
    }

    static class ContentHolder extends RecyclerView.ViewHolder {

        final TextView title;
        final TextView meta;
        final TextView notes;
        final TextView status;
        final TextView date;
        final GradientDrawable cardFace;
        final String[] statusNames;

        ContentHolder(@NonNull View itemView) {
            super(itemView);

            title = itemView.findViewById(R.id.tvContentTitle);
            meta = itemView.findViewById(R.id.tvContentMeta);
            notes = itemView.findViewById(R.id.tvContentNotesPreview);
            status = itemView.findViewById(R.id.tvContentStatus);
            date = itemView.findViewById(R.id.tvContentDate);

            LayerDrawable background =
                    (LayerDrawable) itemView.getBackground().mutate();
            cardFace = (GradientDrawable)
                    background.findDrawableByLayerId(R.id.studioCardFace);

            statusNames = itemView.getResources()
                    .getStringArray(R.array.content_statuses);
        }
    }
}