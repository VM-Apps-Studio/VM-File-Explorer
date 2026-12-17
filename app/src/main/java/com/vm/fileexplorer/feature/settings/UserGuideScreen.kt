package com.vm.fileexplorer.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.BuildConfig
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes

private data class GuideSection(
    val id: String,
    val titleRes: Int,
    val bodyRes: Int,
    val icon: ImageVector,
    val tint: Color,
    val badgeRes: Int? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserGuideScreen(
    onBack: () -> Unit
) {
    val colors = LocalVmColors.current
    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>("gestures") }

    val sections = remember {
        listOf(
            GuideSection(
                id = "gestures",
                titleRes = R.string.guide_gestures_title,
                bodyRes = R.string.guide_gestures_body,
                icon = Icons.Outlined.TouchApp,
                tint = Color(0xFF1976D2),
                badgeRes = R.string.guide_badge_tips
            ),
            GuideSection(
                id = "tabs_groups",
                titleRes = R.string.guide_tabs_groups_title,
                bodyRes = R.string.guide_tabs_groups_body,
                icon = Icons.Outlined.Tab,
                tint = Color(0xFF00838F)
            ),
            GuideSection(
                id = "search",
                titleRes = R.string.guide_search_title,
                bodyRes = R.string.guide_search_body,
                icon = Icons.Outlined.Search,
                tint = Color(0xFF3949AB)
            ),
            GuideSection(
                id = "vault",
                titleRes = R.string.guide_vault_title,
                bodyRes = R.string.guide_vault_body,
                icon = Icons.Outlined.Lock,
                tint = Color(0xFF5E35B1)
            ),
            GuideSection(
                id = "trash",
                titleRes = R.string.guide_trash_title,
                bodyRes = R.string.guide_trash_body,
                icon = Icons.Outlined.DeleteOutline,
                tint = Color(0xFFD32F2F)
            ),
            GuideSection(
                id = "archives",
                titleRes = R.string.guide_archives_title,
                bodyRes = R.string.guide_archives_body,
                icon = Icons.Outlined.FolderZip,
                tint = Color(0xFFE09100)
            ),
            GuideSection(
                id = "rename_hash",
                titleRes = R.string.guide_rename_hash_title,
                bodyRes = R.string.guide_rename_hash_body,
                icon = Icons.Outlined.DriveFileRenameOutline,
                tint = Color(0xFF2E7D32)
            ),
            GuideSection(
                id = "network",
                titleRes = R.string.guide_network_title,
                bodyRes = R.string.guide_network_body,
                icon = Icons.Outlined.Cloud,
                tint = Color(0xFF0277BD)
            ),
            GuideSection(
                id = "tools",
                titleRes = R.string.guide_tools_title,
                bodyRes = R.string.guide_tools_body,
                icon = Icons.Outlined.Build,
                tint = Color(0xFFF4511E)
            ),
            GuideSection(
                id = "appearance",
                titleRes = R.string.guide_appearance_title,
                bodyRes = R.string.guide_appearance_body,
                icon = Icons.Outlined.Palette,
                tint = Color(0xFFD81B60)
            )
        )
    }

    val resolvedSections = sections.map { sec ->
        Triple(sec, stringResource(sec.titleRes), stringResource(sec.bodyRes))
    }
    val filtered = remember(searchQuery, resolvedSections) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) resolvedSections
        else resolvedSections.filter { (_, title, body) ->
            title.lowercase().contains(q) || body.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.guide_title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.guide_subtitle_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            VmSoftTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(R.string.guide_search_hint),
                leadingIcon = Icons.Outlined.Search,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2)
            )

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.guide_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = VmDimens.space3,
                        end = VmDimens.space3,
                        top = VmDimens.space1,
                        bottom = VmDimens.space6
                    ),
                    verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    itemsIndexed(filtered, key = { _, item -> item.first.id }) { _, (sec, title, body) ->
                        val isExpanded = expandedId == sec.id || searchQuery.isNotBlank()
                        Surface(
                            shape = VmShapes.medium,
                            color = colors.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedId = if (expandedId == sec.id) null else sec.id
                                        }
                                        .padding(VmDimens.cardPadding),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(sec.tint.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = sec.icon,
                                            contentDescription = null,
                                            tint = sec.tint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(VmDimens.space3))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (sec.badgeRes != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(colors.primary.copy(alpha = 0.14f))
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = stringResource(sec.badgeRes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = VmDimens.cardPadding,
                                                end = VmDimens.cardPadding,
                                                bottom = VmDimens.cardPadding
                                            )
                                    ) {
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(VmDimens.space2))
                        Text(
                            text = stringResource(R.string.guide_footer_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = VmDimens.space2)
                        )
                    }
                }
            }
        }
    }
}
