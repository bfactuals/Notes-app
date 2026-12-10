package com.example.workspace

import android.content.Context
import android.net.Uri
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.VeilDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

data class WorkspaceStreamMessage(
  val id: String,
  val sender: String, // "Phone" or "PC"
  val text: String = "",
  val imageId: String? = null,
  val imageMime: String? = null,
  val imageFilePath: String? = null,
  val imageSizeBytes: Long = 0L,
  val timestamp: Long = System.currentTimeMillis()
)

data class PcWorkspaceState(
  val isRunning: Boolean = false,
  val serverUrl: String = "",
  val sessionPassword: String = "",
  val messages: List<WorkspaceStreamMessage> = emptyList(),
  val errorMessage: String? = null
)

class PcWorkspaceServer(
  private val appContext: Context,
  private val unlockedNotesProvider: () -> List<NoteEntity>,
  private val onSaveMessageToNote: (WorkspaceStreamMessage) -> Unit
) {
  companion object {
    const val MAX_IMAGE_BYTES: Long = 8L * 1024L * 1024L
    private const val MAX_JSON_BODY_BYTES = 128 * 1024
    private const val INACTIVITY_TIMEOUT_MS = 30L * 60L * 1000L
    private const val PASSWORD_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val SAFE_ID_REGEX = Regex("^[a-f0-9]{16,40}$")
    private val ALLOWED_IMAGE_MIMES = mapOf(
      "image/jpeg" to "jpg",
      "image/jpg" to "jpg",
      "image/png" to "png",
      "image/webp" to "webp",
      "image/gif" to "gif",
      "image/bmp" to "bmp",
      "image/x-ms-bmp" to "bmp"
    )

    private val sessionSeqCounter = AtomicLong(0L)

    @Volatile
    private var activeInstance: PcWorkspaceServer? = null

    fun clearActiveStream() {
      val instance = activeInstance ?: return
      instance.scope.launch {
        instance.clearAllStream()
      }
    }
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val rng = SecureRandom()
  private val tmpDir: File get() = File(appContext.cacheDir, "pc_ws_tmp")

  private val _state = MutableStateFlow(PcWorkspaceState())
  val state: StateFlow<PcWorkspaceState> = _state.asStateFlow()

  private var serverSocket: ServerSocket? = null
  private var acceptJob: Job? = null
  private var watchdogJob: Job? = null

  private val validTokens = ConcurrentHashMap.newKeySet<String>()
  private val streamMessages = CopyOnWriteArrayList<WorkspaceStreamMessage>()
  private val imageRegistry = ConcurrentHashMap<String, Pair<File, String>>()
  private val lastActivityMs = AtomicLong(0L)

  @Volatile
  private var normalizedPassword: String = ""

  @Synchronized
  fun start() {
    if (_state.value.isRunning) return
    wipeTempDir()
    tmpDir.mkdirs()

    val socket = bindAvailablePort()
    if (socket == null) {
      _state.value = PcWorkspaceState(isRunning = false, errorMessage = "Could not start local server port.")
      return
    }

    val rawPass = generateFreshPassword()
    normalizedPassword = normalizePassword(rawPass)
    validTokens.clear()
    streamMessages.clear()
    imageRegistry.clear()
    lastActivityMs.set(System.currentTimeMillis())

    val ip = detectLocalWifiIp() ?: "127.0.0.1"
    val url = "http://$ip:${socket.localPort}"
    val seq = sessionSeqCounter.incrementAndGet()
    serverSocket = socket
    activeInstance = this
    PcWorkspaceService.activeSessionSeq = seq
    PcWorkspaceService.activeStopHandler = { stopAndWipe() }
    PcWorkspaceService.start(appContext, url, rawPass, seq)

    _state.value = PcWorkspaceState(
      isRunning = true,
      serverUrl = url,
      sessionPassword = rawPass,
      messages = emptyList(),
      errorMessage = null
    )

    acceptJob = scope.launch {
      while (isActive && !socket.isClosed) {
        val client = try {
          socket.accept()
        } catch (_: SocketException) {
          break
        } catch (_: Exception) {
          continue
        }
        launch { handleClient(client) }
      }
    }

    watchdogJob = scope.launch {
      while (isActive) {
        delay(30_000L)
        if (_state.value.isRunning) {
          val idle = System.currentTimeMillis() - lastActivityMs.get()
          if (idle >= INACTIVITY_TIMEOUT_MS) {
            stopAndWipe()
            break
          }
        }
      }
    }
  }

  @Synchronized
  fun stopAndWipe() {
    PcWorkspaceService.activeStopHandler = null
    PcWorkspaceService.activeSessionSeq = 0L
    if (activeInstance === this) activeInstance = null
    PcWorkspaceService.stop(appContext)
    acceptJob?.cancel()
    acceptJob = null
    watchdogJob?.cancel()
    watchdogJob = null
    runCatching { serverSocket?.close() }
    serverSocket = null
    normalizedPassword = ""
    validTokens.clear()
    streamMessages.clear()
    imageRegistry.clear()
    wipeTempDir()
    _state.value = PcWorkspaceState(isRunning = false)
  }

  @Synchronized
  fun clearAllStream() {
    touchActivity()
    streamMessages.clear()
    imageRegistry.clear()
    wipeTempDir()
    if (_state.value.isRunning) {
      tmpDir.mkdirs()
    }
    publishMessages()
  }

  fun sendMobileText(rawText: String) {
    val text = rawText.trim()
    if (text.isEmpty() || !_state.value.isRunning) return
    touchActivity()
    val msg = WorkspaceStreamMessage(
      id = randomHex(16),
      sender = "Phone",
      text = text.take(40_000)
    )
    streamMessages.add(msg)
    publishMessages()
  }

  fun sendMobileImageFromUri(uri: Uri): Result<Unit> {
    if (!_state.value.isRunning) return Result.failure(IllegalStateException("Workspace is offline"))
    return runCatching {
      touchActivity()
      val resolver = appContext.contentResolver
      val rawMime = resolver.getType(uri)?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim()
      tmpDir.mkdirs()
      val imageId = randomHex(20)
      val tempFile = File(tmpDir, "$imageId.tmp")

      var totalRead = 0L
      val sniffBuf = ByteArray(16)
      var sniffLen = 0
      val input = resolver.openInputStream(uri) ?: error("Could not read image")
      input.use { src ->
        FileOutputStream(tempFile).use { dst ->
          val buf = ByteArray(16 * 1024)
          while (true) {
            val n = src.read(buf)
            if (n < 0) break
            if (sniffLen < sniffBuf.size) {
              val copyLen = minOf(n, sniffBuf.size - sniffLen)
              System.arraycopy(buf, 0, sniffBuf, sniffLen, copyLen)
              sniffLen += copyLen
            }
            totalRead += n
            if (totalRead > MAX_IMAGE_BYTES) {
              tempFile.delete()
              error("Image exceeds 8 MB limit")
            }
            dst.write(buf, 0, n)
          }
        }
      }
      if (totalRead <= 0L) {
        tempFile.delete()
        error("Empty image file")
      }
      val sniffed = sniffImageMime(sniffBuf, sniffLen)
      val resolvedMime = when {
        sniffed != null -> sniffed
        rawMime in ALLOWED_IMAGE_MIMES -> if (rawMime == "image/jpg") "image/jpeg" else rawMime!!
        else -> "image/jpeg"
      }
      val ext = ALLOWED_IMAGE_MIMES[resolvedMime] ?: "jpg"
      val finalFile = File(tmpDir, "$imageId.$ext")
      if (!tempFile.renameTo(finalFile)) {
        tempFile.copyTo(finalFile, overwrite = true)
        tempFile.delete()
      }
      imageRegistry[imageId] = finalFile to resolvedMime
      val msg = WorkspaceStreamMessage(
        id = randomHex(16),
        sender = "Phone",
        imageId = imageId,
        imageMime = resolvedMime,
        imageFilePath = finalFile.absolutePath,
        imageSizeBytes = totalRead
      )
      streamMessages.add(msg)
      publishMessages()
    }
  }

  fun deleteMessage(messageId: String) {
    touchActivity()
    val target = streamMessages.firstOrNull { it.id == messageId } ?: return
    streamMessages.remove(target)
    target.imageId?.let { imgId ->
      imageRegistry.remove(imgId)?.first?.delete()
    }
    publishMessages()
  }

  fun saveMessageToNote(messageId: String): Boolean {
    touchActivity()
    val target = streamMessages.firstOrNull { it.id == messageId } ?: return false
    onSaveMessageToNote(target)
    return true
  }

  private fun publishMessages() {
    _state.update { it.copy(messages = streamMessages.toList()) }
  }

  private fun touchActivity() {
    lastActivityMs.set(System.currentTimeMillis())
  }

  private suspend fun handleClient(socket: Socket) {
    socket.use { s ->
      s.soTimeout = 20_000
      // Keep raw Socket InputStream unbuffered so header parsing stops cleanly at \r\n\r\n
      // and binary image uploads read exact raw bytes directly from the socket stream.
      val rawInput = s.getInputStream()
      val output = BufferedOutputStream(s.getOutputStream())
      try {
        val requestLine = readRawAsciiLine(rawInput) ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) {
          writeJson(output, 400, """{"error":"Bad request"}""")
          return
        }
        val method = parts[0].uppercase(Locale.ROOT)
        val rawTarget = parts[1]
        val path = rawTarget.substringBefore('?')
        val queryParams = parseQueryParams(rawTarget.substringAfter('?', ""))

        val headers = HashMap<String, String>()
        var headerCount = 0
        while (headerCount < 48) {
          val line = readRawAsciiLine(rawInput) ?: break
          if (line.isEmpty()) break
          val colon = line.indexOf(':')
          if (colon > 0) {
            headers[line.substring(0, colon).trim().lowercase(Locale.ROOT)] =
              line.substring(colon + 1).trim()
          }
          headerCount++
        }

        if (headers["expect"]?.equals("100-continue", ignoreCase = true) == true) {
          output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.US_ASCII))
          output.flush()
        }

        if (method == "GET" && path == "/favicon.ico") {
          writeEmpty(output, 204)
          return
        }

        if (method == "GET" && (path == "/" || path == "/index.html")) {
          writeBytes(output, 200, "text/html; charset=utf-8", PcWorkspaceHtml.HTML.toByteArray(Charsets.UTF_8))
          return
        }

        if (method == "POST" && path == "/api/auth") {
          handleAuth(rawInput, output, headers)
          return
        }

        val allowQueryToken = method == "GET" && path.startsWith("/api/image/")
        if (!isAuthorized(headers, queryParams, allowQueryToken)) {
          writeJson(output, 401, """{"error":"Session locked"}""")
          return
        }

        // Only update inactivity timestamp on real user actions (not automated background /api/poll pings)
        if (path != "/api/poll") {
          touchActivity()
        }

        when {
          method == "GET" && (path == "/api/state" || path == "/api/poll") -> handleGetState(output)
          method == "POST" && path == "/api/stream" -> handlePostText(rawInput, output, headers)
          method == "POST" && path == "/api/upload-image" -> handleUploadImage(rawInput, output, headers)
          method == "DELETE" && path == "/api/stream" -> {
            clearAllStream()
            writeJson(output, 200, """{"ok":true}""")
          }
          method == "POST" && path == "/api/clear" -> {
            clearAllStream()
            writeJson(output, 200, """{"ok":true}""")
          }
          method == "GET" && path.startsWith("/api/image/") -> {
            val imageId = path.removePrefix("/api/image/")
            val isDownload = queryParams["download"] == "1" || queryParams["download"] == "true"
            handleGetImage(output, imageId, isDownload)
          }
          method == "DELETE" && path.startsWith("/api/stream/") -> {
            val id = path.removePrefix("/api/stream/")
            deleteMessage(id)
            writeJson(output, 200, """{"ok":true}""")
          }
          method == "POST" && path.startsWith("/api/stream/") && path.endsWith("/save-note") -> {
            val id = path.removePrefix("/api/stream/").removeSuffix("/save-note")
            val ok = saveMessageToNote(id)
            if (ok) writeJson(output, 200, """{"ok":true}""")
            else writeJson(output, 404, """{"error":"Message not found"}""")
          }
          else -> writeJson(output, 404, """{"error":"Not found"}""")
        }
      } catch (_: Exception) {
        runCatching { writeJson(output, 500, """{"error":"Request failed"}""") }
      }
    }
  }

  private fun handleAuth(input: InputStream, output: BufferedOutputStream, headers: Map<String, String>) {
    val len = headers["content-length"]?.toIntOrNull() ?: 0
    if (len <= 0 || len > 4096) {
      writeJson(output, 400, """{"error":"Invalid request"}""")
      return
    }
    val raw = readExactBytes(input, len) ?: run {
      writeJson(output, 400, """{"error":"Incomplete body"}""")
      return
    }
    val submitted = runCatching {
      JSONObject(String(raw, Charsets.UTF_8)).optString("password", "")
    }.getOrDefault("")
    val candidate = normalizePassword(submitted)
    val expected = normalizedPassword
    val ok = expected.isNotEmpty() && MessageDigest.isEqual(
      candidate.toByteArray(Charsets.UTF_8),
      expected.toByteArray(Charsets.UTF_8)
    )
    if (!ok) {
      Thread.sleep(350L)
      writeJson(output, 401, """{"error":"Incorrect session password"}""")
      return
    }
    touchActivity()
    val token = randomHex(32)
    validTokens.add(token)
    val resp = JSONObject().put("token", token).toString()
    writeJson(output, 200, resp)
  }

  private suspend fun handleGetState(output: BufferedOutputStream) {
    val msgsArr = JSONArray()
    streamMessages.forEach { m ->
      msgsArr.put(
        JSONObject().apply {
          put("id", m.id)
          put("sender", m.sender)
          put("text", m.text)
          put("imageId", m.imageId ?: JSONObject.NULL)
          put("imageMime", m.imageMime ?: JSONObject.NULL)
          put("imageSize", m.imageSizeBytes)
          put("timestamp", m.timestamp)
        }
      )
    }

    // Strict Privacy Rule: Query Room directly so background state never goes stale,
    // and strictly exclude Stealth Vault, Biometric/PIN-locked, Archived, Trashed, and Expired notes.
    val now = System.currentTimeMillis()
    val snapshot = runCatching {
      VeilDatabase.getDatabase(appContext).noteDao().getAllNotesSnapshot()
    }.getOrElse { unlockedNotesProvider() }

    val sortedUnlocked = snapshot
      .asSequence()
      .filter { note -> !isPrivateOrInactiveNote(note, now) }
      .sortedWith(
        compareByDescending<NoteEntity> { it.isPinned }
          .thenBy { it.sortOrder }
          .thenByDescending { it.updatedAt }
      )
      .toList()

    val notesArr = JSONArray()
    sortedUnlocked.forEach { note ->
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      val linkUrl = note.cleanUrl.ifBlank { extras.savedLink?.cleanUrl.orEmpty() }
      val linkReason = note.reasonNote.ifBlank { extras.savedLink?.reason.orEmpty() }
      val displayTitle = note.title.ifBlank {
        linkReason.ifBlank { extras.savedLink?.domain.orEmpty() }
      }
      val body = buildString {
        if (note.content.isNotBlank()) append(note.content.trimEnd())
        if (extras.checklist.isNotEmpty()) {
          if (isNotEmpty()) append("\n\n")
          extras.checklist.forEachIndexed { idx, item ->
            if (idx > 0) append('\n')
            append(if (item.checked) "☑ " else "☐ ").append(item.text)
          }
        }
        if (extras.codeBlocks.isNotEmpty()) {
          extras.codeBlocks.forEach { cb ->
            if (cb.text.isNotBlank()) {
              if (isNotEmpty()) append("\n\n")
              append(cb.text)
            }
          }
        }
        if (linkReason.isNotBlank() && !linkReason.equals(displayTitle, ignoreCase = true)) {
          if (isNotEmpty()) append("\n\n")
          append(linkReason)
        }
        if (linkUrl.isNotBlank()) {
          if (isNotEmpty()) append("\n\n")
          append(linkUrl)
        }
      }.trim()

      notesArr.put(
        JSONObject().apply {
          put("id", note.id)
          put("title", displayTitle)
          put("body", body)
          put("updatedAt", note.updatedAt)
          put("isPinned", note.isPinned)
          if (note.isLinkCard || linkUrl.isNotBlank()) {
            put("isLink", true)
            put("cleanUrl", linkUrl)
          }
        }
      )
    }

    val payload = JSONObject().apply {
      put("messages", msgsArr)
      put("notes", notesArr)
    }.toString()
    writeJson(output, 200, payload)
  }

  private fun isPrivateOrInactiveNote(note: NoteEntity, nowMs: Long): Boolean {
    if (note.isHidden || note.isArchived || note.isTrashed) return true
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    if (extras.isBiometricLocked) return true
    if (extras.deletedAt > 0L) return true
    if (extras.expiresAt in 1L..nowMs) return true

    // Exclude internal Secret Vault / Stealth Vault setup instruction notes from PC Workspace
    val titleLower = note.title.trim().lowercase(Locale.ROOT)
    val contentLower = note.content.lowercase(Locale.ROOT)
    val isVaultInstructionTitle = titleLower.contains("secret vault") ||
      titleLower.contains("stealth vault") ||
      titleLower.contains("vault setup") ||
      titleLower.contains("secret code setup")
    val isVaultInstructionBody = (contentLower.contains("5 rapid taps") ||
      contentLower.contains("7 rapid taps") ||
      contentLower.contains("type your secret") ||
      contentLower.contains("search bar to unlock")) &&
      (contentLower.contains("vault") || contentLower.contains("stealth") || contentLower.contains("secret code"))
    if (isVaultInstructionTitle || isVaultInstructionBody) return true

    val rawExtras = note.checklistJson
    if (rawExtras.startsWith("{")) {
      val root = runCatching { JSONObject(rawExtras) }.getOrNull()
      if (root != null) {
        if (root.optBoolean("bioLock", false) ||
          root.optBoolean("isBiometricLocked", false) ||
          root.optBoolean("isLocked", false) ||
          root.optBoolean("locked", false) ||
          root.optBoolean("pinLock", false) ||
          root.optBoolean("isPinLocked", false) ||
          root.optBoolean("isHidden", false) ||
          root.optBoolean("isVault", false) ||
          root.optBoolean("vaultLocked", false) ||
          root.optString("pinHash", "").isNotBlank()
        ) {
          return true
        }
      }
    }
    return false
  }

  private fun handlePostText(input: InputStream, output: BufferedOutputStream, headers: Map<String, String>) {
    val len = headers["content-length"]?.toIntOrNull() ?: 0
    if (len <= 0 || len > MAX_JSON_BODY_BYTES) {
      writeJson(output, 413, """{"error":"Message too large"}""")
      return
    }
    val raw = readExactBytes(input, len) ?: run {
      writeJson(output, 400, """{"error":"Incomplete body"}""")
      return
    }
    val text = runCatching {
      JSONObject(String(raw, Charsets.UTF_8)).optString("text", "")
    }.getOrDefault("").trim()
    if (text.isEmpty()) {
      writeJson(output, 400, """{"error":"Empty message"}""")
      return
    }
    val msg = WorkspaceStreamMessage(
      id = randomHex(16),
      sender = "PC",
      text = text.take(40_000)
    )
    streamMessages.add(msg)
    publishMessages()
    writeJson(output, 200, JSONObject().put("id", msg.id).toString())
  }

  private fun handleUploadImage(input: InputStream, output: BufferedOutputStream, headers: Map<String, String>) {
    val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
    if (contentLength <= 0L) {
      writeJson(output, 400, """{"error":"Missing image content"}""")
      return
    }
    if (contentLength > MAX_IMAGE_BYTES) {
      writeJson(output, 413, """{"error":"Image exceeds 8 MB limit"}""")
      return
    }
    val rawMime = headers["content-type"]?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim().orEmpty()
    tmpDir.mkdirs()
    val imageId = randomHex(20)
    val tempFile = File(tmpDir, "$imageId.tmp")

    var remaining = contentLength
    var written = 0L
    val sniffBuf = ByteArray(16)
    var sniffLen = 0

    try {
      FileOutputStream(tempFile).use { dst ->
        val buf = ByteArray(32 * 1024)
        while (remaining > 0L) {
          val toRead = minOf(buf.size.toLong(), remaining).toInt()
          val n = input.read(buf, 0, toRead)
          if (n < 0) break
          if (sniffLen < sniffBuf.size) {
            val copyLen = minOf(n, sniffBuf.size - sniffLen)
            System.arraycopy(buf, 0, sniffBuf, sniffLen, copyLen)
            sniffLen += copyLen
          }
          written += n
          if (written > MAX_IMAGE_BYTES) {
            tempFile.delete()
            writeJson(output, 413, """{"error":"Image exceeds 8 MB limit"}""")
            return
          }
          dst.write(buf, 0, n)
          remaining -= n
        }
      }
    } catch (_: Exception) {
      tempFile.delete()
      writeJson(output, 500, """{"error":"Upload interrupted"}""")
      return
    }
    if (written <= 0L || remaining > 0L) {
      tempFile.delete()
      writeJson(output, 400, """{"error":"Incomplete upload"}""")
      return
    }

    val sniffedMime = sniffImageMime(sniffBuf, sniffLen)
    val normalizedMime = when {
      sniffedMime != null -> sniffedMime
      rawMime in ALLOWED_IMAGE_MIMES -> if (rawMime == "image/jpg") "image/jpeg" else rawMime
      else -> {
        tempFile.delete()
        writeJson(output, 415, """{"error":"Unsupported image type"}""")
        return
      }
    }
    val ext = ALLOWED_IMAGE_MIMES[normalizedMime] ?: "jpg"
    val finalFile = File(tmpDir, "$imageId.$ext")
    if (!tempFile.renameTo(finalFile)) {
      tempFile.copyTo(finalFile, overwrite = true)
      tempFile.delete()
    }

    imageRegistry[imageId] = finalFile to normalizedMime
    val msg = WorkspaceStreamMessage(
      id = randomHex(16),
      sender = "PC",
      imageId = imageId,
      imageMime = normalizedMime,
      imageFilePath = finalFile.absolutePath,
      imageSizeBytes = written
    )
    streamMessages.add(msg)
    publishMessages()
    val resp = JSONObject().put("id", msg.id).put("imageId", imageId).toString()
    writeJson(output, 200, resp)
  }

  private fun handleGetImage(output: BufferedOutputStream, imageId: String, isDownload: Boolean) {
    if (!SAFE_ID_REGEX.matches(imageId)) {
      writeJson(output, 400, """{"error":"Invalid image id"}""")
      return
    }
    val entry = imageRegistry[imageId] ?: run {
      writeJson(output, 404, """{"error":"Image not found"}""")
      return
    }
    val file = entry.first
    val mime = entry.second
    val canonicalBase = tmpDir.canonicalPath + File.separator
    if (!file.exists() || !file.canonicalPath.startsWith(canonicalBase)) {
      writeJson(output, 404, """{"error":"Image unavailable"}""")
      return
    }
    val ext = ALLOWED_IMAGE_MIMES[mime] ?: "jpg"
    val header = buildString {
      append("HTTP/1.1 200 OK\r\n")
      append("Content-Type: ").append(mime).append("\r\n")
      append("Content-Length: ").append(file.length()).append("\r\n")
      if (isDownload) {
        append("Content-Disposition: attachment; filename=\"veil_image_")
          .append(imageId)
          .append('.')
          .append(ext)
          .append("\"\r\n")
      }
      append("Cache-Control: no-store\r\n")
      append("X-Content-Type-Options: nosniff\r\n")
      append("Connection: close\r\n\r\n")
    }
    output.write(header.toByteArray(Charsets.US_ASCII))
    FileInputStream(file).use { src ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val n = src.read(buf)
        if (n < 0) break
        output.write(buf, 0, n)
      }
    }
    output.flush()
  }

  private fun isAuthorized(
    headers: Map<String, String>,
    queryParams: Map<String, String>,
    allowQueryToken: Boolean
  ): Boolean {
    val auth = headers["authorization"]
    if (auth != null && auth.startsWith("Bearer ", ignoreCase = true)) {
      val bearerToken = auth.substring(7).trim()
      if (bearerToken.isNotEmpty() && validTokens.contains(bearerToken)) return true
    }
    if (allowQueryToken) {
      val queryToken = queryParams["token"].orEmpty().trim()
      if (queryToken.isNotEmpty() && validTokens.contains(queryToken)) return true
    }
    return false
  }

  private fun parseQueryParams(queryString: String): Map<String, String> {
    if (queryString.isBlank()) return emptyMap()
    val result = HashMap<String, String>()
    queryString.split('&').forEach { pair ->
      if (pair.isEmpty()) return@forEach
      val eq = pair.indexOf('=')
      val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
      val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
      val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
      val value = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
      if (key.isNotEmpty()) result[key] = value
    }
    return result
  }

  private fun sniffImageMime(bytes: ByteArray, len: Int): String? {
    if (len >= 8 &&
      bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
      bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() &&
      bytes[4] == 0x0D.toByte() && bytes[5] == 0x0A.toByte() &&
      bytes[6] == 0x1A.toByte() && bytes[7] == 0x0A.toByte()
    ) return "image/png"

    if (len >= 3 &&
      bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
    ) return "image/jpeg"

    if (len >= 6 &&
      bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
      bytes[2] == 'F'.code.toByte() && bytes[3] == '8'.code.toByte() &&
      (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
      bytes[5] == 'a'.code.toByte()
    ) return "image/gif"

    if (len >= 12 &&
      bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
      bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
      bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
      bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
    ) return "image/webp"

    if (len >= 2 &&
      bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()
    ) return "image/bmp"

    return null
  }

  private fun readRawAsciiLine(input: InputStream): String? {
    val buf = ByteArrayOutputStream(128)
    while (true) {
      val b = input.read()
      if (b == -1) return if (buf.size() == 0) null else buf.toString("UTF-8")
      if (b == '\n'.code) break
      if (b != '\r'.code) buf.write(b)
      if (buf.size() > 8192) return null
    }
    return buf.toString("UTF-8")
  }

  private fun readExactBytes(input: InputStream, length: Int): ByteArray? {
    val data = ByteArray(length)
    var offset = 0
    while (offset < length) {
      val n = input.read(data, offset, length - offset)
      if (n < 0) return null
      offset += n
    }
    return data
  }

  private fun writeEmpty(output: BufferedOutputStream, status: Int) {
    val header = "HTTP/1.1 $status No Content\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
    output.write(header.toByteArray(Charsets.US_ASCII))
    output.flush()
  }

  private fun writeJson(output: BufferedOutputStream, status: Int, json: String) {
    writeBytes(output, status, "application/json; charset=utf-8", json.toByteArray(Charsets.UTF_8))
  }

  private fun writeBytes(output: BufferedOutputStream, status: Int, contentType: String, body: ByteArray) {
    val reason = when (status) {
      200 -> "OK"
      400 -> "Bad Request"
      401 -> "Unauthorized"
      404 -> "Not Found"
      413 -> "Payload Too Large"
      415 -> "Unsupported Media Type"
      else -> "Error"
    }
    val header = buildString {
      append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n")
      append("Content-Type: ").append(contentType).append("\r\n")
      append("Content-Length: ").append(body.size).append("\r\n")
      append("Cache-Control: no-store\r\n")
      append("X-Content-Type-Options: nosniff\r\n")
      append("Connection: close\r\n\r\n")
    }
    output.write(header.toByteArray(Charsets.US_ASCII))
    output.write(body)
    output.flush()
  }

  private fun bindAvailablePort(): ServerSocket? {
    for (port in 8080..8088) {
      try {
        return ServerSocket().apply {
          reuseAddress = true
          bind(InetSocketAddress(port))
        }
      } catch (_: Exception) {
        // Try next port
      }
    }
    return null
  }

  private fun generateFreshPassword(): String {
    val chars = CharArray(8) { PASSWORD_ALPHABET[rng.nextInt(PASSWORD_ALPHABET.length)] }
    return "${String(chars, 0, 4)}-${String(chars, 4, 4)}"
  }

  private fun normalizePassword(input: String): String {
    return input.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
  }

  private fun randomHex(byteLen: Int): String {
    val bytes = ByteArray(byteLen)
    rng.nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  private fun wipeTempDir() {
    runCatching {
      val dir = tmpDir
      if (dir.exists()) {
        dir.listFiles()?.forEach { it.delete() }
        dir.delete()
      }
    }
  }

  private fun detectLocalWifiIp(): String? {
    return runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
      var fallback: String? = null
      for (iface in interfaces) {
        if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
        val name = iface.name.lowercase(Locale.ROOT)
        for (addr in iface.inetAddresses.toList()) {
          if (addr is Inet4Address && !addr.isLoopbackAddress) {
            val host = addr.hostAddress ?: continue
            if (name.startsWith("wlan") || name.startsWith("ap")) return host
            if (addr.isSiteLocalAddress && fallback == null) fallback = host
          }
        }
      }
      fallback
    }.getOrNull()
  }
}
