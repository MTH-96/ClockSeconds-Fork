package io.github.kelebao.colorosclockseconds.settings;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.List;

/** Manages launcher aliases while leaving the LSPosed settings activity available. */
final class LauncherIcons {
    private static final String ALIAS_PREFIX = "io.github.kelebao.colorosclockseconds.settings.";

    enum Icon {
        FISH("LauncherAlias"),
        DRAGON("DragonLauncherAlias");

        private final String alias;

        Icon(String alias) {
            this.alias = alias;
        }
    }

    private static final String KEY_DRAGON_SELECTED = "dragon_selected";

    private final Context context;
    private final PackageManager packages;
    private final SharedPreferences preferences;

    LauncherIcons(Context context) {
        this.context = context.getApplicationContext();
        packages = this.context.getPackageManager();
        preferences = this.context.getSharedPreferences("launcher_icon", Context.MODE_PRIVATE);
    }

    Icon selection() {
        if (isEnabled(Icon.DRAGON)) return Icon.DRAGON;
        if (isEnabled(Icon.FISH)) return Icon.FISH;
        return preferences.getBoolean(KEY_DRAGON_SELECTED, false) ? Icon.DRAGON : Icon.FISH;
    }

    boolean isHidden() {
        return !isEnabled(Icon.FISH) && !isEnabled(Icon.DRAGON);
    }

    void select(Icon icon) {
        if (!isHidden()) setVisibleAlias(icon);
        remember(icon);
    }

    void setHidden(boolean hidden) {
        Icon selected = selection();
        remember(selected);
        setVisibleAlias(hidden ? null : selected);
    }

    private void remember(Icon icon) {
        preferences.edit().putBoolean(KEY_DRAGON_SELECTED, icon == Icon.DRAGON).apply();
    }

    private ComponentName alias(Icon icon) {
        return new ComponentName(context, ALIAS_PREFIX + icon.alias);
    }

    private boolean isEnabled(Icon icon) {
        return isEnabled(icon, packages.getComponentEnabledSetting(alias(icon)));
    }

    private static boolean isEnabled(Icon icon, int state) {
        // Existing installs keep the original alias default or its explicit hidden state.
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == Icon.FISH);
    }

    private void setVisibleAlias(Icon visible) {
        // On older Android versions, make the replacement available first.
        Icon first = visible == Icon.DRAGON ? Icon.DRAGON : Icon.FISH;
        Icon second = first == Icon.FISH ? Icon.DRAGON : Icon.FISH;
        ComponentName firstAlias = alias(first);
        ComponentName secondAlias = alias(second);
        int oldFirst = packages.getComponentEnabledSetting(firstAlias);
        int oldSecond = packages.getComponentEnabledSetting(secondAlias);
        boolean showFirst = visible == first;
        boolean changeFirst = isEnabled(first, oldFirst) != showFirst;
        boolean changeSecond = isEnabled(second, oldSecond);

        int newFirst = showFirst ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        int newSecond = PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        int flags = PackageManager.DONT_KILL_APP;

        if (changeFirst && changeSecond && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.setComponentEnabledSettings(List.of(
                    new PackageManager.ComponentEnabledSetting(firstAlias, newFirst, flags),
                    new PackageManager.ComponentEnabledSetting(secondAlias, newSecond, flags)));
            return;
        }

        if (changeFirst) packages.setComponentEnabledSetting(firstAlias, newFirst, flags);
        if (changeSecond) {
            try {
                packages.setComponentEnabledSetting(secondAlias, newSecond, flags);
            } catch (RuntimeException failure) {
                if (changeFirst) {
                    try {
                        packages.setComponentEnabledSetting(firstAlias, oldFirst, flags);
                    } catch (RuntimeException rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                }
                throw failure;
            }
        }
    }
}
