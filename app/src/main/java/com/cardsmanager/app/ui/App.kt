package com.cardsmanager.app.ui

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardsmanager.app.data.CardRepository
import com.cardsmanager.app.data.StoragePaths
import com.cardsmanager.app.data.WalletExporter
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.navigation.AppNavigator
import com.cardsmanager.app.navigation.NavigationDirection
import com.cardsmanager.app.navigation.AppScreen
import com.cardsmanager.app.security.AppLockGate
import com.cardsmanager.app.security.BiometricHelper
import com.cardsmanager.app.security.BootstrapResult
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.StorageMigration
import com.cardsmanager.app.security.TransientDataCleaner
import com.cardsmanager.app.security.WalletSecurity
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.state.CardStore
import com.cardsmanager.app.ui.camera.CameraCaptureScreen
import com.cardsmanager.app.ui.form.CardFormScreen
import com.cardsmanager.app.ui.home.HomeScreen
import com.cardsmanager.app.ui.lock.KeyLostScreen
import com.cardsmanager.app.ui.lock.LockScreen
import com.cardsmanager.app.ui.settings.SettingsScreen
import com.cardsmanager.app.ui.theme.CardsManagerTheme
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletMotion
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.components.GlassSurface
import com.cardsmanager.app.ui.components.WalletBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun App() {
    val context = LocalContext.current
    val settings = remember { SettingsStore(context) }
    CardsManagerTheme(mode = settings.themeMode, style = settings.themeStyle) {
        WalletRoot(settings)
    }
}

@Composable
private fun WalletRoot(settings: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalWalletColors.current
    val crypto = remember { WalletSecurity.crypto ?: WalletSecurity.install(CryptoManager(context)) }
    val activity = remember(context) { context.findActivity() }
    val biometric = remember(activity, crypto) { activity?.let { BiometricHelper(it, crypto) } }

    var bootstrapDone by remember { mutableStateOf(false) }
    var unlocked by remember { mutableStateOf(false) }
    var keyLost by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var lockError by remember { mutableStateOf<String?>(null) }
    var lockVersion by remember { mutableIntStateOf(0) }

    val lockType = remember(lockVersion) { crypto.lockType() }
    val pinLength = remember(lockVersion) { crypto.pinLength() }
    val biometricEnabled = remember(lockVersion) { crypto.isBiometricEnabled() }

    suspend fun enterSession() {
        withContext(Dispatchers.IO) { TransientDataCleaner.clean(context) }
        StorageMigration.migrate(context, crypto)
        unlocked = true
        keyLost = false
        lockError = null
        AppLockGate.lastStoppedAt = 0
        lockVersion++
    }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { crypto.bootstrap() }
        when (result) {
            BootstrapResult.UNLOCKED -> enterSession()
            BootstrapResult.LOCKED -> Unit
            BootstrapResult.KEY_LOST -> keyLost = true
        }
        bootstrapDone = true
    }

    AutoLock(
        settings = settings,
        crypto = crypto,
        active = unlocked,
        onLock = {
            crypto.lock()
            unlocked = false
            lockError = null
            submitting = false
            lockVersion++
        }
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when {
            !bootstrapDone -> BootstrapScreen()
            keyLost -> KeyLostScreen(
                onReset = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            crypto.resetAll()
                            clearWalletFiles(context)
                        }
                        val result = withContext(Dispatchers.IO) { crypto.bootstrap() }
                        if (result == BootstrapResult.UNLOCKED) {
                            keyLost = false
                            enterSession()
                        } else {
                            keyLost = true
                        }
                    }
                },
                onExit = { activity?.finish() }
            )
            !unlocked -> LockScreen(
                lockType = lockType,
                pinLength = pinLength,
                biometricEnabled = biometricEnabled && biometric?.canAuthenticate() == true,
                submitting = submitting,
                error = lockError,
                onSecret = { secret ->
                    lockError = null
                    submitting = true
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) { crypto.unlockWithSecret(secret) }
                        if (ok) {
                            enterSession()
                        } else {
                            lockError = "凭据错误，请重试"
                        }
                        submitting = false
                    }
                },
                onBiometric = {
                    if (biometric == null) {
                        lockError = "此设备不支持指纹解锁"
                    } else {
                        lockError = null
                        biometric.unlock { ok ->
                            if (ok) {
                                scope.launch { enterSession() }
                            } else {
                                lockError = "指纹解锁失败，请使用凭据"
                            }
                        }
                    }
                }
            )
            else -> WalletSession(
                settings = settings,
                crypto = crypto,
                onSettingsChanged = { lockVersion++ }
            )
        }
    }
}

