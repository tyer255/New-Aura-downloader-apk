package com.auradownloader.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val TAG = "UpdateChecker"
private const val PREFS_NAME = "aura_update_prefs"
private const val KEY_BASELINE_TAG = "baseline_release_tag"
private const val IDLE_RESUME_COOLDOWN_MS = 5 * 60 * 1000L
private const val REQUIRED_RESUME_COOLDOWN_MS = 15 * 1000L
private const val CONNECT_TIMEOUT_MS = 7000
private const val READ_TIMEOUT_MS = 7000

private val DEBUG_BUILD_TAG_REGEX = Regex(
    """^debug-apk-build-(\d+)(?:-(\d+))?$""",
    RegexOption.IGNORE_CASE
)
private val NUMERIC_GROUP_REGEX = Regex("""\d+""")

data class BuildTag(
    val rawTag: String,
    val runNumber: Int,
    val runAttempt: Int = 1
) : Comparable<BuildTag> {
    override fun compareTo(other: BuildTag): Int {
        val runCmp = runNumber.compareTo(other.runNumber)
        if (runCmp != 0) return runCmp
        return runAttempt.compareTo(other.runAttempt)
    }
}

data class ReleaseInfo(
    val tag: BuildTag,
    val title: String,
    val notesSummary: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val assetSizeLabel: String?
)

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpdateRequired(
        val info: ReleaseInfo,
        val installedBuildNumber: Int?,
        val isRefreshing: Boolean = false,
        val errorMessage: String? = null
    ) : UpdateUiState
}

private sealed interface FetchReleaseResult {
    data class Success(val release: ReleaseInfo) : FetchReleaseResult
    data object NotFound : FetchReleaseResult
    data class Failure(val reason: String) : FetchReleaseResult
}

internal fun parseBuildTag(rawTag: String): BuildTag? {
    val trimmed = rawTag.trim()
    if (trimmed.isEmpty()) return null

    DEBUG_BUILD_TAG_REGEX.matchEntire(trimmed)?.let { match ->
        val runNumber = match.groupValues[1].toIntOrNull() ?: return null
        val runAttempt = match.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
        return BuildTag(rawTag = trimmed, runNumber = runNumber, runAttempt = runAttempt)
    }

    val numbers = NUMERIC_GROUP_REGEX.findAll(trimmed).mapNotNull { it.value.toIntOrNull() }.toList()
    if (numbers.isEmpty()) return null
    val runNumber = numbers[0]
    val runAttempt = numbers.getOrNull(1)?.coerceAtLeast(1) ?: 1
    return BuildTag(rawTag = trimmed, runNumber = runNumber, runAttempt = runAttempt)
}

internal fun parseGitHubRelease(json: JSONObject): ReleaseInfo? {
    if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
        return null
    }
    val rawTag = json.optString("tag_name", "").trim()
    val parsedTag = parseBuildTag(rawTag) ?: return null
    val htmlUrl = json.optString("html_url", "").trim()
    val title = json.optString("name", "").trim().ifEmpty { "Build #${parsedTag.runNumber}" }
    val notesSummary = cleanReleaseNotes(json.optString("body", ""))

    var apkUrl: String? = null
    var apkSizeLabel: String? = null
    val assets = json.optJSONArray("assets")
    if (assets != null) {
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "").trim()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                apkUrl = url
                apkSizeLabel = formatFileSize(asset.optLong("size", 0L))
                break
            }
        }
    }

    val finalDownloadUrl = apkUrl ?: htmlUrl
    if (finalDownloadUrl.isEmpty()) return null

    return ReleaseInfo(
        tag = parsedTag,
        title = title,
        notesSummary = notesSummary,
        downloadUrl = finalDownloadUrl,
        htmlUrl = htmlUrl,
        assetSizeLabel = apkSizeLabel
    )
}

private fun formatFileSize(bytes: Long): String? {
    if (bytes <= 0L) return null
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

private fun cleanReleaseNotes(body: String): String {
    if (body.isBlank()) return ""
    val cleanedLines = body.lines()
        .map { line ->
            line.trim()
                .removePrefix("###").removePrefix("##").removePrefix("#")
                .removePrefix(">")
                .replace("**", "")
                .replace("`", "")
                .trim()
        }
        .filter { it.isNotEmpty() }
        .take(6)

    val joined = cleanedLines.joinToString("\n")
    return if (joined.length > 320) joined.take(317).trimEnd() + "..." else joined
}

private suspend fun fetchLatestRelease(repo: String): FetchReleaseResult = withContext(Dispatchers.IO) {
    val endpoint = "https://api.github.com/repos/$repo/releases/latest"
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "AuraDownloader-Android")
        }

        val code = connection.responseCode
        when (code) {
            HttpURLConnection.HTTP_OK -> {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val info = parseGitHubRelease(json)
                if (info != null) {
                    FetchReleaseResult.Success(info)
                } else {
                    FetchReleaseResult.NotFound
                }
            }
            HttpURLConnection.HTTP_NOT_FOUND -> FetchReleaseResult.NotFound
            else -> {
                Log.w(TAG, "GitHub releases API returned HTTP $code for $repo")
                FetchReleaseResult.Failure("HTTP $code")
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to check GitHub releases for $repo", e)
        FetchReleaseResult.Failure(e.message ?: "Network error")
    } finally {
        connection?.disconnect()
    }
}

