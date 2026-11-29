/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.statusbar;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.util.ArraySet;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class QsBrightnessSliderSettings extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener, Searchable {

    private static final String SHARED_PREF_NAME = "qs_brightness_slider_prefs";
    private static final String PREF_LAST_SHOW_MODE = "qs_show_brightness_slider_last_mode";

    private static final String KEY_SWITCH = "qs_brightness_slider_switch";
    private static final String KEY_SHOW_CATEGORY = "qs_brightness_slider_show_category";
    private static final String KEY_POSITION_CATEGORY = "qs_brightness_slider_position_category";
    private static final String KEY_AUTO_BRIGHTNESS_CATEGORY = "qs_show_auto_brightness_category";
    private static final String KEY_AUTO_BRIGHTNESS = "qs_show_auto_brightness";
    private static final String KEY_FOOTER = "qs_brightness_slider_footer";

    private static final String PREF_SHOW_KEY_PREFIX = "qs_brightness_slider_show_";
    private static final String PREF_POSITION_KEY_PREFIX = "qs_brightness_slider_position_";

    private static final int SLIDER_OFF = 0;
    private static final int SLIDER_EXPANDED = 1;
    private static final int SLIDER_ALWAYS = 2;

    private static final int POSITION_TOP = 0;

    private final Map<Integer, SelectorWithWidgetPreference> mShowPreferences =
            new LinkedHashMap<>();
    private final Map<Integer, SelectorWithWidgetPreference> mPositionPreferences =
            new LinkedHashMap<>();

    private MainSwitchPreference mSwitch;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.qs_brightness_slider_settings);

        final PreferenceScreen screen = getPreferenceScreen();
        mSwitch = screen.findPreference(KEY_SWITCH);
        if (mSwitch != null) {
            mSwitch.setOnPreferenceChangeListener((preference, newValue) ->
                    setSliderEnabled(requireContext(), (Boolean) newValue));
        }

        if (!getResources().getBoolean(
                com.android.internal.R.bool.config_automatic_brightness_available)) {
            final PreferenceCategory autoBrightnessCategory =
                    screen.findPreference(KEY_AUTO_BRIGHTNESS_CATEGORY);
            if (autoBrightnessCategory != null) {
                screen.removePreference(autoBrightnessCategory);
            }
        }

        populateRadioCategory(screen.findPreference(KEY_SHOW_CATEGORY),
                R.array.status_bar_brightness_slider_show_entries,
                R.array.status_bar_brightness_slider_show_values,
                PREF_SHOW_KEY_PREFIX, mShowPreferences);
        populateRadioCategory(screen.findPreference(KEY_POSITION_CATEGORY),
                R.array.status_bar_brightness_slider_position_entries,
                R.array.status_bar_brightness_slider_position_values,
                PREF_POSITION_KEY_PREFIX, mPositionPreferences);

        watch(LineageSettings.Secure.getUriFor(LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER),
                LineageSettings.Secure.getUriFor(
                        LineageSettings.Secure.QS_BRIGHTNESS_SLIDER_POSITION));
    }

    private void populateRadioCategory(PreferenceCategory category, int entriesResId,
            int valuesResId, String keyPrefix, Map<Integer, SelectorWithWidgetPreference> target) {
        if (category == null) {
            return;
        }
        category.removeAll();
        target.clear();

        final Resources res = getResources();
        final String[] entries = res.getStringArray(entriesResId);
        final String[] values = res.getStringArray(valuesResId);
        for (int i = 0; i < values.length; i++) {
            final int value = Integer.parseInt(values[i]);
            final SelectorWithWidgetPreference pref =
                    new SelectorWithWidgetPreference(category.getContext());
            pref.setKey(keyPrefix + value);
            pref.setTitle(entries[i]);
            pref.setOnClickListener(this);
            category.addPreference(pref);
            target.put(value, pref);
        }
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
        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : mShowPreferences.entrySet()) {
            if (entry.getValue() == preference) {
                setShowMode(requireContext(), entry.getKey());
                return;
            }
        }
        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry :
                mPositionPreferences.entrySet()) {
            if (entry.getValue() == preference) {
                LineageSettings.Secure.putInt(requireContext().getContentResolver(),
                        LineageSettings.Secure.QS_BRIGHTNESS_SLIDER_POSITION, entry.getKey());
                return;
            }
        }
    }

    private void updateState() {
        final Context context = getActivity();
        if (context == null) {
            return;
        }
        final int mode = getShowMode(context);
        final boolean isEnabled = mode != SLIDER_OFF;
        final int selectedShowMode;
        if (isEnabled) {
            saveLastShowMode(context, mode);
            selectedShowMode = mode;
        } else {
            selectedShowMode = getLastShowMode(context);
        }

        if (mSwitch != null && mSwitch.isChecked() != isEnabled) {
            mSwitch.setChecked(isEnabled);
        }

        updateRadioGroup(mShowPreferences, selectedShowMode, isEnabled);
        updateRadioGroup(mPositionPreferences, getSliderPosition(context), isEnabled);
    }

    private static void updateRadioGroup(Map<Integer, SelectorWithWidgetPreference> prefs,
            int selectedValue, boolean enabled) {
        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : prefs.entrySet()) {
            final SelectorWithWidgetPreference pref = entry.getValue();
            final boolean isChecked = entry.getKey() == selectedValue;
            if (pref.isChecked() != isChecked) {
                pref.setChecked(isChecked);
            }
            pref.setEnabled(enabled);
        }
    }

    private static int getShowMode(Context context) {
        return LineageSettings.Secure.getInt(context.getContentResolver(),
                LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER, SLIDER_EXPANDED);
    }

    private static int getSliderPosition(Context context) {
        return LineageSettings.Secure.getInt(context.getContentResolver(),
                LineageSettings.Secure.QS_BRIGHTNESS_SLIDER_POSITION, POSITION_TOP);
    }

    private static int getLastShowMode(Context context) {
        final SharedPreferences prefs = context.getSharedPreferences(
                SHARED_PREF_NAME, Context.MODE_PRIVATE);
        final int saved = prefs.getInt(PREF_LAST_SHOW_MODE, SLIDER_EXPANDED);
        return saved != SLIDER_OFF ? saved : SLIDER_EXPANDED;
    }

    private static void saveLastShowMode(Context context, int mode) {
        if (mode != SLIDER_OFF) {
            context.getSharedPreferences(SHARED_PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(PREF_LAST_SHOW_MODE, mode)
                    .apply();
        }
    }

    private static boolean setShowMode(Context context, int mode) {
        saveLastShowMode(context, mode);
        return LineageSettings.Secure.putInt(context.getContentResolver(),
                LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER, mode);
    }

    private static boolean setSliderEnabled(Context context, boolean enabled) {
        final int current = getShowMode(context);
        if (enabled) {
            final int target = current != SLIDER_OFF ? current : getLastShowMode(context);
            return LineageSettings.Secure.putInt(context.getContentResolver(),
                    LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER, target);
        }
        saveLastShowMode(context, current);
        return LineageSettings.Secure.putInt(context.getContentResolver(),
                LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER, SLIDER_OFF);
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final int mode = getShowMode(context);
        if (mode == SLIDER_OFF) {
            return context.getString(R.string.status_bar_brightness_slider_off);
        } else if (mode == SLIDER_ALWAYS) {
            return context.getString(R.string.status_bar_brightness_slider_show_always);
        }
        return context.getString(R.string.status_bar_brightness_slider_show_expanded);
    };

    public static final SwitchProvider SWITCH_PROVIDER = new SwitchProvider() {
        @Override
        public boolean isChecked(Context context, String key) {
            return getShowMode(context) != SLIDER_OFF;
        }

        @Override
        public boolean setChecked(Context context, String key, boolean checked) {
            return setSliderEnabled(context, checked);
        }

        @Override
        public Uri getWatchUri(Context context, String key) {
            return LineageSettings.Secure.getUriFor(
                    LineageSettings.Secure.QS_SHOW_BRIGHTNESS_SLIDER);
        }
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_FOOTER);
            if (!context.getResources().getBoolean(
                    com.android.internal.R.bool.config_automatic_brightness_available)) {
                result.add(KEY_AUTO_BRIGHTNESS);
            }
            return result;
        }
    };
}
