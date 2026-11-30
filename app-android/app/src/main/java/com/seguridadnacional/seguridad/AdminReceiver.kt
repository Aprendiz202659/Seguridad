package com.seguridadnacional.seguridad

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class AdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        PolicyManager(context).concederPermisosBase()
        PolicyManager(context).applyLockdown()
    }
    override fun onEnabled(context: Context, intent: Intent) {
        PolicyManager(context).concederPermisosBase()
        PolicyManager(context).applyLockdown()
    }
}
