/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.content.res.Resources;
import android.hardware.display.AmbientDisplayConfiguration;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.ArraySet;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class TapToWakeSettings extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener, Searchable {

    private static final String KEY_ILLUSTRATION = "tap_to_wake_illustration";
    private static final String KEY_SWITCH = "tap_to_wake_switch";
    private static final String KEY_MODE_CATEGORY = "tap_to_wake_mode_category";
    private static final String KEY_FOOTER = "tap_to_wake_footer";
    private static final String PREF_KEY_PREFIX = "tap_to_wake_mode_";

    private static final int MODE_WAKE = 0;
    private static final int MODE_CHECK_PHONE = 1;

    private final Map<Integer, SelectorWithWidgetPreference> mPreferences = new LinkedHashMap<>();

    private MainSwitchPreference mSwitch;
    private PreferenceCategory mModeCategory;
    private boolean mAmbientAvailable;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.tap_to_wake_settings);

        final Context context = requireContext();
        mAmbientAvailable = new AmbientDisplayConfiguration(context).pulseOnNotificationAvailable();

        final PreferenceScreen screen = getPreferenceScreen();
        mSwitch = screen.findPreference(KEY_SWITCH);
        if (mSwitch != null) {
            mSwitch.setOnPreferenceChangeListener((preference, newValue) ->
                    setTapToWakeEnabled(context, (Boolean) newValue));
        }

        mModeCategory = screen.findPreference(KEY_MODE_CATEGORY);
        if (mModeCategory != null) {
            mModeCategory.removeAll();
            mPreferences.clear();

            addModePreference(MODE_WAKE,
                    R.string.tap_to_wake_mode_wake,
                    R.string.tap_to_wake_mode_wake_summary);
            if (mAmbientAvailable) {
                addModePreference(MODE_CHECK_PHONE,
                        R.string.tap_to_wake_mode_check_phone,
                        R.string.tap_to_wake_mode_check_phone_summary);
            }
        }

        watch(Settings.Secure.getUriFor(Settings.Secure.DOUBLE_TAP_TO_WAKE));
        watch(Settings.Secure.getUriFor(Settings.Secure.DOUBLE_TAP_TO_WAKE_AMBIENT));
    }

    private void addModePreference(int mode, int titleRes, int summaryRes) {
        final SelectorWithWidgetPreference pref =
                new SelectorWithWidgetPreference(mModeCategory.getContext());
        pref.setKey(PREF_KEY_PREFIX + mode);
        pref.setTitle(titleRes);
        pref.setSummary(summaryRes);
        pref.setOnClickListener(this);
        mModeCategory.addPreference(pref);
        mPreferences.put(mode, pref);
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
                setTapToWakeMode(requireContext(), entry.getKey());
                break;
            }
        }
    }

    private void updateState() {
        final Context context = getActivity();
        if (context == null) {
            return;
        }
        final boolean isEnabled = isTapToWakeEnabled(context);
        final int selectedMode = mAmbientAvailable ? getTapToWakeMode(context) : MODE_WAKE;

        if (mSwitch != null && mSwitch.isChecked() != isEnabled) {
            mSwitch.setChecked(isEnabled);
        }

        for (Map.Entry<Integer, SelectorWithWidgetPreference> entry : mPreferences.entrySet()) {
            final SelectorWithWidgetPreference pref = entry.getValue();
            final boolean isChecked = entry.getKey() == selectedMode;
            if (pref.isChecked() != isChecked) {
                pref.setChecked(isChecked);
            }
            pref.setEnabled(isEnabled);
        }
    }

    private static boolean isTapToWakeEnabled(Context context) {
        return Settings.Secure.getInt(context.getContentResolver(),
                Settings.Secure.DOUBLE_TAP_TO_WAKE, 0) != 0;
    }

    private static boolean setTapToWakeEnabled(Context context, boolean enabled) {
        return Settings.Secure.putInt(context.getContentResolver(),
                Settings.Secure.DOUBLE_TAP_TO_WAKE, enabled ? 1 : 0);
    }

    private static int getTapToWakeMode(Context context) {
        return Settings.Secure.getInt(context.getContentResolver(),
                Settings.Secure.DOUBLE_TAP_TO_WAKE_AMBIENT, MODE_WAKE) != 0
                ? MODE_CHECK_PHONE : MODE_WAKE;
    }

    private static boolean setTapToWakeMode(Context context, int mode) {
        return Settings.Secure.putInt(context.getContentResolver(),
                Settings.Secure.DOUBLE_TAP_TO_WAKE_AMBIENT, mode == MODE_CHECK_PHONE ? 1 : 0);
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final Resources res = context.getResources();
        if (!isTapToWakeEnabled(context)) {
            return res.getString(R.string.tap_to_wake_summary_off);
        }
        final boolean ambientAvailable =
                new AmbientDisplayConfiguration(context).pulseOnNotificationAvailable();
        final int modeRes = (ambientAvailable && getTapToWakeMode(context) == MODE_CHECK_PHONE)
                ? R.string.tap_to_wake_mode_check_phone
                : R.string.tap_to_wake_mode_wake;
        return res.getString(R.string.tap_to_wake_summary_on, res.getString(modeRes));
    };

    public static final SwitchProvider SWITCH_PROVIDER = new SwitchProvider() {
        @Override
        public boolean isChecked(Context context, String key) {
            return isTapToWakeEnabled(context);
        }

        @Override
        public boolean setChecked(Context context, String key, boolean checked) {
            return setTapToWakeEnabled(context, checked);
        }

        @Override
        public Uri getWatchUri(Context context, String key) {
            return Settings.Secure.getUriFor(Settings.Secure.DOUBLE_TAP_TO_WAKE);
        }
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_ILLUSTRATION);
            result.add(KEY_FOOTER);
            if (!context.getResources().getBoolean(
                    com.android.internal.R.bool.config_supportDoubleTapWake)) {
                result.add(KEY_SWITCH);
                result.add(KEY_MODE_CATEGORY);
            }
            return result;
        }
    };
}
