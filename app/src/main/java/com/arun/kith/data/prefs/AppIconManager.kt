package com.arun.kith.data.prefs

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.arun.kith.R

/**
 * User-selectable launcher icon variants backed by manifest `<activity-alias>` entries.
 */
enum class AppIconOption(
    val label: String,
    val subtitle: String,
    val aliasClassName: String,
    @param:DrawableRes val foregroundRes: Int,
    @param:ColorRes val backgroundColorRes: Int,
    val isDefault: Boolean = false
) {
    LINEN(
        label = "Warm Linen",
        subtitle = "Default script",
        aliasClassName = "com.arun.kith.MainActivityLinen",
        foregroundRes = R.drawable.ic_launcher_linen_foreground,
        backgroundColorRes = R.color.ic_launcher_linen_background,
        isDefault = true
    ),
    POLAROIDS(
        label = "Polaroids",
        subtitle = "Pastel portraits",
        aliasClassName = "com.arun.kith.MainActivityPolaroids",
        foregroundRes = R.drawable.ic_launcher_polaroids_foreground,
        backgroundColorRes = R.color.ic_launcher_polaroids_background
    );

    companion object {
        val DEFAULT: AppIconOption = LINEN
    }
}

/**
 * Reads and switches Kith's active launcher `<activity-alias>` via [PackageManager].
 *
 * Switching enables the target alias before disabling any previously active aliases
 * with [PackageManager.DONT_KILL_APP] so the launcher never sees zero MAIN/LAUNCHER
 * components and the active Settings screen is not terminated abruptly.
 */
object AppIconManager {

    fun currentIcon(context: Context): AppIconOption {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        for (option in AppIconOption.entries) {
            if (option.isDefault) continue
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return option
            }
        }
        return AppIconOption.DEFAULT
    }

    /**
     * Switches the launcher icon to [target].
     *
     * Returns `true` if component states were updated, or `false` if [target] was already
     * cleanly active (no-op).
     */
    fun applyIcon(context: Context, target: AppIconOption): Boolean {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        if (isCleanlyActive(pm, pkg, target)) {
            return false
        }

        // Enable the desired alias first so the package always retains a valid LAUNCHER entry.
        pm.setComponentEnabledSetting(
            ComponentName(pkg, target.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        for (option in AppIconOption.entries) {
            if (option == target) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, option.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
        return true
    }

    private fun isCleanlyActive(
        pm: PackageManager,
        pkg: String,
        target: AppIconOption
    ): Boolean {
        return AppIconOption.entries.all { option ->
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
            if (option == target) {
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (option.isDefault && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            } else {
                state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    (!option.isDefault && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            }
        }
    }
}
