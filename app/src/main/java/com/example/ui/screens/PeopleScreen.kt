package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.links
import com.example.ui.components.ProfileAvatar
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.example.data.PeopleFilter
import com.example.data.computeGroupNet
import com.example.data.computePersonStats
import com.example.data.formatInr
import androidx.compose.animation.animateContentSize
import com.example.ui.components.HisabCard
import com.example.ui.components.PersonAvatar
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VerifiedTick
import com.example.ui.components.pressClickable
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabUiState
import kotlin.math.abs

@Composable
fun PeopleScreen(
    state: HisabUiState,
    onSelectFilter: (PeopleFilter) -> Unit,
    onNewPerson: () -> Unit,
    onNewGroup: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    cloudUnreadCount: Int = 0,
    onOpenCloudSocial: (() -> Unit)? = null,
    onScanToAdd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    val hide = state.prefs.hideAmounts

    val filteredPeople = state.people
        .map { it to computePersonStats(it.id, state.debts) }
        .filter { (_, stats) ->
            when (state.peopleFilter) {
                PeopleFilter.ALL -> true
                PeopleFilter.GET -> stats.confirmed > 0 || stats.pending > 0
                PeopleFilter.OWE -> stats.confirmed < 0 || stats.pending < 0
                PeopleFilter.GROUPS -> false
            }
        }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentPadding = PaddingValues(start = dimensionResource(R.dimen.screen_gutter), end = dimensionResource(R.dimen.screen_gutter), top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "People",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.text
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenCloudSocial != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.card2,
                            border = BorderStroke(1.dp, if (cloudUnreadCount > 0) colors.blue else colors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("btn_cloud_social")
                                .clickable(onClick = onOpenCloudSocial)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cloudUnreadCount > 0) "Inbox ($cloudUnreadCount)" else "Cloud",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (cloudUnreadCount > 0) colors.blue else colors.text
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onScanToAdd,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.card2)
                            .border(1.dp, colors.border, CircleShape)
                            .testTag("btn_scan_qr_people")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = stringResource(R.string.people_scan_qr),
                            tint = colors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.primaryButtonBg,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("btn_new_person")
                        .clickable(onClick = onNewPerson)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Person",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryButtonFg
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.card2,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("btn_new_group")
                        .clickable(onClick = onNewGroup)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Group",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.text
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeopleFilter.entries.forEach { filter ->
                    val active = state.peopleFilter == filter
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) colors.primaryButtonBg else colors.card,
                        border = BorderStroke(1.dp, if (active) Color.Transparent else colors.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("pfilter_${filter.name.lowercase()}")
                            .clickable { onSelectFilter(filter) }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) colors.primaryButtonFg else colors.textMuted
                            )
                        }
                    }
                }
            }
        }

        // People List Card (hidden when viewing Groups filter)
        if (state.peopleFilter != PeopleFilter.GROUPS) {
        item {
            StaggeredEntrance(index = 0) {
                HisabCard(
                    padding = 14.dp,
                    modifier = Modifier.animateContentSize()
                ) {
                if (filteredPeople.isEmpty()) {
                    Text(
                        text = "No people in this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp)
                    )
                } else {
                    filteredPeople.forEachIndexed { idx, (person, stats) ->
                        val amtColor = when {
                            stats.confirmed > 0 -> colors.green
                            stats.confirmed < 0 -> colors.red
                            else -> colors.textMuted
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("people_row_${person.id}")
                                .clickable { onOpenPerson(person.id) }
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PersonAvatar(
                                    person = person,
                                    size = 42.dp,
                                    showVerifiedBadge = person.verified
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = person.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.text
                                        )
                                        if (person.verified) VerifiedTick()
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (person.verified) stringResource(R.string.people_verified_profile) else stringResource(R.string.people_private_avatar_hint),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatInr(abs(stats.confirmed), hide),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = amtColor
                                )
                                if (stats.pending != 0.0) {
                                    Text(
                                        text = if (hide) {
                                            stringResource(R.string.people_pending_hidden)
                                        } else {
                                            "${formatInr(stats.pending, showSign = true)} ${stringResource(R.string.people_pending_hidden)}"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textPending
                                    )
                                } else {
                                    Text(
                                        text = when {
                                            stats.confirmed > 0 -> stringResource(R.string.people_owes_you)
                                            stats.confirmed < 0 -> stringResource(R.string.people_you_owe)
                                            else -> stringResource(R.string.people_settled)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                        }
                        if (idx < filteredPeople.lastIndex) {
                            HorizontalDivider(color = colors.border, thickness = 1.dp)
                        }
                    }
                }
            }
            }
        }
        }

        // Split Bill Groups section (shown on All and Groups filters)
        if (state.peopleFilter == PeopleFilter.ALL || state.peopleFilter == PeopleFilter.GROUPS) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Split bill groups",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                color = colors.text
            )
        }

        if (state.groups.isEmpty()) {
            item {
                HisabCard(padding = 16.dp) {
                    Text(
                        text = "No groups yet. Tap \"+ Group\" to split a bill.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            items(state.groups, key = { it.id }) { group ->
                val net = computeGroupNet(group, state.groupItems)
                val inactive = group.inactiveMembersCsv.split("||").toSet()
                val members = group.members.filterNot { it in inactive }
                val links = group.links()
                val label = when {
                    net.total > 0.01 -> "You get back"
                    net.total < -0.01 -> "You owe"
                    else -> "All square"
                }
                val col = when {
                    net.total > 0.01 -> colors.green
                    net.total < -0.01 -> colors.red
                    else -> colors.textMuted
                }

                StaggeredEntrance(index = 1) {
                    HisabCard(
                        onClick = { onOpenGroup(group.id) },
                        padding = 15.dp,
                        cornerRadius = 22.dp,
                        modifier = Modifier.testTag("group_card_${group.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = group.icon.ifBlank { "☕" }, fontSize = 26.sp)
                                Column {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.text
                                    )
                                    Text(
                                        text = "${group.type} · ${members.size} members",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                    Row(
                                        modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {
                                            contentDescription = members.joinToString(", ")
                                        },
                                        horizontalArrangement = Arrangement.spacedBy((-7).dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        members.take(3).forEach { member ->
                                            val person = state.people.firstOrNull { it.id == links[member] }
                                            if (person != null) PersonAvatar(person, size = 28.dp)
                                            else ProfileAvatar(name = member, size = 28.dp)
                                        }
                                        if (members.size > 3) {
                                            Box(Modifier.size(28.dp).background(colors.card3, CircleShape),
                                                contentAlignment = Alignment.Center) {
                                                Text("+${members.size - 3}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatInr(abs(net.total), hide = false),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = col
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
