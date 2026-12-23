package cc.dinnerparty.compose.data.model

/** 地址搜索命中的一条结果 */
data class AddressHit(
    val name: String,
    val address: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
)
