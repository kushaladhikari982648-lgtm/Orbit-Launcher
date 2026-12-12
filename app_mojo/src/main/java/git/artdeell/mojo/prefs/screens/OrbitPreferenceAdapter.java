package git.artdeell.mojo.prefs.screens;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;

import git.artdeell.mojo.R;

/** Applies the workspace's visual style without replacing preference behavior. */
class OrbitPreferenceAdapter extends PreferenceGroupAdapter {
    OrbitPreferenceAdapter(PreferenceScreen screen) { super(screen); }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position) {
        super.onBindViewHolder(holder, position);
        Preference preference = getItem(position);
        boolean category = preference instanceof PreferenceCategory;
        holder.itemView.setBackground(category ? null : ContextCompat.getDrawable(holder.itemView.getContext(), R.drawable.orbit_preference_row));
        TextView title = (TextView) holder.findViewById(android.R.id.title);
        TextView summary = (TextView) holder.findViewById(android.R.id.summary);
        if (title != null) {
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            title.setTextColor(Color.parseColor(category ? "#B8BEC8" : "#F4F5F7"));
            title.setTextSize(category ? 12 : 14);
        }
        if (summary != null) {
            summary.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            summary.setTextColor(Color.parseColor("#B8BEC8"));
            summary.setTextSize(12);
        }
        styleSwitches(holder.itemView);
    }

    private void styleSwitches(View view) {
        if (view instanceof SwitchCompat) {
            SwitchCompat toggle = (SwitchCompat) view;
            toggle.setThumbTintList(null);
            toggle.setTrackTintList(null);
            toggle.setThumbDrawable(ContextCompat.getDrawable(view.getContext(), R.drawable.orbit_switch_thumb));
            toggle.setTrackDrawable(ContextCompat.getDrawable(view.getContext(), R.drawable.orbit_switch_track));
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) styleSwitches(group.getChildAt(i));
        }
    }
}
