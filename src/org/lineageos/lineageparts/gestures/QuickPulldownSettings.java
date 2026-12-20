/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.util.ArraySet;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.IllustrationPreference;
import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.ResourceUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class QuickPulldownSettings extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener, Searchable {

    private static final String SHARED_PREF_NAME = "qs_quick_pulldown_prefs";
    private static final String PREF_LAST_PULLDOWN_SIDE = "qs_quick_pulldown_last_side";

    private static final String KEY_ILLUSTRATION = "qs_quick_pulldown_illustration";
    private static final String KEY_SWITCH = "qs_quick_pulldown_switch";
    private static final String KEY_SIDE_CATEGORY = "qs_quick_pulldown_side_category";
    private static final String KEY_FOOTER = "qs_quick_pulldown_footer";
    private static final String PREF_KEY_PREFIX = "qs_quick_pulldown_side_";

    private static final int PULLDOWN_DIR_NONE = 0;
    private static final int PULLDOWN_DIR_RIGHT = 1;
    private static final int PULLDOWN_DIR_LEFT = 2;

    private final Map<Integer, SelectorWithWidgetPreference> mPreferences = new LinkedHashMap<>();

    private IllustrationPreference mIllustration;
    private MainSwitchPreference mSwitch;
    private PreferenceCategory mSideCategory;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.quick_pulldown_gesture_settings);

        final PreferenceScreen screen = getPreferenceScreen();
        mIllustration = screen.findPreference(KEY_ILLUSTRATION);
        mSwitch = screen.findPreference(KEY_SWITCH);
        if (mSwitch != null) {
            mSwitch.setOnPreferenceChangeListener((preference, newValue) ->
                    setPulldownEnabled(requireContext(), (Boolean) newValue));
        }

        mSideCategory = screen.findPreference(KEY_SIDE_CATEGORY);
        if (mSideCategory != null) {
            mSideCategory.removeAll();
            mPreferences.clear();

            final Resources res = getResources();
            final int entriesRes = ResourceUtils.isRtlMode(res)
                    ? R.array.status_bar_quick_qs_pulldown_entries_rtl
                    : R.array.status_bar_quick_qs_pulldown_entries;
            final String[] entries = res.getStringArray(entriesRes);
            final String[] values = res.getStringArray(R.array.status_bar_quick_qs_pulldown_values);

            for (int i = 0; i < values.length; i++) {
                final int value = Integer.parseInt(values[i]);
                if (value == PULLDOWN_DIR_NONE) {
                    continue;
                }
                final SelectorWithWidgetPreference pref =
                        new SelectorWithWidgetPreference(mSideCategory.getContext());
                pref.setKey(PREF_KEY_PREFIX + value);
                pref.setTitle(entries[i]);
                pref.setOnClickListener(this);
                mSideCategory.addPreference(pref);
                mPreferences.put(value, pref);
            }
        }

        watch(LineageSettings.System.getUriFor(LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN));
    }

    @Override
    public void onResume() {
        super.onResume();
        updateState();
    }

    @Override
    public void onSettingsChanged(Uri contentUri) {
        super.onSettingsChanged(contentUri);
        if (contentUri != null) {
            updateState();
        }
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference preference) {
        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : mPreferences.entrySet()) {
            if (entry.getValue() == preference) {
                setPulldownMode(requireContext(), entry.getKey());
                break;
            }
        }
    }

    private void updateState() {
        final Context context = getActivity();
        if (context == null) {
            return;
        }
        final int mode = getPulldownMode(context);
        final boolean isEnabled = mode != PULLDOWN_DIR_NONE;
        final int selectedValue;
        if (isEnabled) {
            saveLastSide(context, mode);
            selectedValue = mode;
        } else {
            selectedValue = getLastSide(context);
        }

        if (mIllustration != null) {
            final boolean isRtl = ResourceUtils.isRtlMode(context.getResources());
            final boolean isLeftEdge = (selectedValue == PULLDOWN_DIR_LEFT) ^ isRtl;
            mIllustration.setLottieAnimationResId(isLeftEdge
                    ? R.raw.lottie_shade_panels_separate_rtl
                    : R.raw.lottie_shade_panels_separate_ltr);
        }

        if (mSwitch != null && mSwitch.isChecked() != isEnabled) {
            mSwitch.setChecked(isEnabled);
        }

        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : mPreferences.entrySet()) {
            final SelectorWithWidgetPreference pref = entry.getValue();
            final boolean isChecked = entry.getKey() == selectedValue;
            if (pref.isChecked() != isChecked) {
                pref.setChecked(isChecked);
            }
            pref.setEnabled(isEnabled);
        }
    }

    private static int getPulldownMode(Context context) {
        return LineageSettings.System.getInt(context.getContentResolver(),
                LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN, PULLDOWN_DIR_NONE);
    }

    private static int getLastSide(Context context) {
        final SharedPreferences prefs = context.getSharedPreferences(
                SHARED_PREF_NAME, Context.MODE_PRIVATE);
        final int saved = prefs.getInt(PREF_LAST_PULLDOWN_SIDE, PULLDOWN_DIR_RIGHT);
        return saved != PULLDOWN_DIR_NONE ? saved : PULLDOWN_DIR_RIGHT;
    }

    private static void saveLastSide(Context context, int side) {
        if (side != PULLDOWN_DIR_NONE) {
            context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(PREF_LAST_PULLDOWN_SIDE, side)
                    .apply();
        }
    }

    private static boolean setPulldownMode(Context context, int mode) {
        saveLastSide(context, mode);
        return LineageSettings.System.putInt(context.getContentResolver(),
                LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN, mode);
    }

    private static boolean setPulldownEnabled(Context context, boolean enabled) {
        final int current = getPulldownMode(context);
        if (enabled) {
            final int target = current != PULLDOWN_DIR_NONE ? current : getLastSide(context);
            return LineageSettings.System.putInt(context.getContentResolver(),
                    LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN, target);
        }
        saveLastSide(context, current);
        return LineageSettings.System.putInt(context.getContentResolver(),
                LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN, PULLDOWN_DIR_NONE);
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final int mode = getPulldownMode(context);
        final Resources res = context.getResources();
        switch (mode) {
            case PULLDOWN_DIR_RIGHT:
            case PULLDOWN_DIR_LEFT:
                final boolean isRtl = ResourceUtils.isRtlMode(res);
                final int sideRes = (mode == PULLDOWN_DIR_LEFT) ^ isRtl
                        ? R.string.status_bar_quick_qs_pulldown_summary_left
                        : R.string.status_bar_quick_qs_pulldown_summary_right;
                return res.getString(R.string.status_bar_quick_qs_pulldown_summary,
                        res.getString(sideRes));
            case PULLDOWN_DIR_NONE:
            default:
                return res.getString(R.string.status_bar_quick_qs_pulldown_off);
        }
    };

    public static final SwitchProvider SWITCH_PROVIDER = new SwitchProvider() {
        @Override
        public boolean isChecked(Context context, String key) {
            return getPulldownMode(context) != PULLDOWN_DIR_NONE;
        }

        @Override
        public boolean setChecked(Context context, String key, boolean checked) {
            return setPulldownEnabled(context, checked);
        }

        @Override
        public Uri getWatchUri(Context context, String key) {
            return LineageSettings.System.getUriFor(
                    LineageSettings.System.STATUS_BAR_QUICK_QS_PULLDOWN);
        }
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_ILLUSTRATION);
            result.add(KEY_FOOTER);
            return result;
        }
    };
}
