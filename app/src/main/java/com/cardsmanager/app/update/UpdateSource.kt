package com.cardsmanager.app.update

/**
 * 更新检测的来源。国内直连 GitHub 常常不可用，所以提供第三方代理。
 */
enum class UpdateSource(
    val label: String,
    val summary: String
) {
    GITHUB(
        label = "GitHub 官方",
        summary = "直连 github.com，海外网络适用"
    ),
    GH_PROXY(
        label = "gh-proxy 加速",
        summary = "国内可用，检测与下载都走第三方代理"
    ),
    CUSTOM(
        label = "自定义地址",
        summary = "自己填写返回 Release 信息的 JSON 地址"
    );

    companion object {
        /**
         * 缺省用 gh-proxy 加速：国内直连 api.github.com 经常被限流或不可达，
         * 默认值应该是一次就能成功的那个。想直连的可在设置里切回 GitHub 官方。
         */
        fun fromName(value: String?): UpdateSource =
            entries.firstOrNull { it.name == value } ?: GH_PROXY
    }
}
