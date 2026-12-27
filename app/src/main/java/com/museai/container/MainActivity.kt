package com.museai.container

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.museai.container.ui.AccountEditorContent
import com.museai.container.ui.AccountSort
import com.museai.container.ui.AccountStatus
import com.museai.container.ui.AccentPreset
import com.museai.container.ui.HomeActions
import com.museai.container.ui.HomeScreen
import com.museai.container.ui.LockScreen
import com.museai.container.ui.weeklyLeft
import com.museai.container.ui.HomeState
import com.museai.container.ui.LinkAccountContent
import com.museai.container.ui.MuseSheet
import com.museai.container.ui.NotificationState
import com.museai.container.ui.SpvActions
import com.museai.container.ui.SpvPage
import com.museai.container.ui.SpvUiState
import com.museai.container.ui.ThemeMode
import com.museai.container.ui.UpdateUiState
import com.museai.container.ui.DailyActivityPoint
import com.museai.container.ui.GroupRoomPage
import com.museai.container.ui.HomeTab
import com.museai.container.ui.HomeTelemetry
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import com.museai.container.ui.MuseVaultTheme
import com.museai.container.ui.WebViewWorkspaceScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity(), ReplyWatchService.Screen {
    private lateinit var accountRepository: AccountRepository
    private lateinit var telemetryCollector: TelemetryCollector
    private lateinit var backgroundWebViewHost: FrameLayout
    private lateinit var groupRoom: GroupRoom
    private val webViewManager = MuseWebViewManager()

    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingAvatarAccountId: String? = null
    private lateinit var seenReplies: SeenReplies
    private lateinit var appLock: AppLock
    private val pendingReplies = mutableMapOf<String, Job>()
    private var isOnScreen = false
    private var startUrl: Pair<String, String>? = null
    private var incomingLink by mutableStateOf<String?>(null)
    private var notificationState by mutableStateOf(NotificationState())

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshNotificationState() }

    private val avatarPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val targetId = pendingAvatarAccountId
        pendingAvatarAccountId = null
        if (targetId == null || uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                accountRepository.saveAvatarImage(targetId, uri)
            }
            if (savedPath != null) {
                updateAccountField(targetId) { it.copy(avatarPath = savedPath) }
                Toast.makeText(this@MainActivity, tr("Avatar diperbarui", "Photo updated"), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, tr("Gagal memuat gambar", "Could not load the image"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult

        val data = result.data
        val uris = parseFileChooserResult(result.resultCode, data)
        callback.onReceiveValue(uris)
    }

    private var accounts by mutableStateOf<List<MuseAccount>>(emptyList())
    private var selectedHomeTab by mutableStateOf(HomeTab.ACCOUNTS)
    private var accountSort by mutableStateOf(AccountSort.QUOTA)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var failedLoadIds by mutableStateOf<Set<String>>(emptySet())
    private var activeAccountId by mutableStateOf<String?>(null)
    private var showAddSheet by mutableStateOf(false)
    private var telemetry by mutableStateOf(HomeTelemetry())
    private var dailyActivity by mutableStateOf<List<DailyActivityPoint>>(emptyList())
    private var cookieAccountIds by mutableStateOf<Set<String>>(emptySet())
    private var warmAccountIds by mutableStateOf<Set<String>>(emptySet())
    private var webViewRenderEpoch by mutableIntStateOf(0)
    private var sessionStartElapsedMs: Long = 0L
    private var lastHomeBackPressedMs: Long = 0L
    private var lastUpdateCheckElapsedMs: Long = 0L
    private lateinit var spaceWebViewBridge: SpaceWebViewBridge

    private var installedVersion by mutableStateOf("")
    private var availableUpdate by mutableStateOf<AppUpdateInfo?>(null)
    private var isCheckingUpdate by mutableStateOf(false)
    private var updateStatusMessage by mutableStateOf<String?>(null)
    private var isDownloadingUpdate by mutableStateOf(false)
    private var downloadProgress by mutableIntStateOf(0)
    private var downloadError by mutableStateOf<String?>(null)
    private var downloadedApkFile by mutableStateOf<File?>(null)
    private var backgroundMonitorEnabled by mutableStateOf(true)
    private var resetAlerts by mutableStateOf(true)
    private var officeEnabled by mutableStateOf(true)
    private var showOffice by mutableStateOf(false)
    private lateinit var spvSetup: SpvSetup
    private var spvPage by mutableStateOf<SpvPage?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableHighRefreshRate()
        val appPrefs = AppPrefs.of(this)
        accountSort = AccountSort.fromId(appPrefs.getString(AppPrefs.SORT, null))
        themeMode = ThemeMode.fromId(appPrefs.getString(AppPrefs.THEME, null))
        resetAlerts = appPrefs.getBoolean(AppPrefs.RESET_ALERTS, true)
        officeEnabled = appPrefs.getBoolean(AppPrefs.OFFICE, true)
        appLock = AppLock(this).also { it.applyPrivacy() }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val ram = android.app.ActivityManager.MemoryInfo()
        val activityManager = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        activityManager.getMemoryInfo(ram)
        webViewManager.maxWarm = maxWarmWebViews(ram.totalMem, activityManager.isLowRamDevice)
        webViewManager.isProtected = { it == activeAccountId || groupRoom.isDispatchingAccount(it) }
        webViewManager.onLoadError = { id, failed ->
            failedLoadIds = if (failed) failedLoadIds + id else failedLoadIds - id
        }

        accountRepository = AccountRepository(this)
        telemetryCollector = TelemetryCollector(this)
        backgroundWebViewHost = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean = false
        }.apply {
            isClickable = false
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        spaceWebViewBridge = SpaceWebViewBridge(::prepareAccountWebViewForSpace)
        groupRoom = GroupRoom(
            scope = lifecycleScope,
            spaceClient = CloudflareSpaceClient(this),
            webBridge = spaceWebViewBridge,
            onAccountTurnFinished = { accountId ->
                webViewManager.resetUnreadBaseline(accountId)
            }
        )
        accounts = accountRepository.loadAccounts()
        groupRoom.viaSupervisor = appPrefs.getBoolean(AppPrefs.VIA_SPV, true)
        val spvStore = SpvStore(this)
        spvSetup = SpvSetup(
            scope = lifecycleScope,
            initial = spvStore.load(accounts.mapTo(HashSet()) { it.id }),
            save = { team ->
                spvStore.save(team)
                groupRoom.syncAccounts(accounts, cookieAccountIds, team)
            },
            label = { id -> accounts.firstOrNull { it.id == id }?.label.orEmpty() },
            ask = { id, prompt ->
                accounts.firstOrNull { it.id == id }?.let { groupRoom.ask(it, prompt) }
                    ?: Result.failure(IllegalStateException(tr("Akun tidak ditemukan", "Account not found")))
            }
        )
        seenReplies = SeenReplies(this)
        ReplyWatchService.screen = this
        dailyActivity = accountRepository.loadRecentDailyActivity()
        installedVersion = GitHubUpdateManager.getInstalledVersionName(this)
        backgroundMonitorEnabled = appPrefs.getBoolean(AppPrefs.BACKGROUND_MONITOR, true)
        checkForAppUpdate(manual = false)

        if (!webViewManager.isMultiProfileSupported) {
            Toast.makeText(
                this,
                tr("WebView perangkat tidak mendukung Multi-Profile terisolasi.", "This phone's WebView does not support separate profiles."),
                Toast.LENGTH_LONG
            ).show()
        }

        // A recreated activity gets its old intent again; that link was already handled.
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) { configureSystemBars(dark) }
            MuseVaultTheme(dark = dark) {
                val activeAccount = accounts.firstOrNull { it.id == activeAccountId }

                LaunchedEffect(activeAccountId, selectedHomeTab) {
                    if (activeAccountId == null) {
                        val isTelemetryTab = selectedHomeTab == HomeTab.MONITOR
                        refreshTelemetry(probeNetwork = telemetry.museOnline == null, checkCookies = true)
                        if (selectedHomeTab == HomeTab.GROUP_ROOM) {
                            refreshGroupRoom()
                            warmGroupRoomAgents()
                        }
                        if (isTelemetryTab) {
                            while (activeAccountId == null && selectedHomeTab == HomeTab.MONITOR) {
                                delay(5000L)
                                refreshTelemetry(probeNetwork = false, checkCookies = false)
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Full-size 1%-alpha host behind opaque Home UI keeps Chromium compositing & SSE streams awake at full speed
                    AndroidView(
                        factory = { backgroundWebViewHost },
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.01f)
                    )

                    if (appLock.isLocked) {
                        BackHandler { moveTaskToBack(true) }
                        LockScreen(onUnlock = appLock::unlock)
                    } else if (activeAccount == null) {
                    BackHandler {
                        when {
                            showAddSheet -> showAddSheet = false
                            selectedHomeTab == HomeTab.GROUP_ROOM && groupRoom.replyingTo != null -> {
                                groupRoom.clearReplyTarget()
                            }
                            selectedHomeTab == HomeTab.GROUP_ROOM && groupRoom.activeMentionQuery() != null -> {
                                groupRoom.dismissMentionQuery()
                            }
                            selectedHomeTab != HomeTab.ACCOUNTS -> {
                                selectedHomeTab = HomeTab.ACCOUNTS
                            }
                            groupRoom.activeDispatchAccountIds.isNotEmpty() -> {
                                Toast.makeText(
                                    this@MainActivity,
                                    tr("Berjalan di latar agar balasan Muse tetap masuk", "Still running, so Muse replies keep arriving"),
                                    Toast.LENGTH_SHORT
                                ).show()
                                moveTaskToBack(true)
                            }
                            else -> {
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastHomeBackPressedMs <= 2000L) {
                                    moveTaskToBack(true)
                                } else {
                                    lastHomeBackPressedMs = now
                                    Toast.makeText(
                                        this@MainActivity,
                                        tr("Tekan kembali sekali lagi untuk keluar", "Press back again to exit"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }

                    HomeScreen(
                        state = HomeState(
                            accounts = accounts,
                            tab = selectedHomeTab,
                            sort = accountSort,
                            warmAccountIds = warmAccountIds,
                            maxWarm = webViewManager.maxWarm,
                            telemetry = telemetry,
                            activity = dailyActivity,
                            themeMode = themeMode,
                            backgroundMonitor = backgroundMonitorEnabled,
                            notifications = notificationState,
                            installedVersion = installedVersion,
                            groupIsLocal = !groupRoom.config.isConfigured,
                            update = UpdateUiState(
                                enabled = GitHubUpdateManager.isEnabled,
                                latestVersion = availableUpdate?.latestVersion,
                                notes = availableUpdate?.releaseNotes.orEmpty(),
                                isChecking = isCheckingUpdate,
                                isDownloading = isDownloadingUpdate,
                                progress = downloadProgress,
                                message = downloadError ?: updateStatusMessage
                            ),
                            language = Lang.current,
                            appLock = appLock.isEnabled,
                            resetAlerts = resetAlerts,
                            officeEnabled = officeEnabled,
                            showOffice = showOffice,
                            answeringIds = groupRoom.activeDispatchAccountIds,
                            spv = SpvUiState(
                                team = spvSetup.team,
                                page = spvPage,
                                signedInIds = cookieAccountIds,
                                busyId = spvSetup.busyId,
                                busyText = groupRoom.dispatchStatus,
                                errors = spvSetup.errors
                            )
                        ),
                        actions = homeActions,
                        groupRoomContent = {
                            GroupRoomPage(
                                room = groupRoom,
                                warmAccountIds = warmAccountIds,
                                onOpenAccount = ::openAccount,
                                onWakeAccount = ::warmGroupRoomAgent,
                                onViaSupervisor = ::sendViaSupervisor
                            )
                        }
                    )

                    if (showAddSheet) {
                        MuseSheet(onDismiss = { showAddSheet = false }) {
                            val draft = MuseAccount(
                                id = "draft",
                                label = accountRepository.nextSuggestedLabel(accounts),
                                accentId = AccentPreset.entries[(accounts.size + 1) % AccentPreset.entries.size].id
                            )
                            AccountEditorContent(tr("Tambah akun", "Add account"), tr("Tambah dan login", "Add and sign in"), draft) { label, accentId, iconId, _ ->
                                showAddSheet = false
                                createAndOpenAccount(label, accentId, iconId)
                            }
                        }
                    }
                } else {
                    WebViewWorkspaceScreen(
                        activeAccount = activeAccount,
                        allAccounts = accounts,
                        warmAccountIds = warmAccountIds,
                        loadFailed = activeAccount.id in failedLoadIds,
                        renderEpoch = webViewRenderEpoch,
                        webViewFactory = { context, account, onProgressChanged ->
                            listenToAccount(account.id)
                            webViewManager.getOrCreateWebView(
                                context = context,
                                account = account,
                                onProgressChanged = onProgressChanged,
                                onUsageCaptured = { captured, isManual ->
                                    handleUsageCaptured(account.id, captured, showToast = isManual)
                                },
                                onUsageSyncFailed = {
                                    Toast.makeText(
                                        this@MainActivity,
                                        tr("Pastikan akun sudah login di muse.ai untuk sync kuota.", "Sign in to muse.ai on this account to read its tokens."),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onRendererGone = {
                                    warmAccountIds = webViewManager.warmAccountIds
                                    if (activeAccountId == account.id) {
                                        webViewRenderEpoch++
                                    }
                                },
                                onShowFileChooser = ::launchFileChooser
                            ).also {
                                warmAccountIds = webViewManager.warmAccountIds
                            }
                        },
                        onBackToAccounts = { returnToHome() },
                        onOpenGroupRoom = {
                            selectedHomeTab = HomeTab.GROUP_ROOM
                            returnToHome()
                        },
                        onSwitchAccount = { nextAccount -> openAccount(nextAccount) },
                        onSyncUsage = { webView ->
                            webViewManager.scanUsageNow(webView)
                        },
                        onWebAction = { testId ->
                            webViewManager.triggerWebAction(activeAccount.id, testId)
                        },
                        takeStartUrl = ::takeStartUrl,
                        onWebViewDetached = { detachedAccountId ->
                            if (backgroundMonitorEnabled) {
                                webViewManager.attachToBackgroundHost(detachedAccountId, backgroundWebViewHost)
                            } else {
                                webViewManager.pauseOtherWebViews(exceptId = activeAccountId)
                            }
                        }
                    )
                }

                    val link = incomingLink
                    if (link != null && accounts.isNotEmpty() && !appLock.isLocked) {
                        MuseSheet(onDismiss = { incomingLink = null }) {
                            LinkAccountContent(MuseLinks.isInvite(link), accounts) {
                                incomingLink = null
                                openAccountAt(it, link)
                            }
                        }
                    }
                }
            }
        }
    }

    private val homeActions = HomeActions(
        selectTab = { selectedHomeTab = it },
        changeSort = {
            accountSort = it
            appPrefs().edit().putString(AppPrefs.SORT, it.id).apply()
        },
        openAccount = { openAccount(it) },
        addAccount = { showAddSheet = true },
        editAccount = { target, label, accentId, iconId, clearPhoto ->
            if (clearPhoto) accountRepository.deleteAvatarImage(target.avatarPath)
            updateAccountField(target.id) {
                it.copy(
                    label = label,
                    accentId = accentId,
                    avatarIconId = iconId,
                    avatarPath = if (clearPhoto) null else it.avatarPath
                )
            }
        },
        pickPhoto = {
            pendingAvatarAccountId = it.id
            avatarPickerLauncher.launch("image/*")
        },
        syncQuota = { if (!webViewManager.syncAccountUsageById(it.id)) openAccount(it) },
        resetSession = { resetAccountSession(it) },
        deleteAccount = { deleteAccount(it) },
        closeTab = { closeWarmTab(it) },
        closeAllTabs = { closeAllWarmTabs() },
        refresh = { refreshTelemetry(probeNetwork = true, checkCookies = true) },
        changeTheme = {
            themeMode = it
            appPrefs().edit().putString(AppPrefs.THEME, it.id).apply()
        },
        changeBackgroundMonitor = { enabled ->
            backgroundMonitorEnabled = enabled
            appPrefs().edit().putBoolean(AppPrefs.BACKGROUND_MONITOR, enabled).apply()
            if (enabled) webViewManager.resumeAllWarmWebViews() else webViewManager.pauseOtherWebViews(activeAccountId)
            refreshNotificationState()
        },
        allowNotifications = { askForNotifications() },
        allowBackground = {
            openSettings(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        },
        testNotification = {
            accounts.firstOrNull()?.let { ReplyNotifier.reply(this, it, tr("Notifikasi berfungsi. Ketuk untuk membuka akun ini.", "Notifications work. Tap to open this account.")) }
                ?: Toast.makeText(this, tr("Tambah akun dulu", "Add an account first"), Toast.LENGTH_SHORT).show()
        },
        openNetwork = { openAccountAt(it, MuseLinks.NETWORK_URL) },
        pasteInvite = { pasteInvite() },
        checkUpdate = { checkForAppUpdate(manual = true) },
        installUpdate = { startOrInstallUpdate() },
        changeLanguage = {
            Lang.set(this, it)
            updateStatusMessage = null
            // Android keeps the channel names it was given last.
            ReplyNotifier.ensureChannels(this)
            ReplyWatchService.sync(this)
            dailyActivity = accountRepository.loadRecentDailyActivity()
        },
        changeAppLock = { enabled ->
            if (appLock.hasScreenLock) {
                appLock.changeEnabled(enabled)
            } else {
                Toast.makeText(
                    this,
                    tr("Pasang PIN atau sidik jari di Setelan Android dulu", "Set a PIN or fingerprint in Android Settings first"),
                    Toast.LENGTH_LONG
                ).show()
            }
        },
        changeResetAlerts = { enabled ->
            resetAlerts = enabled
            appPrefs().edit().putBoolean(AppPrefs.RESET_ALERTS, enabled).apply()
            TokenReset.sync(this, accounts)
        },
        changeOffice = { enabled ->
            officeEnabled = enabled
            appPrefs().edit().putBoolean(AppPrefs.OFFICE, enabled).apply()
        },
        showOffice = { showOffice = it },
        spv = SpvActions(
            openPage = {
                if (it != null && spvPage == null) refreshGroupRoom()
                spvPage = it
            },
            setPeople = { supervisorId, memberIds -> spvSetup.setPeople(supervisorId, memberIds) },
            setRules = { spvSetup.setRules(it) },
            sendRules = {
                spvSetup.sendRules { sent ->
                    if (sent > 0) Toast.makeText(this, tr("Izin terkirim ke $sent akun", "Permissions sent to $sent accounts"), Toast.LENGTH_SHORT).show()
                }
            },
            createInvite = { spvSetup.createInvite(it) },
            pasteInvite = { id ->
                val link = MuseLinks.find(clipboardText())
                if (MuseLinks.isInvite(link)) spvSetup.useInvite(id, link!!)
                else Toast.makeText(this, tr("Tidak ada tautan undangan muse.ai", "No muse.ai invite link found"), Toast.LENGTH_SHORT).show()
            },
            openInvite = { id ->
                val link = spvSetup.team?.member(id)?.inviteLink
                val account = accounts.firstOrNull { it.id == id }
                if (account != null && !link.isNullOrEmpty()) openAccountAt(account, link)
            },
            accepted = { spvSetup.accepted(it) },
            openSupervisorNetwork = {
                accounts.firstOrNull { it.id == spvSetup.team?.supervisorId }?.let { openAccountAt(it, MuseLinks.NETWORK_URL) }
            },
            confirmed = { spvSetup.confirmed(it) },
            test = { spvSetup.test(it) },
            markConnected = { spvSetup.markConnected(it) },
            restart = { spvSetup.restart(it) },
            cancel = { spvSetup.cancel() },
            disband = { spvSetup.disband() },
            giveTask = {
                sendViaSupervisor(true)
                selectedHomeTab = HomeTab.GROUP_ROOM
            }
        )
    )

    private fun sendViaSupervisor(on: Boolean) {
        groupRoom.viaSupervisor = on
        appPrefs().edit().putBoolean(AppPrefs.VIA_SPV, on).apply()
    }

    override val loadedAccountIds: Set<String>
        get() = webViewManager.warmAccountIds

    override fun updateAccount(accountId: String, change: (MuseAccount) -> MuseAccount) =
        updateAccountField(accountId, change)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val accountId = intent?.getStringExtra(ReplyNotifier.EXTRA_ACCOUNT_ID)
        if (accountId != null) {
            accounts.firstOrNull { it.id == accountId }?.let { openAccount(it) }
            return
        }
        val shared = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> return
        }
        receiveLink(shared)
    }

    private fun receiveLink(text: String?) {
        val link = MuseLinks.find(text)
        when {
            link == null -> Toast.makeText(this, tr("Tidak ada tautan undangan muse.ai", "No muse.ai invite link found"), Toast.LENGTH_SHORT).show()
            accounts.isEmpty() -> {
                // Kept until the first account exists, then offered.
                incomingLink = link
                Toast.makeText(this, tr("Tambah akun dulu untuk membuka tautan ini", "Add an account first to open this link"), Toast.LENGTH_LONG).show()
            }
            else -> incomingLink = link
        }
    }

    private fun pasteInvite() = receiveLink(clipboardText())

    private fun clipboardText(): String? {
        val clip = getSystemService(android.content.ClipboardManager::class.java)?.primaryClip
        return clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
    }

    private fun openAccountAt(account: MuseAccount, url: String) {
        if (activeAccountId == account.id && webViewManager.openUrl(account.id, url)) return
        startUrl = account.id to url
        openAccount(account)
    }

    private fun takeStartUrl(accountId: String): String? =
        startUrl?.takeIf { it.first == accountId }?.second.also { startUrl = null }

    private fun listenToAccount(accountId: String) {
        webViewManager.setAccountEventCallbacks(
            accountId = accountId,
            onIdentityDetected = { name -> updateAccountField(accountId) { it.copy(detectedName = name) } },
            onSessionStatus = { vmState, vmName, expired ->
                updateAccountField(accountId) {
                    it.copy(vmState = vmState ?: it.vmState, vmName = vmName ?: it.vmName, sessionExpired = expired)
                }
            },
            onIncomingMessage = { preview -> onReplyArriving(accountId, preview) },
            onApprovalsUpdated = { count ->
                val account = accounts.firstOrNull { it.id == accountId }
                if (account != null && count > account.pendingApprovalsCount && !isViewing(accountId)) {
                    ReplyNotifier.approval(this, account, count)
                }
                updateAccountField(accountId) { it.copy(pendingApprovalsCount = count) }
            },
            onScheduledTasksUpdated = { tasks -> updateAccountField(accountId) { it.copy(scheduledTasks = tasks) } }
        )
    }

    private fun isViewing(accountId: String) = isOnScreen && activeAccountId == accountId

    /** A reply is reported in pieces while it is written; announce it once, after it has been quiet for a moment. */
    private fun onReplyArriving(accountId: String, preview: String) {
        if (isViewing(accountId) || groupRoom.shouldSuppressUnread(accountId)) return
        pendingReplies.remove(accountId)?.cancel()
        pendingReplies[accountId] = lifecycleScope.launch {
            delay(REPLY_QUIET_MS)
            pendingReplies.remove(accountId)
            val snapshot = webViewManager.readReply(accountId)
            if (snapshot != null) seenReplies.record(accountId, snapshot)
            if (isViewing(accountId)) return@launch
            updateAccountField(accountId) { it.copy(unreadCount = it.unreadCount + 1) }
            // On the account list the badge is already in view.
            val badgeVisible = isOnScreen && activeAccountId == null
            val account = accounts.firstOrNull { it.id == accountId }
            if (account != null && !badgeVisible) {
                ReplyNotifier.reply(this@MainActivity, account, snapshot?.text?.take(ReplyWatchService.PREVIEW_LENGTH) ?: preview)
            }
        }
    }

    /** What is on screen now has been read, so a later background check must not announce it. */
    private fun markCurrentReplySeen(accountId: String) {
        lifecycleScope.launch {
            webViewManager.readReply(accountId)?.let { seenReplies.record(accountId, it) }
        }
    }

    private fun refreshNotificationState() {
        val power = getSystemService(android.os.PowerManager::class.java)
        notificationState = NotificationState(
            allowed = ReplyNotifier.canNotify(this),
            unrestrictedBattery = power == null || power.isIgnoringBatteryOptimizations(packageName)
        )
        ReplyWatchService.sync(this)
    }

    private fun askForNotifications() {
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (
            !appPrefs().getBoolean(AppPrefs.ASKED_NOTIFICATIONS, false) ||
                shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)
            )
        if (canAsk) {
            appPrefs().edit().putBoolean(AppPrefs.ASKED_NOTIFICATIONS, true).apply()
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSettings(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
    }

    private fun openSettings(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, tr("Buka lewat Setelan Android", "Open it from Android Settings"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun appPrefs() = AppPrefs.of(this)

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Give memory back before Android kills the whole app and every open chat with it.
        if (level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_MODERATE) {
            webViewManager.trimWarm(exceptId = activeAccountId)
            warmAccountIds = webViewManager.warmAccountIds
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.onStart()
    }

    override fun onStop() {
        appLock.onStop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        appLock.onResume()
        TokenReset.sync(this, accounts)
        isOnScreen = true
        refreshNotificationState()
        val currentId = activeAccountId
        if (backgroundMonitorEnabled) webViewManager.resumeAllWarmWebViews()
        if (groupRoom.activeDispatchAccountIds.isNotEmpty()) {
            webViewManager.nudgeWarmWebViews(groupRoom.activeDispatchAccountIds)
            groupRoom.refreshNow()
        }
        if (currentId != null) {
            if (sessionStartElapsedMs == 0L) {
                sessionStartElapsedMs = SystemClock.elapsedRealtime()
            }
            webViewManager.resumeActiveWebView(currentId)
            webViewManager.setAccountBackgroundState(currentId, inBackground = false)
            ReplyNotifier.clear(this, currentId)
            updateAccountField(currentId) { it.copy(unreadCount = 0) }
        } else {
            refreshTelemetry(probeNetwork = false, checkCookies = true)
            if (SystemClock.elapsedRealtime() - lastUpdateCheckElapsedMs >= 30L * 60L * 1000L) {
                checkForAppUpdate(manual = false)
            }
        }
    }

    override fun onPause() {
        flushActiveSessionDuration()
        webViewManager.flushAllCookies()
        isOnScreen = false
        activeAccountId?.let(::markCurrentReplySeen)
        if (backgroundMonitorEnabled && notificationState.allowed) {
            // Loaded accounts keep running under ReplyWatchService, including the one just left.
            activeAccountId?.let { webViewManager.setAccountBackgroundState(it, inBackground = true) }
        } else {
            // Keep active Muse Space dispatch WebViews running across brief minimizes
            webViewManager.pauseAllWebViews(exceptIds = groupRoom.activeDispatchAccountIds)
        }
        super.onPause()
    }

    private fun refreshGroupRoom() {
        val cookies = webViewManager.accountsWithCookies(accounts.map { it.id })
        cookieAccountIds = cookies
        groupRoom.syncAccounts(accounts, cookies, spvSetup.team)
    }

    private fun warmGroupRoomAgents() {
        val toWarm = groupRoom.members.filter { it.hasSavedCookie }.take(minOf(2, webViewManager.maxWarm))
        toWarm.forEach { groupRoom.markUnreadSuppressed(it.account.id, 10_000L) }
        lifecycleScope.launch {
            spaceWebViewBridge.warmAccounts(toWarm)
            toWarm.forEach {
                groupRoom.markUnreadSuppressed(it.account.id, 4_000L)
                webViewManager.resetUnreadBaseline(it.account.id)
            }
            warmAccountIds = webViewManager.warmAccountIds
        }
    }

    private fun warmGroupRoomAgent(account: MuseAccount) {
        val member = groupRoom.members.firstOrNull { it.account.id == account.id } ?: return
        if (!member.hasSavedCookie) return
        groupRoom.markUnreadSuppressed(member.account.id, 10_000L)
        lifecycleScope.launch {
            spaceWebViewBridge.warmAccounts(listOf(member))
            groupRoom.markUnreadSuppressed(member.account.id, 4_000L)
            webViewManager.resetUnreadBaseline(member.account.id)
            warmAccountIds = webViewManager.warmAccountIds
        }
    }

    private fun prepareAccountWebViewForSpace(account: MuseAccount): android.webkit.WebView {
        listenToAccount(account.id)

        val webView = webViewManager.getOrCreateWebView(
            context = this,
            account = account,
            onProgressChanged = {},
            onUsageCaptured = { captured, isManual ->
                handleUsageCaptured(account.id, captured, showToast = isManual)
            },
            onUsageSyncFailed = {},
            onRendererGone = {
                warmAccountIds = webViewManager.warmAccountIds
            },
            onShowFileChooser = ::launchFileChooser,
            forBackground = activeAccountId != account.id
        )
        warmAccountIds = webViewManager.warmAccountIds

        if (activeAccountId != account.id) {
            webViewManager.attachToBackgroundHost(account.id, backgroundWebViewHost)
        }
        webView.resumeTimers()
        webView.onResume()
        if (webView.url.isNullOrBlank() || webView.url == "about:blank") {
            webView.loadUrl(webViewManager.getSavedOrDefaultUrl(this, account))
        }
        return webView
    }

    private fun refreshTelemetry(probeNetwork: Boolean, checkCookies: Boolean = true) {
        lifecycleScope.launch {
            warmAccountIds = webViewManager.warmAccountIds
            val detectedCookies = if (checkCookies) {
                webViewManager.accountsWithCookies(accounts.map { it.id }).also {
                    cookieAccountIds = it
                }
            } else {
                cookieAccountIds
            }
            groupRoom.syncAccounts(accounts, detectedCookies, spvSetup.team)
            if (checkCookies) {
                dailyActivity = accountRepository.loadRecentDailyActivity()
            }

            val snapshot = withContext(Dispatchers.IO) {
                telemetryCollector.collectLocalSnapshot(
                    multiProfileSupported = webViewManager.isMultiProfileSupported,
                    warmWebViewCount = webViewManager.warmCount,
                    cookieProfileCount = detectedCookies.size,
                    previous = telemetry,
                    includeStorage = selectedHomeTab == HomeTab.MONITOR
                )
            }
            telemetry = if (probeNetwork) snapshot.copy(isProbing = true) else snapshot

            if (probeNetwork) {
                telemetry = telemetryCollector.probeMuseEndpoint(telemetry)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enableHighRefreshRate() {
        runCatching {
            val currentDisplay: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                windowManager.defaultDisplay
            } ?: return

            val currentMode = currentDisplay.mode ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: return

            if (bestMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars(dark: Boolean) {
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun returnToHome() {
        val leavingId = activeAccountId
        flushActiveSessionDuration()
        webViewManager.flushAllCookies()
        if (leavingId != null) {
            markCurrentReplySeen(leavingId)
            updateAccountField(leavingId) { if (it.unreadCount > 0) it.copy(unreadCount = 0) else it }
        }
        // Keep warm WebViews running while inside the app so incoming messages trigger in-app badges
        activeAccountId = null
        refreshTelemetry(probeNetwork = true, checkCookies = true)
        // Asked once, after an account has been used: only then is there something to be notified about.
        if (backgroundMonitorEnabled && !notificationState.allowed &&
            !appPrefs().getBoolean(AppPrefs.ASKED_NOTIFICATIONS, false) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askForNotifications()
        } else {
            ReplyWatchService.sync(this)
        }
    }

    private fun flushActiveSessionDuration() {
        val currentId = activeAccountId ?: return
        if (sessionStartElapsedMs <= 0L) return

        val elapsedSeconds = ((SystemClock.elapsedRealtime() - sessionStartElapsedMs) / 1000L)
            .coerceAtLeast(0L)
        sessionStartElapsedMs = 0L
        if (elapsedSeconds == 0L) return

        val updated = accounts.map { item ->
            if (item.id == currentId) {
                item.copy(totalSessionSeconds = item.totalSessionSeconds + elapsedSeconds)
            } else {
                item
            }
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
    }

    private fun openAccount(account: MuseAccount) {
        if (activeAccountId != null && activeAccountId != account.id) {
            flushActiveSessionDuration()
        }

        val nowMs = System.currentTimeMillis()
        val updated = accounts.map { item ->
            if (item.id == account.id) {
                item.copy(
                    status = AccountStatus.ACTIVE,
                    lastOpenedText = accountRepository.formatOpenedTimestamp(),
                    openCount = item.openCount + 1,
                    lastOpenedEpochMs = nowMs,
                    unreadCount = 0
                )
            } else {
                item
            }
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
        accountRepository.recordDailyOpen()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        activeAccountId = account.id
        ReplyNotifier.clear(this, account.id)
        webViewManager.setAccountBackgroundState(account.id, inBackground = false)
    }

    private fun createAndOpenAccount(label: String, accentId: String, avatarIconId: String) {
        val nowMs = System.currentTimeMillis()
        val newAccount = MuseAccount(
            id = accountRepository.newProfileId(),
            label = label,
            status = AccountStatus.ACTIVE,
            accentId = accentId,
            avatarIconId = avatarIconId,
            lastOpenedText = accountRepository.formatOpenedTimestamp(),
            openCount = 1,
            lastOpenedEpochMs = nowMs
        )
        val updated = accounts + newAccount
        accounts = updated
        accountRepository.saveAccounts(updated)
        accountRepository.recordDailyOpen()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        activeAccountId = newAccount.id
    }

    private fun resetAccountSession(account: MuseAccount) {
        spvSetup.recheck(account.id)
        groupRoom.invalidate(account.id)
        seenReplies.forget(account.id)
        ReplyNotifier.clear(this, account.id)
        if (activeAccountId == account.id) {
            flushActiveSessionDuration()
            activeAccountId = null
        }
        webViewManager.clearSavedUrl(this, account.id)
        webViewManager.resetOrDeleteProfile(account.id)
        warmAccountIds = webViewManager.warmAccountIds
        val updated = accounts.map { item ->
            if (item.id == account.id) {
                item.copy(
                    status = AccountStatus.NEW,
                    lastOpenedText = tr("Sesi direset", "Session cleared"),
                    usageQuota = null,
                    sessionExpired = false,
                    detectedName = null,
                    unreadCount = 0,
                    pendingApprovalsCount = 0,
                    scheduledTasks = emptyList()
                )
            } else {
                item
            }
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
        refreshTelemetry(probeNetwork = false, checkCookies = true)
    }

    private fun handleUsageCaptured(
        accountId: String,
        captured: MuseUsageQuota,
        showToast: Boolean
    ) {
        val target = accounts.firstOrNull { it.id == accountId } ?: return
        val normalized = captured.copy(syncedAtText = accountRepository.formatSyncTimestamp())
        val previous = target.usageQuota
        val valuesChanged = previous == null ||
            previous.planName != normalized.planName ||
            previous.weeklyUsedPercent != normalized.weeklyUsedPercent ||
            previous.weeklyResetText != normalized.weeklyResetText ||
            previous.additionalUsedPercent != normalized.additionalUsedPercent ||
            previous.additionalLeftText != normalized.additionalLeftText ||
            previous.additionalPermanent != normalized.additionalPermanent

        val updated = accounts.map { item ->
            if (item.id == accountId) item.copy(usageQuota = normalized, sessionExpired = false) else item
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
        TokenReset.sync(this, updated)
        // No reset time was known, so no alarm could announce this one.
        val cameBack = target.weeklyLeft == 0 && (normalized.weeklyUsedPercent ?: 100) < 100
        if (cameBack && resetAlerts && !isViewing(accountId) && previous?.let(TokenReset::resetTime) == null) {
            ReplyNotifier.tokensReset(this, target)
        }

        if (showToast) {
            val parts = buildList {
                normalized.weeklyUsedPercent?.let { add("Weekly $it%") }
                normalized.additionalUsedPercent?.let { add("Extra $it%") }
            }.joinToString(" • ")
            val suffix = if (parts.isNotEmpty()) ": $parts" else ""
            Toast.makeText(
                this,
                tr("Kuota ${target.label} tersimpan$suffix", "${target.label} tokens saved$suffix"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun deleteAccount(account: MuseAccount) {
        spvSetup.forget(account.id)
        groupRoom.invalidate(account.id)
        seenReplies.forget(account.id)
        ReplyNotifier.clear(this, account.id)
        if (activeAccountId == account.id) {
            sessionStartElapsedMs = 0L
            activeAccountId = null
        }
        accountRepository.deleteAvatarImage(account.avatarPath)
        webViewManager.clearSavedUrl(this, account.id)
        webViewManager.resetOrDeleteProfile(account.id)
        warmAccountIds = webViewManager.warmAccountIds
        val updated = accounts.filterNot { it.id == account.id }
        accounts = updated
        accountRepository.saveAccounts(updated)
        refreshTelemetry(probeNetwork = false, checkCookies = true)
    }

    private fun closeWarmTab(account: MuseAccount) {
        webViewManager.destroyWebView(account.id, clearCache = false)
        warmAccountIds = webViewManager.warmAccountIds
        refreshTelemetry(probeNetwork = false, checkCookies = false)
    }

    private fun closeAllWarmTabs() {
        webViewManager.destroyAll()
        warmAccountIds = webViewManager.warmAccountIds
        refreshTelemetry(probeNetwork = false, checkCookies = false)
    }

    private fun launchFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: WebChromeClient.FileChooserParams
    ): Boolean {
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = filePathCallback

        val intent = runCatching {
            fileChooserParams.createIntent().apply {
                if (fileChooserParams.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
        }.getOrElse {
            pendingFileCallback = null
            filePathCallback.onReceiveValue(null)
            return false
        }

        return runCatching {
            fileChooserLauncher.launch(intent)
            true
        }.getOrElse {
            pendingFileCallback = null
            filePathCallback.onReceiveValue(null)
            false
        }
    }

    private fun parseFileChooserResult(resultCode: Int, data: Intent?): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK || data == null) return null

        val clipData = data.clipData
        if (clipData != null && clipData.itemCount > 0) {
            return Array(clipData.itemCount) { index ->
                clipData.getItemAt(index).uri
            }
        }
        return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
    }

    private fun checkForAppUpdate(manual: Boolean) {
        if (!GitHubUpdateManager.isEnabled || isCheckingUpdate) return
        isCheckingUpdate = true
        lastUpdateCheckElapsedMs = SystemClock.elapsedRealtime()
        if (manual) {
            updateStatusMessage = tr("Memeriksa rilis terbaru di GitHub...", "Checking GitHub for a new release...")
        }
        lifecycleScope.launch {
            when (val result = GitHubUpdateManager.checkForUpdate(installedVersion)) {
                is UpdateCheckResult.Available -> {
                    availableUpdate = result.info
                    updateStatusMessage = tr("Update v${result.info.latestVersion} tersedia", "Update v${result.info.latestVersion} is available")
                }
                is UpdateCheckResult.UpToDate -> {
                    availableUpdate = null
                    updateStatusMessage = tr("Sudah versi terbaru (v${result.currentVersion})", "Up to date (v${result.currentVersion})")
                    if (manual) {
                        Toast.makeText(
                            this@MainActivity,
                            tr("Sekawan sudah versi terbaru (v${result.currentVersion})", "Sekawan is up to date (v${result.currentVersion})"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        updateStatusMessage = result.message
                        Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            isCheckingUpdate = false
        }
    }

    private fun startOrInstallUpdate() {
        val info = availableUpdate ?: return
        val existingFile = downloadedApkFile
        // A newer release may have appeared since the last download.
        if (existingFile != null && existingFile.exists() && existingFile.name.contains("-${info.latestVersion}.apk")) {
            GitHubUpdateManager.installApk(this, existingFile)
            return
        }
        if (isDownloadingUpdate) return

        isDownloadingUpdate = true
        downloadProgress = 0
        downloadError = null

        lifecycleScope.launch {
            val result = GitHubUpdateManager.downloadApk(
                context = this@MainActivity,
                info = info,
                onProgress = { pct -> downloadProgress = pct }
            )
            isDownloadingUpdate = false
            result.onSuccess { apkFile ->
                downloadedApkFile = apkFile
                GitHubUpdateManager.installApk(this@MainActivity, apkFile)
            }.onFailure { err ->
                downloadError = err.localizedMessage ?: tr("Gagal mengunduh file APK", "Could not download the APK")
            }
        }
    }

    private fun updateAccountField(accountId: String, transform: (MuseAccount) -> MuseAccount) {
        val updated = accounts.map { if (it.id == accountId) transform(it) else it }
        // Page observers report the same values repeatedly; do not write or recompose for those.
        if (updated == accounts) return
        accounts = updated
        accountRepository.saveAccounts(updated)
    }

    override fun onDestroy() {
        flushActiveSessionDuration()
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (ReplyWatchService.screen === this) ReplyWatchService.screen = null
        webViewManager.destroyAll()
        super.onDestroy()
    }
}

private const val REPLY_QUIET_MS = 4_000L
