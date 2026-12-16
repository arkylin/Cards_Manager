package com.cardsmanager.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.app.Activity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cardsmanager.app.data.CardRepository
import com.cardsmanager.app.data.OtpRepository
import com.cardsmanager.app.data.StoragePaths
import com.cardsmanager.app.data.WalletExporter
import com.cardsmanager.app.model.CardCategory
import com.cardsmanager.app.model.CardDraft
import com.cardsmanager.app.model.ImageSlot
import com.cardsmanager.app.model.OtpDraft
import com.cardsmanager.app.otp.OtpAuthUri
import com.cardsmanager.app.navigation.AppNavigator
import com.cardsmanager.app.navigation.NavigationDirection
import com.cardsmanager.app.navigation.AppScreen
import com.cardsmanager.app.security.AppLockGate
import com.cardsmanager.app.security.BiometricHelper
import com.cardsmanager.app.security.BootstrapResult
import com.cardsmanager.app.security.CryptoManager
import com.cardsmanager.app.security.StorageMigration
import com.cardsmanager.app.security.TransientDataCleaner
import com.cardsmanager.app.scan.CardTextParser
import com.cardsmanager.app.scan.CardTextRecognizer
import com.cardsmanager.app.scan.CardTextSuggestions
import com.cardsmanager.app.security.WalletSecurity
import com.cardsmanager.app.settings.CardFaceMode
import com.cardsmanager.app.settings.ExpandedTapAction
import com.cardsmanager.app.settings.LauncherIcon
import com.cardsmanager.app.settings.LauncherIconController
import com.cardsmanager.app.settings.SettingsStore
import com.cardsmanager.app.settings.ThemeStyle
import com.cardsmanager.app.settings.toLauncherIcon
import com.cardsmanager.app.state.CardStore
import com.cardsmanager.app.state.OtpStore
import com.cardsmanager.app.ui.camera.CameraCaptureScreen
import com.cardsmanager.app.ui.camera.CropReviewScreen
import com.cardsmanager.app.ui.form.CardFormScreen
import com.cardsmanager.app.ui.form.OcrReviewDialog
import com.cardsmanager.app.ui.util.decodeCardBitmap
import com.cardsmanager.app.ui.home.HomeScreen
import com.cardsmanager.app.ui.lock.KeyLostScreen
import com.cardsmanager.app.ui.lock.LockScreen
import com.cardsmanager.app.ui.otp.OtpEditorScreen
import com.cardsmanager.app.ui.otp.OtpScanScreen
import com.cardsmanager.app.ui.otp.OtpScreen
import com.cardsmanager.app.ui.settings.SettingsScreen
import com.cardsmanager.app.update.UpdateChecker
import com.cardsmanager.app.update.UpdateInfo
import androidx.core.content.pm.PackageInfoCompat
import com.cardsmanager.app.ui.theme.CardsManagerTheme
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletMotion
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import com.cardsmanager.app.ui.components.AppMark
import com.cardsmanager.app.ui.components.CardImageViewer
import com.cardsmanager.app.ui.components.CardViewerHost
import com.cardsmanager.app.ui.components.CardViewerTarget
import com.cardsmanager.app.ui.components.LocalCardViewerHost
import com.cardsmanager.app.ui.components.WalletBackdrop
import com.cardsmanager.app.ui.components.WalletTab
import com.cardsmanager.app.ui.components.WalletTabBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun App() {
    val context = LocalContext.current
    val settings = remember { SettingsStore(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            LauncherIconController.apply(context, settings.themeStyle.toLauncherIcon())
        }
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                LauncherIconController.flushPending(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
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
    // 只用来决定要不要自动弹指纹：手动点按钮照旧可点，弹出失败时把系统原话显示出来
    val biometricAvailable = remember(lockVersion) { biometric?.canAuthenticate() == true }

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

    // 底部主导航在标签根页面才出现；系统导航栏区域跟着它的底色走，
    // 手势条/三键导航才不会在半透明背景上留一条和栏体不一致的色带。
    var bottomChromeVisible by remember { mutableStateOf(false) }
    val bottomChrome by animateColorAsState(
        targetValue = if (bottomChromeVisible) colors.surface else colors.background,
        animationSpec = tween(160, easing = WalletMotion.easeOut),
        label = "bottom-chrome"
    )
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var viewerTarget by remember { mutableStateOf<CardViewerTarget?>(null) }
    val viewerHost = remember { CardViewerHost { target -> viewerTarget = target } }

    // 外层不带任何系统栏内边距：大图预览要铺满整块屏幕（含状态栏和导航栏）
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    if (navBarInset > 0.dp) {
                        val bandHeight = navBarInset.toPx()
                        drawRect(
                            color = bottomChrome,
                            topLeft = Offset(0f, size.height - bandHeight),
                            size = Size(size.width, bandHeight)
                        )
                    }
                }
                // 只给系统导航栏留位：状态栏交给各页面自己处理，
                // 相机、裁切这类深色页才能铺到状态栏底下
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            when {
                !bootstrapDone -> BootstrapScreen(settings.themeStyle.toLauncherIcon())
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
                    biometricEnabled = biometricEnabled,
                    biometricAvailable = biometricAvailable,
                    icon = settings.themeStyle.toLauncherIcon(),
                    autoPromptSessionId = lockVersion,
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
                            biometric.unlock { outcome ->
                                if (outcome.ok) {
                                    AppLockGate.biometricAutoPrompt.markSucceeded(lockVersion)
                                    scope.launch { enterSession() }
                                } else {
                                    // 用户取消不弹提示；真出问题就把系统说法给出来，才查得动
                                    lockError = outcome.message
                                    if (outcome.reset) lockVersion++
                                }
                            }
                        }
                    }
                )
                else -> CompositionLocalProvider(LocalCardViewerHost provides viewerHost) {
                    WalletSession(
                        settings = settings,
                        crypto = crypto,
                        onSettingsChanged = { lockVersion++ },
                        onTabRootChange = { bottomChromeVisible = it }
                    )
                }
            }
        }

        // 大图预览在导航栏内边距之外：黑底一直铺到屏幕底边
        viewerTarget?.let { target ->
            CardImageViewer(
                title = target.title,
                frontFile = target.frontFile,
                frontCrop = target.frontCrop,
                backFile = target.backFile,
                backCrop = target.backCrop,
                initialSide = target.initialSide,
                onDismiss = { viewerTarget = null }
            )
        }
    }
}

