package com.cardsmanager.app.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.cardsmanager.app.model.CropQuad
import com.cardsmanager.app.model.ImageSlot
import java.io.File

/** 一次「看完整照片」请求的完整参数，宿主照此渲染大图，不用再回头查卡片。 */
data class CardViewerTarget(
    val title: String,
    val frontFile: File?,
    val frontCrop: CropQuad?,
    val backFile: File?,
    val backCrop: CropQuad?,
    val initialSide: ImageSlot
)

/**
 * 大图预览的宿主。预览不走 Dialog：Dialog 有自己的窗口，窗口会被系统栏内缩，
 * 状态栏那一条只会露出被压暗的下层页面。改为叠在 Activity 根布局最上层，
 * 和根窗口共用同一份 edge-to-edge。
 */
fun interface CardViewerHost {
    fun show(target: CardViewerTarget)
}

val LocalCardViewerHost = staticCompositionLocalOf<CardViewerHost?> { null }
