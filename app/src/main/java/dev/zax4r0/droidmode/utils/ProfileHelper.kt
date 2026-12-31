package dev.zax4r0.droidmode.utils

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserManager

object ProfileHelper {

    enum class ProfileKind {
        PERSONAL,
        PRIVATE_SPACE,
        WORK_PROFILE,
        CLONE_PROFILE,
        OTHER_PROFILE
    }

    fun currentUserId(): Int = ShizukuHelper.currentUserId()

    fun getProfileKind(context: Context, userId: Int = currentUserId()): ProfileKind {
        if (userId == 0) return ProfileKind.PERSONAL
        val launcherUserType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching {
                val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                launcherApps?.getLauncherUserInfo(Process.myUserHandle())?.userType
            }.getOrNull()
        } else {
            null
        }
        val um = runCatching {
            context.getSystemService(Context.USER_SERVICE) as? UserManager
        }.getOrNull()
        val isManagedProfile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { um?.isManagedProfile == true }.getOrDefault(false)
        } else {
            false
        }
        val isProfile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { um?.isProfile == true }.getOrDefault(false)
        } else {
            false
        }
        return resolveProfileKind(
            userId = userId,
            sdkInt = Build.VERSION.SDK_INT,
            launcherUserType = launcherUserType,
            isManagedProfile = isManagedProfile,
            isProfile = isProfile
        )
    }

    internal fun resolveProfileKind(
        userId: Int,
        sdkInt: Int,
        launcherUserType: String?,
        isManagedProfile: Boolean,
        isProfile: Boolean
    ): ProfileKind {
        if (userId == 0) return ProfileKind.PERSONAL
        when (launcherUserType) {
            "android.os.usertype.profile.PRIVATE" -> return ProfileKind.PRIVATE_SPACE
            "android.os.usertype.profile.MANAGED" -> return ProfileKind.WORK_PROFILE
            "android.os.usertype.profile.CLONE" -> return ProfileKind.CLONE_PROFILE
        }
        if (isManagedProfile) return ProfileKind.WORK_PROFILE
        if (sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM && isProfile && launcherUserType == null) {
            return ProfileKind.PRIVATE_SPACE
        }
        return ProfileKind.OTHER_PROFILE
    }

    fun isPrivateSpace(context: Context): Boolean =
        getProfileKind(context) == ProfileKind.PRIVATE_SPACE

    fun getProfileLabel(context: Context, userId: Int = currentUserId()): String =
        formatProfileLabel(getProfileKind(context, userId), userId)

    internal fun formatProfileLabel(kind: ProfileKind, userId: Int): String = when (kind) {
        ProfileKind.PERSONAL -> "Personal"
        ProfileKind.PRIVATE_SPACE -> "Private Space"
        ProfileKind.WORK_PROFILE -> "Work Profile"
        ProfileKind.CLONE_PROFILE -> "Clone Profile"
        ProfileKind.OTHER_PROFILE -> "Profile u$userId"
    }
}
