package org.umn.tanipadu.util

import android.util.Patterns

object Validators {

    fun required(value: String, label: String): String? =
        if (value.isBlank()) "$label wajib diisi" else null

    fun name(value: String): String? = when {
        value.isBlank() -> "Nama lengkap wajib diisi"
        value.trim().length < 3 -> "Nama minimal 3 huruf"
        value.any { it.isDigit() } -> "Nama tidak boleh berisi angka"
        else -> null
    }

    fun email(value: String): String? = when {
        value.isBlank() -> "Email wajib diisi"
        !Patterns.EMAIL_ADDRESS.matcher(value.trim()).matches() -> "Format email belum benar, contoh: nama@email.com"
        else -> null
    }

    fun password(value: String): String? = when {
        value.isEmpty() -> "Kata sandi wajib diisi"
        value.length < 8 -> "Kata sandi minimal 8 karakter"
        else -> null
    }

    fun loginPassword(value: String): String? =
        if (value.isEmpty()) "Kata sandi wajib diisi" else null

    fun recoveryCode(value: String): String? =
        if (value.matches(Regex("[0-9]{6}"))) null else "Masukkan 6 digit kode dari email"

    fun phone(value: String): String? {
        val compact = value.replace(" ", "").replace("-", "")
        return when {
            compact.isBlank() -> "Nomor WhatsApp wajib diisi"
            !compact.all(Char::isDigit) -> "Nomor hanya boleh berisi angka"
            !compact.startsWith("08") && !compact.startsWith("628") -> "Nomor diawali 08 atau 628"
            compact.length !in 10..14 -> "Nomor WhatsApp 10 sampai 14 digit"
            else -> null
        }
    }

    fun wholeNumber(value: String, label: String, min: Int = 1, max: Int = Int.MAX_VALUE, unit: String = ""): String? {
        val satuan = if (unit.isBlank()) "" else " $unit"
        return when {
            value.isBlank() -> "$label wajib diisi"
            !value.all(Char::isDigit) -> "$label hanya boleh angka"
            value.length > 9 -> "$label terlalu besar"
            value.toInt() < min -> "$label minimal $min$satuan"
            value.toInt() > max -> "$label maksimal $max$satuan"
            else -> null
        }
    }

    fun address(value: String): String? = when {
        value.isBlank() -> "Detail alamat wajib diisi"
        value.trim().length < 10 -> "Tulis lebih lengkap, contoh nama jalan atau patokan"
        value.length > 120 -> "Detail alamat maksimal 120 karakter"
        else -> null
    }

    fun maxLength(value: String, label: String, max: Int): String? =
        if (value.length > max) "$label maksimal $max karakter" else null
    val kendalaReasons = listOf("Barang rusak", "Jumlah kurang", "Tidak sesuai foto", "Terlambat", "Lainnya")

    fun kendalaNeedsPhoto(alasan: String): Boolean = alasan in listOf("Barang rusak", "Jumlah kurang", "Tidak sesuai foto")

    fun kendalaReason(alasan: String): String? = if (alasan !in kendalaReasons) "Pilih alasan kendala" else null

    fun kendalaNote(alasan: String, catatan: String): String? = if (alasan == "Lainnya") required(catatan, "Catatan kendala") else null

    fun kendalaPhoto(alasan: String, adaFoto: Boolean): String? = if (kendalaNeedsPhoto(alasan) && !adaFoto) "Foto bukti wajib untuk $alasan" else null
}
