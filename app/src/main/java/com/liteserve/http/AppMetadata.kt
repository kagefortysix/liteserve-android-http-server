package com.liteserve.http

object AppMetadata {
    const val APP_NAME = "LiteServe"
    const val DEVELOPER_NAME = "kagefortysix"
    const val DEVELOPER_URL = "https://github.com/kagefortysix"
    const val REPO_SLUG = "kagefortysix/liteserve-android-http-server"
    const val REPO_URL = "https://github.com/$REPO_SLUG"
    const val RELEASES_URL = "$REPO_URL/releases/latest"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_SLUG/releases/latest"
    val VERSION_NAME: String get() = BuildConfig.VERSION_NAME
    val VERSION_CODE: Int get() = BuildConfig.VERSION_CODE
    val DEFAULT_SERVER_HEADER: String get() = "$APP_NAME/$VERSION_NAME"
}
