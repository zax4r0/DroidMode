package dev.zax4r0.droidmode.utils

import android.annotation.SuppressLint
import android.os.Bundle
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.PorterApiProvider
import eu.darken.porter.sdk.PorterConnectionState

/**
 * Extends [PorterApiProvider] so DroidMode connects natively on the Porter wire to both official
 * upstream Porter (`eu.darken.porter`) and custom-packaged Porter builds (such as
 * `eu.zax4r0.porter`), including inside Private Space / Work Profile where the manager package is
 * installed only in user 0.
 */
class DroidModePorterApiProvider : PorterApiProvider() {

    @SuppressLint("RestrictedApi")
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val result = super.call(method, arg, extras)
        if (method == METHOD_SEND_BINDER &&
            Porter.state.value is PorterConnectionState.Disconnected
        ) {
            val ctx = context
            val binder = extras?.getBinder(EXTRA_BINDER)
            if (ctx != null && binder != null) {
                Porter.onBinderReceived(binder, ctx.packageName)
            }
        }
        return result
    }

    companion object {
        private const val METHOD_SEND_BINDER = "sendBinder"
        private const val EXTRA_BINDER = "eu.darken.porter.server.extra.BINDER"
    }
}
