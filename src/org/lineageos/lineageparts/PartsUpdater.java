/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod Project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.lineageparts;

import static lineageos.preference.PartsList.EXTRA_PART;
import static lineageos.preference.RemotePreference.EXTRA_CHECKED;
import static lineageos.preference.RemotePreference.EXTRA_KEY;
import static lineageos.preference.RemotePreference.EXTRA_SUMMARY;
import static lineageos.preference.RemotePreference.EXTRA_WATCH_URI;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import lineageos.preference.PartInfo;
import lineageos.preference.PartsList;
import lineageos.preference.RemotePreferenceUpdater;
import lineageos.preference.SettingsHelper;

import java.lang.reflect.Field;

/**
 * PartsRefresher keeps remote UI clients up to date with any changes in the
 * state of the Part which should be reflected immediately. For preferences,
 * the clear use case is refreshing the summary.
 * <p>
 * This works in conjunction with LineagePartsPreference, which will send an
 * ordered broadcast requesting updated information. The part will be
 * looked up, and checked for a static SUMMARY_INFO field. If an
 * instance of SummaryInfo is found in this field, the result of the
 * broadcast will be updated with the new information.
 * <p>
 * Parts can also call refreshPart to send an asynchronous update to any
 * active remote components via broadcast.
 */
public class PartsUpdater extends RemotePreferenceUpdater {

    private static final String TAG = PartsUpdater.class.getSimpleName();

    public static final String FIELD_NAME_SUMMARY_PROVIDER = "SUMMARY_PROVIDER";
    public static final String FIELD_NAME_SWITCH_PROVIDER = "SWITCH_PROVIDER";

    private static final boolean DEBUG = Log.isLoggable(TAG, Log.VERBOSE);

    private Class<?> getRefreshableClass(PartInfo pi) {
        final Class<?> clazz;
        try {
            clazz = Class.forName(pi.getFragmentClass());
        } catch (ClassNotFoundException e) {
            Log.d(TAG, "Cannot find class: " + pi.getFragmentClass());
            return null;
        }

        if (!Refreshable.class.isAssignableFrom(clazz)) {
            return null;
        }
        return clazz;
    }

    private <T> T getPartProvider(Class<?> clazz, String fieldName, Class<T> type) {
        if (clazz == null) {
            return null;
        }
        try {
            final Field f = clazz.getField(fieldName);
            return type.cast(f.get(null));
        } catch (Exception e) {
            // ignore
        }
        return null;
    }

    @Override
    protected boolean onSetChecked(Context context, String key, boolean checked) {
        final PartInfo pi = PartsList.get(context).getPartInfo(key);
        if (pi == null) {
            Log.w(TAG, "Part not found: " + key);
            return false;
        }

        final Refreshable.SwitchProvider sw = getPartProvider(
                getRefreshableClass(pi), FIELD_NAME_SWITCH_PROVIDER,
                Refreshable.SwitchProvider.class);
        if (sw == null) {
            return false;
        }

        return sw.setChecked(context, key, checked);
    }

    @Override
    protected boolean fillResultExtras(Context context, String key, Bundle bundle) {
        final PartInfo pi = PartsList.get(context).getPartInfo(key);
        if (pi == null) {
            Log.w(TAG, "Part not found: " + key);
            return false;
        }

        bundle.putString(EXTRA_KEY, key);

        final Class<?> clazz = getRefreshableClass(pi);
        final Refreshable.SummaryProvider si = getPartProvider(
                clazz, FIELD_NAME_SUMMARY_PROVIDER, Refreshable.SummaryProvider.class);
        if (si != null) {
            pi.setSummary(si.getSummary(context, key));
            bundle.putString(EXTRA_SUMMARY, pi.getSummary());
        }

        final Refreshable.SwitchProvider sw = getPartProvider(
                clazz, FIELD_NAME_SWITCH_PROVIDER, Refreshable.SwitchProvider.class);
        if (sw != null) {
            bundle.putBoolean(EXTRA_CHECKED, sw.isChecked(context, key));
            final Uri watchUri = sw.getWatchUri(context, key);
            if (watchUri != null) {
                bundle.putString(EXTRA_WATCH_URI, watchUri.toString());
            }
        }

        if (DEBUG) Log.d(TAG, "fillResultExtras key=" + key + " part=" + pi);

        bundle.putParcelable(EXTRA_PART, pi);
        return true;
    }

    public interface Refreshable extends SettingsHelper.OnSettingsChangeListener {
        interface SummaryProvider {
            String getSummary(Context context, String key);
        }

        interface SwitchProvider {
            boolean isChecked(Context context, String key);
            boolean setChecked(Context context, String key, boolean checked);

            default Uri getWatchUri(Context context, String key) {
                return null;
            }
        }
    }
}
