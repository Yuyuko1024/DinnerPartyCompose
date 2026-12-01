package cc.dinnerparty.compose.api.model

/** 与后端 adminPermissions.js 一致的权限项 */
enum class AdminPermission {
    MANAGE_USERS,
    MANAGE_USERS_GENERAL,
    MANAGE_TAGS,
    MANAGE_BANS,
    VIEW_AUDIT,
    MANAGE_PLACES,
    MANAGE_INVITES,
    MANAGE_SKIN_CODES,
    MANAGE_COMMENTS,
    MANAGE_ANNOUNCEMENTS,
    MANAGE_FEEDBACK,
}

/** YOUMU 能管普通住民 其余与 YUYUKO 一致 少一个建号权限 */
private val YoumuPermissions = setOf(
    AdminPermission.MANAGE_USERS_GENERAL,
    AdminPermission.MANAGE_TAGS,
    AdminPermission.MANAGE_BANS,
    AdminPermission.VIEW_AUDIT,
    AdminPermission.MANAGE_PLACES,
    AdminPermission.MANAGE_INVITES,
    AdminPermission.MANAGE_COMMENTS,
    AdminPermission.MANAGE_ANNOUNCEMENTS,
    AdminPermission.MANAGE_FEEDBACK,
)

private val YuyukoPermissions = YoumuPermissions + AdminPermission.MANAGE_USERS + AdminPermission.MANAGE_SKIN_CODES

private val KomachiPermissions = setOf(
    AdminPermission.MANAGE_USERS_GENERAL,
    AdminPermission.VIEW_AUDIT,
    AdminPermission.MANAGE_PLACES,
    AdminPermission.MANAGE_COMMENTS,
    AdminPermission.MANAGE_FEEDBACK,
)

fun User.permissions(): Set<AdminPermission> = when (adminLevel) {
    "YUYUKO" -> YuyukoPermissions
    "YOUMU" -> YoumuPermissions
    "KOMACHI" -> KomachiPermissions
    else -> emptySet()
}

fun User.hasPermission(permission: AdminPermission): Boolean =
    permission in permissions()
