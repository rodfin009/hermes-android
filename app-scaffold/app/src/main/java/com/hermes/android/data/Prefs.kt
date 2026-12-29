package com.hermes.android.data

import android.content.Context

/** تفضيلات محفوظة تحكم الخدمة والإقلاع والواجهة. */
object Prefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("hermes_prefs", Context.MODE_PRIVATE)

    fun bootStart(context: Context): Boolean = prefs(context).getBoolean("bootStart", true)
    fun setBootStart(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("bootStart", v).apply()

    fun backgroundAlways(context: Context): Boolean =
        prefs(context).getBoolean("backgroundAlways", true)
    fun setBackgroundAlways(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("backgroundAlways", v).apply()

    fun wakeLock(context: Context): Boolean = prefs(context).getBoolean("wakeLock", false)
    fun setWakeLock(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("wakeLock", v).apply()

    fun taskNotifications(context: Context): Boolean =
        prefs(context).getBoolean("taskNotifications", true)
    fun setTaskNotifications(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("taskNotifications", v).apply()

    fun workspacePath(context: Context): String =
        prefs(context).getString("workspacePath", "~/workspace") ?: "~/workspace"
    fun setWorkspacePath(context: Context, v: String) =
        prefs(context).edit().putString("workspacePath", v).apply()

    fun gitName(context: Context): String = prefs(context).getString("gitName", "") ?: ""
    fun gitEmail(context: Context): String = prefs(context).getString("gitEmail", "") ?: ""
    fun setGitIdentity(context: Context, name: String, email: String) =
        prefs(context).edit().putString("gitName", name).putString("gitEmail", email).apply()

    fun onboardingDone(context: Context): Boolean =
        prefs(context).getBoolean("onboardingDone", false)
    fun setOnboardingDone(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("onboardingDone", v).apply()
    fun onboardingStep(context: Context): Int =
        prefs(context).getInt("onboardingStep", 0)
    fun setOnboardingStep(context: Context, v: Int) =
        prefs(context).edit().putInt("onboardingStep", v).apply()

    fun provider(context: Context): String =
        prefs(context).getString("provider", "OpenRouter") ?: "OpenRouter"
    fun setProvider(context: Context, v: String) =
        prefs(context).edit().putString("provider", v).apply()

    fun model(context: Context): String =
        prefs(context).getString("model", "") ?: ""
    fun setModel(context: Context, v: String) =
        prefs(context).edit().putString("model", v).apply()

    /**
     * وضع الثيم المحفوظ باسم [com.hermes.android.ui.HermesThemeMode].
     * الافتراضي DARK (اتجاه «حبر الليل») لا وضع النظام.
     */
    fun themeModeName(context: Context): String =
        prefs(context).getString("themeMode", "DARK") ?: "DARK"
    fun setThemeModeName(context: Context, v: String) =
        prefs(context).edit().putString("themeMode", v).apply()

    /** اتجاه الواجهة: عربي RTL افتراضياً، ويُحفظ اختيار المستخدم. */
    fun rtl(context: Context): Boolean = prefs(context).getBoolean("rtl", true)
    fun setRtl(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("rtl", v).apply()

    /**
     * مشاركة تخزين الهاتف مع Ubuntu: محفوظة لوقت ربطها فعلياً في
     * ProotRunner؛ الواجهة تعرضها قراءةً فقط حتى يتم الربط.
     */
    fun storageShared(context: Context): Boolean =
        prefs(context).getBoolean("storageShared", false)
    fun setStorageShared(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("storageShared", v).apply()

    /** طلب إذن الإشعارات تلقائياً مرة واحدة فقط؛ بعدها زر الإعدادات. */
    fun notificationPermissionAsked(context: Context): Boolean =
        prefs(context).getBoolean("notificationPermissionAsked", false)
    fun setNotificationPermissionAsked(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("notificationPermissionAsked", v).apply()

    /** آخر فحص تحديث صامت (تقييد 6 ساعات؛ الفحص اليدوي فوري دائماً). */
    fun lastSilentUpdateCheck(context: Context): Long =
        prefs(context).getLong("lastSilentUpdateCheck", 0L)
    fun setLastSilentUpdateCheck(context: Context, v: Long) =
        prefs(context).edit().putLong("lastSilentUpdateCheck", v).apply()

    /** حجم rootfs المحسوب آخر مرة + وقته (إعادة حساب يومية كحد أقصى). */
    fun rootfsSizeCache(context: Context): Pair<Long, Long> =
        prefs(context).getLong("rootfsSizeBytes", 0L) to
            prefs(context).getLong("rootfsSizeAt", 0L)
    fun setRootfsSizeCache(context: Context, bytes: Long, at: Long) =
        prefs(context).edit().putLong("rootfsSizeBytes", bytes)
            .putLong("rootfsSizeAt", at).apply()

    /** زمن إقلاع Gateway الأخير حتى /health سليم (قياس حقيقي). */
    fun lastGatewayBootMs(context: Context): Long =
        prefs(context).getLong("lastGatewayBootMs", 0L)
    fun setLastGatewayBootMs(context: Context, v: Long) =
        prefs(context).edit().putLong("lastGatewayBootMs", v).apply()

    fun gatewayWanted(context: Context): Boolean =
        prefs(context).getBoolean("gatewayWanted", true)
    fun setGatewayWanted(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("gatewayWanted", v).apply()
}
