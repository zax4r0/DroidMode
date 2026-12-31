package dev.zax4r0.droidmode.features.smartnet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.zax4r0.suite.ipc.HoldRegistry
import dev.zax4r0.suite.ipc.SuiteContract

/**
 * In-process bridge for zax4r0 suite IPC holds and host Doze state updates.
 * Uses a TTL-bounded, monotonic [HoldRegistry] so crashed peers cannot leak holds.
 */
object SuiteNetworkBridge {
    val holdRegistry: HoldRegistry = HoldRegistry()

    @Volatile
    var isHostInDeepDoze: Boolean = false

    fun shouldPauseSwitching(): Boolean =
        holdRegistry.hasFlag(SuiteContract.HoldFlags.NETWORK_SWITCH)

    fun shouldPauseProbes(): Boolean =
        holdRegistry.hasFlag(SuiteContract.HoldFlags.PROBES) || isHostInDeepDoze
}

/**
 * Receives signature-gated explicit broadcasts from sibling suite apps.
 */
class SuiteNetworkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SuiteContract.Actions.HOLD_ACQUIRE -> {
                val ownerPkg = intent.getStringExtra(SuiteContract.Extras.OWNER_PKG) ?: return
                val holdId = intent.getStringExtra(SuiteContract.Extras.HOLD_ID) ?: return
                val flags = intent.getIntExtra(SuiteContract.Extras.FLAGS, SuiteContract.HoldFlags.NONE)
                val reason = intent.getStringExtra(SuiteContract.Extras.REASON).orEmpty()
                val ttlMs = intent.getLongExtra(
                    SuiteContract.Extras.TTL_MS,
                    SuiteContract.DEFAULT_HOLD_TTL_MS
                )
                SuiteNetworkBridge.holdRegistry.acquire(
                    ownerPkg = ownerPkg,
                    holdId = holdId,
                    flags = flags,
                    reason = reason,
                    ttlMs = ttlMs
                )
            }
            SuiteContract.Actions.HOLD_RELEASE -> {
                val ownerPkg = intent.getStringExtra(SuiteContract.Extras.OWNER_PKG) ?: return
                val holdId = intent.getStringExtra(SuiteContract.Extras.HOLD_ID) ?: return
                SuiteNetworkBridge.holdRegistry.release(ownerPkg, holdId)
            }
            SuiteContract.Actions.DOZE_STATE_CHANGED -> {
                val state = intent.getStringExtra(SuiteContract.Extras.DOZE_STATE) ?: return
                SuiteNetworkBridge.isHostInDeepDoze = (state == SuiteContract.DozeStates.IDLE)
            }
        }
    }
}
