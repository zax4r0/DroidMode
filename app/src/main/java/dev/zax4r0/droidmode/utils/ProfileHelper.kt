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

    data class PrivateSpaceInfo(
        val userId: Int,
        val name: String,
        val isUnlocked: Boolean
    )

    fun currentUserId(): Int = ShizukuHelper.currentUserId()

    /**
     * Parses `dumpsys user` output to detect an Android 15+ Private Space profile
     * (`android.os.usertype.profile.PRIVATE`) that is accessible to shell (no `no_debugging_features`).
     */
    internal fun parsePrivateSpaceFromDumpsysUser(dumpsysOutput: String): PrivateSpaceInfo? {
        if (dumpsysOutput.isBlank()) return null
        val userHeaderRegex = Regex("""UserInfo\{(\d+):([^:}]+):([0-9a-fA-F]+)\}""")
        val lines = dumpsysOutput.lines()

        var currentId: Int? = null
        var currentName: String? = null
        var isPrivateType = false
        var isUnlocked = false
        var inRestrictions = false
        var debuggingBlocked = false

        fun finalizeCurrent(): PrivateSpaceInfo? {
            val id = currentId ?: return null
            if (id != 0 && isPrivateType && !debuggingBlocked) {
                return PrivateSpaceInfo(
                    userId = id,
                    name = currentName?.ifBlank { "Private Space" } ?: "Private Space",
                    isUnlocked = isUnlocked
                )
            }
            return null
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            val headerMatch = userHeaderRegex.find(line)
            if (headerMatch != null) {
                finalizeCurrent()?.let { return it }
                currentId = headerMatch.groupValues[1].toIntOrNull()
                currentName = headerMatch.groupValues[2].trim()
                isPrivateType = false
                isUnlocked = false
                inRestrictions = false
                debuggingBlocked = false
                continue
            }
            if (currentId == null) continue

            when {
                line.startsWith("Type:") -> {
                    inRestrictions = false
                    if (line.contains("android.os.usertype.profile.PRIVATE")) {
                        isPrivateType = true
                    }
                }
                line.startsWith("State:") -> {
                    inRestrictions = false
                    if (line.contains("RUNNING_UNLOCKED")) {
                        isUnlocked = true
                    }
                }
                line.startsWith("Effective restrictions:") || line.startsWith("Device policy restrictions:") -> {
                    inRestrictions = true
                }
                inRestrictions && line == "no_debugging_features" -> {
                    debuggingBlocked = true
                }
                line.startsWith("Flags:") || line.startsWith("Created:") || line.startsWith("Last logged in:") -> {
                    inRestrictions = false
                }
            }
        }
        return finalizeCurrent()
    }

    /**
     * Detects Android Private Space from Personal space (u0) using Porter/Shell `dumpsys user`.
     * Returns null when already inside a non-personal profile, when Porter permission is unavailable,
     * or when no shell-accessible Private Space exists.
     */
    fun detectPrivateSpace(): PrivateSpaceInfo? {
        if (currentUserId() != 0) return null
        if (!ShizukuHelper.hasPorterPermission()) return null
        val output = ShizukuHelper.runCommandWithOutput("dumpsys user") ?: return null
        return parsePrivateSpaceFromDumpsysUser(output)
    }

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
