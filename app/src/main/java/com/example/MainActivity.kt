package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import com.example.domain.IncomingShareIntentPayload
import com.example.ui.M245App
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val incomingShareState = MutableStateFlow<IncomingShareIntentPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Avoid re-consuming the same launch Intent on configuration recreation
        if (savedInstanceState == null) {
            dispatchShareIntentIfPresent(intent)
        }

        setContent {
            val pendingShare by incomingShareState.collectAsState()
            M245App(
                incomingShare = pendingShare,
                onConsumeIncomingShare = { batchId ->
                    if (incomingShareState.value?.batchId == batchId) {
                        incomingShareState.value = null
                    }
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchShareIntentIfPresent(intent)
    }

    private fun dispatchShareIntentIfPresent(intent: Intent?) {
        val payload = extractSharePayload(intent) ?: return
        incomingShareState.value = payload
    }

    private fun extractSharePayload(intent: Intent?): IncomingShareIntentPayload? {
        if (intent == null) return null
        val action = intent.action ?: return null
        if (action != Intent.ACTION_SEND &&
            action != Intent.ACTION_SEND_MULTIPLE &&
            action != Intent.ACTION_VIEW
        ) {
            return null
        }

        val uris = LinkedHashSet<Uri>()

        when (action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let {
                    uris.add(it)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.forEach { uris.add(it) }
            }
            Intent.ACTION_VIEW -> {
                intent.data?.let { uris.add(it) }
            }
        }

        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i)?.uri?.let { uris.add(it) }
            }
        }

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()

        val payload = IncomingShareIntentPayload(
            batchId = System.currentTimeMillis(),
            action = action,
            mimeType = intent.type,
            uris = uris.toList(),
            sharedText = sharedText,
            sharedSubject = sharedSubject
        )
        return payload.takeIf { it.hasContent }
    }
}
