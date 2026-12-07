package com.aisuma.virtualspace

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.security.MessageDigest

/**
 * Redeem code: menghapus iklan dan membuka semua batasan.
 * Setiap iklan atau batasan baru WAJIB memeriksa [Redeem.isPremium].
 * Yang disimpan hanya hash SHA-256 kode, bukan kodenya.
 */
object Redeem {
    private const val HASH = "ff9526c687532ec465132beb9b9ddf554d3796e3cf53e956d380635722856526"

    private fun prefs(context: Context) = context.getSharedPreferences("redeem", Context.MODE_PRIVATE)

    fun isPremium(context: Context): Boolean = prefs(context).getBoolean("premium", false)

    /** True kalau kode benar; status premium langsung disimpan. */
    fun redeem(context: Context, code: String): Boolean {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(code.trim().uppercase(java.util.Locale.ROOT).toByteArray())
            .joinToString("") { "%02x".format(it) }
        if (hash != HASH) return false
        prefs(context).edit().putBoolean("premium", true).apply()
        return true
    }
}

/** Tombol redeem + dialog; setelah berhasil menampilkan status premium. */
@Composable
fun RedeemSection(premium: Boolean, onUnlocked: () -> Unit) {
    if (premium) {
        Text("✓ Premium: tanpa iklan, tanpa batasan", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    TextButton(onClick = { open = true }) { Text("Redeem code") }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Redeem code") },
        text = {
            Column {
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        wrong = false
                    },
                    label = { Text("Kode") },
                    isError = wrong,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (wrong) Text("Kode salah", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (Redeem.redeem(context, code)) {
                        open = false
                        onUnlocked()
                    } else {
                        wrong = true
                    }
                },
            ) { Text("Pakai") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Batal") } },
    )
}
