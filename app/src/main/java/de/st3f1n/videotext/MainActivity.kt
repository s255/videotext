package de.st3f1n.videotext

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf

data class OpenRequest(
    val nonce: Long = 0,
    val grokId: String? = null,
    val focusNew: Boolean = false,
)

class MainActivity : ComponentActivity() {
    private val request = mutableStateOf(OpenRequest())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { VideotextApp(request) }
        if (savedInstanceState == null) consume(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consume(intent)
    }

    private fun consume(intent: Intent?) {
        intent ?: return
        val grokId = intent.getStringExtra(TodoWidget.EXTRA_GROK)
        val focusNew = intent.getBooleanExtra(TodoWidget.EXTRA_NEW, false)
        if (grokId == null && !focusNew) return
        request.value = OpenRequest(
            nonce = System.nanoTime(),
            grokId = grokId,
            focusNew = focusNew && grokId == null,
        )
    }
}
