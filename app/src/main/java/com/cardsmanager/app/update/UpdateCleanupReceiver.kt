package com.cardsmanager.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 新版装好后系统会发 ACTION_MY_PACKAGE_REPLACED：安装包已经落地，缓存里那份几十兆就该清掉。
 * 用户在系统安装器上取消时不会有这条广播，包留着下次「继续安装」，不必重下。
 */
class UpdateCleanupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        ApkInstaller(context).purgeDownloads()
    }
}
