/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.applications;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.preference.CheckBoxPreference;
import androidx.preference.PreferenceScreen;

import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.PartsUpdater;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProtectedAppsSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String KEY_PROTECTED_APPS = "protected_apps";
    private static final String STATE_AUTHENTICATED = "authenticated";

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final Set<String> mProtectedApps = new HashSet<>();

    private boolean mAuthenticated = false;
    private boolean mAuthPromptShown = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.protected_apps_settings);
        watch(LineageSettings.Secure.getUriFor(LineageSettings.Secure.PROTECTED_APPS));

        if (savedInstanceState != null) {
            mAuthenticated = savedInstanceState.getBoolean(STATE_AUTHENTICATED, false);
        }

        final Context context = requireContext();
        if (!hasSecureKeyguard(context)) {
            Toast.makeText(context, R.string.protected_apps_no_lock_error,
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (mAuthenticated) {
            loadApps();
        } else {
            authenticate();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_AUTHENTICATED, mAuthenticated);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mExecutor.shutdownNow();
    }

    private static boolean hasSecureKeyguard(Context context) {
        final KeyguardManager km = context.getSystemService(KeyguardManager.class);
        return km != null && km.isKeyguardSecure();
    }

    private void authenticate() {
        if (mAuthPromptShown) {
            return;
        }
        mAuthPromptShown = true;

        final Context context = requireContext();
        final BiometricPrompt prompt = new BiometricPrompt.Builder(context)
                .setTitle(getString(R.string.protected_apps_manager_title))
                .setSubtitle(getString(R.string.protected_apps_auth_manager))
                .setAllowedAuthenticators(
                        Authenticators.BIOMETRIC_STRONG | Authenticators.DEVICE_CREDENTIAL)
                .build();

        prompt.authenticate(new CancellationSignal(), mMainHandler::post,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            BiometricPrompt.AuthenticationResult result) {
                        mAuthenticated = true;
                        if (isAdded()) {
                            loadApps();
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        if (isAdded()) {
                            finish();
                        }
                    }
                });
    }

    private void loadApps() {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final Context appContext = context.getApplicationContext();

        mExecutor.execute(() -> {
            final Set<String> protectedPackages = getProtectedApps(appContext);
            final PackageManager pm = appContext.getPackageManager();

            final Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
            launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            final List<ResolveInfo> resolveInfos = pm.queryIntentActivities(
                    launcherIntent, PackageManager.ResolveInfoFlags.of(0));

            final Set<String> seenPackages = new HashSet<>();
            final List<AppEntry> entries = new ArrayList<>();

            for (ResolveInfo info : resolveInfos) {
                final String pkgName = info.activityInfo.packageName;
                if (!seenPackages.add(pkgName)) {
                    continue;
                }
                final CharSequence labelCs = info.loadLabel(pm);
                final String label = TextUtils.isEmpty(labelCs) ? pkgName : labelCs.toString();
                final Drawable icon = info.loadIcon(pm);
                entries.add(new AppEntry(pkgName, label, icon));
            }

            final Collator collator = Collator.getInstance();
            Collections.sort(entries, (a, b) -> collator.compare(a.label, b.label));

            mMainHandler.post(() -> {
                if (!isAdded() || getPreferenceScreen() == null) {
                    return;
                }
                mProtectedApps.clear();
                mProtectedApps.addAll(protectedPackages);
                populatePreferences(entries);
            });
        });
    }

    private void populatePreferences(List<AppEntry> entries) {
        final PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) {
            return;
        }
        screen.removeAll();

        final Context prefContext = getPrefContext();
        for (AppEntry entry : entries) {
            final CheckBoxPreference pref = new CheckBoxPreference(prefContext);
            pref.setKey(entry.packageName);
            pref.setPersistent(false);
            pref.setTitle(entry.label);
            pref.setIcon(entry.icon);
            pref.setChecked(mProtectedApps.contains(entry.packageName));
            pref.setOnPreferenceChangeListener((preference, newValue) -> {
                final boolean isProtected = (Boolean) newValue;
                if (isProtected) {
                    mProtectedApps.add(entry.packageName);
                } else {
                    mProtectedApps.remove(entry.packageName);
                }
                saveProtectedApps(requireContext(), mProtectedApps);
                PartsUpdater.notifyChanged(getActivity(), KEY_PROTECTED_APPS);
                return true;
            });
            screen.addPreference(pref);
        }
    }

    private static Set<String> getProtectedApps(Context context) {
        final Set<String> result = new HashSet<>();
        final String value = LineageSettings.Secure.getString(
                context.getContentResolver(),
                LineageSettings.Secure.PROTECTED_APPS);
        if (!TextUtils.isEmpty(value)) {
            for (String pkg : value.split(",")) {
                if (!TextUtils.isEmpty(pkg)) {
                    result.add(pkg);
                }
            }
        }
        return result;
    }

    private static void saveProtectedApps(Context context, Set<String> apps) {
        LineageSettings.Secure.putString(
                context.getContentResolver(),
                LineageSettings.Secure.PROTECTED_APPS,
                String.join(",", apps));
    }

    private static int getInstalledProtectedAppsCount(Context context) {
        final Set<String> protectedApps = getProtectedApps(context);
        if (protectedApps.isEmpty()) {
            return 0;
        }
        final PackageManager pm = context.getPackageManager();
        int count = 0;
        for (String pkg : protectedApps) {
            try {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0));
                count++;
            } catch (PackageManager.NameNotFoundException ignored) {
                // App was uninstalled
            }
        }
        return count;
    }

    public static final SummaryProvider SUMMARY_PROVIDER = (context, key) -> {
        final int count = getInstalledProtectedAppsCount(context);
        return context.getResources().getQuantityString(
                R.plurals.protected_apps_summary, count, count);
    };

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {
            };

    private static final class AppEntry {
        final String packageName;
        final String label;
        final Drawable icon;

        AppEntry(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }
}
