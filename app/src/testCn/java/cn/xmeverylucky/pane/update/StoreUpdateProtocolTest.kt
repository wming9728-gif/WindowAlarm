package cn.xmeverylucky.pane.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreUpdateProtocolTest {

    @Test
    fun buildVivoUpdateUri_defaultImmediateFullScreen() {
        val uri = StoreUpdateProtocol.buildVivoUpdateUri("cn.xmeverylucky.pane")
        assertEquals(
            "market://details?id=cn.xmeverylucky.pane&th_name=self_update",
            uri,
        )
    }

    @Test
    fun buildVivoUpdateUri_withHalfScreenDelayAndGrayApkId() {
        val uri = StoreUpdateProtocol.buildVivoUpdateUri(
            appPackageName = "cn.xmeverylucky.pane",
            options = VivoUpdateOptions(
                delayInstall = true,
                halfScreen = true,
                grayApkId = "123456",
            ),
        )
        assertEquals(
            "market://details?id=cn.xmeverylucky.pane&th_name=self_update&th_update_delay=1&th_update_half=1&gray_apk_id=123456",
            uri,
        )
    }

    @Test
    fun detectVendor_recognizesMajorChineseOems() {
        assertEquals(StoreVendor.VIVO, StoreUpdateProtocol.detectVendor("vivo", "vivo"))
        assertEquals(StoreVendor.VIVO, StoreUpdateProtocol.detectVendor("vivo", "iQOO"))
        assertEquals(StoreVendor.XIAOMI, StoreUpdateProtocol.detectVendor("Xiaomi", "Redmi"))
        assertEquals(StoreVendor.OPPO, StoreUpdateProtocol.detectVendor("OPPO", "OnePlus"))
        assertEquals(StoreVendor.HONOR, StoreUpdateProtocol.detectVendor("HONOR", "HONOR"))
        assertEquals(StoreVendor.HUAWEI, StoreUpdateProtocol.detectVendor("HUAWEI", "HUAWEI"))
        assertEquals(StoreVendor.MEIZU, StoreUpdateProtocol.detectVendor("Meizu", "Meizu"))
        assertEquals(StoreVendor.SAMSUNG, StoreUpdateProtocol.detectVendor("samsung", "samsung"))
        assertEquals(StoreVendor.OTHER, StoreUpdateProtocol.detectVendor("Google", "Pixel"))
    }

    @Test
    fun buildVendorStoreTargets_includesSpecificStoreAndGenericFallback() {
        val vivoTargets = StoreUpdateProtocol.buildVendorStoreTargets(
            vendor = StoreVendor.VIVO,
            appPackageName = "cn.xmeverylucky.pane",
        )
        assertEquals(3, vivoTargets.size)
        assertEquals("com.bbk.appstore", vivoTargets[0].packageName)
        assertEquals(
            "market://details?id=cn.xmeverylucky.pane&th_name=self_update",
            vivoTargets[0].uri,
        )
        assertNull(vivoTargets.last().packageName)
        assertEquals("market://details?id=cn.xmeverylucky.pane", vivoTargets.last().uri)

        val xiaomiTargets = StoreUpdateProtocol.buildVendorStoreTargets(
            vendor = StoreVendor.XIAOMI,
            appPackageName = "cn.xmeverylucky.pane",
        )
        assertEquals("com.xiaomi.market", xiaomiTargets.first().packageName)
        assertEquals("market://details?id=cn.xmeverylucky.pane", xiaomiTargets.first().uri)
        assertNull(xiaomiTargets.last().packageName)

        val oppoTargets = StoreUpdateProtocol.buildVendorStoreTargets(
            vendor = StoreVendor.OPPO,
            appPackageName = "cn.xmeverylucky.pane",
        )
        assertEquals("com.heytap.market", oppoTargets[0].packageName)
        assertEquals("com.oppo.market", oppoTargets[1].packageName)
        assertTrue(oppoTargets[0].uri.contains("caller=cn.xmeverylucky.pane"))
        assertTrue(oppoTargets[0].uri.contains("atd=false"))
    }

    @Test
    fun isRemoteVersionNewer_comparesCorrectly() {
        assertTrue(StoreUpdateProtocol.isRemoteVersionNewer("2", 1L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer("1", 1L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer("1", 2L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer(null, 1L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer("", 1L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer("0", 1L))
        assertFalse(StoreUpdateProtocol.isRemoteVersionNewer("not_a_number", 1L))
        assertEquals(12L, StoreUpdateProtocol.parseVersionCode(" 12 "))
        assertNull(StoreUpdateProtocol.parseVersionCode("0"))
    }

    @Test
    fun shouldRunSilentCheck_respectsCooldown() {
        val cooldown = StoreUpdateProtocol.AUTO_CHECK_COOLDOWN_MS
        assertTrue(StoreUpdateProtocol.shouldRunSilentCheck(0L, 1_000L, cooldown))
        assertFalse(StoreUpdateProtocol.shouldRunSilentCheck(1_000L, 1_000L + cooldown - 1L, cooldown))
        assertTrue(StoreUpdateProtocol.shouldRunSilentCheck(1_000L, 1_000L + cooldown, cooldown))
        assertTrue(StoreUpdateProtocol.shouldRunSilentCheck(5_000L, 1_000L, cooldown))
    }
}
