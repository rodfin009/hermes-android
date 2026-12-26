package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.composables.icons.lucide.R as LucideR

/**
 * أيقونات Hermes الموحّدة — مصدر واحد لكل أيقونات التطبيق.
 *
 * الحزمة `com.composables:icons-lucide-android:2.2.1` لا توفّر ImageVector؛
 * هي موارد drawable متجهية (`lucide_ic_*`، 1665 أيقونة، تحقّقنا من الأسماء
 * داخل الـ AAR نفسه). لذلك كل قيمة هنا `@DrawableRes Int`، والرسم يكون عبر
 * [HermesIcon] (أو `painterResource(HermesIcons.X)` عند الحاجة المباشرة).
 *
 * مهم لحجم الـ APK: لا تُشِر إلى `LucideR.drawable.*` من أي مكان آخر.
 * إبقاء كل المراجع هنا يجعل R8 ‏(isShrinkResources) يحذف كل الأيقونات غير
 * المستعملة من الحزمة، فلا يبقى في الـ APK إلا ما في هذا الملف فعلاً.
 *
 * الاستعمال:
 * ```
 * HermesIcon(HermesIcons.Menu, contentDescription = "القائمة")
 * Icon(painterResource(HermesIcons.Send), contentDescription = "إرسال")
 * ```
 */
object HermesIcons {

    // -- التنقّل والأقسام ----------------------------------------------------

    /** قائمة / درج الأقسام. */
    @DrawableRes val Menu: Int = LucideR.drawable.lucide_ic_menu

    /** درج جانبي (بديل القائمة عند فتح الدرج). */
    @DrawableRes val Drawer: Int = LucideR.drawable.lucide_ic_panel_left

    /** المحادثة. */
    @DrawableRes val Chat: Int = LucideR.drawable.lucide_ic_message_circle

    /** قائمة المحادثات / الجلسات. */
    @DrawableRes val Chats: Int = LucideR.drawable.lucide_ic_messages_square

    /** محادثة جديدة. */
    @DrawableRes val NewChat: Int = LucideR.drawable.lucide_ic_square_pen

    /** النظام / الحالة العامة. */
    @DrawableRes val System: Int = LucideR.drawable.lucide_ic_activity

    /** موارد النظام (معالج/ذاكرة). */
    @DrawableRes val Resources: Int = LucideR.drawable.lucide_ic_cpu

    /** معاينة localhost. */
    @DrawableRes val Preview: Int = LucideR.drawable.lucide_ic_monitor

    /** معاينة داخل نافذة تطبيق. */
    @DrawableRes val PreviewWindow: Int = LucideR.drawable.lucide_ic_app_window

    /** مهام وعمليات. */
    @DrawableRes val Tasks: Int = LucideR.drawable.lucide_ic_list_checks

    /** مهام مجدولة (cron). */
    @DrawableRes val Cron: Int = LucideR.drawable.lucide_ic_clock

    /** المزيد — كل القدرات. */
    @DrawableRes val More: Int = LucideR.drawable.lucide_ic_ellipsis

    /** المزوّدون والنماذج. */
    @DrawableRes val Providers: Int = LucideR.drawable.lucide_ic_plug_zap

    /** خادم / بوابة محلية. */
    @DrawableRes val Server: Int = LucideR.drawable.lucide_ic_server

    /** مهارات (Skills). */
    @DrawableRes val Skills: Int = LucideR.drawable.lucide_ic_sparkles

    /** إضافة/توسعة (مهارة مركّبة). */
    @DrawableRes val Plugin: Int = LucideR.drawable.lucide_ic_puzzle

    /** ذاكرة. */
    @DrawableRes val Memory: Int = LucideR.drawable.lucide_ic_brain

    /** بوابات مراسلة. */
    @DrawableRes val Gateways: Int = LucideR.drawable.lucide_ic_network

    /** خطّاف ويب (webhook / MCP). */
    @DrawableRes val Webhook: Int = LucideR.drawable.lucide_ic_webhook

    /** الطرفية. */
    @DrawableRes val Terminal: Int = LucideR.drawable.lucide_ic_square_terminal

    /** الإعدادات. */
    @DrawableRes val Settings: Int = LucideR.drawable.lucide_ic_settings

    /** سير عمل / وكلاء. */
    @DrawableRes val Workflow: Int = LucideR.drawable.lucide_ic_workflow

    /** الوكيل نفسه. */
    @DrawableRes val Bot: Int = LucideR.drawable.lucide_ic_bot

    // -- إجراءات عامة -------------------------------------------------------

    /** بحث. */
    @DrawableRes val Search: Int = LucideR.drawable.lucide_ic_search

    /** إغلاق. */
    @DrawableRes val Close: Int = LucideR.drawable.lucide_ic_x

    /** إضافة. */
    @DrawableRes val Add: Int = LucideR.drawable.lucide_ic_plus

    /** إرسال. */
    @DrawableRes val Send: Int = LucideR.drawable.lucide_ic_send_horizontal

    /** إرسال (سهم لأعلى — زر الإدخال الدائري). */
    @DrawableRes val SendUp: Int = LucideR.drawable.lucide_ic_arrow_up

    /** تشغيل. */
    @DrawableRes val Play: Int = LucideR.drawable.lucide_ic_play

