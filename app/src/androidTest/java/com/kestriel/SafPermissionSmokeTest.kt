package com.kestriel

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SafPermissionSmokeTest {

    @Test
    fun openDocumentTreeIntentResolvable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        val resolved = intent.resolveActivity(context.packageManager)
        assertTrue(
            "ACTION_OPEN_DOCUMENT_TREE must resolve on tablet targets",
            resolved != null,
        )
    }

    @Test
    fun openDocumentIntentResolvable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        val resolved = intent.resolveActivity(context.packageManager)
        assertTrue(
            "ACTION_OPEN_DOCUMENT must resolve on tablet targets",
            resolved != null,
        )
    }
}
