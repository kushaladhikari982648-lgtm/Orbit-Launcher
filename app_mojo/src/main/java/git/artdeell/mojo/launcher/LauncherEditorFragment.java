package git.artdeell.mojo.launcher;

import android.graphics.Color;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

/** Full-screen dashboard editor opened from Settings > Launcher. */
public class LauncherEditorFragment extends Fragment {
    public static final String TAG = "LauncherEditorFragment";

    private LauncherCustomButtonContainer mCanvas;
    private SeekBar mOpacity;
    private TextView mOpacityValue;

    public LauncherEditorFragment() {
        super(R.layout.fragment_launcher_editor);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable android.os.Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mCanvas = view.findViewById(R.id.launcher_editor_canvas);
        mOpacity = view.findViewById(R.id.launcher_opacity_seekbar);
        mOpacityValue = view.findViewById(R.id.launcher_opacity_value);
        mCanvas.setButtons(LauncherLayout.load(requireContext()), true, null, this::editButton);
        populatePalette(view);
        bindOpacity(view);
        view.findViewById(R.id.launcher_save_layout).setOnClickListener(v -> saveLayout());
    }

    private void populatePalette(View view) {
        LinearLayout palette = view.findViewById(R.id.launcher_button_palette);
        palette.removeAllViews();
        for (LauncherLayout.Action action : LauncherLayout.getActions()) {
            Button button = new Button(requireContext());
            button.setText(action.getLabel(requireContext()));
            button.setTextColor(Color.WHITE);
            button.setTextSize(12);
            button.setAllCaps(false);
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            button.setCompoundDrawablePadding(dp(6));
            button.setCompoundDrawablesWithIntrinsicBounds(action.getIconResource(), 0, 0, 0);
            button.setBackgroundResource(R.drawable.orbit_modern_stat);
            button.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(154), dp(48));
            params.setMarginEnd(dp(8));
            button.setLayoutParams(params);
            button.setOnClickListener(v -> addButton(action));
            palette.addView(button);
        }
    }

    private void addButton(LauncherLayout.Action action) {
        if (mCanvas.getButtonSpecs().size() >= LauncherLayout.MAX_BUTTONS) {
            Toast.makeText(requireContext(), R.string.launcher_layout_full, Toast.LENGTH_SHORT).show();
            return;
        }
        int index = mCanvas.getButtonSpecs().size();
        float x = 0.16f + (index % 4) * 0.22f;
        float y = 0.18f + ((index / 4) % 4) * 0.20f;
        mCanvas.addButton(new LauncherLayout.ButtonSpec(action.getId(),
                action.getLabel(requireContext()), x, y));
    }

    private void editButton(LauncherLayout.ButtonSpec spec, Button button) {
        EditText input = new EditText(requireContext());
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48)});
        String current = spec.label == null || spec.label.trim().length() == 0
                ? LauncherLayout.findAction(spec.action).getLabel(requireContext()) : spec.label;
        input.setText(current);
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.launcher_button_label)
                .setView(input)
                .setPositiveButton(R.string.launcher_save_layout, (dialog, which) -> {
                    spec.label = input.getText().toString().trim();
                    button.setText(spec.label.length() == 0
                            ? LauncherLayout.findAction(spec.action).getLabel(requireContext()) : spec.label);
                })
                .setNegativeButton(R.string.launcher_button_remove, (dialog, which) ->
                        mCanvas.removeButton(spec))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private void bindOpacity(View view) {
        int opacity = LauncherLayout.getOpacity(requireContext());
        mOpacity.setMax(85);
        mOpacity.setProgress(opacity - 15);
        updateOpacityLabel(opacity);
        mOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateOpacityLabel(progress + 15);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                updateOpacityLabel(seekBar.getProgress() + 15);
            }
        });
    }

    private void updateOpacityLabel(int opacity) {
        if (mOpacityValue != null) mOpacityValue.setText(getString(R.string.launcher_opacity_value, opacity));
    }

    private void saveLayout() {
        if (getActivity() == null) return;
        int opacity = mOpacity.getProgress() + 15;
        boolean saved = LauncherLayout.save(requireContext(), mCanvas.getButtonSpecs());
        if (!saved) {
            Toast.makeText(requireContext(), R.string.launcher_layout_save_failed, Toast.LENGTH_LONG).show();
            return;
        }
        LauncherLayout.setOpacity(requireContext(), opacity);
        Toast.makeText(requireContext(), R.string.launcher_layout_saved, Toast.LENGTH_LONG).show();
        Tools.backToMainMenu(requireActivity());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
