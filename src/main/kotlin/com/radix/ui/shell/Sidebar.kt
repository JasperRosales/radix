package com.radix.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.radix.domain.model.Permission
import com.radix.ui.components.Avatar
import com.radix.ui.components.CountBadge
import com.radix.ui.components.IconAction
import com.radix.ui.components.LogoMark
import com.radix.ui.components.guillocheWaves
import com.radix.ui.core.AppState
import com.radix.ui.core.Route
import com.radix.ui.core.Section
import com.radix.ui.theme.Fonts
import com.radix.ui.theme.Motion
import com.radix.ui.theme.P
import com.radix.ui.theme.Type

/** A place in the rail, shown only to people whose role grants [needs] (null: everyone). */
private data class NavItem(val section: Section, val label: String, val icon: ImageVector, val route: Route, val needs: Permission?)

private val applicantNav = listOf(
    NavItem(Section.HOME, "Home", Icons.Rounded.SpaceDashboard, Route.Home, null),
    NavItem(Section.DIRECTORY, "Services", Icons.Rounded.AccountBalance, Route.Directory, null),
    NavItem(Section.FOLDERS, "My folders", Icons.Rounded.Folder, Route.Folders, null),
    NavItem(Section.NOTIFICATIONS, "Notifications", Icons.Rounded.Notifications, Route.Notifications, null),
    NavItem(Section.ACCOUNT, "Account", Icons.Rounded.ManageAccounts, Route.Account, null),
)

private val staffNav = listOf(
    NavItem(Section.DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, Route.Dashboard, Permission.VIEW_REPORTS),
    NavItem(Section.SERVICES, "Services", Icons.Rounded.AccountBalance, Route.Services, Permission.MANAGE_SERVICES),
    NavItem(Section.REQUIREMENTS, "Requirements", Icons.Rounded.AccountTree, Route.Requirements(), Permission.MANAGE_REQUIREMENTS),
    NavItem(Section.VERIFICATION, "Verification", Icons.AutoMirrored.Rounded.FactCheck, Route.Verification, Permission.VERIFY_SOURCES),
    NavItem(Section.USERS, "Users", Icons.Rounded.Group, Route.Users, Permission.MANAGE_USERS),
    NavItem(Section.ACTIVITY, "Activity log", Icons.Rounded.History, Route.Activity, Permission.VIEW_ACTIVITY),
    NavItem(Section.REPORTS, "Reports", Icons.Rounded.Assessment, Route.Reports, Permission.VIEW_REPORTS),
    NavItem(Section.NOTIFICATIONS, "Notifications", Icons.Rounded.Notifications, Route.Notifications, Permission.VERIFY_SOURCES),
    NavItem(Section.ACCOUNT, "Account", Icons.Rounded.ManageAccounts, Route.Account, null),
)

private val ITEM_H = 44.dp
private val ITEM_GAP = 4.dp

/** The navy rail: the app's mark, where you can go, and who is signed in. */
@Composable
fun Sidebar(app: AppState, modifier: Modifier = Modifier) {
    val user = app.user ?: return
    val items = (if (user.isStaff) staffNav else applicantNav).filter { it.needs == null || user.can(it.needs) }
    val index = items.indexOfFirst { it.section == app.nav.current.section }.coerceAtLeast(0)
    val indicator by animateDpAsState((ITEM_H + ITEM_GAP) * index, Motion.settle())
    Column(
        modifier.width(244.dp).background(P.rail).guillocheWaves(Color.White.copy(alpha = 0.035f), lines = 18, spacing = 5f, top = 600f)
            .padding(horizontal = 14.dp, vertical = 20.dp),
    ) {
        Row(Modifier.padding(start = 6.dp, bottom = 28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LogoMark(34)
            Column {
                Text("Radix", style = Type.Title.copy(fontFamily = Fonts.Serif), color = P.railInk)
                Text(user.role.label, style = Type.Tiny, color = P.railMuted)
            }
        }
        Box {
            Box(
                Modifier.offset(y = indicator).fillMaxWidth().height(ITEM_H)
                    .clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.09f)),
            ) { Box(Modifier.padding(vertical = 12.dp).width(3.dp).height(20.dp).clip(RoundedCornerShape(2.dp)).background(P.kraft)) }
            Column(verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
                items.forEachIndexed { i, item ->
                    NavRow(item, selected = i == index, badge = if (item.section == Section.NOTIFICATIONS) app.unread else 0) {
                        app.nav.root(item.route)
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { app.dark = !app.dark }.pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(if (app.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null, Modifier.size(18.dp), tint = P.railMuted)
            Text(if (app.dark) "Day paper" else "Night desk", style = Type.Small, color = P.railMuted)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(user.initials, 34)
            Column(Modifier.weight(1f)) {
                Text(user.fullName, style = Type.SmallStrong, color = P.railInk, maxLines = 1)
                Text("@${user.username}", style = Type.Tiny, color = P.railMuted, maxLines = 1)
            }
            IconAction(Icons.AutoMirrored.Rounded.Logout, "Sign out", { app.signOut() }, tint = P.railMuted, size = 32, onRail = true)
        }
    }
}

@Composable
private fun NavRow(item: NavItem, selected: Boolean, badge: Int, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val fg by animateColorAsState(if (selected || hovered) P.railInk else P.railMuted, Motion.enter(Motion.SHORT))
    Row(
        Modifier.fillMaxWidth().height(ITEM_H).clip(RoundedCornerShape(12.dp))
            .clickable(source, indication = null, onClick = onClick).pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(item.icon, null, Modifier.size(19.dp), tint = if (selected) P.kraft else fg)
        Text(item.label, Modifier.weight(1f), style = Type.Label, color = fg)
        if (badge > 0) CountBadge(badge)
    }
}
