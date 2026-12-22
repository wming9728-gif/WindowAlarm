package cn.xmeverylucky.pane.region

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import cn.xmeverylucky.pane.R
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists

object CnOemPermissionSupport : BaseOemPermissionSupport() {

    override fun brandGuide(context: Context): BrandGuide = when (DeviceVendor.current()) {
        DeviceVendor.VIVO -> BrandGuide(
            brandLabel = "vivo / iQOO（OriginOS / FuntouchOS）",
            steps = listOf(
                "允许后台运行与防冻：应用信息 → 耗电管理/电池 → 选择「允许后台高耗电」或点进「允许后台使用」文字选择「无限制」（仅开启开关无效），并在应用信息页关闭「暂停闲置应用的活动」。",
                "开机自启动：应用信息 → 权限 → 自启动 → 开启。",
                "允许锁屏通知：应用信息 → 通知 → 闹钟响铃 → 开启锁屏通知与横幅提示。",
                "后台弹出界面：应用信息 → 权限 → 同时开启「锁屏显示」和「后台弹出界面」。",
            ),
        )
        DeviceVendor.XIAOMI -> BrandGuide(
            brandLabel = "小米 / Redmi（HyperOS / MIUI）",
            steps = listOf(
                "允许后台运行与防冻：应用信息 → 省电策略选择「无限制」，并关闭「暂停闲置应用的活动」（如有）。",
                "开机自启动：应用信息 → 自启动 → 开启。",
                "允许锁屏通知：应用信息 → 通知管理 → 闹钟响铃 → 开启锁屏通知与悬浮通知。",
                "后台弹出界面：应用信息 → 其他权限 → 开启「锁屏显示」和「后台弹出界面」。",
            ),
        )
        DeviceVendor.OPPO -> BrandGuide(
            brandLabel = "OPPO / 一加 / realme（ColorOS）",
            steps = listOf(
                "允许后台运行与防冻：应用信息 → 耗电管理开启「允许完全后台行为」，并关闭「暂停闲置应用的活动」（如有）。",
                "开机自启动：应用信息 → 耗电管理 → 开启「允许应用自启动」。",
                "允许锁屏通知：应用信息 → 通知管理 → 闹钟响铃 → 开启锁屏通知与横幅。",
                "后台弹出界面：应用信息 → 权限管理/其他权限 → 允许悬浮窗与锁屏显示。",
            ),
        )
        DeviceVendor.HUAWEI, DeviceVendor.HONOR -> BrandGuide(
            brandLabel = "华为 / 荣耀（HarmonyOS / MagicOS）",
            steps = listOf(
                "后台运行与防冻：应用信息 → 耗电详情/应用启动管理 → 关闭自动管理，开启「允许自启动」和「允许后台活动」，并关闭闲置应用限制（如有）。",
                "允许锁屏通知：应用信息 → 通知管理 → 闹钟响铃 → 开启锁屏通知与横幅。",
                "后台弹出界面：应用信息 → 权限 → 开启悬浮窗与锁屏显示（如设备提供）。",
            ),
        )
        DeviceVendor.SAMSUNG -> BrandGuide(
            brandLabel = "三星（One UI）",
            steps = listOf(
                "允许后台运行与防冻：应用信息 → 电池选择「不受限制」，并关闭「暂停闲置应用的活动」。",
                "允许锁屏通知：应用信息 → 通知 → 通知类别 → 闹钟响铃 → 允许锁屏显示与弹出。",
                "开机自启动：确保本应用未加入「休眠/深度休眠应用程序」列表。",
            ),
        )
        else -> BrandGuide(
            brandLabel = "Android 通用路径",
            steps = listOf(
                "允许后台运行与防冻：应用信息 → 电池/耗电管理 → 点进「允许后台使用」文字选择「无限制/允许后台高耗电」（仅开启开关或保持「优化」无效），并关闭「暂停闲置应用的活动」。",
                "开机自启动：在应用信息或系统管家中允许本应用自启动。",
                "允许锁屏通知：应用信息 → 通知 → 闹钟响铃 → 开启锁屏通知与紧急/横幅提示。",
                "后台弹出界面：应用信息 → 权限 → 开启「锁屏显示」与「后台弹出界面」（如有）。",
            ),
        )
    }

    override fun openNotificationSettings(context: Context) {
        XXPermissions.startPermissionActivity(
            context,
            PermissionLists.getPostNotificationsPermission(),
        )
    }

    override fun openExactAlarmSettings(context: Context) {
        XXPermissions.startPermissionActivity(
            context,
            PermissionLists.getScheduleExactAlarmPermission(),
        )
    }

    @SuppressLint("BatteryLife")
    override fun openBackgroundRun(context: Context, batteryIgnoring: Boolean) {
        if (!batteryIgnoring) {
            // 优先直接拉起系统忽略电池优化确认框，避免仅停留在应用电池一级设置页
            val pkgUri = Uri.parse("package:${context.packageName}")
            val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartAny(context, listOf(directIntent))) {
                showTip(context, context.getString(R.string.oem_tip_bg_run_direct))
                return
            }
            // 直达弹窗被系统拦截或不存在时，回退至 XXPermissions 设置页跳转
            val fallbackStarted = try {
                XXPermissions.startPermissionActivity(
                    context,
                    PermissionLists.getRequestIgnoreBatteryOptimizationsPermission(),
                )
                true
            } catch (_: Exception) {
                false
            }
            if (fallbackStarted) {
                showTip(context, context.getString(R.string.oem_tip_bg_run_fallback))
                return
            }
        }
        openAppDetails(context, context.getString(R.string.oem_tip_bg_run_fallback))
    }

    override fun openAutostart(context: Context) {
        val candidates = when (DeviceVendor.current()) {
            DeviceVendor.VIVO -> listOf(
                componentIntent(context, "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                componentIntent(context, "com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            )
            DeviceVendor.XIAOMI -> listOf(
                componentIntent(context, "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            )
            DeviceVendor.OPPO -> listOf(
                componentIntent(context, "com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                componentIntent(context, "com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
            )
            DeviceVendor.HUAWEI, DeviceVendor.HONOR -> listOf(
                componentIntent(context, "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                componentIntent(context, "com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            )
            else -> emptyList()
        }
        if (tryStartAny(context, candidates)) {
            showTip(context, context.getString(R.string.oem_tip_autostart_direct))
        } else {
            XXPermissions.startPermissionActivity(context)
            showTip(context, context.getString(R.string.oem_tip_autostart_fallback))
        }
    }

    override fun openBackgroundPopup(context: Context) {
        val pkgName = context.packageName
        val candidates = when (DeviceVendor.current()) {
            DeviceVendor.VIVO -> listOf(
                componentIntent(
                    context,
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
                ).putExtra("packagename", pkgName),
            )
            DeviceVendor.XIAOMI -> listOf(
                Intent("miui.intent.action.APP_PERM_EDITOR")
                    .putExtra("extra_pkgname", pkgName)
                    .apply { if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            )
            else -> emptyList()
        }
        if (tryStartAny(context, candidates)) {
            showTip(context, context.getString(R.string.oem_tip_bg_popup_direct))
        } else {
            XXPermissions.startPermissionActivity(context)
            showTip(context, context.getString(R.string.oem_tip_bg_popup_fallback))
        }
    }

    override fun openAppDetails(context: Context, toastMessage: String?) {
        XXPermissions.startPermissionActivity(context)
        if (!toastMessage.isNullOrBlank()) showTip(context, toastMessage)
    }

    private fun componentIntent(context: Context, pkg: String, cls: String): Intent =
        Intent().setComponent(ComponentName(pkg, cls)).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
