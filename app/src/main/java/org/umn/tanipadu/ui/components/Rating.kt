package org.umn.tanipadu.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.umn.tanipadu.data.Rating
import org.umn.tanipadu.ui.theme.TaniTheme
import java.util.Locale

@Composable
fun StarRow(value: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { index ->
            Icon(
                if (index < value) Icons.Filled.Star else Icons.Outlined.StarOutline,
                null,
                tint = if (index < value) TaniTheme.colors.harvest.main else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(size),
            )
        }
    }
}

@Composable
fun StarPicker(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { star ->
            Icon(
                if (star <= value) Icons.Filled.Star else Icons.Outlined.StarOutline,
                "$star bintang",
                tint = if (star <= value) TaniTheme.colors.harvest.main else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .size(40.dp)
                    .selectable(selected = star == value, role = Role.RadioButton) { onChange(star) },
            )
        }
    }
}

fun ratingLabel(stars: Int): String = when (stars) {
    1 -> "Buruk"
    2 -> "Kurang"
    3 -> "Cukup"
    4 -> "Bagus"
    5 -> "Sangat bagus"
    else -> "Ketuk bintang"
}

fun Rating.teks(): String = String.format(Locale.forLanguageTag("id-ID"), "%.1f", rata)

@Composable
fun RatingBadge(rating: Rating?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Star, null, tint = TaniTheme.colors.harvest.main, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        if (rating == null || rating.jumlah == 0) {
            Text("Belum ada ulasan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(rating.teks(), style = MaterialTheme.typography.labelLarge)
            Text(" · ${rating.jumlah} ulasan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
