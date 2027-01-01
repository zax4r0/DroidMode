package dev.zax4r0.droidmode.features.freezer

import com.android.apksig.ApkSigner
import com.reandroid.apk.ApkModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

class SidecarBuilderTest {

    @Test
    fun testIsolatedSidecarSynthesisPerProfile() {
        val templateFile = File("src/main/assets/sidecar_template.apk")
        assertTrue("Template APK must exist", templateFile.exists())

        val p12File = File("src/main/assets/sidecar.p12")
        assertTrue(p12File.exists())

        val ks = KeyStore.getInstance("PKCS12")
        FileInputStream(p12File).use { ks.load(it, "droidmode".toCharArray()) }
        val privateKey = ks.getKey("sidecar", "droidmode".toCharArray()) as PrivateKey
        val cert = ks.getCertificate("sidecar") as X509Certificate
        @Suppress("DEPRECATION")
        val signerConfig = ApkSigner.SignerConfig.Builder("sidecar", privateKey, listOf(cert)).build()

        val profiles = listOf(
            0 to listOf(FreezableApp("com.whatsapp", "WhatsApp", isSelected = true, isFrozen = true)),
            10 to listOf(FreezableApp("com.slack", "Slack", isSelected = true, isFrozen = true)),
            11 to listOf(FreezableApp("com.signal.app", "Signal", isSelected = true, isFrozen = false))
        )

        for ((userId, apps) in profiles) {
            val module = ApkModule.loadApkFile(templateFile)
            assertNotNull(module)

            val dummyPng = byteArrayOf(1, 2, 3, 4)
            val count = SidecarBuilder.configureSidecarModule(module, userId, apps) { dummyPng }
            assertEquals(apps.size, count)

            val unalignedFile = File("build/tmp/test_sidecar_u${userId}_unaligned.apk")
            val signedFile = File("build/tmp/test_sidecar_u${userId}_signed.apk")
            unalignedFile.parentFile?.mkdirs()
            if (unalignedFile.exists()) unalignedFile.delete()
            if (signedFile.exists()) signedFile.delete()

            module.writeApk(unalignedFile)
            assertTrue(unalignedFile.exists() && unalignedFile.length() > 0)

            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(unalignedFile)
                .setOutputApk(signedFile)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .build()
                .sign()

            assertTrue(signedFile.exists() && signedFile.length() > 0)

            // Reload the signed APK and verify complete profile isolation
            val reloaded = ApkModule.loadApkFile(signedFile)
            @Suppress("DEPRECATION")
            val manifest = reloaded.androidManifestBlock
            val expectedPkg = "dev.zax4r0.droidmode.sidecar.u$userId"
            assertEquals(expectedPkg, manifest.packageName)

            val appElement = manifest.applicationElement
            val providers = appElement.listElements("provider")
            assertEquals(1, providers.size)
            assertEquals(
                "$expectedPkg.provider",
                providers[0].searchAttributeByResourceId(0x01010018)?.valueAsString
            )
            assertEquals(
                "dev.zax4r0.droidmode.sidecar.SidecarProvider",
                providers[0].searchAttributeByResourceId(0x01010003)?.valueAsString
            )

            val receivers = appElement.listElements("receiver")
            assertEquals(1, receivers.size)
            assertEquals(
                "dev.zax4r0.droidmode.sidecar.SidecarReceiver",
                receivers[0].searchAttributeByResourceId(0x01010003)?.valueAsString
            )
            val receiverAction = receivers[0]
                .listElements("intent-filter")[0]
                .listElements("action")[0]
                .searchAttributeByResourceId(0x01010003)?.valueAsString
            assertEquals("$expectedPkg.SET_STATE", receiverAction)

            val aliases = appElement.listElements("activity-alias")
            assertEquals(apps.size, aliases.size)
            assertEquals(
                SidecarBuilder.getAliasName(apps[0].packageName),
                aliases[0].searchAttributeByResourceId(0x01010003)?.valueAsString
            )
            assertEquals(
                "dev.zax4r0.droidmode.sidecar.TrampolineActivity",
                aliases[0].searchAttributeByResourceId(0x01010202)?.valueAsString
            )

            val pkgBlock = reloaded.tableBlock.getPackageBlockById(0x7f)
            assertNotNull(pkgBlock)
            assertEquals(expectedPkg, pkgBlock?.name)
        }
    }

