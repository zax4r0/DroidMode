package dev.zax4r0.droidmode.sidecar

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.atomic.AtomicLong

class TrampolineActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var bridgeModeActive = false
    private var timeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val aliasComp = intent.component
        val targetPkg = intent.getStringExtra("target_package")
            ?: getTargetPackageFromMeta(aliasComp)
            ?: componentNameToPackage(aliasComp?.className)

        if (targetPkg.isNullOrBlank()) {
            finish()
            overridePendingTransition(0, 0)
            return
        }

        // Fast path: when DroidMode is installed in THIS user/profile, forward directly.
        if (isLocalDroidModeInstalled()) {
            val forward = Intent().apply {
                component = ComponentName(
                    DROIDMODE_PACKAGE,
                    "dev.zax4r0.droidmode.features.freezer.UnfreezeAndLaunchActivity"
                )
                putExtra("target_package", targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(forward)
                finish()
                overridePendingTransition(0, 0)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Local DroidMode forward failed, falling back to cross-profile bridge", e)
            }
        }

        // Cross-profile bridge path (e.g. Private Space without a duplicate DroidMode install):
        // Show a clean splash screen and signal Main DroidMode's event-driven bridge via logcat.
        bridgeModeActive = true
        setupBridgeSplash(aliasComp, targetPkg)

        val myUserId = Process.myUid() / 100_000
        val seq = launchSeq.incrementAndGet()
        val ts = System.currentTimeMillis()
        Log.i(BRIDGE_LOG_TAG, "LAUNCH user=$myUserId pkg=$targetPkg ts=$ts seq=${Process.myPid()}_$seq")

        val fallback = Runnable {
            if (!isFinishing && !isDestroyed) {
                Toast.makeText(
                    this,
                    "Open DroidMode in Personal space to reconnect Private Space Freezer",
                    Toast.LENGTH_LONG
                ).show()
                finish()
                overridePendingTransition(0, 0)
            }
        }
        timeoutRunnable = fallback
        handler.postDelayed(fallback, BRIDGE_TIMEOUT_MS)
    }

    override fun onStop() {
        super.onStop()
        if (bridgeModeActive) {
            timeoutRunnable?.let { handler.removeCallbacks(it) }
            timeoutRunnable = null
            if (!isFinishing) {
                finish()
                overridePendingTransition(0, 0)
            }
        }
    }

    override fun onDestroy() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        timeoutRunnable = null
        super.onDestroy()
    }

    private fun isLocalDroidModeInstalled(): Boolean = runCatching {
        packageManager.getPackageInfo(DROIDMODE_PACKAGE, 0) != null
    }.getOrDefault(false)

    private fun setupBridgeSplash(aliasComp: ComponentName?, targetPkg: String) {
        val activityInfo = aliasComp?.let {
            runCatching { packageManager.getActivityInfo(it, PackageManager.GET_META_DATA) }.getOrNull()
        }
        val label = activityInfo?.loadLabel(packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: targetPkg
        val icon = runCatching { activityInfo?.loadIcon(packageManager) }.getOrNull()
            ?: packageManager.defaultActivityIcon

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#141416"))
            val pad = dp(24)
            setPadding(pad, pad, pad, pad)
        }

        val appIconView = ImageView(this).apply {
            val iconSize = dp(72)
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
            setImageDrawable(icon)
        }

        val appNameView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
            }
            text = label
            setTextColor(Color.parseColor("#E4E2E6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val progress = ProgressBar(this).apply {
            val pSize = dp(36)
            layoutParams = LinearLayout.LayoutParams(pSize, pSize).apply {
                topMargin = dp(24)
            }
            isIndeterminate = true
        }

        val statusView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
            text = "Unfreezing…"
            setTextColor(Color.parseColor("#919094"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
        }

        root.addView(appIconView)
        root.addView(appNameView)
        root.addView(progress)
        root.addView(statusView)
        setContentView(root)
    }

    private fun getTargetPackageFromMeta(aliasComp: ComponentName?): String? {
        val comp = aliasComp ?: return null
        return runCatching {
            val info = packageManager.getActivityInfo(comp, PackageManager.GET_META_DATA)
            info.metaData?.getString("target_package")
        }.getOrNull()
    }

    private fun componentNameToPackage(className: String?): String? {
        if (className == null) return null
        val prefix = "$packageName.Alias_"
        if (className.startsWith(prefix)) {
            return className.substring(prefix.length).replace('_', '.')
        }
        val simple = className.substringAfterLast('.')
        if (simple.startsWith("Alias_")) {
            return simple.removePrefix("Alias_").replace('_', '.')
        }
        return null
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val TAG = "TrampolineActivity"
        private const val DROIDMODE_PACKAGE = "dev.zax4r0.droidmode"
        const val BRIDGE_LOG_TAG = "DroidModeSidecarBridge"
        private const val BRIDGE_TIMEOUT_MS = 4_500L
        private val launchSeq = AtomicLong(0L)
    }
}