@Composable
private fun BootstrapScreen(icon: LauncherIcon) {
    val colors = LocalWalletColors.current
    WalletBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(WalletSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AppMark(icon = icon, size = 78.dp)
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
    onSettingsChanged: () -> Unit,
    onTabRootChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { CardStore(CardRepository(context, crypto)) }
    val otpStore = remember { OtpStore(OtpRepository(context, crypto)) }
    val navigator = remember { AppNavigator() }
    val exporter = remember { WalletExporter(context, StoragePaths(context), crypto) }
    val reduceMotion = rememberReduceMotion()

    var draft by remember { mutableStateOf<CardDraft?>(null) }
    var otpDraft by remember { mutableStateOf<OtpDraft?>(null) }
    var importing by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf(ImageSlot.FRONT) }
    var expandedCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var recognizing by remember { mutableStateOf(false) }
    var ocrDialog by remember { mutableStateOf<OcrDialogState?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(store) { store.load() }
    LaunchedEffect(otpStore) { otpStore.load() }
    // 启动后静默检测一次新版本；只在拿到比当前更新的版本且用户未忽略时提示
    LaunchedEffect(settings.autoCheckUpdate, settings.updateSource, settings.customUpdateUrl) {
        if (!settings.autoCheckUpdate) return@LaunchedEffect
        val currentCode = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(info).toInt()
        }.getOrDefault(0)
        val found = runCatching {
            UpdateChecker().check(settings.updateSource, settings.customUpdateUrl, currentCode)
        }.getOrNull() ?: return@LaunchedEffect
        settings.markUpdateChecked()
        if (found.versionCode != settings.skippedUpdateVersion) {
            availableUpdate = found
        }
    }
    LaunchedEffect(store.loading, store.cards.toList()) {
        if (!store.loading) {
            // 默认全部合上：只有展开的那张被删除或替换后才清空，不再自动打开第一张
            if (expandedCardId != null && store.cards.none { it.id == expandedCardId }) {
                expandedCardId = null
            }
        }
    }
    LaunchedEffect(store.loadWarning) {
        store.loadWarning?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(otpStore.loadWarning) {
        otpStore.loadWarning?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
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
        val slot = pendingSlot
        if (uri != null && target != null) {
            scope.launch {
                importing = true
                val saved = store.importImage(uri, target.id, slot)
                importing = false
                if (saved == null) {
                    toast("图片导入失败，请重试")
                } else {
                    draft = draft?.let { current ->
                        if (current.id != target.id) {
                            current
                        } else {
                            current.copy(
                                frontImage = if (slot == ImageSlot.FRONT) saved else current.frontImage,
                                backImage = if (slot == ImageSlot.BACK) saved else current.backImage,
                                frontCrop = if (slot == ImageSlot.FRONT) null else current.frontCrop,
                                backCrop = if (slot == ImageSlot.BACK) null else current.backCrop
                            )
                        }
                    }
                    if (draft?.id == target.id && navigator.current is AppScreen.Form) {
                        navigator.push(AppScreen.Crop(slot, saved))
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

    val otpScanPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            navigator.push(AppScreen.OtpScan)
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

    fun openCropImage(slot: ImageSlot) {
        val current = draft ?: return
        val imageName = if (slot == ImageSlot.FRONT) current.frontImage else current.backImage
        if (imageName == null || store.imageFile(imageName) == null) {
            toast("请先添加卡面图片")
            return
        }
        if (navigator.current is AppScreen.Form) {
            navigator.push(AppScreen.Crop(slot, imageName))
        }
    }

    fun recognizeImage(slot: ImageSlot) {
        val target = draft ?: return
        if (recognizing) return
        val imageName = if (slot == ImageSlot.FRONT) target.frontImage else target.backImage
        if (imageName == null) {
            toast("请先添加卡面图片")
            return
        }
        val file = store.imageFile(imageName) ?: return
        val crop = if (slot == ImageSlot.FRONT) target.frontCrop else target.backCrop
        recognizing = true
        toast("正在离线识别卡面文字…")
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    val bitmap = decodeCardBitmap(file, 1600, crop)
                        ?: return@withContext null
                    try {
                        val recognized = CardTextRecognizer.recognize(bitmap)
                        val suggestions = recognized?.let { CardTextParser.parse(it.lines) }
                        if (recognized == null || suggestions == null) {
                            null
                        } else {
                            recognized.lines to suggestions
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            } catch (_: Throwable) {
                null
            } finally {
                recognizing = false
            }
            if (result == null || result.first.isEmpty()) {
                toast("未识别到可用文字，请换一张更清晰的卡面")
            } else if (draft?.id == target.id) {
                ocrDialog = OcrDialogState(target.id, result.first, result.second)
            }
        }
    }

    fun applyOcrValue(cardId: String, update: (CardDraft) -> CardDraft) {
        draft = draft?.let { current ->
            if (current.id == cardId) update(current) else current
        }
    }

    fun startAdd() {
        // 新卡片默认排在最后：取当前最大排序值加一，用户之后可以自己改
        val nextOrder = (store.cards.maxOfOrNull { it.sortOrder } ?: -1) + 1
        draft = CardDraft(sortOrder = nextOrder)
        navigator.push(AppScreen.Form(editId = null))
    }

    fun startEdit(cardId: String) {
        val card = store.find(cardId) ?: return
        draft = CardDraft.from(card)
        navigator.push(AppScreen.Form(editId = cardId))
    }

    fun startAddOtp() {
        otpDraft = OtpDraft()
        navigator.push(AppScreen.OtpEditor(editId = null))
    }

    fun startEditOtp(accountId: String) {
        val account = otpStore.find(accountId) ?: return
        otpDraft = OtpDraft.from(account)
        navigator.push(AppScreen.OtpEditor(editId = accountId))
    }

    fun copyOtpCode(code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("验证码", code))
        toast("验证码已复制")
    }

    fun applyOtpImport(raw: String) {
        val parsed = OtpAuthUri.parse(raw)
        if (parsed.isNullOrEmpty()) {
            toast("无法识别这个二维码或链接")
            return
        }
        if (parsed.size == 1) {
            val current = otpDraft
            val editing = navigator.current is AppScreen.OtpEditor
            val id = (if (editing) current?.id else null) ?: UUID.randomUUID().toString()
            val imported = OtpDraft.fromImport(parsed.first(), id = id)
            otpDraft = if (editing && current != null) {
                imported.copy(createdAt = current.createdAt, updatedAt = current.updatedAt)
            } else {
                imported
            }
            if (navigator.current !is AppScreen.OtpEditor) {
                navigator.push(AppScreen.OtpEditor(editId = null))
            }
            toast("已填入密钥，确认后保存")
            return
        }
        scope.launch {
            val added = otpStore.addAll(parsed.map { OtpDraft.fromImport(it).toRecord() })
            if (added > 0) {
                otpDraft = null
                if (navigator.current !is AppScreen.Otp) navigator.reset(AppScreen.Otp)
                toast("已导入 $added 个验证码")
            } else {
                toast(otpStore.error ?: "导入失败，请重试")
            }
        }
    }

    fun pasteOtpLink() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0)?.coerceToText(context)?.toString()
        } else {
            null
        }
        if (text.isNullOrBlank()) {
            toast("剪贴板里没有可识别的链接")
            return
        }
        applyOtpImport(text)
    }

    fun openOtpScanner() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            navigator.push(AppScreen.OtpScan)
        } else {
            otpScanPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun isTabRoot(screen: AppScreen): Boolean =
        screen is AppScreen.Home || screen is AppScreen.Otp

    // 底部栏显隐由这里决定，根页面之外的页签不显示，系统导航栏区域跟着一起收色
    LaunchedEffect(navigator.current) { onTabRootChange(isTabRoot(navigator.current)) }
    DisposableEffect(Unit) { onDispose { onTabRootChange(false) } }

    fun selectTab(tab: WalletTab) {
        val target: AppScreen = when (tab) {
            WalletTab.CARDS -> AppScreen.Home
            WalletTab.OTP -> AppScreen.Otp
        }
        if (navigator.current != target) navigator.reset(target)
    }

    fun handleBack() {
        if (!navigator.pop() && !isTabRoot(navigator.current)) {
            navigator.reset(AppScreen.Home)
        }
    }

    BackHandler(enabled = !isTabRoot(navigator.current)) { handleBack() }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            AnimatedContent(
                targetState = navigator.current,
                transitionSpec = {
                    val replace = navigator.direction == NavigationDirection.REPLACE
                    val returningHome = targetState == AppScreen.Home ||
                        navigator.direction == NavigationDirection.BACKWARD
                    val enterSlide = if (reduceMotion || replace) {
                        androidx.compose.animation.EnterTransition.None
                    } else {
                        slideInHorizontally(
                            animationSpec = tween(WalletMotion.Standard, easing = WalletMotion.easeOut)
                        ) { width -> if (returningHome) -width / 16 else width / 12 }
                    }
                    val exitSlide = if (reduceMotion || replace) {
                        androidx.compose.animation.ExitTransition.None
                    } else {
                        slideOutHorizontally(
                            animationSpec = tween(180, easing = WalletMotion.easeInOut)
                        ) { width -> if (returningHome) width / 16 else -width / 22 }
                    }
                    val enter = fadeIn(
                        tween(
                            if (reduceMotion) 120 else WalletMotion.Standard,
                            easing = WalletMotion.easeOut
                        )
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
                        cards = store.activeCards,
                        imageFile = { name -> store.imageFile(name) },
                        loading = store.loading,
                        expandedCardId = expandedCardId,
                        onExpandedChange = { expandedCardId = it },
                        onAdd = { startAdd() },
                        onSettings = { navigator.push(AppScreen.Settings) },
                        onEdit = { card -> startEdit(card.id) },
                        onMove = { from, to ->
                            scope.launch {
                                if (!store.move(from, to)) toast(store.error ?: "保存失败")
                            }
                        },
                        stacked = settings.stackCards,
                        showCardPhoto = settings.cardFaceMode == CardFaceMode.PHOTO,
                        cardSliceHeight = settings.cardSliceHeight.value.dp,
                        expandedOpensEditor =
                            settings.expandedTapAction == ExpandedTapAction.EDIT,
                        cardBackDisplay = settings.cardBackDisplay,
                        onTrash = { card ->
                            scope.launch {
                                if (store.moveToTrash(card)) {
                                    if (expandedCardId == card.id) expandedCardId = null
                                    toast("已移到垃圾桶")
                                } else {
                                    toast(store.error ?: "移动失败")
                                }
                            }
                        },
                        onDelete = { card ->
                            scope.launch {
                                if (store.purge(card)) {
                                    if (expandedCardId == card.id) expandedCardId = null
                                    toast("卡片已删除")
                                } else {
                                    toast(store.error ?: "删除失败")
                                }
                            }
                        },
                        availableUpdateVersion = availableUpdate?.versionName,
                        onUpdateClick = {
                            availableUpdate = null
                            navigator.push(AppScreen.Settings)
                        }
                    )

                    AppScreen.Otp -> OtpScreen(
                        accounts = otpStore.accounts,
                        loading = otpStore.loading,
                        onAdd = { startAddOtp() },
                        onSettings = { navigator.push(AppScreen.Settings) },
                        onEdit = { account -> startEditOtp(account.id) },
                        onCopy = { code -> copyOtpCode(code) }
                    )

                    AppScreen.Settings -> SettingsScreen(
                        settings = settings,
                        crypto = crypto,
                        exporter = exporter,
                        cards = store.cards,
                        onInspectBackup = { uri -> store.isEncryptedBackup(uri) },
                        onImportBackup = { uri, password, mode -> store.importBackup(uri, password, mode) },
                        onBack = { handleBack() },
                        onLockChanged = onSettingsChanged,
                        trashedCards = store.trashedCards,
                        onRestoreCard = { card ->
                            scope.launch {
                                if (store.restore(card)) {
                                    toast("已恢复回卡包")
                                } else {
                                    toast(store.error ?: "恢复失败")
                                }
                            }
                        },
                        onPurgeCard = { card ->
                            scope.launch {
                                if (store.purge(card)) {
                                    toast("卡片已彻底删除")
                                } else {
                                    toast(store.error ?: "删除失败")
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
                                onCropImage = { slot -> openCropImage(slot) },
                                onRecognizeImage = { slot -> recognizeImage(slot) },
                                onDelete = screen.editId?.let { editId ->
                                    {
                                        val card = store.find(editId)
                                        if (card == null) {
                                            draft = null
                                            navigator.reset(AppScreen.Home)
                                        } else {
                                            scope.launch {
                                                if (store.delete(card)) {
                                                    if (expandedCardId == card.id) {
                                                        expandedCardId = null
                                                    }
                                                    draft = null
                                                    navigator.reset(AppScreen.Home)
                                                } else {
                                                    toast(store.error ?: "删除失败")
                                                }
                                            }
                                        }
                                    }
                                },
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
                                                expandedCardId = null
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
                            onCaptured = { file, crop ->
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
                                            draft = draft?.let { current ->
                                                current.copy(
                                                    frontImage = if (screen.slot == ImageSlot.FRONT) saved else current.frontImage,
                                                    backImage = if (screen.slot == ImageSlot.BACK) saved else current.backImage,
                                                    frontCrop = if (screen.slot == ImageSlot.FRONT) crop else current.frontCrop,
                                                    backCrop = if (screen.slot == ImageSlot.BACK) crop else current.backCrop
                                                )
                                            }
                                        }
                                        if (navigator.current === screen) navigator.pop()
                                    }
                                }
                            },
                            onCancel = { navigator.pop() },
                            onError = { message -> toast(message) }
                        )
                    }

                    is AppScreen.Crop -> {
                        val current = draft
                        val imageName = current?.let {
                            if (screen.slot == ImageSlot.FRONT) it.frontImage else it.backImage
                        }
                        val imageFile = imageName?.let(store::imageFile)
                        if (current == null || imageFile == null) {
                            Box(Modifier.fillMaxSize())
                        } else {
                            CropReviewScreen(
                                file = imageFile,
                                initialQuad = if (screen.slot == ImageSlot.FRONT) {
                                    current.frontCrop
                                } else {
                                    current.backCrop
                                },
                                onCancel = {
                                    if (navigator.current === screen) navigator.pop()
                                },
                                onConfirm = { quad ->
                                    draft = draft?.let { latest ->
                                        if (latest.id != current.id) {
                                            latest
                                        } else if (screen.slot == ImageSlot.FRONT) {
                                            latest.copy(frontCrop = quad)
                                        } else {
                                            latest.copy(backCrop = quad)
                                        }
                                    }
                                    if (navigator.current === screen) navigator.pop()
                                }
                            )
                        }
                    }

                    is AppScreen.OtpEditor -> {
                        val current = otpDraft
                        if (current == null || (screen.editId != null && current.id != screen.editId)) {
                            Box(Modifier.fillMaxSize())
                        } else {
                            OtpEditorScreen(
                                draft = current,
                                saving = otpStore.saving,
                                onDraftChange = { updated -> otpDraft = updated },
                                onSave = {
                                    val validated = current.validate()
                                    otpDraft = validated
                                    if (validated.secretError == null && validated.nameError == null) {
                                        scope.launch {
                                            val saved = otpStore.save(validated.toRecord())
                                            if (saved != null) {
                                                otpDraft = null
                                                navigator.reset(AppScreen.Otp)
                                            } else {
                                                toast(otpStore.error ?: "保存失败")
                                            }
                                        }
                                    }
                                },
                                onBack = {
                                    otpDraft = null
                                    handleBack()
                                },
                                onPaste = { pasteOtpLink() },
                                onScan = { openOtpScanner() },
                                onDelete = screen.editId?.let { editId ->
                                    {
                                        scope.launch {
                                            if (otpStore.delete(editId)) {
                                                otpDraft = null
                                                navigator.reset(AppScreen.Otp)
                                            } else {
                                                toast(otpStore.error ?: "删除失败")
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    AppScreen.OtpScan -> OtpScanScreen(
                        onScanned = { raw ->
                            if (navigator.current is AppScreen.OtpScan) navigator.pop()
                            applyOtpImport(raw)
                        },
                        onCancel = { if (navigator.current is AppScreen.OtpScan) navigator.pop() }
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = isTabRoot(navigator.current),
            enter = fadeIn(tween(160, easing = WalletMotion.easeOut)),
            exit = fadeOut(tween(120, easing = WalletMotion.easeOut))
        ) {
            WalletTabBar(
                selected = if (navigator.current is AppScreen.Otp) WalletTab.OTP else WalletTab.CARDS,
                onSelect = { tab -> selectTab(tab) }
            )
        }
    }

    ocrDialog?.let { state ->
        OcrReviewDialog(
            lines = state.lines,
            suggestions = state.suggestions,
            onUseNumber = { value ->
                applyOcrValue(state.cardId) { it.copy(cardNumber = value) }
                toast("已填入卡号")
            },
            onUseExpiry = { value ->
                applyOcrValue(state.cardId) { it.copy(validUntil = value) }
                toast("已填入有效期")
            },
            onUseName = { value ->
                applyOcrValue(state.cardId) { it.copy(name = value, nameError = null) }
                toast("已填入名称")
            },
            onUseIssuer = { value ->
                applyOcrValue(state.cardId) { it.copy(issuer = value) }
                toast("已填入发卡行 / 发行方")
            },
            onUseCategory = { value ->
                val category = CardCategory.entries.firstOrNull { it.label == value }
                if (category != null) {
                    applyOcrValue(state.cardId) { it.copy(category = category) }
                    toast("已填入类别：${category.label}")
                }
            },
            onDismiss = { ocrDialog = null }
        )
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

private data class OcrDialogState(
    val cardId: String,
    val lines: List<String>,
    val suggestions: CardTextSuggestions
)

private fun clearWalletFiles(context: Context) {
    val paths = StoragePaths(context)
    paths.cardsFile.delete()
    paths.cardsBackupFile.delete()
    paths.cardsCorruptFile.delete()
    paths.cardsNewFile.delete()
    paths.otpFile.delete()
    paths.otpBackupFile.delete()
    paths.otpCorruptFile.delete()
    paths.otpNewFile.delete()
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