@Composable
private fun BootstrapScreen() {
    val colors = LocalWalletColors.current
    WalletBackdrop {
        Column(
            modifier = Modifier.fillMaxSize().padding(WalletSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GlassSurface(
                modifier = Modifier.size(78.dp),
                shape = WalletShapes.circle,
                fill = colors.accentSoft,
                elevation = 10.dp
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(WalletSpacing.xl))
            Text("卡包", color = colors.textPrimary, style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(WalletSpacing.xs))
            Text(
                "正在准备本地加密存储…",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(WalletSpacing.xl))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = colors.accent,
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun WalletSession(
    settings: SettingsStore,
    crypto: CryptoManager,
    onSettingsChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { CardStore(CardRepository(context, crypto)) }
    val navigator = remember { AppNavigator() }
    val exporter = remember { WalletExporter(context, StoragePaths(context), crypto) }
    val reduceMotion = rememberReduceMotion()

    var draft by remember { mutableStateOf<CardDraft?>(null) }
    var importing by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf(ImageSlot.FRONT) }
    var expandedCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingCardId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(store) { store.load() }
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
        AppLockGate.suppressAutoLockUntil = 0
        AppLockGate.lastStoppedAt = 0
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
        AppLockGate.suppressAutoLockUntil = System.currentTimeMillis() + 10 * 60 * 1000L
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

    AnimatedContent(
        targetState = navigator.current,
        transitionSpec = {
            val returningHome = targetState == AppScreen.Home ||
                navigator.direction == NavigationDirection.BACKWARD
            val enterSlide = if (reduceMotion) {
                androidx.compose.animation.EnterTransition.None
            } else {
                slideInHorizontally(
                    animationSpec = tween(WalletMotion.Standard, easing = WalletMotion.easeOut)
                ) { width -> if (returningHome) -width / 16 else width / 12 }
            }
            val exitSlide = if (reduceMotion) {
                androidx.compose.animation.ExitTransition.None
            } else {
                slideOutHorizontally(
                    animationSpec = tween(180, easing = WalletMotion.easeInOut)
                ) { width -> if (returningHome) width / 16 else -width / 22 }
            }
            val enter = fadeIn(
                tween(if (reduceMotion) 120 else WalletMotion.Standard, easing = WalletMotion.easeOut)
            ) + enterSlide
            val exit = fadeOut(
                tween(if (reduceMotion) 100 else 150, easing = WalletMotion.easeOut)
            ) + exitSlide
            enter togetherWith exit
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
                onSettings = { navigator.push(AppScreen.Settings) },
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

            AppScreen.Settings -> SettingsScreen(
                settings = settings,
                crypto = crypto,
                exporter = exporter,
                cards = store.cards,
                onInspectBackup = { uri -> store.isEncryptedBackup(uri) },
                onImportBackup = { uri, password, mode -> store.importBackup(uri, password, mode) },
                onBack = { handleBack() },
                onLockChanged = onSettingsChanged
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

@Composable
private fun AutoLock(
    settings: SettingsStore,
    crypto: CryptoManager,
    active: Boolean,
    onLock: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val timeout = settings.lockTimeout
    DisposableEffect(lifecycleOwner, active, timeout) {
        val observer = LifecycleEventObserver { _, event ->
            val now = System.currentTimeMillis()
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (now >= AppLockGate.suppressAutoLockUntil) {
                        AppLockGate.lastStoppedAt = now
                    }
                }

                Lifecycle.Event.ON_START -> {
                    if (now < AppLockGate.suppressAutoLockUntil) {
                        AppLockGate.lastStoppedAt = 0
                    } else if (active && crypto.hasUserLock() &&
                        AppLockGate.lastStoppedAt > 0 &&
                        now - AppLockGate.lastStoppedAt >= timeout.seconds * 1000L
                    ) {
                        AppLockGate.lastStoppedAt = 0
                        onLock()
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private fun clearWalletFiles(context: Context) {
    val paths = StoragePaths(context)
    paths.cardsFile.delete()
    paths.cardsBackupFile.delete()
    paths.cardsCorruptFile.delete()
    paths.cardsNewFile.delete()
    paths.imagesDir.listFiles()?.forEach { it.delete() }
    File(context.filesDir, "cards.json").delete()
    File(context.filesDir, "cards.json.bak").delete()
    File(context.filesDir, "cards.json.tmp").delete()
    File(context.filesDir, "cards.json.new").delete()
    File(context.filesDir, "cards.json.corrupt").delete()
    paths.cacheDir.listFiles()
        ?.filter { it.name.startsWith("wallet-export-") }
        ?.forEach { it.delete() }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
