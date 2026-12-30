package core.presentation.permission

import android.content.Context
import androidx.activity.ComponentActivity

actual interface PermissionsController {
    actual suspend fun providePermission(permission: Permission)
    actual suspend fun isPermissionGranted(permission: Permission): Boolean
    actual suspend fun getPermissionState(permission: Permission): PermissionState
    actual fun openAppSettings()
    actual fun openNotificationSettings()

    /** Does nothing by default, because a controller that never opens a system prompt, such as a test fake, needs no activity. */
    fun bind(activity: ComponentActivity) = Unit

    companion object {
        operator fun invoke(
            applicationContext: Context
        ): PermissionsController {
            return PermissionsControllerImpl(
                applicationContext = applicationContext
            )
        }
    }
}
