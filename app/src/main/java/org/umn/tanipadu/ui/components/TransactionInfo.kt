package org.umn.tanipadu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.umn.tanipadu.data.*
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.util.rupiah

@Composable
fun PaymentInfo(interest: Interest) {
    InfoBanner(
        when {
            interest.dibayar -> "Pembayaran sudah dikonfirmasi penjual"
            interest.mintaBatal != null -> "Tahan pembayaran dulu, penjual sedang memutuskan pembatalan"
            else -> "Bayar ${interest.totalBarang.rupiah()} ke penjual lewat WhatsApp"
        },
        if (interest.dibayar) TaniTheme.colors.success else TaniTheme.colors.warning,
        Icons.Outlined.Info,
    )
}

@Composable
fun KendalaInfo(interest: Interest) {
    interest.kendala?.let { k ->
        Spacer(Modifier.height(14.dp))
        InfoBanner(
            if (k.status == KendalaStatus.DILAPORKAN) "Kendala dicek admin: ${k.alasan}"
            else "Keputusan admin: ${k.keputusan}",
            if (k.status == KendalaStatus.DILAPORKAN) TaniTheme.colors.warning else TaniTheme.colors.info,
            Icons.Outlined.Info,
        )
    }
}

@Composable
fun MitraContact(delivery: Delivery?, mitra: Profile?) {
    Spacer(Modifier.height(14.dp))
    if (delivery == null || mitra == null) {
        InfoBanner("Mencari Mitra Logistik", TaniTheme.colors.neutral, Icons.Outlined.Schedule)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.LocalShipping, TaniTheme.colors.info, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(mitra.nama, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${delivery.kode} · Mitra Logistik",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Pill(delivery.status.label, if (delivery.status == DeliveryStatus.DIBATALKAN) TaniTheme.colors.danger else TaniTheme.colors.info, Modifier.padding(start = 8.dp))
        }
    }
}
