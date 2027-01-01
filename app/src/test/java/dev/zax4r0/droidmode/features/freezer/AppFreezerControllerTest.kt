package dev.zax4r0.droidmode.features.freezer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFreezerControllerTest {
    @Test fun bulkActionFreezesWhenAnySelectedAppIsActive() {
        assertEquals(BulkFreezeAction.FREEZE, AppFreezerController.nextBulkAction(3, 2))
    }

    @Test fun bulkActionUnfreezesWhenAllSelectedAppsAreFrozen() {
        assertEquals(BulkFreezeAction.UNFREEZE, AppFreezerController.nextBulkAction(3, 3))
    }

    @Test fun bulkActionDoesNothingWithoutSelection() {
        assertEquals(BulkFreezeAction.NONE, AppFreezerController.nextBulkAction(0, 0))
    }

    @Test fun freezeShellCommandScopesForceStopAndDisableToProfileUser() {
        val freezeCmd = AppFreezerController.buildFreezeShellCommand(11, "com.example.app", frozen = true)
        assertEquals(
            "am force-stop --user 11 com.example.app; pm disable-user --user 11 com.example.app",
            freezeCmd
        )

        val unfreezeCmd = AppFreezerController.buildFreezeShellCommand(10, "com.example.app", frozen = false)
        assertEquals("pm enable --user 10 com.example.app", unfreezeCmd)
    }

    @Test fun usageStatsGrantCommandScopesToProfileUser() {
        val cmd = AppTrackerManager.buildUsageStatsGrantCommand(11, "dev.zax4r0.droidmode")
        assertTrue(cmd.contains("appops set --user 11 dev.zax4r0.droidmode GET_USAGE_STATS allow"))
        assertTrue(cmd.contains("appops set --user 11 dev.zax4r0.droidmode android:get_usage_stats allow"))
        assertTrue(cmd.contains("pm grant --user 11 dev.zax4r0.droidmode android.permission.PACKAGE_USAGE_STATS"))
    }

    @Test fun parseTopResumedActivityExtractsUserIdAndPackage() {
        val sample = """
            mResumedActivity: ActivityRecord{1234 u11 com.whatsapp/.HomeActivity t88}
            topResumedActivity=ActivityRecord{9a8b7c6 u11 com.whatsapp/.HomeActivity t88}
        """.trimIndent()
        assertEquals(11 to "com.whatsapp", AppTrackerManager.parseTopResumedActivity(sample))

        val mainLauncher = "  topResumedActivity=ActivityRecord{1a2b3c u0 com.google.android.apps.nexuslauncher/.NexusLauncherActivity t1}"
        assertEquals(0 to "com.google.android.apps.nexuslauncher", AppTrackerManager.parseTopResumedActivity(mainLauncher))

        assertNull(AppTrackerManager.parseTopResumedActivity("no resumed activity here"))
    }

    @Test fun parsePrivateSpacePackageSnapshotExtractsPathsDisabledThirdPartyAndLaunchers() {
        val sample = """
            ---ALL---
            package:/data/app/~~abc/com.instagram.android-1/base.apk=com.instagram.android
            package:/data/app/~~def/com.Slack-1/base.apk=com.Slack
            package:/system/app/Chrome/Chrome.apk=com.android.chrome
            ---DISABLED---
            package:com.instagram.android
            ---THIRDPARTY---
            package:com.instagram.android
            package:com.Slack
            ---LAUNCHER---
            2 activities found:
              Activity #0:
                priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
                com.android.chrome/com.google.android.apps.chrome.Main
              Activity #1:
                priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
                com.Slack/slack.app.HomeActivity
        """.trimIndent()

        val snap = AppFreezerController.parsePrivateSpacePackageSnapshot(sample)
        assertEquals("/data/app/~~abc/com.instagram.android-1/base.apk", snap.apkPathsByPackage["com.instagram.android"])
        assertEquals(setOf("com.instagram.android"), snap.disabledPackages)
        assertEquals(setOf("com.instagram.android", "com.Slack"), snap.thirdPartyPackages)
        assertEquals(setOf("com.android.chrome", "com.Slack"), snap.launchablePackages)
    }

    @Test fun parseResolvedComponentAndBridgeLaunchLines() {
        val resolved = AppFreezerController.parseResolvedComponent(
            "priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=false\ncom.github.android/.main.MainActivity"
        )
        assertEquals("com.github.android/.main.MainActivity", resolved)
        assertNull(AppFreezerController.parseResolvedComponent("No activity found"))

        val event = PrivateSpaceBridgeService.parseBridgeLaunchLine(
            "LAUNCH user=10 pkg=com.instagram.android ts=1767225600000 seq=4210_1"
        )
        assertEquals(
            PrivateSpaceBridgeService.BridgeLaunchEvent(10, "com.instagram.android", 1767225600000L, "4210_1"),
            event
        )
        assertNull(PrivateSpaceBridgeService.parseBridgeLaunchLine("LAUNCH user=0 pkg=com.instagram.android ts=123 seq=1"))
        assertNull(PrivateSpaceBridgeService.parseBridgeLaunchLine("unrelated log line"))
    }

    @Test fun resolveShouldBridgeRunPreservesBridgeWhilePrivateSpaceLocked() {
        // Locked Private Space hasn't been scanned yet, so sidecarInstalled=false must not stop the bridge.
        assertTrue(
            PrivateSpaceBridgeService.resolveShouldBridgeRun(
                hasSelected = true,
                privateSpaceDetected = true,
                privateSpaceUnlocked = false,
                sidecarInstalled = false,
                savedBridgeUserId = 10
            )
        )
        // Not yet detected (e.g. Porter still connecting) keeps bridge active if previously configured.
        assertTrue(
            PrivateSpaceBridgeService.resolveShouldBridgeRun(
                hasSelected = true,
                privateSpaceDetected = false,
                privateSpaceUnlocked = false,
                sidecarInstalled = false,
                savedBridgeUserId = 10
            )
        )
        // Unlocked scan with sidecar missing is authoritative: stop the bridge.
        assertFalse(
            PrivateSpaceBridgeService.resolveShouldBridgeRun(
                hasSelected = true,
                privateSpaceDetected = true,
                privateSpaceUnlocked = true,
                sidecarInstalled = false,
                savedBridgeUserId = 10
            )
        )
        // Unlocked scan with sidecar installed runs even before savedBridgeUserId is written.
        assertTrue(
            PrivateSpaceBridgeService.resolveShouldBridgeRun(
                hasSelected = true,
                privateSpaceDetected = true,
                privateSpaceUnlocked = true,
                sidecarInstalled = true,
                savedBridgeUserId = -1
            )
        )
        // No selected packages always stops the bridge.
        assertFalse(
            PrivateSpaceBridgeService.resolveShouldBridgeRun(
                hasSelected = false,
                privateSpaceDetected = true,
                privateSpaceUnlocked = true,
                sidecarInstalled = true,
                savedBridgeUserId = 10
            )
        )
    }
}
