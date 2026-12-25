package org.umn.tanipadu.ui.navigation

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.umn.tanipadu.data.Role

data class TabItem(val route: String, val label: String, val icon: ImageVector, val isAction: Boolean = false)

fun tabsFor(role: Role?): List<TabItem> = when (role) {
    Role.PENJUAL -> listOf(
        TabItem(Routes.SELLER_HOME, "Beranda", Icons.Outlined.Home),
        TabItem(Routes.SELLER_SALES, "Penjualan", Icons.Outlined.Spa),
        TabItem(Routes.SELLER_SELL, "Jual", Icons.Filled.Add, isAction = true),
        TabItem(Routes.SELLER_INCOMING, "Tawaran", Icons.AutoMirrored.Outlined.ReceiptLong),
        TabItem(Routes.SELLER_PRICES, "Harga", Icons.AutoMirrored.Outlined.TrendingUp),
    )
    Role.PEMBELI -> listOf(
        TabItem(Routes.BUYER_HOME, "Beranda", Icons.Outlined.Home),
        TabItem(Routes.BUYER_MARKET, "Pasar", Icons.Outlined.Storefront),
        TabItem(Routes.BUYER_ORDERS, "Pesanan", Icons.AutoMirrored.Outlined.Assignment),
        TabItem(Routes.BUYER_PRICES, "Harga", Icons.AutoMirrored.Outlined.TrendingUp),
    )
    Role.LOGISTIK -> listOf(
        TabItem(Routes.MITRA_HOME, "Beranda", Icons.Outlined.Home),
        TabItem(Routes.MITRA_TASKS, "Tugas", Icons.Outlined.Inventory2),
        TabItem(Routes.MITRA_ROUTE, "Rute", Icons.Outlined.Map),
    )
    Role.ADMIN -> listOf(
        TabItem(Routes.ADMIN_HOME, "Beranda", Icons.Outlined.Home),
        TabItem(Routes.ADMIN_PRICES, "Harga", Icons.AutoMirrored.Outlined.TrendingUp),
        TabItem(Routes.ADMIN_ANALYTICS, "Analitik", Icons.Outlined.BarChart),
        TabItem(Routes.ADMIN_ACTIVITY, "Aktivitas", Icons.Outlined.MonitorHeart),
        TabItem(Routes.ADMIN_USERS, "Pengguna", Icons.Outlined.People),
    )
    null -> emptyList()
}

fun String.routeBase(): String = substringBefore("?")

@Composable
fun RoleBottomBar(tabs: List<TabItem>, currentRoute: String?, badges: Map<String, Int>, onSelect: (TabItem) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        tabs.forEach { tab ->
            if (tab.isAction) {
                NavigationBarItem(
                    selected = false,
                    onClick = { onSelect(tab) },
                    icon = {
                        FloatingActionButton(
                            onClick = { onSelect(tab) },
                            modifier = Modifier.size(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            containerColor = MaterialTheme.colorScheme.primary,
                            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                        ) { Icon(tab.icon, contentDescription = "Jual Panen") }
                    },
                )
            } else {
                val selected = currentRoute?.routeBase() == tab.route.routeBase()
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    icon = {
                        val count = badges[tab.route] ?: 0
                        BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
                            Icon(tab.icon, contentDescription = null)
                        }
                    },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
