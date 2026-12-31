package com.jinatra.cuelist.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.jinatra.cuelist.ui.theme.CueAccent

/**
 * Makes the launcher icon follow the accent the user picked.
 *
 * Android fixes an app's icon at install time, so the only way to change it afterwards is to
 * ship one `<activity-alias>` per icon and enable exactly one of them. That is what the
 * manifest does, and this is the switch.
 *
 * Two details decide whether it works or annoys:
 *
 *  - **When it runs.** Never while the app is on screen. Turning off an alias ends the task
 *    that was launched from it, and `DONT_KILL_APP` spares the process rather than the task,
 *    so switching on the spot threw the user out of Appearance and looked like the app closing
 *    itself for choosing a colour. The caller waits for the app to be stopped; by then there
 *    is no task on screen to lose, and the icon is already right when anyone looks.
 *  - **Enable before disabling.** If the alias currently in the launcher were turned off first
 *    there would be an instant with no launcher entry at all, and some launchers take that as
 *    the app being uninstalled and drop it from the drawer for good.
 *
 * What is still not in our hands: when the icon visibly updates. The Pixel launcher repaints
 * within about a second. Some third-party and OEM launchers cache icons and will not repaint
 * until they are themselves restarted. There is no API that forces them to, so the honest
 * position is that this works on the launchers that respect the change and does nothing
 * harmful on the ones that do not.
 */
object LauncherIcon {

    private const val ALIAS = "com.jinatra.cuelist.Icon_"

    private fun component(context: Context, accent: CueAccent) =
        ComponentName(context.packageName, ALIAS + accent.name)

    /** Whether [accent]'s alias is already the enabled one, so we can skip a pointless write. */
    fun current(context: Context): CueAccent? {
        val pm = context.packageManager
        return CueAccent.entries.firstOrNull {
            pm.getComponentEnabledSetting(component(context, it)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
    }

    fun apply(context: Context, accent: CueAccent) {
        val pm = context.packageManager
        val wanted = component(context, accent)

        // Already the live one, including the manifest default before anything has been
        // switched. Writing it again would make some launchers flicker for no reason.
        if (pm.getComponentEnabledSetting(wanted) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        ) {
            return
        }

        pm.setComponentEnabledSetting(
            wanted,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (other in CueAccent.entries) {
            if (other == accent) continue
            pm.setComponentEnabledSetting(
                component(context, other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
