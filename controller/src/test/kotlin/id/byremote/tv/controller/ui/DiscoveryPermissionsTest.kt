package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoveryPermissionsTest {
    @Test fun nothingIsRequiredWhileTheAppTargetsSdk36EvenOnAndroid17() = assertEquals(emptyList(), DiscoveryPermissions.required(deviceSdk = 37, targetSdk = 36))
    @Test fun nothingIsRequiredOnOlderDevicesEvenWhenTargeting37() = assertEquals(emptyList(), DiscoveryPermissions.required(deviceSdk = 36, targetSdk = 37))
    @Test fun localNetworkPermissionIsRequiredOnlyWhenBothDeviceAndTargetAre37OrHigher() =
        assertEquals(listOf("android.permission.ACCESS_LOCAL_NETWORK"), DiscoveryPermissions.required(deviceSdk = 37, targetSdk = 37))
}
