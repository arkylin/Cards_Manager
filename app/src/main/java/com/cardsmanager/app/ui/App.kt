package com.cardsmanager.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.cardsmanager.app.data.CardRepository
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.navigation.AppNavigator
import com.cardsmanager.app.navigation.AppScreen
import com.cardsmanager.app.settings.ThemeMode
import com.cardsmanager.app.state.CardStore
import com.cardsmanager.app.ui.camera.CameraCaptureScreen
import com.cardsmanager.app.ui.form.CardFormScreen
import com.cardsmanager.app.ui.home.HomeScreen
import com.cardsmanager.app.ui.theme.CardsManagerTheme
import com.cardsmanager.app.ui.theme.WalletBackground
import kotlinx.coroutines.launch

@Composable
fun App() {
    CardsManagerTheme(mode = ThemeMode.DARK) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val store = remember { CardStore(CardRepository(context)) }
        val navigator = remember { AppNavigator() }

        var draft by remember { mutableStateOf<CardDraft?>(null) }
        var importing by remember { mutableStateOf(false) }
        var pendingSlot by remember { mutableStateOf(ImageSlot.FRONT) }
        var expandedCardId by rememberSaveable { mutableStateOf<String?>(null) }
        var deletingCardId by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) { store.load() }
        LaunchedEffect(store.loading, store.cards.toList()) {
            if (!store.loading) {
                if (store.cards.isEmpty()) {
                    expandedCardId = null
                } else if (store.cards.none { it.id == expandedCardId }) {
                    expandedCardId = store.cards.first().id
                }
            }
        }
        LaunchedEffect(store.loadWarning) {
            store.loadWarning?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        }

        fun toast(message: String?) {
            if (!message.isNullOrBlank()) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }

        val galleryLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            val target = draft
            if (uri != null && target != null) {
                scope.launch {
                    importing = true
                    val saved = store.importImage(uri, target.id, pendingSlot)
                    importing = false
                    if (saved == null) {
                        toast("图片导入失败，请重试")
                    } else {
                        draft = draft?.let { current ->
                            if (current.id != target.id) {
                                current
                            } else {
                                current.copy(
                                    frontImage = if (pendingSlot == ImageSlot.FRONT) saved else current.frontImage,
                                    backImage = if (pendingSlot == ImageSlot.BACK) saved else current.backImage
                                )
                            }
                        }
                    }
                }
            }
        }

        fun openGallery(slot: ImageSlot) {
            pendingSlot = slot
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val cameraPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                navigator.push(AppScreen.Camera(pendingSlot))
            } else {
                toast("未授予相机权限，请在系统设置中开启后重试")
            }
        }

        fun openCamera(slot: ImageSlot) {
            pendingSlot = slot
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                navigator.push(AppScreen.Camera(slot))
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        fun startAdd() {
            draft = CardDraft()
            navigator.push(AppScreen.Form(editId = null))
        }

        fun startEdit(cardId: String) {
            val card = store.find(cardId) ?: return
            draft = CardDraft.from(card)
            navigator.push(AppScreen.Form(editId = cardId))
        }

        fun handleBack() {
            if (!navigator.pop() && navigator.current != AppScreen.Home) {
                navigator.reset(AppScreen.Home)
            }
        }

        BackHandler(enabled = navigator.current != AppScreen.Home) { handleBack() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WalletBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            AnimatedContent(
                targetState = navigator.current,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 10 })
                        .togetherWith(
                            fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { -it / 20 }
                        )
                },
                label = "wallet-screen"
            ) { screen ->
                when (screen) {
                    AppScreen.Home -> HomeScreen(
                        cards = store.cards,
                        imageFile = { name -> store.imageFile(name) },
                        loading = store.loading,
                        expandedCardId = expandedCardId,
                        onExpandedChange = { expandedCardId = it },
                        onAdd = { startAdd() },
                        onEdit = { card -> startEdit(card.id) },
                        onDelete = { card ->
                            if (deletingCardId == null) {
                                deletingCardId = card.id
                                scope.launch {
                                    try {
                                        if (store.delete(card)) {
                                            if (expandedCardId == card.id) {
                                                expandedCardId = store.cards.firstOrNull()?.id
                                            }
                                        } else {
                                            toast(store.error ?: "删除失败")
                                        }
                                    } finally {
                                        deletingCardId = null
                                    }
                                }
                            }
                        }
                    )

                    is AppScreen.Form -> {
                        val current = draft
                        if (current == null || (screen.editId != null && current.id != screen.editId)) {
                            // The draft is cleared only after navigation has already
                            // moved on; never navigate from composition here.
                            Box(Modifier.fillMaxSize())
                        } else {
                            CardFormScreen(
                                draft = current,
                                imageFile = { name -> store.imageFile(name) },
                                saving = store.saving,
                                importing = importing,
                                onDraftChange = { updated -> draft = updated },
                                onPickGallery = { slot -> openGallery(slot) },
                                onOpenCamera = { slot -> openCamera(slot) },
                                onBack = {
                                    draft = null
                                    handleBack()
                                },
                                onSave = {
                                    val validated = current.validate()
                                    draft = validated
                                    if (validated.nameError == null) {
                                        scope.launch {
                                            val saved = store.save(validated)
                                            if (saved != null) {
                                                expandedCardId = saved.id
                                                navigator.reset(AppScreen.Home)
                                                draft = null
                                            } else {
                                                toast(store.error ?: "保存失败")
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    is AppScreen.Camera -> {
                        CameraCaptureScreen(
                            onCaptured = { file ->
                                val target = draft
                                if (target == null) {
                                    file.delete()
                                    if (navigator.current === screen) navigator.pop()
                                } else {
                                    scope.launch {
                                        importing = true
                                        val saved = store.importCaptured(file, target.id, screen.slot)
                                        importing = false
                                        file.delete()
                                        if (saved == null) {
                                            toast("照片处理失败，请重试")
                                        } else if (draft?.id == target.id) {
                                            draft = draft?.copy(
                                                frontImage = if (screen.slot == ImageSlot.FRONT) saved else draft?.frontImage,
                                                backImage = if (screen.slot == ImageSlot.BACK) saved else draft?.backImage
                                            )
                                        }
                                        if (navigator.current === screen) navigator.pop()
                                    }
                                }
                            },
                            onCancel = { navigator.pop() },
                            onError = { message -> toast(message) }
                        )
                    }
                }
            }
        }
    }
}
