package com.museai.container.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.RecognizerIntent
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.museai.container.GroupRoom
import com.museai.container.PendingGroupAttachment
import com.museai.container.RoomMember
import com.museai.container.SpaceMessage
import com.museai.container.SpvReport
import com.museai.container.SpvStatus
import com.museai.container.formatAttachmentSize
import com.museai.container.tr
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun GroupRoomPage(
    room: GroupRoom,
    warmAccountIds: Set<String>,
    onOpenAccount: (MuseAccount) -> Unit,
    onWakeAccount: (MuseAccount) -> Unit,
    onViaSupervisor: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var localError by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            title = tr("Bersihkan obrolan grup?", "Clear the group chat?"),
            message = tr("Semua pesan di grup ini dihapus dan tidak bisa dikembalikan. Chat di tiap akun Muse tetap ada.", "Every message in this group is deleted and cannot be recovered. Chats inside each Muse account stay."),
            confirmLabel = tr("Bersihkan", "Clear"),
            onDismiss = { confirmClear = false },
            onConfirm = { confirmClear = false; room.clearHistory() }
        )
    }
    var draftFieldValue by remember { mutableStateOf(TextFieldValue(room.draft)) }
    val listState = rememberLazyListState()
    val composerFocusRequester = remember { FocusRequester() }

    val coroutineScope = rememberCoroutineScope()
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    val recordingActiveFlag = remember { AtomicBoolean(false) }
    var activeAudioRecord by remember { mutableStateOf<AudioRecord?>(null) }
    var activeCaptureJob by remember { mutableStateOf<Job?>(null) }
    var activePcmBuffer by remember { mutableStateOf<ByteArrayOutputStream?>(null) }
    var activeSampleRate by remember { mutableStateOf(16_000) }

    val attachFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val warning = room.addAttachments(context, uris)
            if (warning != null) {
                localError = warning
            } else {
                localError = null
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(room::appendDictatedText)
    }

    fun cancelVoiceCapture() {
        recordingActiveFlag.set(false)
        isRecordingVoice = false
        recordingSeconds = 0
        val job = activeCaptureJob
        activeCaptureJob = null
        job?.cancel()
        val rec = activeAudioRecord
        activeAudioRecord = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        activePcmBuffer = null
    }

    fun stopAndTranscribeVoice() {
        if (!isRecordingVoice && activeAudioRecord == null) return
        recordingActiveFlag.set(false)
        isRecordingVoice = false
        recordingSeconds = 0
        val job = activeCaptureJob
        val rec = activeAudioRecord
        val pcmOut = activePcmBuffer
        val sampleRate = activeSampleRate
        activeCaptureJob = null
        activeAudioRecord = null
        activePcmBuffer = null

        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { rec?.stop() }
                runCatching { job?.join() }
                runCatching { rec?.release() }
            }
            val pcmBytes = pcmOut?.toByteArray() ?: ByteArray(0)
            if (pcmBytes.size < sampleRate) {
                localError = tr("Rekaman terlalu pendek. Bicara minimal 1 detik lalu tekan Stop.", "The recording is too short. Speak for at least 1 second, then press Stop.")
                return@launch
            }
            val wavBytes = withContext(Dispatchers.Default) {
                wrapPcmAsWav(pcmBytes, sampleRate)
            }
            localError = null
            room.transcribeRecordedAudio(wavBytes) { errMsg ->
                if (errMsg != null) {
                    localError = errMsg
                } else {
                    localError = null
                    runCatching { composerFocusRequester.requestFocus() }
                }
            }
        }
    }

    fun startVoiceCapture() {
        localError = null
        cancelVoiceCapture()
        val configs = listOf(
            MediaRecorder.AudioSource.MIC to 16_000,
            MediaRecorder.AudioSource.VOICE_RECOGNITION to 16_000,
            MediaRecorder.AudioSource.DEFAULT to 16_000,
            MediaRecorder.AudioSource.MIC to 44_100
        )
        var initialized: Pair<AudioRecord, Int>? = null
        var lastErr: Throwable? = null
        for ((source, rate) in configs) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue
            val bufSize = (minBuf * 2).coerceAtLeast(rate / 2)
            val attempt = runCatching {
                @Suppress("MissingPermission")
                val rec = AudioRecord(
                    source,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    rec.release()
                    error("AudioRecord state=${rec.state}")
                }
                rec.startRecording()
                if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    rec.release()
                    error("recordingState=${rec.recordingState}")
                }
                rec to rate
            }
            if (attempt.isSuccess) {
                initialized = attempt.getOrNull()
                break
            } else {
                lastErr = attempt.exceptionOrNull()
            }
        }
        val (rec, rate) = initialized ?: run {
            Log.e("GroupRoomVoice", "Failed to open microphone", lastErr)
            val detail = lastErr?.localizedMessage?.take(60)
            localError = if (!detail.isNullOrBlank()) {
                tr("Tidak dapat membuka mikrofon ($detail).", "Could not open the microphone ($detail).")
            } else {
                tr("Tidak dapat membuka mikrofon perangkat. Pastikan izin mikrofon aktif di Pengaturan.", "Could not open the microphone. Check that its permission is on in Settings.")
            }
            return
        }

        val pcmOut = ByteArrayOutputStream(rate * 2 * 10)
        activeAudioRecord = rec
        activePcmBuffer = pcmOut
        activeSampleRate = rate
        recordingSeconds = 0
        recordingActiveFlag.set(true)
        isRecordingVoice = true

        val maxPcmBytes = 2_100_000 // ~65s at 16kHz mono 16-bit
        activeCaptureJob = coroutineScope.launch(Dispatchers.IO) {
            val chunk = ByteArray(4096)
            while (recordingActiveFlag.get()) {
                val read = runCatching { rec.read(chunk, 0, chunk.size) }.getOrDefault(-1)
                if (read > 0) {
                    pcmOut.write(chunk, 0, read)
                    if (pcmOut.size() >= maxPcmBytes) {
                        recordingActiveFlag.set(false)
                        break
                    }
                } else if (read < 0) {
                    break
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            coroutineScope.launch {
                delay(280L)
                startVoiceCapture()
            }
        } else {
            localError = tr("Izin mikrofon diperlukan untuk merekam suara.", "Recording needs microphone permission.")
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (!isRecordingVoice) return@LaunchedEffect
        while (isRecordingVoice) {
            delay(1000L)
            recordingSeconds += 1
            if (recordingSeconds >= 55 || !recordingActiveFlag.get()) {
                stopAndTranscribeVoice()
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelVoiceCapture()
        }
    }

    LaunchedEffect(room.draft) {
        if (draftFieldValue.text != room.draft) {
            draftFieldValue = TextFieldValue(
                text = room.draft,
                selection = TextRange(room.draft.length)
            )
        }
    }

    val mentionQuery = room.activeMentionQuery()
    val mentionSuggestions = remember(room.members, mentionQuery) {
        if (mentionQuery == null) {
            emptyList()
        } else {
            val q = mentionQuery.trim().lowercase()
            room.members.filter { member ->
                q.isEmpty() ||
                    member.account.label.lowercase().contains(q) ||
                    member.mention.contains(q)
            }
        }
    }
    val selectedMembers = room.resolvedSelectedMembers()

    DisposableEffect(room.config.normalizedBaseUrl, room.config.normalizedRoom, room.config.token) {
        room.startPolling()
        onDispose {
            room.stopPolling()
        }
    }

    LaunchedEffect(room.messages.size) {
        if (room.messages.isNotEmpty()) {
            listState.animateScrollToItem(room.messages.lastIndex)
        }
    }

    val readyMembers = room.members.filter { it.hasSavedCookie }
    var composerFocused by remember { mutableStateOf(false) }

    // The keyboard takes the lower half of the list, so bring the newest message back into view.
    LaunchedEffect(composerFocused) {
        if (composerFocused && room.messages.isNotEmpty()) {
            delay(250)
            listState.animateScrollToItem(room.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            // The navigation bar below is already consumed by HomeScreen, so this adds only the rest of the keyboard.
            .imePadding()
    ) {
        GroupHeader(
            readyCount = readyMembers.size,
            leader = room.supervisor?.takeIf { room.viaSupervisor }?.account?.label,
            onRefresh = if (room.config.isConfigured) ({ room.refreshNow() }) else null,
            onClear = if (room.messages.isNotEmpty()) ({ confirmClear = true }) else null
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (room.isLoadingMessages && room.messages.isEmpty()) {
                item(key = "loading_space") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = MuseColors.Accent
                        )
                    }
                }
            } else if (room.messages.isEmpty()) {
                item(key = "empty_space") { EmptyGroup(room.members, onOpenAccount) }
            } else {
                val lastReport = room.messages.lastOrNull { it.role == "agent" && it.sender == room.supervisor?.account?.label }?.id
                items(room.messages, key = { it.id }) { msg ->
                    SwipeableReplyMessageItem(
                        message = msg,
                        members = room.members,
                        onSwipeReply = { swipedMsg ->
                            room.startReplyTo(swipedMsg)?.let { onWakeAccount(it.account) }
                            runCatching { composerFocusRequester.requestFocus() }
                            localError = null
                        },
                        onSwipeTagOnly = { swipedMsg ->
                            room.tagMemberOnlyFromMessage(swipedMsg)?.let { onWakeAccount(it.account) }
                            runCatching { composerFocusRequester.requestFocus() }
                            localError = null
                        },
                        onDeleteMessage = { room.deleteMessage(it) },
                        onResendMessage = { room.resendMessageToAgents(it) },
                        onAskReport = if (msg.id == lastReport && room.activeDispatchAccountIds.isEmpty() && !room.isSending) {
                            { localError = room.askReport(context) }
                        } else {
                            null
                        },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(160),
                            placementSpec = tween(180),
                            fadeOutSpec = tween(100)
                        )
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activeStatus = room.dispatchStatus
            when {
                isRecordingVoice -> {
                    val timer = String.format(Locale.US, "%d:%02d", recordingSeconds / 60, recordingSeconds % 60)
                    StatusStrip(
                        text = tr("Merekam $timer. Ketuk kotak untuk selesai.", "Recording $timer. Tap the square to finish."),
                        onCancel = { cancelVoiceCapture() },
                        leading = {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MuseColors.StatusDanger)
                            )
                        }
                    )
                }
                room.isTranscribingVoice ->
                    StatusStrip(tr("Mengubah suara menjadi teks", "Turning your voice into text"), onCancel = null)
                !activeStatus.isNullOrBlank() -> StatusStrip(activeStatus, onCancel = { room.cancelDispatch() })
            }

            if (mentionSuggestions.isNotEmpty()) {
                MentionList(
                    suggestions = mentionSuggestions,
                    warmAccountIds = warmAccountIds,
                    selectedIds = room.selectedIds,
                    onPick = {
                        room.insertMention(it)
                        onWakeAccount(it.account)
                        localError = null
                    }
                )
            } else if (readyMembers.isNotEmpty() && (composerFocused || selectedMembers.isNotEmpty() || room.supervisor != null)) {
                val selected = selectedMembers.mapTo(HashSet()) { it.account.id }
                val lead = room.supervisor?.let {
                    LeadChoice(on = room.leadingSupervisor != null) { on ->
                        if (on) selectedMembers.forEach(room::removeSelectedMember)
                        onViaSupervisor(on)
                        localError = null
                    }
                }
                RecipientRow(readyMembers, selected, lead) { member ->
                    if (member.account.id in selected) {
                        room.removeSelectedMember(member)
                    } else {
                        room.insertMention(member)
                        onWakeAccount(member.account)
                    }
                    localError = null
                }
            }

            val shownError = localError ?: room.errorMessage
            if (!shownError.isNullOrBlank()) {
                Text(
                    text = shownError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MuseColors.StatusDanger,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            val canSendNow = (room.hasMessageBodyText() || room.pendingAttachments.isNotEmpty()) &&
                !isRecordingVoice && !room.isTranscribingVoice

            // One rounded surface holds the quote, the attachments, the text and every button.
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MuseColors.SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    room.replyingTo?.let { ReplyBanner(it, onCancel = { room.clearReplyTarget() }) }
                    if (room.pendingAttachments.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            room.pendingAttachments.forEach { file ->
                                PendingAttachmentChip(file, onRemove = { room.removeAttachment(file.id) })
                            }
                        }
                    }
                    Row(modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.Bottom) {
                        ComposerButton(
                            Icons.Rounded.Add,
                            tr("Lampirkan file", "Attach files"),
                            enabled = !room.isSending && !isRecordingVoice
                        ) {
                            runCatching { attachFilesLauncher.launch(arrayOf("*/*")) }.onFailure {
                                localError = tr("Tidak bisa membuka pemilih file.", "Could not open the file picker.")
                            }
                        }
                        val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MuseColors.TextPrimary)
                        BasicTextField(
                            value = draftFieldValue,
                            onValueChange = { value ->
                                draftFieldValue = value
                                room.draft = value.text
                                localError = null
                            },
                            textStyle = textStyle,
                            cursorBrush = SolidColor(MuseColors.Accent),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            maxLines = 5,
                            visualTransformation = MentionTransformation,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(composerFocusRequester)
                                .onFocusChanged { composerFocused = it.isFocused },
                            decorationBox = { field ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 4.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (draftFieldValue.text.isEmpty()) {
                                        Text(
                                            if (room.leadingSupervisor != null) tr("Tulis tugas untuk SPV", "Write a task for the supervisor") else tr("Tulis pesan", "Write a message"),
                                            style = textStyle,
                                            color = MuseColors.TextMuted,
                                            maxLines = 1
                                        )
                                    }
                                    field()
                                }
                            }
                        )
                        ComposerButton(
                            Icons.Rounded.AlternateEmail,
                            tr("Pilih akun yang menjawab", "Choose who answers"),
                            enabled = room.members.isNotEmpty() && !isRecordingVoice
                        ) {
                            if (room.activeMentionQuery() == null) {
                                val sep = if (room.draft.isEmpty() || room.draft.endsWith(" ")) "" else " "
                                room.draft = "${room.draft}$sep@"
                            }
                            runCatching { composerFocusRequester.requestFocus() }
                            localError = null
                        }
                        SendButton(
                            busy = room.isSending || room.isTranscribingVoice,
                            recording = isRecordingVoice,
                            canSend = canSendNow
                        ) {
                            when {
                                isRecordingVoice -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    stopAndTranscribeVoice()
                                }
                                canSendNow -> {
                                    localError = room.send(context)
                                    runCatching { composerFocusRequester.requestFocus() }
                                }
                                !room.config.isConfigured -> {
                                    // No transcription server: use the phone's own speech recognizer.
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tr("id-ID", "en-US"))
                                    runCatching { speechLauncher.launch(intent) }.onFailure {
                                        localError = tr(
                                            "HP ini tidak punya layanan suara ke teks. Ketik pesannya.",
                                            "This phone has no speech-to-text service. Type the message instead."
                                        )
                                    }
                                }
                                else -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        startVoiceCapture()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(readyCount: Int, leader: String? = null, onRefresh: (() -> Unit)?, onClear: (() -> Unit)?) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                HomeTab.GROUP_ROOM.label,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                color = MuseColors.TextPrimary
            )
            Text(
                if (leader != null) {
                    tr("Dipimpin $leader", "Led by $leader")
                } else if (readyCount == 0) {
                    tr("Belum ada akun yang login", "No account is signed in yet")
                } else {
                    tr("$readyCount akun siap menjawab", "$readyCount accounts ready to answer")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextSecondary
            )
        }
        if (onRefresh != null || onClear != null) {
            Box {
                HeaderIconButton(
                    Icons.Rounded.MoreVert,
                    tr("Menu grup", "Group menu"),
                    { menuOpen = true },
                    container = MuseColors.SurfaceWhite
                )
                DropdownMenu(menuOpen, { menuOpen = false }, containerColor = MuseColors.SurfaceWhite) {
                    if (onRefresh != null) {
                        DropdownMenuItem(
                            text = { Text(tr("Muat ulang", "Reload"), color = MuseColors.TextPrimary) },
                            onClick = { menuOpen = false; onRefresh() }
                        )
                    }
                    if (onClear != null) {
                        DropdownMenuItem(
                            text = { Text(tr("Bersihkan obrolan", "Clear chat"), color = MuseColors.StatusDanger) },
                            onClick = { menuOpen = false; onClear() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyGroup(members: List<RoomMember>, onOpenAccount: (MuseAccount) -> Unit) {
    SectionCard {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                tr("Tanya beberapa akun sekaligus", "Ask several accounts at once"),
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
            Text(
                tr(
                    "Tulis pesan untuk semua akun yang sudah login, atau ketik @ untuk memilih. Setiap balasan memakai token akun itu.",
                    "Write to every signed-in account, or type @ to choose. Each reply uses that account's tokens."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextSecondary
            )
            members.filterNot { it.hasSavedCookie }.forEach { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenAccount(member.account) }
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccountAvatar(member.account, size = 32.dp)
                    Text(
                        member.account.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MuseColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(tr("Login dulu", "Sign in"), style = MaterialTheme.typography.labelLarge, color = MuseColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun StatusStrip(
    text: String,
    onCancel: (() -> Unit)?,
    leading: @Composable () -> Unit = {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MuseColors.Accent)
    }
) {
    Surface(shape = CircleShape, color = MuseColors.AccentSoft, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leading()
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onCancel != null) {
                TextButton(onClick = onCancel) { Text(tr("Batal", "Cancel"), color = MuseColors.StatusDanger) }
            }
        }
    }
}

@Composable
private fun MentionList(
    suggestions: List<RoomMember>,
    warmAccountIds: Set<String>,
    selectedIds: Set<String>,
    onPick: (RoomMember) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MuseColors.SurfaceWhite,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
    ) {
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            items(suggestions, key = { "suggest_${it.account.id}" }) { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(member) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccountAvatar(member.account, size = 36.dp, showLiveDot = member.account.id in warmAccountIds)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            member.account.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MuseColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("@${member.mention}", style = MaterialTheme.typography.bodySmall, color = MuseColors.TextSecondary)
                    }
                    if (member.account.id in selectedIds) {
                        Icon(Icons.Rounded.Check, tr("Dipilih", "Selected"), tint = MuseColors.TextPrimary)
                    }
                }
            }
        }
    }
}

private class LeadChoice(val on: Boolean, val onChange: (Boolean) -> Unit)

/** Who answers. Nothing selected means the supervisor when it leads, otherwise everyone who is signed in. */
@Composable
private fun RecipientRow(members: List<RoomMember>, selected: Set<String>, lead: LeadChoice?, onToggle: (RoomMember) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (lead != null) {
            Surface(
                shape = CircleShape,
                color = if (lead.on) MuseColors.Accent else MuseColors.SurfaceWhite,
                modifier = Modifier
                    .clip(CircleShape)
                    .toggleable(value = lead.on, role = Role.Switch, onValueChange = lead.onChange)
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val ink = if (lead.on) MuseColors.InkOnAccent else MuseColors.TextPrimary
                    Icon(Icons.Rounded.SupervisorAccount, null, tint = ink, modifier = Modifier.size(20.dp))
                    Text(tr("Lewat SPV", "Via supervisor"), style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
                }
            }
        }
        members.forEach { member ->
            val on = member.account.id in selected
            val container by animateColorAsState(
                if (on) MuseColors.Accent else MuseColors.SurfaceWhite,
                tween(140),
                label = "recipient"
            )
            Surface(
                shape = CircleShape,
                color = container,
                modifier = Modifier
                    .clip(CircleShape)
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(member) })
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(start = 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccountAvatar(member.account, size = 32.dp)
                    Text(
                        member.account.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) MuseColors.InkOnAccent else MuseColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplyBanner(target: SpaceMessage, onCancel: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 4.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.AutoMirrored.Rounded.Reply, null, tint = MuseColors.TextSecondary, modifier = Modifier.size(18.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(
                tr("Membalas ${target.sender}", "Replying to ${target.sender}"),
                style = MaterialTheme.typography.labelMedium,
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                target.text.replace('\n', ' ').trim(),
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HeaderIconButton(Icons.Rounded.Close, tr("Batalkan balasan", "Cancel reply"), onCancel, MuseColors.TextMuted)
    }
}

@Composable
private fun ComposerButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = CircleShape, color = Color.Transparent) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                description,
                tint = if (enabled) MuseColors.TextSecondary else MuseColors.TextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun SendButton(busy: Boolean, recording: Boolean, canSend: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !busy,
        shape = CircleShape,
        color = if (recording) MuseColors.StatusDanger else MuseColors.Accent
    ) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MuseColors.InkOnAccent)
            } else {
                val icon = if (recording) Icons.Rounded.Stop else if (canSend) Icons.Rounded.ArrowUpward else Icons.Rounded.Mic
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        (fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.7f)) togetherWith fadeOut(tween(80))
                    },
                    label = "send"
                ) { shown ->
                    Icon(
                        shown,
                        contentDescription = when (shown) {
                            Icons.Rounded.Stop -> tr("Selesai merekam", "Finish recording")
                            Icons.Rounded.ArrowUpward -> tr("Kirim pesan", "Send message")
                            else -> tr("Bicara untuk mengetik", "Speak to type")
                        },
                        tint = if (recording) MuseColors.InkOnDanger else MuseColors.InkOnAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

private val MENTION_TOKEN = Regex("(?<![\\p{L}\\p{N}_])@[\\p{L}\\p{N}_-]+")

private fun emphasizeMentions(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    MENTION_TOKEN.findAll(text).forEach {
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
    }
}

/** Shows @names in bold while typing. The text itself keeps its length, so the cursor needs no mapping. */
private val MentionTransformation = VisualTransformation {
    TransformedText(emphasizeMentions(it.text), OffsetMapping.Identity)
}

private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
    val channels = 1
    val bitsPerSample = 16
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = channels * bitsPerSample / 8
    val dataSize = pcmData.size
    val totalDataLen = 36 + dataSize
    val header = ByteArray(44)
    header[0] = 'R'.code.toByte()
    header[1] = 'I'.code.toByte()
    header[2] = 'F'.code.toByte()
    header[3] = 'F'.code.toByte()
    header[4] = (totalDataLen and 0xff).toByte()
    header[5] = ((totalDataLen shr 8) and 0xff).toByte()
    header[6] = ((totalDataLen shr 16) and 0xff).toByte()
    header[7] = ((totalDataLen shr 24) and 0xff).toByte()
    header[8] = 'W'.code.toByte()
    header[9] = 'A'.code.toByte()
    header[10] = 'V'.code.toByte()
    header[11] = 'E'.code.toByte()
    header[12] = 'f'.code.toByte()
    header[13] = 'm'.code.toByte()
    header[14] = 't'.code.toByte()
    header[15] = ' '.code.toByte()
    header[16] = 16
    header[17] = 0
    header[18] = 0
    header[19] = 0
    header[20] = 1 // PCM
    header[21] = 0
    header[22] = channels.toByte()
    header[23] = 0
    header[24] = (sampleRate and 0xff).toByte()
    header[25] = ((sampleRate shr 8) and 0xff).toByte()
    header[26] = ((sampleRate shr 16) and 0xff).toByte()
    header[27] = ((sampleRate shr 24) and 0xff).toByte()
    header[28] = (byteRate and 0xff).toByte()
    header[29] = ((byteRate shr 8) and 0xff).toByte()
    header[30] = ((byteRate shr 16) and 0xff).toByte()
    header[31] = ((byteRate shr 24) and 0xff).toByte()
    header[32] = blockAlign.toByte()
    header[33] = 0
    header[34] = bitsPerSample.toByte()
    header[35] = 0
    header[36] = 'd'.code.toByte()
    header[37] = 'a'.code.toByte()
    header[38] = 't'.code.toByte()
    header[39] = 'a'.code.toByte()
    header[40] = (dataSize and 0xff).toByte()
    header[41] = ((dataSize shr 8) and 0xff).toByte()
    header[42] = ((dataSize shr 16) and 0xff).toByte()
    header[43] = ((dataSize shr 24) and 0xff).toByte()
    val out = ByteArray(44 + dataSize)
    System.arraycopy(header, 0, out, 0, 44)
    System.arraycopy(pcmData, 0, out, 44, dataSize)
    return out
}

@Composable
private fun PendingAttachmentChip(attachment: PendingGroupAttachment, onRemove: () -> Unit) {
    val isImage = attachment.mimeType.startsWith("image/", ignoreCase = true)
    val sizeText = formatAttachmentSize(attachment.sizeBytes)
    Surface(shape = CircleShape, color = MuseColors.SurfaceSoft) {
        Row(modifier = Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isImage) Icons.Rounded.Image else Icons.AutoMirrored.Rounded.InsertDriveFile,
                contentDescription = null,
                tint = MuseColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                if (sizeText.isNotEmpty()) "${attachment.fileName} ($sizeText)" else attachment.fileName,
                style = MaterialTheme.typography.labelMedium,
                color = MuseColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .widthIn(max = 170.dp)
            )
            HeaderIconButton(Icons.Rounded.Close, tr("Hapus lampiran", "Remove attachment"), onRemove, MuseColors.TextMuted)
        }
    }
}

@Composable
private fun SwipeableReplyMessageItem(
    message: SpaceMessage,
    members: List<RoomMember>,
    onSwipeReply: (SpaceMessage) -> Unit,
    onSwipeTagOnly: (SpaceMessage) -> Unit,
    onDeleteMessage: (SpaceMessage) -> Unit,
    onResendMessage: (SpaceMessage) -> Unit,
    onAskReport: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val maxDragPx = with(density) { 78.dp.toPx() }
    val triggerPx = with(density) { 48.dp.toPx() }
    val offsetX = remember(message.id) { Animatable(0f) }
    var hapticTriggered by remember(message.id) { mutableStateOf(false) }

    val leftProgress = ((-offsetX.value) / triggerPx).coerceIn(0f, 1f)
    val rightProgress = ((offsetX.value) / triggerPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val current = offsetX.value
                        hapticTriggered = false
                        when {
                            -current >= triggerPx -> onSwipeReply(message)
                            current >= triggerPx -> onSwipeTagOnly(message)
                        }
                        scope.launch {
                            offsetX.animateTo(0f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f))
                        }
                    },
                    onDragCancel = {
                        hapticTriggered = false
                        scope.launch {
                            offsetX.animateTo(0f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f))
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-maxDragPx, maxDragPx)
                        scope.launch { offsetX.snapTo(next) }
                        val absNext = kotlin.math.abs(next)
                        if (!hapticTriggered && absNext >= triggerPx) {
                            hapticTriggered = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else if (hapticTriggered && absNext < triggerPx * 0.7f) {
                            hapticTriggered = false
                        }
                    }
                )
            }
    ) {
        // Right swipe indicator: tag name only (@)
        if (rightProgress > 0.05f) {
            Surface(
                shape = CircleShape,
                color = if (rightProgress >= 1f) MuseColors.Accent else MuseColors.AccentSoft,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(34.dp)
                    .alpha(rightProgress)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AlternateEmail,
                        contentDescription = tr("Sebut akun ini", "Mention this account"),
                        tint = if (rightProgress >= 1f) MuseColors.InkOnAccent else MuseColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Left swipe indicator: quote reply
        if (leftProgress > 0.05f) {
            Surface(
                shape = CircleShape,
                color = if (leftProgress >= 1f) MuseColors.Accent else MuseColors.AccentSoft,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(34.dp)
                    .alpha(leftProgress)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = tr("Balas pesan ini", "Reply to this message"),
                        tint = if (leftProgress >= 1f) MuseColors.InkOnAccent else MuseColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
        ) {
            SpaceMessageBubble(
                message = message,
                members = members,
                onReplyClick = { onSwipeReply(message) },
                onDeleteClick = { onDeleteMessage(message) },
                onResendClick = if (message.role != "agent") ({ onResendMessage(message) }) else null,
                onAskReport = onAskReport
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpaceMessageBubble(
    message: SpaceMessage,
    members: List<RoomMember>,
    onReplyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onResendClick: (() -> Unit)? = null,
    onAskReport: (() -> Unit)? = null
) {
    var menuOpen by remember(message.id) { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val isUser = message.role != "agent"
    val sender = remember(members, message.sender) {
        members.firstOrNull {
            it.account.label.equals(message.sender, ignoreCase = true) ||
                it.mention.equals(message.sender, ignoreCase = true)
        }
    }
    val account = sender?.account
    val (plain, report) = remember(message.text, isUser) { if (isUser) message.text to emptyList() else SpvReport.parse(message.text) }
    val body = remember(plain) { emphasizeMentions(plain) }
    val time = remember(message.createdAt) {
        if (message.createdAt > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAt)) else ""
    }
    val shape = if (isUser) {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Spacer(Modifier.width(48.dp))
        } else {
            Box(modifier = Modifier.padding(end = 10.dp)) {
                if (account != null) {
                    AccountAvatar(account, size = 28.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MuseColors.AccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(message.sender.take(1).uppercase(), style = MaterialTheme.typography.labelMedium, color = MuseColors.AccentText)
                    }
                }
            }
        }
        Box(modifier = Modifier.weight(1f, fill = false)) {
            Surface(
                shape = shape,
                color = if (isUser) MuseColors.UserBubble else MuseColors.SurfaceWhite,
                modifier = Modifier
                    .clip(shape)
                    .combinedClickable(
                        onClickLabel = tr("Aksi pesan", "Message actions"),
                        onLongClickLabel = tr("Aksi pesan", "Message actions"),
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuOpen = true
                        },
                        onClick = { menuOpen = true }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (!isUser) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                message.sender,
                                style = MaterialTheme.typography.labelLarge,
                                color = MuseColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (sender?.isSupervisor == true) {
                                Surface(shape = CircleShape, color = MuseColors.Accent) {
                                    Text(tr("SPV", "Lead"), style = MaterialTheme.typography.labelMedium, color = MuseColors.InkOnAccent, modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp))
                                }
                            }
                            Text(time, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = MuseColors.TextMuted)
                        }
                    }
                    if (body.isNotEmpty()) {
                        Text(
                            body,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
                            color = if (isUser) Color.White else MuseColors.TextPrimary
                        )
                    }
                    report.forEach { StatusLine(it) }
                    if (report.isNotEmpty()) {
                        Text(tr("Menurut laporan SPV", "As reported by the supervisor"), style = MaterialTheme.typography.bodySmall, color = MuseColors.TextSecondary)
                    }
                    if (onAskReport != null) {
                        PillButton(onAskReport, container = MuseColors.SurfaceSoft, contentColor = MuseColors.TextPrimary, modifier = Modifier.padding(top = 6.dp)) {
                            Text(tr("Minta laporan", "Ask for a report"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (isUser) {
                        Text(time, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = MuseColors.UserBubbleMeta)
                    }
                }
            }
            DropdownMenu(menuOpen, { menuOpen = false }, containerColor = MuseColors.SurfaceWhite) {
                val entry: @Composable (ImageVector, String, Color, () -> Unit) -> Unit = { icon, label, color, action ->
                    DropdownMenuItem(
                        text = { Text(label, color = color) },
                        leadingIcon = { Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            menuOpen = false
                            action()
                        }
                    )
                }
                entry(Icons.AutoMirrored.Rounded.Reply, tr("Balas", "Reply"), MuseColors.TextPrimary, onReplyClick)
                entry(Icons.Rounded.ContentCopy, tr("Salin teks", "Copy text"), MuseColors.TextPrimary) {
                    clipboard.setText(AnnotatedString(message.text))
                }
                if (onResendClick != null) {
                    entry(Icons.Rounded.Replay, tr("Kirim ulang ke Muse", "Send to Muse again"), MuseColors.TextPrimary, onResendClick)
                }
                entry(Icons.Rounded.DeleteOutline, tr("Hapus", "Delete"), MuseColors.StatusDanger, onDeleteClick)
            }
        }
        if (!isUser) Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun StatusLine(status: SpvStatus) {
    val (icon, tint, word) = when (status.state) {
        SpvStatus.State.DONE -> Triple(Icons.Rounded.CheckCircle, MuseColors.StatusLive, tr("Selesai", "Done"))
        SpvStatus.State.WORKING -> Triple(Icons.Rounded.Pending, MuseColors.StatusInfo, tr("Dikerjakan", "Working"))
        SpvStatus.State.WAITING -> Triple(Icons.Rounded.Schedule, MuseColors.StatusWarn, tr("Menunggu", "Waiting"))
        SpvStatus.State.FAILED -> Triple(Icons.Rounded.Error, MuseColors.StatusDanger, tr("Gagal", "Failed"))
    }
    Row(modifier = Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Column {
            Text(status.name, style = MaterialTheme.typography.titleSmall, color = MuseColors.TextPrimary)
            Text(if (status.note.isEmpty()) word else "$word: ${status.note}", style = MaterialTheme.typography.bodySmall, color = MuseColors.TextSecondary)
        }
    }
}

/** The group as it looks with these messages, for the guide. */
@Composable
internal fun GroupSample(accounts: List<MuseAccount>, messages: List<SpaceMessage>, supervisorId: String? = null) {
    val members = remember(accounts) { accounts.map { RoomMember(it, GuideSamples.handle(it), hasSavedCookie = true, isSupervisor = it.id == supervisorId) } }
    Column(
        modifier = Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GroupHeader(members.size, leader = members.firstOrNull { it.isSupervisor }?.account?.label, onRefresh = {}, onClear = {})
        messages.forEach { message ->
            SwipeableReplyMessageItem(message, members, {}, {}, {}, {})
        }
    }
}
