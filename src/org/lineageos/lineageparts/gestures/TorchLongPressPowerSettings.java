/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.ArraySet;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.SelectorWithWidgetPreference;

import lineageos.preference.LineageSystemSettingMainSwitchPreference;
import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.DeviceUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class TorchLongPressPowerSettings extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener, Searchable {

    private static final String KEY_PART = "torch_long_press_power";
    private static final String KEY_ILLUSTRATION = "torch_long_press_power_illustration";
    private static final String KEY_SWITCH = "torch_long_press_power_gesture";
    private static final String KEY_TIMEOUT_CATEGORY = "torch_long_press_power_timeout_category";
    private static final String KEY_FOOTER = "torch_long_press_power_footer";
    private static final String PREF_KEY_PREFIX = "torch_timeout_";

    private final Map<Integer, SelectorWithWidgetPreference> mPreferences = new LinkedHashMap<>();

    private LineageSystemSettingMainSwitchPreference mSwitch;
    private PreferenceCategory mTimeoutCategory;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.torch_long_press_power_gesture_settings);

        final PreferenceScreen screen = getPreferenceScreen();
        mSwitch = screen.findPreference(KEY_SWITCH);
        mTimeoutCategory = screen.findPreference(KEY_TIMEOUT_CATEGORY);

        if (mTimeoutCategory != null) {
            mTimeoutCategory.removeAll();
            mPreferences.clear();

            final String[] entries = getResources().getStringArray(
                    R.array.torch_long_press_power_timeout_entries);
            final String[] values = getResources().getStringArray(
                    R.array.torch_long_press_power_timeout_values);

            for (int i = 0; i < values.length; i++) {
                final int value = Integer.parseInt(values[i]);
                SelectorWithWidgetPreference pref =
                        new SelectorWithWidgetPreference(mTimeoutCategory.getContext());
                pref.setKey(PREF_KEY_PREFIX + value);
                pref.setTitle(entries[i]);
                pref.setOnClickListener(this);
                mTimeoutCategory.addPreference(pref);
                mPreferences.put(value, pref);
            }
        }

        watch(LineageSettings.System.getUriFor(
                        LineageSettings.System.TORCH_LONG_PRESS_POWER_GESTURE),
                LineageSettings.System.getUriFor(
                        LineageSettings.System.TORCH_LONG_PRESS_POWER_TIMEOUT));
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
                LineageSettings.System.putInt(getContentResolver(),
                        LineageSettings.System.TORCH_LONG_PRESS_POWER_TIMEOUT, entry.getKey());
                break;
            }
        }
    }

    private void updateState() {
        final Context context = getActivity();
        if (context == null) {
            return;
        }
        final boolean enabled = LineageSettings.System.getInt(context.getContentResolver(),
                LineageSettings.System.TORCH_LONG_PRESS_POWER_GESTURE, 0) != 0;
        final int currentTimeout = LineageSettings.System.getInt(context.getContentResolver(),
                LineageSettings.System.TORCH_LONG_PRESS_POWER_TIMEOUT, 0);

        if (mSwitch != null && mSwitch.isChecked() != enabled) {
            mSwitch.setChecked(enabled);
        }

        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : mPreferences.entrySet()) {
            final SelectorWithWidgetPreference pref = entry.getValue();
            final boolean isChecked = entry.getKey() == currentTimeout;
            if (pref.isChecked() != isChecked) {
                pref.setChecked(isChecked);
            }
            pref.setEnabled(enabled);
        }
    }

    public static boolean isTorchLongPressPowerGestureAvailable(Context context) {
        if (!DeviceUtils.hasPowerKey()) {
            return false;
        }
        if (!context.getResources().getBoolean(
                com.android.internal.R.bool.config_supportLongPressPowerWhenNonInteractive)) {
            return false;
        }
        return DeviceUtils.deviceSupportsFlashLight(context);
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final boolean enabled = LineageSettings.System.getInt(context.getContentResolver(),
                LineageSettings.System.TORCH_LONG_PRESS_POWER_GESTURE, 0) != 0;
        if (!enabled) {
            return context.getString(R.string.disabled);
        }
        final int timeout = LineageSettings.System.getInt(context.getContentResolver(),
                LineageSettings.System.TORCH_LONG_PRESS_POWER_TIMEOUT, 0);
        final String[] entries = context.getResources().getStringArray(
                R.array.torch_long_press_power_timeout_entries);
        final String[] values = context.getResources().getStringArray(
                R.array.torch_long_press_power_timeout_values);
        for (int i = 0; i < values.length; i++) {
            if (Integer.parseInt(values[i]) == timeout) {
                return entries[i];
            }
        }
        return context.getString(R.string.torch_long_press_power_timeout_never);
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_ILLUSTRATION);
            result.add(KEY_FOOTER);
            if (!isTorchLongPressPowerGestureAvailable(context)) {
                result.add(KEY_PART);
                result.add(KEY_SWITCH);
                result.add(KEY_TIMEOUT_CATEGORY);
            }
            return result;
        }
    };
}
