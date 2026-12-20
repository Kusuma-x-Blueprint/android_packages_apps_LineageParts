/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;

import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.DeviceUtils;

import java.util.Set;

public class VolumeButtonMusicControlsSettings extends SettingsPreferenceFragment
        implements Searchable {

    private static final String KEY_PART = "volume_button_music_controls";
    private static final String KEY_ILLUSTRATION = "volume_button_music_controls_illustration";
    private static final String KEY_MUSIC_CONTROLS = LineageSettings.System.VOLBTN_MUSIC_CONTROLS;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.volume_button_music_controls_gesture_settings);

        watch(LineageSettings.System.getUriFor(KEY_MUSIC_CONTROLS));
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final boolean enabled = LineageSettings.System.getInt(context.getContentResolver(),
                KEY_MUSIC_CONTROLS, 1) != 0;
        return context.getString(enabled ? R.string.on : R.string.off);
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_ILLUSTRATION);
            if (!DeviceUtils.hasVolumeKeys(context)) {
                result.add(KEY_PART);
                result.add(KEY_MUSIC_CONTROLS);
            }
            return result;
        }
    };
}