internal fun getInstalledCiBuildTag(): BuildTag? {
    val buildNum = BuildConfig.GITHUB_BUILD_NUMBER
    if (buildNum <= 0) return null
    val attempt = BuildConfig.GITHUB_BUILD_ATTEMPT.coerceAtLeast(1)
    return BuildTag(
        rawTag = "debug-apk-build-$buildNum-$attempt",
        runNumber = buildNum,
        runAttempt = attempt
    )
}

internal sealed interface UpdateEvaluation {
    data class UpToDate(val info: ReleaseInfo, val installedBuildNumber: Int?) : UpdateEvaluation
    data class UpdateAvailable(val info: ReleaseInfo, val installedBuildNumber: Int?) : UpdateEvaluation
    data object NoRelease : UpdateEvaluation
    data object NotConfigured : UpdateEvaluation
    data class Error(val reason: String) : UpdateEvaluation
}

internal suspend fun evaluateGitHubUpdate(context: Context): UpdateEvaluation {
    val repo = BuildConfig.GITHUB_REPO.trim()
    if (repo.isEmpty()) return UpdateEvaluation.NotConfigured

    val installedCiTag = getInstalledCiBuildTag()
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    return when (val result = fetchLatestRelease(repo)) {
        is FetchReleaseResult.Success -> {
            val latest = result.release
            val referenceTag = installedCiTag ?: run {
                val saved = prefs.getString(KEY_BASELINE_TAG, null)
                val parsedSaved = saved?.let { parseBuildTag(it) }
                if (parsedSaved == null) {
                    // First check on a non-CI preview build: store baseline to avoid false lockout
                    prefs.edit().putString(KEY_BASELINE_TAG, latest.tag.rawTag).apply()
                    Log.d(TAG, "Stored baseline tag for non-CI build: ${latest.tag.rawTag}")
                    return UpdateEvaluation.UpToDate(info = latest, installedBuildNumber = null)
                }
                parsedSaved
            }

            Log.d(TAG, "Remote tag: ${latest.tag}, Installed/baseline tag: $referenceTag")
            val installedNumber = installedCiTag?.runNumber ?: referenceTag.runNumber
            if (latest.tag > referenceTag) {
                UpdateEvaluation.UpdateAvailable(
                    info = latest,
                    installedBuildNumber = installedNumber
                )
            } else {
                UpdateEvaluation.UpToDate(
                    info = latest,
                    installedBuildNumber = installedCiTag?.runNumber
                )
            }
        }
        FetchReleaseResult.NotFound -> UpdateEvaluation.NoRelease
        is FetchReleaseResult.Failure -> UpdateEvaluation.Error(result.reason)
    }
}

internal fun launchUpdateBrowser(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (e: Exception) {
        Log.w(TAG, "Failed to open update URL: $url", e)
        false
    }
}