    /** إيقاف مؤقت. */
    @DrawableRes val Pause: Int = LucideR.drawable.lucide_ic_pause

    /** إيقاف. */
    @DrawableRes val Stop: Int = LucideR.drawable.lucide_ic_square

    /** طاقة (تشغيل/إيقاف خدمة). */
    @DrawableRes val Power: Int = LucideR.drawable.lucide_ic_power

    /** عين — إظهار. */
    @DrawableRes val Eye: Int = LucideR.drawable.lucide_ic_eye

    /** عين مشطوبة — إخفاء. */
    @DrawableRes val EyeOff: Int = LucideR.drawable.lucide_ic_eye_off

    /** اختيار / تم. */
    @DrawableRes val Check: Int = LucideR.drawable.lucide_ic_check

    /** مختار (دائرة صح). */
    @DrawableRes val Selected: Int = LucideR.drawable.lucide_ic_circle_check

    /** نسخ. */
    @DrawableRes val Copy: Int = LucideR.drawable.lucide_ic_copy

    /** حذف. */
    @DrawableRes val Delete: Int = LucideR.drawable.lucide_ic_trash_2

    /** حفظ. */
    @DrawableRes val Save: Int = LucideR.drawable.lucide_ic_save

    /** تحديث / إعادة محاولة. */
    @DrawableRes val Refresh: Int = LucideR.drawable.lucide_ic_refresh_cw

    /** تنزيل (تحديث التطبيق/الملفات). */
    @DrawableRes val Download: Int = LucideR.drawable.lucide_ic_download

    /** رفع. */
    @DrawableRes val Upload: Int = LucideR.drawable.lucide_ic_upload

    /** مفتاح API. */
    @DrawableRes val Key: Int = LucideR.drawable.lucide_ic_key_round

    /** ملفات / مجلد. */
    @DrawableRes val Folder: Int = LucideR.drawable.lucide_ic_folder_open

    /** كود / مشروع. */
    @DrawableRes val Code: Int = LucideR.drawable.lucide_ic_code

    /** سجل / تاريخ. */
    @DrawableRes val History: Int = LucideR.drawable.lucide_ic_history

    /** إشعارات. */
    @DrawableRes val Notifications: Int = LucideR.drawable.lucide_ic_bell

    /** ويب / رابط خارجي. */
    @DrawableRes val Globe: Int = LucideR.drawable.lucide_ic_globe

    // -- طيّ وتوسيع واتجاه --------------------------------------------------

    /** طيّ (إخفاء التفاصيل). */
    @DrawableRes val Collapse: Int = LucideR.drawable.lucide_ic_chevron_up

    /** توسيع (إظهار التفاصيل). */
    @DrawableRes val Expand: Int = LucideR.drawable.lucide_ic_chevron_down

    /** السابق / رجوع (يُعكَس بصرياً في RTL عند الحاجة). */
    @DrawableRes val ChevronLeft: Int = LucideR.drawable.lucide_ic_chevron_left

    /** التالي / تقدّم. */
    @DrawableRes val ChevronRight: Int = LucideR.drawable.lucide_ic_chevron_right

    // -- نشاط الوكيل داخل المحادثة -------------------------------------------

    /** تفكير الوكيل. */
    @DrawableRes val Thinking: Int = LucideR.drawable.lucide_ic_brain_circuit

    /** استدعاء أداة. */
    @DrawableRes val Tool: Int = LucideR.drawable.lucide_ic_wrench

    /** نتيجة أداة. */
    @DrawableRes val ToolResult: Int = LucideR.drawable.lucide_ic_clipboard_check

    /** جارٍ العمل (يُدوَّر بالأنيميشن عند الاستعمال). */
    @DrawableRes val Loading: Int = LucideR.drawable.lucide_ic_loader_circle

    // -- نسخ احتياطي وفحص ----------------------------------------------------

    /** نسخ احتياطي. */
    @DrawableRes val Backup: Int = LucideR.drawable.lucide_ic_database_backup

    /** أرشفة. */
    @DrawableRes val Archive: Int = LucideR.drawable.lucide_ic_archive

    /** استعادة نسخة احتياطية. */
    @DrawableRes val Restore: Int = LucideR.drawable.lucide_ic_archive_restore

    /** فحص صحة النظام/البوابة. */
    @DrawableRes val HealthCheck: Int = LucideR.drawable.lucide_ic_heart_pulse

    /** تشخيص. */
    @DrawableRes val Diagnostics: Int = LucideR.drawable.lucide_ic_stethoscope

    /** تحقق / سلامة. */
    @DrawableRes val Verified: Int = LucideR.drawable.lucide_ic_shield_check

    // -- حالات ---------------------------------------------------------------

    /** معلومة. */
    @DrawableRes val Info: Int = LucideR.drawable.lucide_ic_info

    /** تحذير. */
    @DrawableRes val Warning: Int = LucideR.drawable.lucide_ic_triangle_alert

    /** خطأ. */
    @DrawableRes val Error: Int = LucideR.drawable.lucide_ic_circle_alert
}

/**
 * يرسم أيقونة من [HermesIcons] بلون المحتوى الحالي افتراضياً.
 * أيقونات Lucide خطوط سوداء في الأصل، و[tint] يلوّنها عبر مرشّح لوني.
 */
@Composable
fun HermesIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
