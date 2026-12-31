package dev.zax4r0.droidmode.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileHelperTest {

    @Test
    fun `resolves personal profile for user 0`() {
        val kind = ProfileHelper.resolveProfileKind(
            userId = 0,
            sdkInt = 35,
            launcherUserType = null,
            isManagedProfile = false,
            isProfile = false
        )
        assertEquals(ProfileHelper.ProfileKind.PERSONAL, kind)
        assertEquals("Personal", ProfileHelper.formatProfileLabel(kind, 0))
    }

    @Test
    fun `resolves private space via Android 15 launcher user type`() {
        val kind = ProfileHelper.resolveProfileKind(
            userId = 11,
            sdkInt = 35,
            launcherUserType = "android.os.usertype.profile.PRIVATE",
            isManagedProfile = false,
            isProfile = true
        )
        assertEquals(ProfileHelper.ProfileKind.PRIVATE_SPACE, kind)
        assertEquals("Private Space", ProfileHelper.formatProfileLabel(kind, 11))
    }

    @Test
    fun `resolves work profile via managed flag or launcher user type`() {
        val fromType = ProfileHelper.resolveProfileKind(
            userId = 10,
            sdkInt = 35,
            launcherUserType = "android.os.usertype.profile.MANAGED",
            isManagedProfile = true,
            isProfile = true
        )
        assertEquals(ProfileHelper.ProfileKind.WORK_PROFILE, fromType)
        assertEquals("Work Profile", ProfileHelper.formatProfileLabel(fromType, 10))

        val fromFlag = ProfileHelper.resolveProfileKind(
            userId = 10,
            sdkInt = 34,
            launcherUserType = null,
            isManagedProfile = true,
            isProfile = true
        )
        assertEquals(ProfileHelper.ProfileKind.WORK_PROFILE, fromFlag)
    }

    @Test
    fun `resolves clone profile without treating it as private space`() {
        val kind = ProfileHelper.resolveProfileKind(
            userId = 12,
            sdkInt = 35,
            launcherUserType = "android.os.usertype.profile.CLONE",
            isManagedProfile = false,
            isProfile = true
        )
        assertEquals(ProfileHelper.ProfileKind.CLONE_PROFILE, kind)
        assertEquals("Clone Profile", ProfileHelper.formatProfileLabel(kind, 12))
    }

    @Test
    fun `falls back to private space on Android 15+ when unmanaged profile has null launcher type`() {
        val kind = ProfileHelper.resolveProfileKind(
            userId = 11,
            sdkInt = 35,
            launcherUserType = null,
            isManagedProfile = false,
            isProfile = true
        )
        assertEquals(ProfileHelper.ProfileKind.PRIVATE_SPACE, kind)
    }

    @Test
    fun `parses unlocked private space from dumpsys user while ignoring restricted work profile`() {
        val dumpsys = """
            Users:
              UserInfo{0:Vishwas:4c13} serialNo=0 isPrimary=true
                Type: android.os.usertype.full.SYSTEM
                State: RUNNING_UNLOCKED
                Effective restrictions:
              UserInfo{10:Private space:1010} serialNo=15 isPrimary=false parentId=0
                Type: android.os.usertype.profile.PRIVATE
                Flags: 4112 (INITIALIZED|PROFILE)
                State: RUNNING_UNLOCKED
                Effective restrictions:
              UserInfo{11:Work profile:1030} serialNo=16 isPrimary=false parentId=0
                Type: android.os.usertype.profile.MANAGED
                Flags: 4144 (INITIALIZED|MANAGED_PROFILE|PROFILE)
                State: RUNNING_UNLOCKED
                Effective restrictions:
                  no_debugging_features
        """.trimIndent()

        val ps = ProfileHelper.parsePrivateSpaceFromDumpsysUser(dumpsys)
        assertEquals(ProfileHelper.PrivateSpaceInfo(10, "Private space", isUnlocked = true), ps)
    }

    @Test
    fun `parses locked private space from dumpsys user`() {
        val dumpsys = """
            Users:
              UserInfo{10:Private space:1010} serialNo=15 isPrimary=false parentId=0
                Type: android.os.usertype.profile.PRIVATE
                Flags: 4112 (INITIALIZED|PROFILE)
                State: SHUTDOWN
                Effective restrictions:
        """.trimIndent()

        val ps = ProfileHelper.parsePrivateSpaceFromDumpsysUser(dumpsys)
        assertEquals(ProfileHelper.PrivateSpaceInfo(10, "Private space", isUnlocked = false), ps)
    }
}