@Composable
fun UpdateChecker(context: Context, isDarkMode: Boolean) {
    val repo = remember { BuildConfig.GITHUB_REPO.trim() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var uiState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var lastCheckMs by remember { mutableLongStateOf(0L) }
    var isCheckInFlight by remember { mutableStateOf(false) }

    val noBrowserError = stringResource(R.string.update_error_no_browser)
    val checkFailedError = stringResource(R.string.update_error_check_failed)

    fun runCheck(isManualRetry: Boolean) {
        if (repo.isEmpty() || isCheckInFlight) return
        isCheckInFlight = true
        lastCheckMs = System.currentTimeMillis()

        val currentState = uiState
        if (currentState is UpdateUiState.UpdateRequired) {
            uiState = currentState.copy(isRefreshing = isManualRetry, errorMessage = null)
        } else {
            uiState = UpdateUiState.Checking
        }

        scope.launch {
            val evaluation = evaluateGitHubUpdate(context)
            isCheckInFlight = false

            when (evaluation) {
                is UpdateEvaluation.UpdateAvailable -> {
                    uiState = UpdateUiState.UpdateRequired(
                        info = evaluation.info,
                        installedBuildNumber = evaluation.installedBuildNumber
                    )
                }

                is UpdateEvaluation.UpToDate,
                UpdateEvaluation.NoRelease,
                UpdateEvaluation.NotConfigured -> {
                    uiState = UpdateUiState.Idle
                }

                is UpdateEvaluation.Error -> {
                    val existing = uiState
                    uiState = if (existing is UpdateUiState.UpdateRequired) {
                        existing.copy(
                            isRefreshing = false,
                            errorMessage = if (isManualRetry) checkFailedError else existing.errorMessage
                        )
                    } else {
                        UpdateUiState.Idle
                    }
                }
            }
        }
    }

    LaunchedEffect(repo) {
        if (repo.isNotEmpty()) {
            runCheck(isManualRetry = false)
        } else {
            Log.d(TAG, "GITHUB_REPO is not configured in BuildConfig; skipping update check.")
        }
    }

    DisposableEffect(lifecycleOwner, repo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && repo.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val cooldown = if (uiState is UpdateUiState.UpdateRequired) {
                    REQUIRED_RESUME_COOLDOWN_MS
                } else {
                    IDLE_RESUME_COOLDOWN_MS
                }
                if (now - lastCheckMs >= cooldown) {
                    runCheck(isManualRetry = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requiredState = uiState as? UpdateUiState.UpdateRequired ?: return

    MandatoryUpdateDialog(
        info = requiredState.info,
        installedBuildNumber = requiredState.installedBuildNumber,
        isRefreshing = requiredState.isRefreshing,
        errorMessage = requiredState.errorMessage,
        isDarkMode = isDarkMode,
        onUpdateNow = {
            if (!launchUpdateBrowser(context, requiredState.info.downloadUrl)) {
                uiState = requiredState.copy(errorMessage = noBrowserError)
            }
        },
        onCheckAgain = {
            runCheck(isManualRetry = true)
        }
    )
}

@Composable
internal fun MandatoryUpdateDialog(
    info: ReleaseInfo,
    installedBuildNumber: Int?,
    isRefreshing: Boolean,
    errorMessage: String?,
    isDarkMode: Boolean,
    onUpdateNow: () -> Unit,
    onCheckAgain: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "update_dialog_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "update_dialog_alpha"
    )

    val surfaceColor = if (isDarkMode) Color(0xFF141416) else Color(0xFFFFFFFF)
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.10f)
    val titleColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val bodyColor = if (isDarkMode) Color(0xFFA1A1AA) else Color(0xFF475569)
    val pillBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)
    val pillText = if (isDarkMode) Color(0xFFE4E4E7) else Color(0xFF1E293B)
    val iconBadgeBg = if (isDarkMode) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    val primaryBg = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val primaryContent = if (isDarkMode) Color(0xFF0F172A) else Color.White
    val notesBg = if (isDarkMode) Color.White.copy(alpha = 0.04f) else Color(0xFFF8FAFC)
    val errorColor = if (isDarkMode) Color(0xFFFCA5A5) else Color(0xFFDC2626)

    Dialog(
        onDismissRequest = { /* Mandatory update cannot be dismissed */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 400.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .testTag("mandatory_update_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = surfaceColor,
            tonalElevation = 0.dp,
            shadowElevation = 24.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(iconBadgeBg)
                        .border(1.dp, borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = stringResource(R.string.update_icon_description),
                        tint = titleColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.update_required_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.update_required_message),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = bodyColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val buildLabel = if (
                        installedBuildNumber != null &&
                        installedBuildNumber > 0 &&
                        installedBuildNumber != info.tag.runNumber
                    ) {
                        stringResource(
                            R.string.update_build_transition,
                            installedBuildNumber,
                            info.tag.runNumber
                        )
                    } else {
                        stringResource(R.string.update_build_single, info.tag.runNumber)
                    }

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = pillBg
                    ) {
                        Text(
                            text = buildLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = pillText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    info.assetSizeLabel?.let { sizeLabel ->
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = pillBg
                        ) {
                            Text(
                                text = sizeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = bodyColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (info.notesSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 128.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = notesBg,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_whats_new_label),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = titleColor.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = info.notesSummary,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = bodyColor
                            )
                        }
                    }
                }

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = errorColor,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onUpdateNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("update_now_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryBg,
                        contentColor = primaryContent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.update_now_button),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = onCheckAgain,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("update_check_again_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = bodyColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.update_check_again_button),
                        style = MaterialTheme.typography.labelLarge,
                        color = bodyColor
                    )
                }
            }
        }
    }
}
