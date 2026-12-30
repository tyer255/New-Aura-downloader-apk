package com.auradownloader.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface UpdatesPageStatus {
    data object Idle : UpdatesPageStatus
    data object Checking : UpdatesPageStatus
    data class UpToDate(val info: ReleaseInfo, val installedBuildNumber: Int?) : UpdatesPageStatus
    data class UpdateAvailable(
        val info: ReleaseInfo,
        val installedBuildNumber: Int?,
        val dialogError: String? = null
    ) : UpdatesPageStatus
    data object NoRelease : UpdatesPageStatus
    data object Error : UpdatesPageStatus
}

@Composable
fun AppUpdatesScreen(
    isDarkMode: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installedCiTag = remember { getInstalledCiBuildTag() }
    val repo = remember { BuildConfig.GITHUB_REPO.trim() }

    var status by remember { mutableStateOf<UpdatesPageStatus>(UpdatesPageStatus.Idle) }
    var isRefreshing by remember { mutableStateOf(false) }
    var lastCheckedLabel by remember { mutableStateOf<String?>(null) }

    val noBrowserError = stringResource(R.string.update_error_no_browser)
    val checkFailedError = stringResource(R.string.update_error_check_failed)

    fun refreshUpdates(fromDialog: Boolean = false) {
        if (isRefreshing) return
        isRefreshing = true
        if (!fromDialog) {
            status = UpdatesPageStatus.Checking
        }

        scope.launch {
            val evaluation = evaluateGitHubUpdate(context)
            isRefreshing = false
            lastCheckedLabel = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

            status = when (evaluation) {
                is UpdateEvaluation.UpToDate -> {
                    UpdatesPageStatus.UpToDate(
                        info = evaluation.info,
                        installedBuildNumber = evaluation.installedBuildNumber
                    )
                }

                is UpdateEvaluation.UpdateAvailable -> {
                    UpdatesPageStatus.UpdateAvailable(
                        info = evaluation.info,
                        installedBuildNumber = evaluation.installedBuildNumber
                    )
                }

                UpdateEvaluation.NoRelease,
                UpdateEvaluation.NotConfigured -> UpdatesPageStatus.NoRelease

                is UpdateEvaluation.Error -> {
                    val existing = status
                    if (fromDialog && existing is UpdatesPageStatus.UpdateAvailable) {
                        existing.copy(dialogError = checkFailedError)
                    } else {
                        UpdatesPageStatus.Error
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshUpdates()
    }

    val textColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subTextColor = if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF475569)
    val glassBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.88f)
    val glassBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)
    val pillBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)
    val primaryBg = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val primaryContent = if (isDarkMode) Color(0xFF0F172A) else Color.White
    val successAccent = if (isDarkMode) Color(0xFF34D399) else Color(0xFF059669)
    val successBg = successAccent.copy(alpha = if (isDarkMode) 0.14f else 0.12f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("updates_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.updates_back_description),
                        tint = textColor
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_updates_title),
                    color = textColor,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Hero status card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = glassBg),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedContent(
                        targetState = status,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.88f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.88f))
                        },
                        label = "updates_status_icon"
                    ) { current ->
                        val badgeColor = when (current) {
                            is UpdatesPageStatus.UpToDate -> successBg
                            else -> pillBg
                        }
                        val iconTint = when (current) {
                            is UpdatesPageStatus.UpToDate -> successAccent
                            else -> textColor
                        }
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                                .border(1.dp, glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            when (current) {
                                UpdatesPageStatus.Checking -> CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 2.5.dp,
                                    color = textColor
                                )

                                is UpdatesPageStatus.UpToDate -> Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.updates_page_latest_title),
                                    tint = iconTint,
                                    modifier = Modifier.size(34.dp)
                                )

                                UpdatesPageStatus.Error,
                                UpdatesPageStatus.NoRelease -> Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(32.dp)
                                )

                                UpdatesPageStatus.Idle,
                                is UpdatesPageStatus.UpdateAvailable -> Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = stringResource(R.string.update_icon_description),
                                    tint = iconTint,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val titleText = when (val s = status) {
                        UpdatesPageStatus.Idle -> stringResource(R.string.updates_page_idle_title)
                        UpdatesPageStatus.Checking -> stringResource(R.string.updates_page_checking_title)
                        is UpdatesPageStatus.UpToDate -> stringResource(R.string.updates_page_latest_title)
                        is UpdatesPageStatus.UpdateAvailable -> stringResource(R.string.updates_page_available_title)
                        UpdatesPageStatus.NoRelease -> stringResource(R.string.updates_page_no_release_title)
                        UpdatesPageStatus.Error -> stringResource(R.string.updates_page_error_title)
                    }

                    val bodyText = when (val s = status) {
                        UpdatesPageStatus.Idle -> stringResource(R.string.updates_page_idle_message)
                        UpdatesPageStatus.Checking -> stringResource(R.string.updates_page_checking_message)
                        is UpdatesPageStatus.UpToDate -> stringResource(R.string.updates_page_latest_message)
                        is UpdatesPageStatus.UpdateAvailable -> stringResource(
                            R.string.updates_page_available_message,
                            s.info.tag.runNumber
                        )
                        UpdatesPageStatus.NoRelease -> stringResource(R.string.updates_page_no_release_message)
                        UpdatesPageStatus.Error -> stringResource(R.string.updates_page_error_message)
                    }

                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = if (status is UpdatesPageStatus.UpToDate) successAccent else textColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("updates_status_title")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = subTextColor,
                        textAlign = TextAlign.Center
                    )

                    val latestInfo = when (val s = status) {
                        is UpdatesPageStatus.UpToDate -> s.info
                        is UpdatesPageStatus.UpdateAvailable -> s.info
                        else -> null
                    }

                    if (latestInfo != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(100.dp), color = pillBg) {
                                Text(
                                    text = stringResource(R.string.update_build_single, latestInfo.tag.runNumber),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = textColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            latestInfo.assetSizeLabel?.let { size ->
                                Surface(shape = RoundedCornerShape(100.dp), color = pillBg) {
                                    Text(
                                        text = size,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = subTextColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = { refreshUpdates() },
                        enabled = !isRefreshing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("settings_check_updates_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryBg,
                            contentColor = primaryContent,
                            disabledContainerColor = primaryBg.copy(alpha = 0.65f),
                            disabledContentColor = primaryContent.copy(alpha = 0.8f)
                        )
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = primaryContent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.updates_checking_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.updates_refresh_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Build details card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = glassBg),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    UpdateInfoRow(
                        label = stringResource(R.string.updates_info_version),
                        value = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        textColor = textColor,
                        subTextColor = subTextColor
                    )
                    HorizontalDivider(color = glassBorder)
                    UpdateInfoRow(
                        label = stringResource(R.string.updates_info_installed_build),
                        value = installedCiTag?.let { "Build #${it.runNumber}" }
                            ?: stringResource(R.string.updates_build_preview),
                        textColor = textColor,
                        subTextColor = subTextColor
                    )
                    val latestRelease = when (val s = status) {
                        is UpdatesPageStatus.UpToDate -> s.info
                        is UpdatesPageStatus.UpdateAvailable -> s.info
                        else -> null
                    }
                    if (latestRelease != null) {
                        HorizontalDivider(color = glassBorder)
                        UpdateInfoRow(
                            label = stringResource(R.string.updates_info_latest_build),
                            value = "Build #${latestRelease.tag.runNumber}",
                            textColor = textColor,
                            subTextColor = subTextColor
                        )
                    }
                    HorizontalDivider(color = glassBorder)
                    UpdateInfoRow(
                        label = stringResource(R.string.updates_info_source),
                        value = repo.ifEmpty { "GitHub Releases" },
                        textColor = textColor,
                        subTextColor = subTextColor
                    )
                    lastCheckedLabel?.let { checkedTime ->
                        HorizontalDivider(color = glassBorder)
                        UpdateInfoRow(
                            label = stringResource(R.string.updates_info_last_checked),
                            value = checkedTime,
                            textColor = textColor,
                            subTextColor = subTextColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }

    val available = status as? UpdatesPageStatus.UpdateAvailable
    if (available != null) {
        MandatoryUpdateDialog(
            info = available.info,
            installedBuildNumber = available.installedBuildNumber,
            isRefreshing = isRefreshing,
            errorMessage = available.dialogError,
            isDarkMode = isDarkMode,
            onUpdateNow = {
                if (!launchUpdateBrowser(context, available.info.downloadUrl)) {
                    status = available.copy(dialogError = noBrowserError)
                }
            },
            onCheckAgain = {
                refreshUpdates(fromDialog = true)
            }
        )
    }
}

@Composable
private fun UpdateInfoRow(
    label: String,
    value: String,
    textColor: Color,
    subTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = subTextColor
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = textColor,
            textAlign = TextAlign.End
        )
    }
}
