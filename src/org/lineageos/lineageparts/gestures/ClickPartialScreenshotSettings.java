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

public class ClickPartialScreenshotSettings extends SettingsPreferenceFragment
        implements Searchable {

    private static final String KEY_PART = "click_partial_screenshot_settings";
    private static final String KEY_ILLUSTRATION = "click_partial_screenshot_illustration";
    private static final String KEY_PARTIAL_SCREENSHOT =
            LineageSettings.System.CLICK_PARTIAL_SCREENSHOT;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        addPreferencesFromResource(R.xml.click_partial_screenshot_gesture_settings);

        watch(LineageSettings.System.getUriFor(KEY_PARTIAL_SCREENSHOT));
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final boolean enabled = LineageSettings.System.getInt(context.getContentResolver(),
                KEY_PARTIAL_SCREENSHOT, 0) != 0;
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
                result.add(KEY_PARTIAL_SCREENSHOT);
            }
            return result;
        }
    };
}
