package com.example.ui.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * Device-local store mapping chat conversation/user IDs to saved phone numbers
 * so phone numbers remain private on the user's device and auto-fill on repeat calls.
 */
class ContactPhoneStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPhone(contactKey: String): String =
        if (contactKey.isBlank()) "" else prefs.getString(contactKey, "") ?: ""

    fun savePhone(contactKey: String, phone: String) {
        if (contactKey.isBlank()) return
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) {
            prefs.edit().remove(contactKey).apply()
        } else {
            prefs.edit().putString(contactKey, cleaned).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "daymark_contact_phones"
    }
}

/**
 * Launches the system phone dialer with the given number (zero dangerous permissions required).
 */
fun launchPhoneDialer(context: Context, rawPhone: String): Boolean {
    val sanitized = rawPhone.trim().filter { it.isDigit() || it == '+' }
    if (sanitized.isEmpty()) return false
    val intent = Intent(Intent.ACTION_DIAL).apply {
        data = Uri.parse("tel:$sanitized")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickCallSheet(
    contactName: String? = null,
    contactKey: String? = null,
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val phoneStore = remember(context) { ContactPhoneStore(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var phone by remember(contactKey) {
        mutableStateOf(if (!contactKey.isNullOrBlank()) phoneStore.getPhone(contactKey) else "")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (!contactName.isNullOrBlank()) "Call $contactName"
                else stringResource(R.string.call_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (!contactKey.isNullOrBlank())
                    "Saved privately on your device for 1-tap calling from this chat."
                else
                    "Opens your device phone dialer to place a real call.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { value ->
                    phone = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                },
                label = { Text(stringResource(R.string.call_phone_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("call_phone_input")
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (!contactKey.isNullOrBlank()) {
                            phoneStore.savePhone(contactKey, phone)
                        }
                        val launched = launchPhoneDialer(context, phone)
                        if (launched) {
                            onDismiss()
                        } else {
                            onError("Could not open phone dialer")
                        }
                    },
                    enabled = phone.any { it.isDigit() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("call_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.call_now))
                }
            }
        }
    }
}
