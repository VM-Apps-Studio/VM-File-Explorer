package com.vm.fileexplorer.core.navigation

import android.net.Uri

object VmRoutes {
    const val EXPLORER = "explorer"
    const val APPEARANCE = "appearance"
    const val USER_GUIDE = "user_guide"
    const val ANALYZER = "analyzer"
    const val DUPLICATES = "duplicates"
    const val APPS_MANAGER = "apps_manager"
    const val WIFI_SHARE = "wifi_share"
    const val FTP_CLIENT = "ftp_client"
    const val COMPONENT_GALLERY = "component_gallery"
    const val VIEWER_ARG_PATH = "path"
    const val VIEWER = "viewer/{$VIEWER_ARG_PATH}"

    fun viewerRoute(filePath: String): String = "viewer/${Uri.encode(filePath)}"
}