    @Test
    fun testPerUserNamingAndBroadcastIsolation() {
        val pkg = "com.whatsapp"
        assertEquals("dev.zax4r0.droidmode.sidecar.u0", SidecarBuilder.getSidecarPackage(0))
        assertEquals("dev.zax4r0.droidmode.sidecar.u11", SidecarBuilder.getSidecarPackage(11))
        assertEquals(".Alias_com_whatsapp", SidecarBuilder.getAliasName(pkg))
        assertEquals("dev.zax4r0.droidmode.sidecar.u0.Alias_com_whatsapp", SidecarBuilder.getAliasClassName(pkg, 0))
        assertEquals("dev.zax4r0.droidmode.sidecar.u11.Alias_com_whatsapp", SidecarBuilder.getAliasClassName(pkg, 11))
        assertEquals("dev.zax4r0.droidmode.sidecar.u11/.Alias_com_whatsapp", SidecarBuilder.getFullComponent(pkg, 11))

        assertTrue(SidecarBuilder.isSidecarPackage("dev.zax4r0.droidmode.sidecar"))
        assertTrue(SidecarBuilder.isSidecarPackage("dev.zax4r0.droidmode.sidecar.u0"))
        assertTrue(SidecarBuilder.isSidecarPackage("dev.zax4r0.droidmode.sidecar.u11"))
        assertFalse(SidecarBuilder.isSidecarPackage("dev.zax4r0.droidmode"))
        assertFalse(SidecarBuilder.isSidecarPackage("com.whatsapp"))

        val cmd = SidecarBuilder.buildSyncBroadcastCommand(11, pkg, frozen = true)
        assertTrue(cmd.contains("--user 11"))
        assertTrue(cmd.contains("-a dev.zax4r0.droidmode.sidecar.u11.SET_STATE"))
        assertTrue(cmd.contains("-n dev.zax4r0.droidmode.sidecar.u11/dev.zax4r0.droidmode.sidecar.SidecarReceiver"))
        assertTrue(cmd.contains("--ei expected_user_id 11"))

        val callCmd = SidecarBuilder.buildCrossUserContentCallCommand(10, pkg, frozen = true)
        assertTrue(callCmd.contains("content call --user 10"))
        assertTrue(callCmd.contains("--uri content://dev.zax4r0.droidmode.sidecar.u10.provider"))
        assertTrue(callCmd.contains("--method set_state"))
        assertTrue(callCmd.contains("--extra expected_user_id:i:10"))

        val batchCmd = SidecarBuilder.buildCrossUserBatchContentCallCommand(
            10,
            listOf(
                FreezableApp("com.instagram.android", "Instagram", isSelected = true, isFrozen = true, userId = 10),
                FreezableApp("com.Slack", "Slack", isSelected = true, isFrozen = false, userId = 10)
            )
        )
        assertTrue(batchCmd.contains("content call --user 10"))
        assertTrue(batchCmd.contains("--method set_all_states_csv"))
        assertTrue(batchCmd.contains("--extra pairs:s:com.instagram.android=1,com.Slack=0"))

        assertEquals(1, SidecarBuilder.parseVersionCodeFromDumpsys("    versionCode=1 minSdk=26 targetSdk=36"))
        assertEquals(2, SidecarBuilder.parseVersionCodeFromDumpsys("    versionCode=2 minSdk=26 targetSdk=36"))
        assertEquals(null, SidecarBuilder.parseVersionCodeFromDumpsys("no version here"))
    }
}
