package cc.dinnerparty.compose.utils

import android.net.Uri
import cc.dinnerparty.compose.api.ApiClient

/**
 * 图片地址解析。
 *
 * 规则与 web 的 `resolveResourceUrl` / `imageThumbnailUrl` 保持一致：
 * 后端返回的可能是完整地址、协议相对地址，也可能是相对后端根路径的地址（如 `/uploads/...`、
 * `/places/check-in-photos/...`），展示前统一补成可直接加载的完整 URL。
 */
object ImageUrls {

    /** 地点图片所在的 OSS 目录，只有落在这里的地址才追加缩略参数 */
    private const val OssBase = "https://cdn.mccolor.cc/food"

    /** 历史上出现过的旧域名，展示前换成新域名 */
    private const val LegacyHost = "//dinnerparty.cc:2053"
    private const val CurrentHost = "//cn.dinnerparty.cc:2053"

    /** 列表与详情用的缩略宽度，与 web 卡片一致 */
    const val DetailWidth = 800

    /**
     * 把后端返回的地址补成完整 URL，拿不到有效地址时返回 null。
     */
    fun resolve(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return when {
            value.startsWith("data:") || value.startsWith("blob:") -> value
            value.startsWith("http://") || value.startsWith("https://") ->
                value.replace(LegacyHost, CurrentHost)
            // 协议相对地址
            value.startsWith("//") -> "https:$value".replace(LegacyHost, CurrentHost)
            // 相对后端根路径的地址
            else -> ApiClient.BASE_URL + value.trimStart('/')
        }
    }

    /**
     * 卡片里展示的缩略图：仅 OSS 地址且未带查询参数、不是动图时追加缩略参数，其余原样返回。
     */
    fun thumbnail(raw: String?, width: Int = DetailWidth): String? {
        val url = resolve(raw) ?: return null
        val size = width.coerceIn(16, 4096)
        if (!url.startsWith("$OssBase/") || url.contains('?') || url.endsWith(".gif", true)) {
            return url
        }
        return "$url?x-oss-process=image/auto-orient,1/resize,w_$size/quality,q_80/format,webp"
    }

    /** 公开日记里的照片，快照 id 与图片 id 一起定位。 */
    fun publicDiaryMediaUrl(publicId: String, mediaId: String): String =
        "${ApiClient.BASE_URL}api/public/journeys/${Uri.encode(publicId)}/media/${Uri.encode(mediaId)}"

    /**
     * 住民头像地址，规则与 web 的 `resolveAvatarUrl` 一致：
     * 完整地址直用，`/xxx` 补后端基址，没有地址但有 `has_avatar` 时退回 `/users/{id}/avatar`，
     * 都没有返回 null，由调用方显示默认头像。
     */
    fun avatarUrl(raw: String?, hasAvatar: Boolean, userId: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        if (value.startsWith("/")) return ApiClient.BASE_URL + value.trimStart('/')
        val id = userId?.trim().orEmpty()
        if (id.isNotEmpty() && hasAvatar) return "${ApiClient.BASE_URL}users/${Uri.encode(id)}/avatar"
        return null
    }
}
